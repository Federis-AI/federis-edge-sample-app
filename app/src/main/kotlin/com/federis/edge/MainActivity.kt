package com.federis.edge.sample

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.*
import com.federis.edge.*
import kotlinx.coroutines.*
import java.text.DateFormat
import java.util.Date

/** Native model settings and governed completion. No model is loaded implicitly. */
class MainActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var controller: ShowcaseController? = null
    private lateinit var scroll: ScrollView
    private lateinit var body: LinearLayout
    private lateinit var status: TextView
    private var page = 4
    private val probe = RuntimeProbe()
    private val runtimes = DeviceRuntimeRegistry(probe)
    private lateinit var modelFiles: ModelFiles
    private var nano: NanoAccess? = null
    private var modelChoice = DeviceModel.E2B
    private var useGpu = false
    private var importingModel: DeviceModel? = null
    private var modelMessage = "No model loaded. Choose a file or explicitly enable ML Kit."
    private var nanoMessage = "Not checked"
    private var modelJob: Job? = null
    private var scenario = ShowcaseScenario.APPROVED
    private var input = scenario.request.prompt
    private var purpose = scenario.request.purpose
    private var classification = scenario.request.classification
    private var report: ShowcaseReport? = null
    private var advisory: ShowcaseEvaluation? = null
    private var records: List<AuditEvent>? = null
    private var policyMessage: String? = null
    private var busy = false
    private var unavailable = false
    private val ink = Color.rgb(23, 60, 103)
    private val muted = Color.rgb(83, 101, 119)
    private val accent = Color.rgb(0, 119, 103)
    private val paper = Color.rgb(244, 247, 250)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modelFiles = ModelFiles(applicationContext)
        modelChoice = savedInstanceState?.getString("modelChoice")?.let { runCatching { DeviceModel.valueOf(it) }.getOrNull() }?.takeIf { it != DeviceModel.NANO } ?: DeviceModel.E2B
        importingModel = savedInstanceState?.getString("importingModel")?.let { runCatching { DeviceModel.valueOf(it) }.getOrNull() }
        useGpu = savedInstanceState?.getBoolean("useGpu") ?: false
        page = savedInstanceState?.getInt("page", 4) ?: 4
        scenario = savedInstanceState?.getString("scenario")?.let { runCatching { ShowcaseScenario.valueOf(it) }.getOrNull() } ?: ShowcaseScenario.APPROVED
        input = scenario.request.prompt; purpose = scenario.request.purpose; classification = scenario.request.classification
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(paper) }
        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val system = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(system.left, system.top, system.right, system.bottom)
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(16)); setBackgroundColor(ink) }
        header.addView(ImageView(this).apply { setImageResource(R.drawable.ic_edge_demo); contentDescription = getString(R.string.app_name) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val headings = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        headings.addView(label(getString(R.string.app_name), 22f, Color.WHITE, true))
        status = label(getString(R.string.initializing), 11f, Color.rgb(190, 220, 234), false)
        headings.addView(status); header.addView(headings, LinearLayout.LayoutParams(0, -2, 1f)); root.addView(header)
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), dp(6), dp(8), dp(6)); setBackgroundColor(Color.WHITE) }
        for ((index, title) in resources.getStringArray(R.array.tabs).withIndex()) {
            val tab = Button(this).apply { text = title; textSize = 11f; isAllCaps = false; minWidth = 0; minimumWidth = 0; setPadding(0, 0, 0, 0); setTextColor(ink); background = shape(Color.WHITE, 0f) }
            tab.setOnClickListener { page = index; render(); scroll.smoothScrollTo(0, 0) }
            tabs.addView(tab, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
        root.addView(tabs)
        scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(24)) }
        scroll.addView(body); root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f)); setContentView(root)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        render(); initialize()
    }
    private fun initialize() {
        unavailable = false; status.setText(R.string.initializing); render()
        scope.launch {
            try {
                val created = ShowcaseAndroidFactory.create(applicationContext, runtimes, probe)
                if (!isActive) { created.close(); return@launch }
                controller = created
                ui { status.setText(R.string.ready); render() }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { ui { unavailable = true; status.setText(R.string.init_denied); render() } }
        }
    }
    private fun render() {
        body.removeAllViews()
        if (unavailable) {
            val card = card(); card.addView(label(getString(R.string.init_denied), 16f, ink, true))
            card.addView(label(getString(R.string.init_help), 14f, muted))
            card.addView(action(R.string.retry, enabled = true) { initialize() }); return
        }
        when (page) { 0 -> playground(); 1 -> policy(); 2 -> audit(); 3 -> integration(); else -> settings() }
        body.addView(label(getString(R.string.footer), 11f, muted).apply { setPadding(dp(4), dp(16), dp(4), 0) })
    }
    private fun settings() {
        val local = card()
        local.addView(label(getString(R.string.models_title), 25f, ink, true))
        local.addView(label(getString(R.string.models_intro), 14f, muted))
        val choice = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Gemma 4 E2B", "Gemma 4 E4B"))
            setSelection(if (modelChoice == DeviceModel.E4B) 1 else 0); isEnabled = !busy
        }
        choice.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val selected = if (position == 0) DeviceModel.E2B else DeviceModel.E4B
                if (modelChoice != selected) { modelChoice = selected; render() }
            }
        }
        local.addView(choice)
        local.addView(CheckBox(this).apply {
            setText(R.string.use_gpu); isChecked = useGpu; isEnabled = !busy
            setOnCheckedChangeListener { _, checked -> useGpu = checked }
        })
        modelFiles.current(modelChoice)?.let {
            local.addView(label(getString(R.string.imported_model, it.bytes / 1_048_576, it.sha256), 11f, muted).apply { setTextIsSelectable(true) })
        }
        local.addView(label(modelMessage, 13f, ink))
        local.addView(action(R.string.import_model) {
            AlertDialog.Builder(this).setTitle(R.string.import_model).setMessage(R.string.model_identity_notice)
                .setPositiveButton(R.string.select_file) { _, _ ->
                    importingModel = modelChoice
                    @Suppress("DEPRECATION")
                    startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                        type = "*/*"; addCategory(android.content.Intent.CATEGORY_OPENABLE)
                        putExtra(android.content.Intent.EXTRA_LOCAL_ONLY, true)
                    }, 200)
                }.setNegativeButton(android.R.string.cancel, null).show()
        })
        local.addView(action(R.string.load_model, enabled = !busy && controller != null && modelFiles.current(modelChoice) != null) {
            val selected = modelChoice; val gpu = useGpu
            modelAction {
                modelMessage = "Verifying model fingerprint…"; ui { render() }
                val file = modelFiles.verify(selected)
                runtimes.unload()
                val cache = java.io.File(cacheDir, "litert-${selected.name}-${file.sha256.take(12)}").apply { mkdirs() }
                modelMessage = "Loading ${selected.modelId} on ${if (gpu) "GPU" else "CPU"}…"; ui { render() }
                val loaded = LiteRtLoadedRuntime(com.federis.edge.litert.LiteRtRuntime.load(file.file.absolutePath, cache.absolutePath, gpu))
                activate(selected, loaded)
            }
        })
        local.addView(action(R.string.remove_model) { modelAction { runtimes.unload(); modelFiles.remove(modelChoice); modelMessage = "Imported model removed" } })
        local.addView(action(R.string.unload_model) { modelAction { runtimes.unload(); modelMessage = "Model unloaded; inference is blocked" } })
        if (busy && modelJob != null) local.addView(action(R.string.cancel_loading, enabled = true) { modelJob?.cancel() })
        val system = card()
        system.addView(label(getString(R.string.nano_title), 20f, ink, true))
        system.addView(label(getString(R.string.nano_privacy), 13f, muted))
        system.addView(label(nanoMessage, 13f, ink))
        system.addView(action(R.string.check_nano) {
            AlertDialog.Builder(this).setTitle(R.string.check_nano).setMessage(R.string.nano_privacy)
                .setPositiveButton(R.string.enable_nano) { _, _ -> modelAction {
                    if (nano == null) nano = NanoFactory.create(applicationContext)
                    nanoMessage = nano!!.status()
                } }.setNegativeButton(android.R.string.cancel, null).show()
        })
        system.addView(action(R.string.download_nano, enabled = !busy && nano != null && NanoFactory.included) {
            AlertDialog.Builder(this).setTitle(R.string.download_nano).setMessage(R.string.nano_download_notice)
                .setPositiveButton(R.string.download_nano) { _, _ -> modelAction {
                    nano!!.download { value -> ui { nanoMessage = value; render() } }; nanoMessage = nano!!.status()
                } }.setNegativeButton(android.R.string.cancel, null).show()
        })
        system.addView(action(R.string.load_nano, enabled = !busy && nano != null && NanoFactory.included) {
            modelAction { runtimes.unload(); activate(DeviceModel.NANO, nano!!.load()) }
        })
    }
    private suspend fun activate(model: DeviceModel, loaded: LoadedDeviceRuntime) {
        try { currentCoroutineContext().ensureActive(); runtimes.activate(model, loaded) }
        catch (e: Throwable) { withContext(NonCancellable) { loaded.close() }; throw e }
        controller!!.selectRoute(model.route)
        modelMessage = "Loaded · ${model.modelId}"; ui { status.text = modelMessage }
    }
    private fun modelAction(operation: suspend () -> Unit) {
        if (busy || controller == null) return
        busy = true; render()
        modelJob = scope.launch {
            try { operation() }
            catch (_: CancellationException) { modelMessage = "Operation cancelled" }
            catch (_: Exception) { modelMessage = "Model operation failed. Check model format, storage, device support and memory. No fallback was used." }
            finally { ui { busy = false; modelJob = null; render() } }
        }
    }
    @Deprecated("Android Activity file picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 200 && resultCode == RESULT_OK) data?.data?.let { uri ->
            val selected = importingModel ?: modelChoice
            importingModel = null
            modelAction {
                runtimes.unload()
                var last = 0L
                modelFiles.import(selected, uri) { bytes ->
                    if (bytes - last >= 32L * 1_048_576) { last = bytes; ui { modelMessage = "Importing ${bytes / 1_048_576} MiB…"; render() } }
                }
                modelMessage = "Imported ${selected.modelId}. Tap Load to validate the LiteRT-LM file and initialize inference."
            }
        }
    }
    private fun playground() {
        val intro = card()
        intro.addView(label(getString(R.string.demo_badge), 10f, accent, true))
        intro.addView(label(getString(R.string.play_title), 25f, ink, true))
        intro.addView(label(getString(R.string.play_intro), 14f, muted))
        val selection = card()
        selection.addView(label(getString(R.string.choose_scenario), 14f, ink, true))
        val names = resources.getStringArray(R.array.scenario_names)
        val spinner = Spinner(this).apply { id = R.id.scenario_selector }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names.toList())
        spinner.setSelection(scenario.ordinal); spinner.isEnabled = !busy
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val next = ShowcaseScenario.entries[position]
                if (next != scenario) { scenario = next; input = next.request.prompt; purpose = next.request.purpose; classification = next.request.classification; report = null; advisory = null; render() }
            }
        }
        selection.addView(spinner)
        selection.addView(label(resources.getStringArray(R.array.scenario_descriptions)[scenario.ordinal], 13f, muted))
        selection.addView(label(getString(R.string.prompt_label), 12f, ink, true))
        val prompt = EditText(this).apply { setText(input); setHint(R.string.prompt_hint); minLines = 2; maxLines = 5; textSize = 15f; isEnabled = !busy; isSaveEnabled = false; setTextColor(ink); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE }
        selection.addView(prompt)
        val metadata = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun metadataInput(title: Int, value: String): EditText {
            val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), dp(8), 0) }
            column.addView(label(getString(title), 12f, ink, true))
            val field = EditText(this).apply { setText(value); textSize = 13f; isSingleLine = true; isEnabled = !busy; isSaveEnabled = false; inputType = android.text.InputType.TYPE_CLASS_TEXT }
            column.addView(field); metadata.addView(column, LinearLayout.LayoutParams(0, -2, 1f)); return field
        }
        val purposeField = metadataInput(R.string.purpose_label, purpose)
        val classField = metadataInput(R.string.classification_label, classification)
        selection.addView(metadata)
        selection.addView(action(if (busy) R.string.running else R.string.run_scenario) {
            input = prompt.text.toString(); purpose = purposeField.text.toString(); classification = classField.text.toString()
            val request = scenario.request.copy(prompt = input, purpose = purpose, classification = classification)
            report = null; advisory = null
            perform {
                val result = controller!!.run(scenario, request)
                ui { report = result; records = null }
            }
        })
        selection.addView(action(R.string.evaluate_only, secondary = true) {
            input = prompt.text.toString(); purpose = purposeField.text.toString(); classification = classField.text.toString()
            val request = scenario.request.copy(prompt = input, purpose = purpose, classification = classification)
            report = null; advisory = null
            perform { val result = controller!!.evaluate(request); ui { advisory = result } }
        })
        advisory?.let { result ->
            selection.addView(label(getString(R.string.advisory_title), 15f, accent, true))
            selection.addView(label(if (result.decision.allowed) getString(R.string.advisory_allowed)
                else getString(R.string.advisory_denied, result.decision.reason?.name.orEmpty()), 13f, muted))
            selection.addView(label(getString(R.string.advisory_calls, result.modelCalls), 12f, ink))
        }
        if (busy) selection.addView(action(R.string.cancel, enabled = true, secondary = true) { controller?.cancel() })
        val result = report
        if (result != null) {
            val receipt = card()
            val approved = result.completion as? Completion.Approved
            receipt.addView(label(getString(if (approved != null) R.string.approved else R.string.denied), 21f, if (approved != null) accent else Color.rgb(163, 45, 61), true))
            if (approved != null) receipt.addView(label(approved.text, 16f, ink))
            else {
                val reason = (result.completion as Completion.Denied).reason
                receipt.addView(label(reason.name, 15f, ink, true))
                receipt.addView(label(getString(if (result.modelCalls == 0) R.string.denied_before_model else R.string.denied_after_model), 14f, muted))
            }
            receipt.addView(label(getString(R.string.receipt, result.modelCalls, result.elapsedMs, result.revision, result.completion.requestId.toString()), 12f, muted).apply { setTextIsSelectable(true) })
            receipt.id = R.id.result_card
            scroll.post { if (page == 0 && !isDestroyed) scroll.smoothScrollTo(0, maxOf(0, receipt.top - dp(12))) }
            result.modelInput?.let {
                receipt.addView(label(getString(R.string.governed_input), 12f, accent, true)); receipt.addView(label(it, 13f, ink))
            }
        }
        val flow = card(); flow.addView(label(getString(R.string.flow_title), 14f, ink, true)); flow.addView(label(getString(R.string.flow_body), 13f, muted))
    }
    private fun policy() {
        val intro = card(); intro.addView(label(getString(R.string.policy_title), 25f, ink, true)); intro.addView(label(getString(R.string.policy_intro), 14f, muted))
        val current = controller?.currentPolicy()
        if (current == null) { intro.addView(label(getString(R.string.initializing), 14f, muted)); return }
        val details = card()
        details.addView(label(getString(R.string.policy_receipt, current.revision, DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(current.expiresAtMillis))), 13f, ink, true))
        details.addView(label(getString(R.string.policy_permissions, current.purposes.joinToString(), current.classifications.joinToString()), 14f, muted))
        details.addView(label(getString(R.string.policy_limits, current.limits.maxInputBytes, current.limits.maxOutputBytes, current.limits.maxOutputTokens, current.limits.timeoutMs), 13f, muted))
        details.addView(label(getString(R.string.offline_description), 13f, accent, true))
        val restricted = "support" !in current.purposes
        details.addView(action(if (restricted) R.string.restore_policy else R.string.restrict_policy) {
            perform { val result = controller!!.restrictSupport(!restricted); ui { policyMessage = getString(R.string.policy_updated, result.revision) } }
        })
        val tests = card(); tests.addView(label(getString(R.string.policy_tests), 16f, ink, true))
        fun rejection(button: Int, operation: suspend (ShowcaseController) -> PolicyAction) {
            tests.addView(action(button, secondary = true) {
                perform {
                    val result = operation(controller!!)
                    ui { policyMessage = getString(R.string.policy_rejected, result.rejectedReason?.name.orEmpty(), result.revision) }
                }
            })
        }
        rejection(R.string.test_rollback) { it.testRollback() }; rejection(R.string.test_signature) { it.testSignature() }; rejection(R.string.test_expiry) { it.testExpiry() }
        policyMessage?.let { tests.addView(label(it, 14f, accent, true)) }
        val explanation = card(); explanation.addView(label(getString(R.string.policy_demo_boundary), 13f, muted))
    }
    private fun audit() {
        val intro = card(); intro.addView(label(getString(R.string.audit_title), 25f, ink, true)); intro.addView(label(getString(R.string.audit_intro), 14f, muted))
        intro.addView(action(R.string.export) {
            perform { val events = controller!!.auditRecords(consent = true); ui { records = events } }
        })
        intro.addView(action(R.string.clear_audit, secondary = true) {
            AlertDialog.Builder(this).setTitle(R.string.clear_title).setMessage(R.string.clear_body)
                .setNegativeButton(android.R.string.cancel, null).setPositiveButton(R.string.clear_confirm) { _, _ ->
                    perform { controller!!.clearAudit(consent = true); val events = controller!!.auditRecords(consent = true); ui { records = events } }
                }.show()
        })
        val events = records
        if (events == null) intro.addView(label(getString(R.string.audit_hidden), 13f, muted))
        else if (events.isEmpty()) intro.addView(label(getString(R.string.no_audit), 14f, muted))
        else {
            body.addView(label(getString(R.string.audit_count, events.size), 12f, muted))
            for ((_, group) in events.groupBy { it.requestId }.entries.toList().takeLast(12).asReversed()) {
                val row = card(); val last = group.last()
                row.addView(label(getString(R.string.audit_heading, if (last.stage == "terminal") last.reason else getString(R.string.audit_incomplete), DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(last.timestampMillis))), 15f, ink, true))
                row.addView(label(group.joinToString("\n") { getString(R.string.audit_stage, it.stage, it.reason, it.elapsedMillis) }, 12f, muted))
                row.addView(label(getString(R.string.audit_metadata, last.providerId, last.modelId, last.policyRevision, last.requestId.toString()), 11f, muted).apply { setTextIsSelectable(true) })
            }
        }
    }
    private fun integration() {
        val intro = card(); intro.addView(label(getString(R.string.integration_title), 25f, ink, true)); intro.addView(label(getString(R.string.integration_intro), 14f, muted))
        for ((title, code) in listOf(R.string.code_generate_title to R.string.code_generate, R.string.code_evaluate_title to R.string.code_evaluate,
            R.string.code_policy_title to R.string.code_policy, R.string.code_audit_title to R.string.code_audit, R.string.code_close_title to R.string.code_close)) {
            val section = card(); section.addView(label(getString(title), 15f, ink, true))
            val horizontal = HorizontalScrollView(this)
            horizontal.addView(label(getString(code), 12f, ink).apply { typeface = Typeface.MONOSPACE; setTextIsSelectable(true); setPadding(0, dp(8), 0, dp(8)) })
            section.addView(horizontal)
        }
        val sources = card(); sources.addView(label(getString(R.string.source_title), 15f, ink, true)); sources.addView(label(getString(R.string.source_description), 13f, muted))
    }
    private fun perform(operation: suspend () -> Unit) {
        if (busy || controller == null) return
        busy = true; render()
        scope.launch {
            try { operation() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { ui { Toast.makeText(this@MainActivity, R.string.operation_failed, Toast.LENGTH_LONG).show() } }
            finally { ui { busy = false; render() } }
        }
    }
    private fun action(title: Int, enabled: Boolean = !busy && controller != null, secondary: Boolean = false, operation: () -> Unit): Button = Button(this).apply {
        setText(title); isAllCaps = false; textSize = 13f; minHeight = dp(46); setPadding(dp(12), 0, dp(12), 0)
        background = shape(if (secondary) Color.rgb(231, 240, 246) else ink, 10f)
        setTextColor(if (secondary) ink else Color.WHITE); isEnabled = enabled; alpha = if (enabled) 1f else 0.5f
        layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) }
        setOnClickListener { operation() }
    }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(18)); background = shape(Color.WHITE, 16f)
        elevation = dp(1).toFloat(); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) }
        body.addView(this)
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color); setLineSpacing(dp(3).toFloat(), 1f)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(3), 0, dp(7))
    }
    private fun shape(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius.toInt()).toFloat() }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun ui(operation: () -> Unit) { runOnUiThread { if (!isDestroyed) operation() } }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("modelChoice", modelChoice.name); outState.putString("importingModel", importingModel?.name); outState.putBoolean("useGpu", useGpu)
        outState.putInt("page", page); outState.putString("scenario", scenario.name); super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        scope.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            try { controller?.close() } finally { try { runtimes.unload() } finally { nano?.close() } }
        }
        super.onDestroy()
    }
}
