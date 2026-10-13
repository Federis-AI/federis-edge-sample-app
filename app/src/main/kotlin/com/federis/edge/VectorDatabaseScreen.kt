package com.federis.edge.sample

import android.app.AlertDialog
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import com.federis.edge.rag.*
import com.federis.edge.vector.*
import kotlinx.coroutines.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Explicit administration demo; no model calls, fake embeddings or automatic database creation. */
class VectorDatabaseScreen(private val context: Context, private val changed: () -> Unit, private val run: (suspend () -> Unit) -> Unit) {
    private val manager = AtomicReference<AndroidVectorDatabase?>(null)
    private val disposed = AtomicBoolean(false)
    // App-owned demo namespace. Production hosts must resolve authenticated collection ownership.
    private val access = VectorDatabaseAccess { database, _, _ -> !disposed.get() && database == "local_rag" }
    @Volatile private var message = "No database opened. Install / open creates or reopens an encrypted local database only after you tap it."
    @Volatile private var information = ""
    @Volatile private var collections = emptyList<VectorCollectionInfo>()
    private var collectionId = "documents"
    private var providerId = "local-embedding"
    private var modelId = ""
    private var dimensions = "384"

    fun render(parent: LinearLayout, busy: Boolean, back: () -> Unit) {
        fun text(value: String) = parent.addView(TextView(context).apply { text = value; textSize = 14f; setPadding(16, 12, 16, 12) })
        fun button(title: String, enabled: Boolean = !busy, action: () -> Unit) = parent.addView(Button(context).apply { text = title; isEnabled = enabled; setOnClickListener { action() } })
        fun field(label: String, value: String, assign: (String) -> Unit) {
            text(label)
            parent.addView(EditText(context).apply {
                setText(value); isSingleLine = true; isEnabled = !busy
                filters = arrayOf(android.text.InputFilter.LengthFilter(256))
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { assign(s.toString()) }
                    override fun afterTextChanged(s: Editable?) = Unit
                })
            })
        }
        text("Local vector database")
        text("Encrypted SQLite storage inside this app. No server, network or extension download. Install creates storage; embedding models and governed document indexing are configured separately. This demo uses app-owned management authorization.")
        button("Back to Models", action = back)
        text(message)
        if (information.isNotEmpty()) text(information)
        button("Install / open local vector database", !busy && manager.get() == null) {
            operation {
                val opened = AndroidVectorDatabase.install(context, "local_rag", access)
                try {
                    currentCoroutineContext().ensureActive()
                    if (disposed.get()) throw CancellationException("Screen closed")
                    manager.set(opened)
                    if (disposed.get()) { manager.compareAndSet(opened, null); throw CancellationException("Screen closed") }
                    refresh(opened); message = "Local database ready. Closing preserves its collections."
                } catch (e: Exception) {
                    manager.compareAndSet(opened, null)
                    withContext(NonCancellable) { opened.close() }
                    throw e
                }
            }
        }
        val database = manager.get()
        if (database == null) {
            button("Delete stored database / key (including unreadable data)") {
                confirm("Delete stored local database?", "This removes this app's local RAG database and key, including unreadable data. This cannot be undone.") {
                    operation { AndroidVectorDatabase.uninstall(context, "local_rag", access); information = ""; collections = emptyList(); message = "Stored database and key removed." }
                }
            }
        }
        if (database != null) {
            button("Refresh database / collection information") { operation { refresh(database) } }
            button("Check database integrity") { operation { database.checkIntegrity(); message = "SQLite structure and encrypted collection payloads passed integrity checks." } }
            button("Compact database storage") { operation { database.compact(); refresh(database); message = "Unused SQLite pages reclaimed." } }
            field("Collection ID · letters, numbers, underscore or hyphen (max 32)", collectionId) { collectionId = it }
            field("Embedding provider ID · must match your governed adapter", providerId) { providerId = it }
            field("Exact embedding model ID / version · required", modelId) { modelId = it }
            field("Embedding dimensions · 1 to 4096", dimensions) { dimensions = it }
            button("Create empty vector collection") {
                val capturedId = collectionId
                val identity = try { RagIndexIdentity(providerId, modelId, dimensions.toInt(), "local-document-qa", "private", 512, 64) }
                catch (_: Exception) { message = "Enter valid embedding IDs and dimensions before creating a collection."; changed(); return@button }
                operation {
                    val created = database.createCollection(capturedId, identity)
                    created.close(); refresh(database)
                    message = "Empty collection created. Register this exact embedding model and signed RAG routes before indexing documents."
                }
            }
            for (collection in collections) {
                val metadata = collection.metadata
                text("${collection.collectionId} · ${metadata.stats.documents} documents / ${metadata.stats.chunks} chunks\n${metadata.identity.embeddingModelId} · ${metadata.identity.dimensions} dimensions · ${metadata.identity.classification}\nRevision ${metadata.revision} · estimated ${metadata.stats.estimatedBytes / 1024} KiB payload")
                button("Delete collection · ${collection.collectionId}") {
                    confirm("Delete ${collection.collectionId}?", "Its stored document passages and vectors will be removed. Models are unaffected.") {
                        operation { database.deleteCollection(collection.collectionId); refresh(database); message = "Collection deleted." }
                    }
                }
            }
            button("Close database · keep data") {
                operation { database.close(); manager.compareAndSet(database, null); information = ""; collections = emptyList(); message = "Database closed. Install / open will reopen its persistent collections." }
            }
            button("Uninstall local database and delete data") {
                confirm("Delete local database?", "This removes all collections and the database encryption key from this app. This cannot be undone.") {
                    operation {
                        try { database.uninstall() } finally { manager.compareAndSet(database, null) }
                        information = ""; collections = emptyList(); message = "Local database and key deleted."
                    }
                }
            }
        }
    }
    private suspend fun refresh(database: AndroidVectorDatabase) {
        val info = database.inspect()
        information = "Schema ${info.schemaVersion} · ${info.collections} collections · database file ${info.fileBytes / 1024} KiB\nExact cosine retrieval; bounded collections. Document text and vectors remain in encrypted persistent storage."
        collections = database.listCollections().map { database.inspectCollection(it) }
    }
    private fun operation(action: suspend () -> Unit) = run {
        try { action() }
        catch (e: CancellationException) { throw e }
        catch (e: VectorDatabaseException) { message = "Database operation denied: ${e.reason.name}" }
        catch (e: RagException) { message = "Collection operation denied: ${e.reason.name}" }
        catch (_: Exception) { message = "Invalid configuration or database operation failed. No automatic reset was performed." }
        finally { changed() }
    }
    private fun confirm(title: String, detail: String, action: () -> Unit) {
        AlertDialog.Builder(context).setTitle(title).setMessage(detail).setPositiveButton("Delete") { _, _ -> action() }.setNegativeButton(android.R.string.cancel, null).show()
    }
    suspend fun close() {
        disposed.set(true)
        manager.getAndSet(null)?.close()
    }
}
