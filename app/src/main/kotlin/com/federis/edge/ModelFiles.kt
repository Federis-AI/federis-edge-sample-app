package com.federis.edge.sample

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class ModelFile(val file: File, val bytes: Long, val sha256: String)

/** Explicit file import only. Never reads model files into the Java heap or downloads weights. */
// Synchronous commit is intentional: persistence acknowledgement is checked.
@android.annotation.SuppressLint("UseKtx")
class ModelFiles(private val context: Context) {
    private val folder = File(context.noBackupFilesDir, "local-models").apply { mkdirs() }
    private val preferences = context.getSharedPreferences("local-models", Context.MODE_PRIVATE)
    fun current(model: DeviceModel): ModelFile? {
        val name = preferences.getString("${model.name}.file", null) ?: return null
        if (!name.matches(Regex("[a-f0-9-]{36}\\.litertlm"))) return null
        val file = File(folder, name)
        val bytes = preferences.getLong("${model.name}.bytes", -1)
        val hash = preferences.getString("${model.name}.hash", null) ?: return null
        return if (file.isFile && file.length() == bytes && hash.matches(Regex("[a-f0-9]{64}"))) ModelFile(file, bytes, hash) else null
    }
    suspend fun import(model: DeviceModel, uri: Uri, progress: (Long) -> Unit): ModelFile = withContext(Dispatchers.IO) {
        require(model != DeviceModel.NANO)
        val filename = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: throw IllegalArgumentException("Missing filename")
        require(filename.endsWith(".litertlm", ignoreCase = true)) { "Select a LiteRT-LM model" }
        val old = current(model)
        val file = File(folder, "${UUID.randomUUID()}.litertlm")
        val temporary = File(folder, "${file.name}.partial")
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            context.contentResolver.openInputStream(uri)?.use { source ->
                FileOutputStream(temporary).use { target ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        total += count
                        require(total <= 8L * 1024 * 1024 * 1024) { "Model exceeds import limit" }
                        check(folder.usableSpace > count + 64L * 1024 * 1024) { "Insufficient storage" }
                        target.write(buffer, 0, count); digest.update(buffer, 0, count); progress(total)
                    }
                    target.fd.sync()
                }
            } ?: throw IllegalArgumentException("File unavailable")
            require(total >= 1024) { "Model is empty or invalid" }
            check(temporary.renameTo(file))
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            check(preferences.edit().putString("${model.name}.file", file.name).putLong("${model.name}.bytes", total)
                .putString("${model.name}.hash", hash).commit())
            old?.file?.delete()
            ModelFile(file, total, hash)
        } catch (e: Throwable) { temporary.delete(); file.delete(); throw e }
    }
    fun rememberDirectory(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        check(preferences.edit().putString("discoveryDirectory", uri.toString()).commit())
    }
    suspend fun discover(): List<Pair<DeviceModel, Uri>> = withContext(Dispatchers.IO) {
        val directory = preferences.getString("discoveryDirectory", null)?.let(Uri::parse) ?: return@withContext emptyList()

        val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(directory, android.provider.DocumentsContract.getTreeDocumentId(directory))
        val found = mutableListOf<Pair<DeviceModel, Uri>>()
        context.contentResolver.query(children, arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val model = AutoModelSelection.identify(cursor.getString(1)) ?: continue
                found.add(model to android.provider.DocumentsContract.buildDocumentUriUsingTree(directory, cursor.getString(0)))
            }
        }
        found.sortedBy { it.first.ordinal }
    }
    suspend fun verify(model: DeviceModel): ModelFile = withContext(Dispatchers.IO) {
        val record = current(model) ?: throw IllegalStateException("Import a model first")
        val digest = MessageDigest.getInstance("SHA-256")
        record.file.inputStream().use { source ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = source.read(buffer); if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        check(digest.digest().joinToString("") { "%02x".format(it) } == record.sha256) { "Model changed since import" }
        record
    }
    suspend fun remove(model: DeviceModel) = withContext(Dispatchers.IO) {
        val old = current(model)
        check(preferences.edit().remove("${model.name}.file").remove("${model.name}.bytes").remove("${model.name}.hash").commit())
        check(old == null || old.file.delete())
    }
}
