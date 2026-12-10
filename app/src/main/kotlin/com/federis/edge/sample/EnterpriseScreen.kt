package com.federis.edge.sample

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*
import com.federis.edge.Completion
import com.federis.edge.Request
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

class EnterpriseScreen(private val activity: Activity, private val changed: () -> Unit,
    private val run: (suspend () -> Unit) -> Unit, private val ready: () -> Boolean,
    private val generate: suspend (Request) -> Completion, private val cancelModel: () -> Unit) {
    companion object { const val IMPORT = 303; const val EXPORT = 304 }
    private val session = EnterpriseSession()
    private var pendingExport: Pair<Long, String>? = null
    private var pendingImport: Long? = null
    private var fileMessage = ""
    fun clear() { session.clear(); pendingExport = null; pendingImport = null; fileMessage = "" }
    fun open(choice: EnterpriseUseCase) { clear(); session.update(EnterpriseInput(choice, "")) }
    private fun picker(intent: Intent, code: Int) {
        try { activity.startActivityForResult(intent, code) }
        catch (_: Exception) { pendingExport = null; pendingImport = null; fileMessage = "No compatible document app is available."; changed() }
    }
    fun result(code: Int, result: Int, data: Intent?) {
        if (code == IMPORT) {
            val ticket = pendingImport; pendingImport = null
            if (ticket == null || result != Activity.RESULT_OK || data?.data == null) return
            val uri = data.data!!
            run {
                try {
                    val text = withContext(Dispatchers.IO) {
                        val raw = activity.contentResolver.openInputStream(uri)?.use { stream ->
                            val buffer = java.io.ByteArrayOutputStream(); val chunk = ByteArray(2048)
                            while (buffer.size() <= EnterpriseWorkflows.MAX_SOURCE_BYTES) {
                                val count = stream.read(chunk, 0, minOf(chunk.size, EnterpriseWorkflows.MAX_SOURCE_BYTES + 1 - buffer.size()))
                                if (count < 0) break
                                if (count == 0) continue
                                buffer.write(chunk, 0, count)
                            }
                            require(buffer.size() <= EnterpriseWorkflows.MAX_SOURCE_BYTES)
                            buffer.toByteArray()
                        } ?: error("Unreadable file")
                        Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString().removePrefix("\uFEFF")
                    }
                    withContext(Dispatchers.Main) {
                        if (ticket == session.revision) { session.update(session.input.copy(source = text)); pendingExport = null; fileMessage = "Text imported. Check the content before generation."; changed() }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { withContext(Dispatchers.Main) { fileMessage = "Import failed. Select a UTF-8 plain-text file up to 32,000 bytes. PDF and Word are not supported here."; changed() } }
            }
        } else if (code == EXPORT) {
            val snapshot = pendingExport; pendingExport = null
            if (snapshot == null || result != Activity.RESULT_OK || data?.data == null) return
            if (!session.matches(snapshot.first, snapshot.second)) { fileMessage = "Report changed. Review it again before saving."; changed(); return }
            val uri = data.data!!
            run {
                try {
                    withContext(Dispatchers.IO) {
                        activity.contentResolver.openOutputStream(uri, "wt")?.use { it.write(snapshot.second.toByteArray(Charsets.UTF_8)) } ?: error("Cannot write file")
                    }
                    withContext(Dispatchers.Main) { fileMessage = "Report saved to your selected destination."; changed() }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { withContext(Dispatchers.Main) { fileMessage = "Save failed. The destination may contain a partial file; inspect it before retrying."; changed() } }
            }
        }
    }
    fun render(parent: LinearLayout, busy: Boolean) {
        fun panel(): LinearLayout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL; setPadding(24, 20, 24, 20)
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = 20f }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }; parent.addView(this)
        }
        fun LinearLayout.text(value: String, heading: Boolean = false): TextView = TextView(activity).apply {
            text = value; textSize = if (heading) 21f else 15f; setTextColor(Color.rgb(23, 60, 103)); setPadding(0, 10, 0, 12)
            if (heading) setTypeface(typeface, Typeface.BOLD); isSaveEnabled = false; setTextIsSelectable(true)
            this@text.addView(this)
        }
        fun LinearLayout.button(title: String, enabled: Boolean = !busy, action: () -> Unit): Button = Button(activity).apply {
            text = title; isAllCaps = false; isEnabled = enabled; setOnClickListener { action() }; this@button.addView(this)
        }
        fun LinearLayout.editor(value: String, hint: String, viewId: Int, limit: Int, update: (String) -> Unit): EditText = EditText(activity).apply {
            id = viewId; setText(value); this.hint = hint; isSaveEnabled = false; isEnabled = !busy
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            minLines = 3; maxLines = 10; filters = arrayOf(android.text.InputFilter.LengthFilter(limit))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { update(s.toString()) }
                override fun afterTextChanged(s: Editable?) = Unit
            }); this@editor.addView(this)
        }
        val intro = panel(); intro.text("Enterprise employee tools", true)
        intro.text("Use your own notes or company policy. Your local model prepares an editable working draft; nothing is submitted to CRM, HR or a customer.")
        intro.addView(Spinner(activity).apply {
            id = R.id.enterprise_case; adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, EnterpriseUseCase.entries.map { it.title })
            val current = session.input.choice.ordinal; setSelection(current); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { if (position != current) { open(EnterpriseUseCase.entries[position]); changed() } }
            }
        })
        val choice = session.input.choice
        intro.text(choice.title, true); intro.text(choice.hint)
        intro.text(if (choice == EnterpriseUseCase.SERVICE) "Policy limit: 32,000 UTF-8 bytes. Local keyword retrieval selects up to 8 excerpts; it may miss relevant clauses. Ask a short, specific question." else "Notes limit: 1,200 UTF-8 bytes. Include the facts you want in the report. No sample facts or invented customer records are inserted.")
        intro.text("Input and drafts remain in this app session until you clear it or the activity is recreated. Use only company information you are authorized to process. Keyboard and document-provider privacy depend on your device; a cloud-backed save location can upload the exported text.")
        val message = intro.text(session.message)
        var resultPanel: LinearLayout? = null
        fun update(value: EnterpriseInput) {
            session.update(value); pendingExport = null; fileMessage = ""; resultPanel?.removeAllViews(); message.text = session.message
        }
        intro.editor(session.input.source, if (choice == EnterpriseUseCase.SERVICE) "Paste company policy text" else "Enter your visit notes", R.id.enterprise_input, 32_000) { update(session.input.copy(source = it)) }
        if (choice == EnterpriseUseCase.SERVICE) intro.editor(session.input.question, "What would you like to know?", R.id.enterprise_question, 200) { update(session.input.copy(question = it)) }
        intro.button("Import plain-text file") {
            pendingImport = session.revision
            picker(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "text/plain"; addCategory(Intent.CATEGORY_OPENABLE) }, IMPORT)
        }
        intro.button("Generate from my input", !busy && ready()) {
            fileMessage = ""; pendingExport = null
            val started = try { session.begin() } catch (e: IllegalArgumentException) { fileMessage = e.message ?: "Check the input limits."; changed(); null }
            if (started != null) {
                val (ticket, prepared) = started
                run {
                    try {
                        val completion = generate(prepared.request)
                        withContext(Dispatchers.Main) { session.finish(ticket, prepared, completion); changed() }
                    } catch (e: CancellationException) {
                        withContext(NonCancellable + Dispatchers.Main) { session.fail(ticket, "Generation cancelled. No report delivered."); changed() }; throw e
                    } catch (_: Exception) {
                        withContext(Dispatchers.Main) { session.fail(ticket, "Generation failed. No report delivered. Retry explicitly after checking the model."); changed() }
                    }
                }
            }
        }.id = R.id.enterprise_generate
        if (!ready()) intro.text("Load a local model on Models to generate a report. There is no template or cloud fallback.")
        if (session.pending) intro.button("Cancel generation", true) { session.fail(session.revision, "Generation cancelled. No report delivered."); cancelModel(); changed() }
        intro.button("Clear notes and report") { clear(); changed() }
        if (fileMessage.isNotBlank()) intro.text(fileMessage)
        resultPanel = panel()
        session.document?.let { document ->
            val output = resultPanel!!; output.text("Review and edit your report", true)
            output.text("Selected source excerpts (${document.prepared.excerpts.size}). Company policies and employee notes are not independently verified.")
            document.prepared.excerpts.forEach { output.text("[${it.id}] ${it.text}") }
            document.sections.forEachIndexed { index, section ->
                output.text("${choice.sectionTitle(section.key)} · source ${section.refs.joinToString(", ")}", true)
                output.editor(session.edits[index], "Edit this section", View.generateViewId(), 3000) { session.edit(index, it); pendingExport = null }
            }
            output.text("Check facts, names, dates, commitments and citations. Reference IDs only identify source excerpts; they do not verify the model's claims. Your edits are not rechecked by AI.")
            output.button("Review and save report") {
                val snapshot = runCatching { session.export() }.getOrElse { fileMessage = "Each report section must contain valid text within 3,000 UTF-8 bytes."; changed(); return@button }
                AlertDialog.Builder(activity).setTitle("Save this report and its source excerpts?").setMessage(snapshot.second)
                    .setNegativeButton("Keep editing", null).setPositiveButton("Choose save location") { _, _ ->
                        if (session.matches(snapshot.first, snapshot.second)) {
                            pendingExport = snapshot
                            picker(Intent(Intent.ACTION_CREATE_DOCUMENT).apply { type = "text/plain"; addCategory(Intent.CATEGORY_OPENABLE); putExtra(Intent.EXTRA_TITLE, when (choice) { EnterpriseUseCase.FIELD -> "federis-field-service-report.txt"; EnterpriseUseCase.SALES -> "federis-sales-visit-report.txt"; EnterpriseUseCase.SERVICE -> "federis-policy-answer.txt" }) }, EXPORT)
                        } else { fileMessage = "Report changed. Review it again."; changed() }
                    }.show()
            }
        }
    }
}
