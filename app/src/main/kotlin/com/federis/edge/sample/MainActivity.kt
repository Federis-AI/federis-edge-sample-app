package com.federis.edge.sample

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.*
import com.federis.edge.*
import kotlinx.coroutines.*

/** Public, runtime-independent host. Every model invocation goes through the SDK. */
class MainActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var controller: ShowcaseController? = null
    private val probe = RuntimeProbe()
    private val registry = DeviceRuntimeRegistry(probe)
    private var host: HostRuntimeHandle? = null
    private var runtimeReady = false
    private var runtimeMessage = "No local runtime installed. Generation is unavailable until a host adapter is configured."
    private var busy = false
    private var page = 0
    private lateinit var body: LinearLayout
    private lateinit var enterprise: EnterpriseScreen
    private lateinit var finance: SmsFinanceScreen
    private var selectedScenario = ShowcaseScenario.APPROVED
    private var policyMessage = ""
    private var scenarioMessage = ""
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterprise = EnterpriseScreen(this, { ui { render() } }, { perform(it) }, { runtimeReady && controller != null },
            { controller!!.run(ShowcaseScenario.APPROVED, it).completion }, { controller?.cancel() })
        finance = SmsFinanceScreen(this, { ui { render() } }, { perform(it) }, { runtimeReady && controller != null },
            { controller!!.run(ShowcaseScenario.APPROVED, TransactionQuestions.planRequest(it, java.time.LocalDate.now())).completion })
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(12, 32, 12, 16) }
        root.addView(TextView(this).apply { text = "Federis Edge Community Sample\n${BuildConfig.VERSION_NAME} · SDK 0.1.0-preview.5"; textSize = 22f; setPadding(8, 8, 8, 16) })
        val tabs = LinearLayout(this)
        listOf("Runtime", "Tools", "Policy checks", "Audit", "Transactions").forEachIndexed { index, title ->
            tabs.addView(Button(this).apply { text = title; isAllCaps = false; setOnClickListener { page = index; render() } })
        }
        root.addView(HorizontalScrollView(this).apply { addView(tabs) })
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(8, 8, 8, 24) }
        root.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        render(); initialize()
    }
    private fun ui(block: () -> Unit) = runOnUiThread { if (!isDestroyed) block() }
    private fun text(value: String, heading: Boolean = false) { body.addView(TextView(this).apply { text = value; textSize = if (heading) 21f else 15f; setPadding(8, 10, 8, 12); setTextIsSelectable(true); isSaveEnabled = false }) }
    private fun button(title: String, enabled: Boolean = !busy, action: () -> Unit) { body.addView(Button(this).apply { text = title; isAllCaps = false; isEnabled = enabled; setOnClickListener { action() } }) }
    private fun perform(operation: suspend () -> Unit) {
        if (busy) return
        busy = true; render()
        scope.launch {
            try { operation() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { ui { Toast.makeText(this@MainActivity, "Operation failed; no fallback used.", Toast.LENGTH_LONG).show() } }
            finally { ui { busy = false; render() } }
        }
    }
    private fun initialize() = perform {
        runtimeReady = false
        val previous = controller; controller = null
        val previousHost = host; host = null
        withContext(NonCancellable + Dispatchers.IO) { try { previous?.close() } finally { previousHost?.close() } }
        val created = ShowcaseAndroidFactory.create(applicationContext, registry, probe)
        var installed = false
        try {
            withContext(Dispatchers.Main) {
                if (isDestroyed) throw CancellationException()
                controller = created; installed = true
                runtimeMessage = "Policy ready. No runtime is loaded. The public build includes no inference engine or weights."
            }
        } finally { if (!installed) withContext(NonCancellable + Dispatchers.IO) { created.close() } }
    }
    private fun loadHost() = perform {
        val sdk = controller ?: return@perform
        if (host != null) return@perform
        var opened: HostRuntimeHandle? = null
        try {
            val configured = Class.forName(BuildConfig.LOCAL_RUNTIME_FACTORY).getDeclaredConstructor().newInstance() as HostRuntimeFactory
            val handle = configured.open(applicationContext); opened = handle
            require(handle.providerId.matches(Regex("[A-Za-z0-9._:/-]{1,120}")) && handle.modelId.matches(Regex("[A-Za-z0-9._:/-]{1,200}")))
            val provider = HostLocalProvider(handle.providerId, handle.modelId, LocalRuntime { input, limits, output ->
                probe.calls.incrementAndGet()
                handle.runtime.generate(input, limits, output)
            })
            sdk.configureCatalogProvider(provider)
            withContext(Dispatchers.Main) { if (isDestroyed) throw CancellationException(); host = handle; opened = null; runtimeReady = true; runtimeMessage = "Loaded host assertion: ${handle.providerId} / ${handle.modelId}. Identity/provenance must be verified by the host." }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { withContext(Dispatchers.Main) { runtimeMessage = "Host runtime could not be loaded. Generation remains unavailable; no fallback used." } }
        finally { withContext(NonCancellable + Dispatchers.IO) { opened?.close() } }
    }
    private fun render() {
        if (!::body.isInitialized) return
        body.removeAllViews()
        if (page == 1 || page == 4) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        when (page) {
            0 -> {
                text("Runtime and community SDK", true); text(runtimeMessage)
                text("Uses the public community SDK 0.1.0-preview.5. No Internet, SMS, microphone or gallery permission. Builds fetch dependencies; app inference remains offline. Company identity and device signing in this sample are app assertions, not production enterprise authorization.")
                if (BuildConfig.LOCAL_RUNTIME_FACTORY.isEmpty()) text("To use actual local inference, integrate a separately licensed HostRuntimeFactory and set -PlocalRuntimeFactory=your.package.Factory. See docs/HOST_RUNTIME.md. No canned answers are supplied.")
                else button("Load configured host runtime", controller != null && !busy && !runtimeReady) { loadHost() }
                button("Unload runtime and renew demo session", !busy && controller != null) { initialize() }
                button("Open Field Service Copilot") { enterprise.open(EnterpriseUseCase.FIELD); page = 1; render() }
                text("Policy checks work without a model. Report generation requires a configured runtime. Model quality and compatible devices depend on the independent adapter; this release does not certify them.")
            }
            1 -> enterprise.render(body, busy)
            2 -> {
                text("Actual SDK policy and guard checks", true)
                text("Preflight is advisory and executes no model. Run repeats all checks and delivers only approved buffered output. The examples are literal, synthetic guard tests, not broad safety coverage. Activated restrictions affect employee tools and accumulate until a new demo session.")
                body.addView(Spinner(this).apply {
                    adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, ShowcaseScenario.entries.map { it.name })
                    setSelection(selectedScenario.ordinal); isEnabled = !busy
                    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                        override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { if (selectedScenario.ordinal != position) { selectedScenario = ShowcaseScenario.entries[position]; scenarioMessage = ""; render() } }
                    }
                })
                text("Input: ${selectedScenario.request.prompt}\nPurpose: ${selectedScenario.request.purpose} · classification: ${selectedScenario.request.classification}")
                button("Check preflight", !busy && controller != null) { val choice = selectedScenario; perform { val result = controller!!.evaluate(choice.request); withContext(Dispatchers.Main) { scenarioMessage = "Preflight ${if (result.decision.allowed) "allowed (advisory)" else "denied: ${result.decision.reason}"}; model calls: ${result.modelCalls}" } } }
                button("Run through SDK", !busy && controller != null && runtimeReady) {
                    val choice = selectedScenario
                    perform {
                        val result = controller!!.run(choice)
                        withContext(Dispatchers.Main) { scenarioMessage = when (val completion = result.completion) { is Completion.Approved -> "Approved: ${completion.text}\nModel calls: ${result.modelCalls}"; is Completion.Denied -> "Denied: ${completion.reason}; model calls: ${result.modelCalls}" } }
                    }
                }
                text(scenarioMessage)
                text("Activate a signed restriction", true)
                GovernanceExample.entries.forEach { example -> button(example.title, !busy && controller != null) {
                    perform { val action = controller!!.activateExample(example); withContext(Dispatchers.Main) { policyMessage = "Activated ${example.title}; signed revision ${action.revision}." } }
                } }
                text(policyMessage)
                controller?.currentPolicy()?.let { text("Signed revision ${it.revision} · expires ${java.time.Instant.ofEpochMilli(it.expiresAtMillis)}\nPurposes ${it.purposes.joinToString()} · classifications ${it.classifications.joinToString()}") }
            }
            3 -> {
                text("Encrypted SDK audit", true)
                text("View metadata only with consent. No prompt, source excerpt, generated report or employee edit is exported here. Host file actions are separate from SDK inference audit.")
                button("Consent and view audit metadata", !busy && controller != null) { perform { val events = controller!!.auditRecords(true); withContext(Dispatchers.Main) { policyMessage = events.joinToString("\n") { "${it.requestId} · ${it.stage} · policy ${it.policyRevision} · ${it.providerId}/${it.modelId}" }.ifEmpty { "No audit events." } } } }
                text(policyMessage)
            }
            4 -> finance.render(body, busy)
        }
        if (busy && runtimeReady) button("Cancel inference", true) { controller?.cancel() }
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == EnterpriseScreen.IMPORT || requestCode == EnterpriseScreen.EXPORT) enterprise.result(requestCode, resultCode, data)
    }
    override fun onDestroy() {
        enterprise.clear(); finance.clear(); scope.cancel()
        CoroutineScope(Dispatchers.IO).launch { try { controller?.close() } finally { try { host?.close() } finally { registry.unload() } } }
        super.onDestroy()
    }
}
