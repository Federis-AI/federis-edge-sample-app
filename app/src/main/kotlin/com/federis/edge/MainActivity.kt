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
    private var memeIdea = "When the meeting could have been an email"
    private var memeTemplate = 0
    private var memeCaptions: MemeCaptions? = null
    private var memeMessage: String? = null
    private var pendingMemeExport: MemeCaptions? = null
    private var pendingMemeTemplate = 0
    private var governanceExample = GovernanceExample.SECRET
    private var exampleMessage: String? = null
    private var exampleActivated: GovernanceExample? = null
    private var everydayTool = EverydayTool.REPLY
    private val everydayDrafts = mutableMapOf<EverydayTool, String>()
    private var everydayOption = 0
    private var everydayClassification = "public"
    private var everydayResult: ShowcaseReport? = null
    private var everydayMessage: String? = null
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
    private val editorValues = linkedMapOf<String, String>()
    private val editorRules = mutableListOf<EditorGuard>()
    private var editorMessage: String? = null
    private var editorTarget = GuardTarget.INPUT
    private var editorKind = 0
    private var editorIgnoreCase = true
    private var autoLoadAfterImport = false
    private var busy = false
    private var unavailable = false
    private lateinit var catalogScreen: ModelCatalogScreen
    private lateinit var vectorScreen: VectorDatabaseScreen
    private var catalogIdentity: String? = null
    private val ink = Color.rgb(23, 60, 103)
    private val muted = Color.rgb(83, 101, 119)
    private val accent = Color.rgb(0, 119, 103)
    private val paper = Color.rgb(244, 247, 250)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        modelFiles = ModelFiles(applicationContext)
        vectorScreen = VectorDatabaseScreen(this, { ui { render() } }, { operation -> modelAction(operation) })
        catalogScreen = ModelCatalogScreen(this, { ui { render() } }, { operation -> modelAction(operation) }, { downloaded, backend ->
            runtimes.unload()
            val device = com.federis.edge.android.AndroidDeviceProfiler.inspect(applicationContext)
            var owned: LoadedDeviceRuntime? = null
            try {
                val configured = catalogScreen.provisioner.configureModel(downloaded, device,
                    com.federis.edge.catalog.RuntimeSupport.LITERT_TEXT, backend, com.federis.edge.catalog.LocalModelLoader { config ->
                        val delegate = LiteRtLoadedRuntime(com.federis.edge.litert.LiteRtRuntime.load(config.file.absolutePath,
                            java.io.File(cacheDir, "hf-${config.artifact.sha256.take(12)}").apply { mkdirs() }.absolutePath,
                            config.backend == com.federis.edge.catalog.Accelerator.GPU))
                        object : LoadedDeviceRuntime {
                            override suspend fun generate(input: String, limits: Limits, output: OutputSink): Int {
                                probe.calls.incrementAndGet(); probe.lastInput = input
                                return delegate.generate(input, limits, output)
                            }
                            override suspend fun close() = delegate.close()
                        }.also { owned = it }
                    })
                controller!!.configureCatalogProvider(configured.provider)
                runtimes.activate(DeviceModel.CATALOG, owned!!); owned = null
                catalogIdentity = downloaded.artifact.identity
                controller!!.selectRoute("catalog")
                modelMessage = "Loaded · ${downloaded.artifact.repository} · $backend"
                ui { status.text = modelMessage }
            } finally { withContext(NonCancellable) { owned?.close() } }
        }, { identity -> runtimes.selected == DeviceModel.CATALOG && catalogIdentity == identity }, { modelJob?.cancel() })
        memeIdea = savedInstanceState?.getString("memeIdea") ?: memeIdea
        memeTemplate = savedInstanceState?.getInt("memeTemplate") ?: 0
        pendingMemeTemplate = savedInstanceState?.getInt("pendingMemeTemplate") ?: 0
        val exportTop = savedInstanceState?.getString("exportTop")
        val exportBottom = savedInstanceState?.getString("exportBottom")
        if (exportTop != null && exportBottom != null) pendingMemeExport = MemeCaptions(exportTop, exportBottom)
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
            tabs.addView(tab, LinearLayout.LayoutParams(dp(86), dp(44)))
        }
        val tabStrip = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(tabs) }
        root.addView(tabStrip)
        tabStrip.post { tabStrip.smoothScrollTo(maxOf(0, page.coerceAtMost(6) * dp(86) - dp(86)), 0) }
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
                ui { status.setText(R.string.ready); render(); if (!intent.getBooleanExtra("skipAutoLoad", false)) autoLoadModels() }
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
        when (page) { 10 -> vectorScreen.render(body, busy) { page = 4; render() }; 0 -> playground(); 1 -> policy(); 2 -> audit(); 3 -> integration(); 5 -> memes(); 6 -> everydayTools(); 8 -> governanceEditor(); 9 -> governanceExamples(); 7 -> catalogScreen.render(body, busy) { page = 4; render() }; else -> settings() }
        body.addView(label(getString(R.string.footer), 11f, muted).apply { setPadding(dp(4), dp(16), dp(4), 0) })
    }
    private fun settings() {
        val local = card()
        local.addView(label(getString(R.string.models_title), 25f, ink, true))
        local.addView(label(getString(R.string.models_intro), 14f, muted))
        local.addView(action(R.string.open_vector_database) { page = 10; render(); scroll.smoothScrollTo(0, 0) })
        local.addView(action(R.string.open_model_catalog) { page = 7; render(); scroll.smoothScrollTo(0, 0) })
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
        local.addView(label(getString(R.string.model_folder_notice), 12f, muted))
        local.addView(action(R.string.model_folder) {
            @Suppress("DEPRECATION")
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, 202)
        })
        local.addView(action(R.string.import_model) {
            AlertDialog.Builder(this).setTitle(R.string.import_model).setMessage(R.string.model_identity_notice)
                .setPositiveButton(R.string.select_file) { _, _ ->
                    importingModel = modelChoice
                    @Suppress("DEPRECATION")
                    startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                        type = "*/*"; addCategory(android.content.Intent.CATEGORY_OPENABLE)
                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                            android.net.Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"))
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
    private fun autoLoadModels() {
        modelAction {
            try {
                for ((model, uri) in modelFiles.discover()) {
                    if (modelFiles.current(model) == null) {
                        modelMessage = "Importing discovered ${model.modelId}…"; ui { render() }
                        modelFiles.import(model, uri) { }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { modelMessage = "Model folder access unavailable. Select the folder again." }
            for (model in listOf(DeviceModel.E2B, DeviceModel.E4B)) {
                val file = modelFiles.current(model) ?: continue
                val memory = android.app.ActivityManager.MemoryInfo()
                getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(memory)
                if (!AutoModelSelection.fits(file.bytes, memory.availMem, memory.lowMemory)) {
                    modelMessage = "Skipping ${model.modelId}: insufficient available memory with safety reserve."
                    continue
                }
                try {
                    val verified = modelFiles.verify(model)
                    val cache = java.io.File(cacheDir, "litert-${model.name}-${verified.sha256.take(12)}").apply { mkdirs() }
                    modelMessage = "Automatically loading ${model.modelId} on CPU…"; ui { render() }
                    activate(model, LiteRtLoadedRuntime(com.federis.edge.litert.LiteRtRuntime.load(verified.file.absolutePath, cache.absolutePath, false)))
                    modelChoice = model
                    return@modelAction
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { modelMessage = "Local model could not load; checking the next available model." }
            }
            if (NanoFactory.included) {
                if (nano == null) nano = NanoFactory.create(applicationContext)
                nanoMessage = withTimeout(30_000) { nano!!.status() }
                if (nanoMessage.startsWith("Available")) {
                    activate(DeviceModel.NANO, nano!!.load()); return@modelAction
                }
            }
            modelMessage = "No model could be loaded automatically. Import a compatible model or check ML Kit availability."
        }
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
            finally { ui { busy = false; modelJob = null; render(); if (autoLoadAfterImport) { autoLoadAfterImport = false; autoLoadModels() } } }
        }
    }
    @Deprecated("Android Activity file picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 202) {
            if (resultCode == RESULT_OK) data?.data?.let { uri ->
                try { modelFiles.rememberDirectory(uri); autoLoadModels() }
                catch (_: Exception) { modelMessage = "Folder permission unavailable. Try importing an individual model file."; render() }
            }
            return
        }
        if (requestCode == 201) {
            val captions = pendingMemeExport
            pendingMemeExport = null
            if (resultCode == RESULT_OK && captions != null) data?.data?.let { uri ->
                val template = pendingMemeTemplate
                perform(requireController = false) {
                    withContext(Dispatchers.IO) {
                        val bitmap = MemeRenderer.render(captions, template)
                        try {
                            contentResolver.openOutputStream(uri, "wt")?.use { stream ->
                                check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream))
                            } ?: error("Cannot open selected destination")
                        } finally { bitmap.recycle() }
                    }
                    ui { memeMessage = getString(R.string.meme_saved) }
                }
            }
            return
        }
        if (requestCode == 200 && resultCode == RESULT_OK) data?.data?.let { uri ->
            val selected = importingModel ?: modelChoice
            importingModel = null
            modelAction {
                runtimes.unload()
                var last = 0L
                modelFiles.import(selected, uri) { bytes ->
                    if (bytes - last >= 32L * 1_048_576) { last = bytes; ui { modelMessage = "Importing ${bytes / 1_048_576} MiB…"; render() } }
                }
                modelMessage = "Imported ${selected.modelId}. Checking automatic loading…"
                ui { autoLoadAfterImport = true }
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
    private fun memes() {
        val editor = card()
        editor.addView(label(getString(R.string.meme_title), 25f, ink, true))
        editor.addView(label(getString(R.string.meme_intro), 14f, muted))
        if (runtimes.selected == null) editor.addView(label(getString(R.string.meme_load_first), 14f, accent))
        val idea = EditText(this).apply {
            hint = getString(R.string.meme_hint); setText(memeIdea); minLines = 2; maxLines = 6
            filters = arrayOf(android.text.InputFilter.LengthFilter(MemeCreator.MAX_IDEA_BYTES))
            isEnabled = !busy
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { memeIdea = s.toString() }
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
        }
        editor.addView(idea)
        val templates = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, resources.getStringArray(R.array.meme_templates))
            setSelection(memeTemplate); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (memeTemplate != position) { memeTemplate = position; render() }
                }
            }
        }
        editor.addView(templates)
        editor.addView(action(R.string.meme_generate, enabled = !busy && controller != null && runtimes.selected != null) {
            val value = memeIdea.trim()
            memeCaptions = null; memeMessage = null
            if (value.isBlank() || value.toByteArray(Charsets.UTF_8).size > MemeCreator.MAX_IDEA_BYTES) {
                memeMessage = getString(R.string.meme_invalid_idea); render()
            } else perform {
                val result = MemeCreator.create(controller!!, value)
                ui {
                    when (result) {
                        is MemeResult.Ready -> memeCaptions = result.captions
                        is MemeResult.Denied -> memeMessage = getString(R.string.meme_denied, result.reason)
                        MemeResult.InvalidFormat -> memeMessage = getString(R.string.meme_invalid_output)
                    }
                }
            }
        })
        if (busy) editor.addView(action(R.string.cancel, enabled = true, secondary = true) { controller?.cancel() })
        memeMessage?.let { editor.addView(label(it, 14f, accent)) }
        memeCaptions?.let { captions ->
            val preview = card()
            preview.addView(ImageView(this).apply {
                setImageBitmap(MemeRenderer.render(captions, memeTemplate)); adjustViewBounds = true
                contentDescription = "${captions.top}. ${captions.bottom}"
            }, LinearLayout.LayoutParams(-1, -2))
            preview.addView(action(R.string.meme_save) {
                pendingMemeExport = captions; pendingMemeTemplate = memeTemplate
                @Suppress("DEPRECATION")
                startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "image/png"
                    putExtra(android.content.Intent.EXTRA_TITLE, "federis-meme.png")
                }, 201)
            })
        }
    }
    private fun everydayTools() {
        val editor = card()
        editor.addView(label(getString(R.string.tools_title), 25f, ink, true))
        editor.addView(label(getString(R.string.tools_intro), 14f, muted))
        editor.addView(action(R.string.examples_open, secondary = true) { page = 9; render(); scroll.smoothScrollTo(0, 0) })
        fun selector(items: List<String>, selected: Int, onChange: (Int) -> Unit): Spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items)
            setSelection(selected); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { onChange(position) }
            }
        }
        editor.addView(selector(EverydayTool.entries.map { it.title }, everydayTool.ordinal) { position ->
            if (everydayTool.ordinal != position) {
                everydayTool = EverydayTool.entries[position]; everydayOption = 0
                everydayResult = null; everydayMessage = null; render()
            }
        }.apply { id = R.id.everyday_tool_selector })
        editor.addView(label(everydayTool.description, 14f, ink))
        editor.addView(selector(everydayTool.options, everydayOption) { position ->
            if (everydayOption != position) { everydayOption = position; everydayResult = null; everydayMessage = null; render() }
        })
        editor.addView(label(getString(R.string.classification_label), 12f, muted))
        editor.addView(selector(listOf("public", "internal"), if (everydayClassification == "internal") 1 else 0) { position ->
            val next = if (position == 1) "internal" else "public"
            if (next != everydayClassification) { everydayClassification = next; everydayResult = null; render() }
        })
        editor.addView(EditText(this).apply {
            id = R.id.everyday_tool_input; hint = everydayTool.hint; setText(everydayDrafts[everydayTool].orEmpty())
            minLines = 3; maxLines = 8; textSize = 15f; isEnabled = !busy; isSaveEnabled = false
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            filters = arrayOf(android.text.InputFilter.LengthFilter(EverydayTool.MAX_INPUT_BYTES))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    everydayDrafts[everydayTool] = s.toString(); everydayResult = null
                    findViewById<View>(R.id.everyday_tool_result)?.visibility = View.GONE
                }
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
        })
        editor.addView(action(R.string.tools_example, secondary = true) {
            everydayDrafts[everydayTool] = everydayTool.example; everydayResult = null; everydayMessage = null; render()
        })
        val modelReady = runtimes.selected != null
        if (!modelReady) editor.addView(label(getString(R.string.tools_model_needed), 14f, accent))
        editor.addView(action(if (busy) R.string.running else R.string.tools_generate, enabled = !busy && controller != null && modelReady) {
            everydayResult = null; everydayMessage = null
            val request = try { everydayTool.request(everydayDrafts[everydayTool].orEmpty().trim(), everydayTool.options[everydayOption], everydayClassification) }
            catch (_: IllegalArgumentException) { everydayMessage = getString(R.string.tools_invalid_input); render(); return@action }
            perform {
                val result = controller!!.run(ShowcaseScenario.APPROVED, request)
                ui { everydayResult = result; records = null }
            }
        }.apply { id = R.id.everyday_tool_generate })
        if (busy) editor.addView(action(R.string.cancel, enabled = true, secondary = true) { controller?.cancel() })
        everydayMessage?.let { editor.addView(label(it, 14f, accent)) }
        everydayResult?.let { report ->
            val result = card(); result.id = R.id.everyday_tool_result
            when (val completion = report.completion) {
                is Completion.Approved -> {
                    result.addView(label(getString(R.string.tools_result), 18f, ink, true))
                    result.addView(label(completion.text, 16f, ink).apply { setTextIsSelectable(true) })
                    result.addView(action(R.string.tools_copy, secondary = true) {
                        getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("Federis Edge result", completion.text))
                        Toast.makeText(this, R.string.tools_copied, Toast.LENGTH_SHORT).show()
                    })
                }
                is Completion.Denied -> result.addView(label(getString(R.string.tools_denied, completion.reason.name), 15f, ink))
            }
            result.addView(label(getString(R.string.tools_review), 12f, muted))
        }
    }
    private fun policy() {
        val intro = card(); intro.addView(label(getString(R.string.policy_title), 25f, ink, true)); intro.addView(label(getString(R.string.policy_intro), 14f, muted))
        intro.addView(action(R.string.examples_open, secondary = true) { page = 9; render(); scroll.smoothScrollTo(0, 0) })
        val current = controller?.currentPolicy()
        if (current == null) { intro.addView(label(getString(R.string.initializing), 14f, muted)); return }
        intro.addView(action(R.string.authoring_open) {
            if (editorValues.isEmpty()) {
                val draft = PolicyEditorDraft.from(current)
                editorValues.putAll(mapOf("purposes" to draft.purposes.joinToString(","), "classes" to draft.classifications.joinToString(","),
                    "routes" to draft.routeIds.joinToString(","), "input" to draft.maxInputBytes.toString(), "output" to draft.maxOutputBytes.toString(),
                    "tokens" to draft.maxOutputTokens.toString(), "timeout" to (draft.timeoutMs / 1000).toString(), "lifetime" to "60", "battery" to draft.minBatteryPercent.toString()))
                editorRules.addAll(controller!!.currentAuthoredGuards())
            }
            page = 8; render(); scroll.smoothScrollTo(0, 0)
        })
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
    private fun governanceExamples() {
        val intro = card()
        intro.addView(label(getString(R.string.examples_title), 25f, ink, true))
        intro.addView(label(getString(R.string.examples_intro), 14f, muted))
        intro.addView(action(R.string.examples_back, secondary = true) { page = 1; render() })
        val chooser = Spinner(this).apply {
            id = R.id.governance_example_selector
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, GovernanceExample.entries.map { it.title })
            setSelection(governanceExample.ordinal); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (governanceExample.ordinal != position) { governanceExample = GovernanceExample.entries[position]; exampleMessage = null; render() }
                }
            }
        }
        intro.addView(chooser)
        val example = governanceExample
        val details = card()
        details.addView(label(example.explanation, 15f, ink))
        details.addView(label("Test request: ${example.request.prompt}\nPurpose: ${example.request.purpose} · Classification: ${example.request.classification}", 13f, muted))
        details.addView(label("Expected: ${example.expected}", 14f, accent, true))
        example.guard()?.let { guard ->
            details.addView(action(R.string.examples_preview, secondary = true) {
                perform {
                    val text = if (example == GovernanceExample.OUTPUT) "This contains demo-private-answer" else example.request.prompt
                    val decision = guard.definition.createGuard().inspect(text, TrustedContext(Assurance.APP_ASSERTED, setOf("assistant"), setOf("public")))
                    ui { exampleMessage = when (decision) {
                        GuardDecision.Permit -> "Guard preview: allowed · no model execution"
                        GuardDecision.Block -> "Guard preview: blocked · no model execution"
                        is GuardDecision.Transform -> "Guard preview: ${decision.text} · no model execution"
                    } }
                }
            })
        }
        details.addView(action(R.string.examples_activate) {
            perform {
                try {
                    val result = controller!!.activateExample(example)
                    ui {
                        exampleActivated = example; everydayResult = null; memeCaptions = null; report = null; advisory = null
                        exampleMessage = "Signed example activated at revision ${result.revision}. Existing restrictions retained."
                    }
                } catch (e: EdgeException) { ui { exampleMessage = "Activation denied: ${e.reason.name}. Current policy retained." } }
            }
        })
        details.addView(action(R.string.examples_check, enabled = !busy && controller != null && exampleActivated == example, secondary = true) {
            perform {
                val evaluation = controller!!.evaluate(example.request)
                ui { exampleMessage = "Preflight: ${if (evaluation.decision.allowed) "allowed (advisory)" else "denied · ${evaluation.decision.reason?.name}"}\nModel calls: ${evaluation.modelCalls}. Generate repeats all checks." }
            }
        })
        details.addView(action(R.string.examples_generate, enabled = !busy && controller != null && runtimes.selected != null && exampleActivated == example) {
            perform {
                val result = controller!!.run(ShowcaseScenario.APPROVED, example.request)
                ui { exampleMessage = when (val completion = result.completion) {
                    is Completion.Approved -> "Approved draft: ${completion.text}\nModel calls: ${result.modelCalls}"
                    is Completion.Denied -> "Delivery denied: ${completion.reason.name}\nModel calls: ${result.modelCalls}. No denied output delivered."
                } }
            }
        })
        if (busy) details.addView(action(R.string.cancel, enabled = true, secondary = true) { controller?.cancel() })
        exampleMessage?.let { details.addView(label(it, 14f, ink).apply { id = R.id.governance_example_result; setTextIsSelectable(true) }) }
    }
    private fun governanceEditor() {
        val intro = card()
        intro.addView(label(getString(R.string.authoring_title), 25f, ink, true))
        intro.addView(label(getString(R.string.authoring_intro), 14f, muted))
        intro.addView(label(getString(R.string.authoring_session), 13f, accent))
        intro.addView(action(R.string.authoring_back, secondary = true) { page = 1; render() })
        val policyForm = card()
        policyForm.addView(label(getString(R.string.authoring_policy), 18f, ink, true))
        fun field(parent: LinearLayout, key: String, title: String, initial: String = "", multiline: Boolean = false): EditText {
            parent.addView(label(title, 12f, ink, true))
            return EditText(this).apply {
                setText(editorValues[key] ?: initial); textSize = 14f; isEnabled = !busy; isSaveEnabled = false
                maxLines = if (multiline) 5 else 1
                inputType = android.text.InputType.TYPE_CLASS_TEXT or if (multiline) android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0
                filters = arrayOf(android.text.InputFilter.LengthFilter(if (multiline) 4096 else 256))
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { editorValues[key] = s.toString() }
                    override fun afterTextChanged(s: android.text.Editable?) = Unit
                })
                parent.addView(this)
            }
        }
        field(policyForm, "purposes", "Allowed purposes · assistant, support")
        field(policyForm, "classes", "Allowed classifications · public, internal")
        val routes = controller?.authoringRoutes()?.joinToString { it.id }.orEmpty()
        field(policyForm, "routes", "Allowed local routes · $routes")
        field(policyForm, "input", "Maximum input bytes")
        field(policyForm, "output", "Maximum output bytes")
        field(policyForm, "tokens", "Maximum output tokens")
        field(policyForm, "timeout", "Request timeout in seconds")
        field(policyForm, "lifetime", "Policy lifetime in minutes · 1–1440")
        field(policyForm, "battery", "Minimum battery percentage")
        policyForm.addView(label(getString(R.string.authoring_limits), 13f, muted))
        val guards = card()
        guards.addView(label(getString(R.string.authoring_guards), 18f, ink, true))
        field(guards, "ruleName", "Guardrail name", "My guardrail")
        fun chooser(values: List<String>, selected: Int, changed: (Int) -> Unit): Spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, values)
            setSelection(selected); isEnabled = !busy
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { changed(position) }
            }
        }
        guards.addView(chooser(listOf("Block matching text", "Redact matching text"), editorKind) {
            if (editorKind != it) { editorKind = it; render() }
        })
        guards.addView(chooser(listOf("Input", "Output", "Input and output"), editorTarget.ordinal) { editorTarget = GuardTarget.entries[it] })
        if (editorKind == 0) {
            field(guards, "terms", "Blocked terms · one per line", "private-code", multiline = true)
            guards.addView(CheckBox(this).apply {
                text = "Match without case sensitivity"; isChecked = editorIgnoreCase; isEnabled = !busy
                setOnCheckedChangeListener { _, checked -> editorIgnoreCase = checked }
            })
        } else {
            field(guards, "source", "Text to replace", "private-code")
            field(guards, "replacement", "Replacement text", "[redacted]")
        }
        fun newRule(): EditorGuard = if (editorKind == 0)
            SamplePolicyEditor.block(editorValues["ruleName"] ?: "My guardrail", editorTarget,
                editorValues["terms"] ?: "private-code", editorIgnoreCase)
        else SamplePolicyEditor.redact(editorValues["ruleName"] ?: "My guardrail", editorTarget,
                editorValues["source"] ?: "private-code", editorValues["replacement"] ?: "[redacted]")
        guards.addView(action(R.string.authoring_add, enabled = !busy && controller != null && editorRules.size < 16) {
            try {
                val rule = newRule()
                if (editorRules.any { it.definition.id == rule.definition.id }) throw EdgeException(Reason.CONFIG_INVALID)
                editorRules.add(rule); editorMessage = "Guardrail created in draft. Activate the policy to enforce it."; render()
            } catch (_: Exception) { editorMessage = getString(R.string.authoring_invalid_guard); render() }
        })
        field(guards, "preview", "Test text · no model call", "Example private-code", multiline = true)
        guards.addView(action(R.string.authoring_preview, secondary = true) {
            perform {
                val rule = newRule()
                val decision = rule.definition.createGuard().inspect(editorValues["preview"] ?: "Example private-code",
                    TrustedContext(Assurance.APP_ASSERTED, setOf("assistant"), setOf("public")))
                ui { editorMessage = when (decision) {
                    GuardDecision.Permit -> "Preview: allowed"
                    GuardDecision.Block -> "Preview: blocked"
                    is GuardDecision.Transform -> "Preview: ${decision.text}"
                } }
            }
        })
        for (rule in editorRules.toList()) {
            guards.addView(label("${rule.label} · ${rule.target.name.lowercase()}", 14f, ink, true))
            guards.addView(actionText("Remove ${rule.label}") { editorRules.remove(rule); render() })
        }
        val review = card()
        review.addView(action(R.string.authoring_activate) {
            try {
                fun values(key: String) = editorValues[key].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                fun number(key: String) = editorValues[key]?.toIntOrNull() ?: throw EdgeException(Reason.CONFIG_INVALID)
                val draft = PolicyEditorDraft(values("purposes"), values("classes"), values("routes"), number("input"), number("output"),
                    number("tokens"), number("timeout").toLong() * 1000, number("lifetime"), number("battery"))
                val rules = editorRules.toList()
                val current = controller!!.currentPolicy()
                // Validate the complete draft before offering activation.
                SamplePolicyEditor.createPolicy(current, ShowcaseDefinition.policy(1, System.currentTimeMillis()).inputGuards,
                    ShowcaseDefinition.policy(1, System.currentTimeMillis()).outputGuards, draft, rules, System.currentTimeMillis())
                AlertDialog.Builder(this).setTitle(R.string.authoring_review).setMessage(
                    "Purposes: ${draft.purposes.joinToString()}\nClassifications: ${draft.classifications.joinToString()}\nRoutes: ${draft.routeIds.joinToString()}\nNew guards: ${rules.size}\nLifetime: ${draft.lifetimeMinutes} minutes\n\n" + getString(R.string.authoring_session))
                    .setNegativeButton(android.R.string.cancel, null).setPositiveButton(R.string.authoring_activate) { _, _ ->
                        perform {
                            try {
                                val result = controller!!.createAndActivatePolicy(draft, rules)
                                ui { policyMessage = "Created and activated policy revision ${result.revision}"; editorMessage = policyMessage; report = null; advisory = null }
                            } catch (e: EdgeException) { ui { editorMessage = "Activation denied: ${e.reason.name}. Previous policy remains active." } }
                        }
                    }.show()
            } catch (_: Exception) { editorMessage = getString(R.string.authoring_invalid_policy); render() }
        })
        editorMessage?.let { review.addView(label(it, 14f, accent, true)) }
    }
    private fun actionText(title: String, operation: () -> Unit): Button = action(R.string.authoring_remove, secondary = true, operation = operation).apply { text = title }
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
    private fun perform(requireController: Boolean = true, operation: suspend () -> Unit) {
        if (busy || (requireController && controller == null)) return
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
        outState.putString("memeIdea", memeIdea); outState.putInt("memeTemplate", memeTemplate)
        outState.putString("exportTop", pendingMemeExport?.top); outState.putString("exportBottom", pendingMemeExport?.bottom)
        outState.putInt("pendingMemeTemplate", pendingMemeTemplate)
        outState.putString("modelChoice", modelChoice.name); outState.putString("importingModel", importingModel?.name); outState.putBoolean("useGpu", useGpu)
        outState.putInt("page", page); outState.putString("scenario", scenario.name); super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        scope.cancel()
        CoroutineScope(Dispatchers.IO).launch {
            try { if (this@MainActivity::vectorScreen.isInitialized) vectorScreen.close() } finally { try { controller?.close() } finally { try { runtimes.unload() } finally { nano?.close() } } }
        }
        super.onDestroy()
    }
}
