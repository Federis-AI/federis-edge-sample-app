package com.federis.edge.sample

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import java.io.File

/** Dedicated-device UI smoke checks and screenshots. No test framework dependency. */
class ShowcaseUiChecks : Instrumentation() {
    private lateinit var activity: MainActivity
    private var passed = 0
    private var probeNano = false
    private var probeHub = false
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); probeNano = arguments?.getString("probeNano") == "true"; probeHub = arguments?.getString("probeHub") == "true"; start() }
    override fun onStart() {
        var result = Activity.RESULT_CANCELED
        var report = "FAIL: showcase UI initialization\n"
        try {
            activity = startActivitySync(Intent(targetContext, MainActivity::class.java).putExtra("skipAutoLoad", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            await { texts().contains(targetContext.getString(R.string.ready)) }
            check(targetContext.getString(R.string.code_generate).contains("\"assistant\""))
            success("Startup and real code snippets")
            check(texts().contains(targetContext.getString(R.string.models_title)))
            check(texts().any { it.contains("No model loaded") })
            // Nano card only in Gemini Nano builds; elsewhere it must be absent.
            check(texts().contains("Not checked") == NanoFactory.included)
            check(texts().contains(targetContext.getString(R.string.nano_title)) == NanoFactory.included)
            runOnMainSync {
                val buttons = views(activity.window.decorView).filterIsInstance<Button>()
                fun enabled(id: Int) = buttons.first { it.text == targetContext.getString(id) }.isEnabled
                // With no imported file and no active model, file and runtime actions are disabled.
                check(!enabled(R.string.load_model) && !enabled(R.string.remove_model) && !enabled(R.string.unload_model))
            }
            capture("01-model-settings"); success("Explicit runtime selection; no automatic ML Kit client; Nano card only when included; empty-state actions disabled")
            click(R.string.open_vector_database)
            check(texts().contains("Local vector database"))
            check(texts().any { it.startsWith("No database opened.") })
            check(texts().contains("Install / open local vector database"))
            capture("14-vector-management"); success("Vector management opens without creating a database or running a model")
            clickText("Back to Models")
            click(R.string.open_model_catalog)
            check(texts().contains(targetContext.getString(R.string.open_model_catalog)))
            check(texts().any { it.startsWith("No Hub requests made") })
            // Opening the screen reads local device facts automatically; search stays disabled until access is allowed.
            await { texts().any { it.startsWith("CPU:") && it.contains("RAM:") } }
            runOnMainSync { check(!views(activity.window.decorView).filterIsInstance<Button>().first { it.text == "Search Hugging Face" }.isEnabled) }
            runOnMainSync {
                val all = views(activity.window.decorView)
                // No fixed default keyword; no Load all; Models tab stays highlighted.
                check(all.filterIsInstance<android.widget.EditText>().any { it.hint?.startsWith("Search by name") == true && it.text.isEmpty() })
                check(all.filterIsInstance<Button>().none { it.text.startsWith("Load all") })
                check(all.filterIsInstance<Button>().single { it.text == targetContext.resources.getStringArray(R.array.tabs)[4] }.isSelected)
            }
            if (probeHub) {
                check(targetContext.checkSelfPermission(android.Manifest.permission.INTERNET) == android.content.pm.PackageManager.PERMISSION_GRANTED)
                val page = kotlinx.coroutines.runBlocking {
                    kotlinx.coroutines.withTimeout(60_000) {
                        com.federis.edge.catalog.HuggingFaceCatalog().listModels(
                            com.federis.edge.catalog.CatalogQuery(search = "gemma", limit = 1), true)
                    }
                }
                check(page.models.isNotEmpty()) { "Phone Hub query returned no weight repositories" }
                println("PASS live phone Hugging Face SDK catalog: ${page.models.first().id}; no weights downloaded")
            }
            capture("09-model-catalog"); success("Model catalog profiles device without contacting Hub or downloading weights")
            check(targetContext.resources.getStringArray(R.array.tabs).none { it == "Memes" })
            clickText("Back to Models")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[0])
            choose(ShowcaseScenario.APPROVED); click(R.string.run_scenario); await { texts().contains("PROVIDER_UNAVAILABLE") }
            check(texts().none { it == targetContext.getString(R.string.approved) }); capture("02-unloaded-model"); success("Unloaded real runtime fails closed")
            choose(ShowcaseScenario.INPUT_BLOCKED); click(R.string.run_scenario); await { texts().contains("GUARD_BLOCKED") }
            check(texts().contains(targetContext.getString(R.string.denied_before_model))); capture("03-input-blocked"); success("Preflight denial")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[1]); click(R.string.restrict_policy)
            await { texts().any { it.startsWith("Signed policy activated:") } }
            capture("04-policy"); clickText(targetContext.resources.getStringArray(R.array.tabs)[0])
            choose(ShowcaseScenario.SUPPORT); click(R.string.run_scenario); await { texts().contains("POLICY_DENIED") }; success("Live policy restriction")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[1]); click(R.string.test_signature)
            await { texts().any { it.contains("POLICY_INVALID") } }; success("Modified policy rejected")
            click(R.string.authoring_open)
            check(texts().contains(targetContext.getString(R.string.authoring_title)))
            click(R.string.authoring_add); click(R.string.authoring_preview)
            await { texts().contains("Preview: blocked") }
            click(R.string.authoring_activate)
            uiAutomation.waitForIdle(200, 3000)
            val confirm = uiAutomation.rootInActiveWindow.findAccessibilityNodeInfosByText(targetContext.getString(R.string.authoring_activate))
                .single { it.className.toString() == "android.widget.Button" && it.isClickable }
            check(confirm.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            await { texts().any { it.startsWith("Created and activated policy revision") } }
            capture("08-governance-creator"); click(R.string.authoring_back)
            clickText(targetContext.resources.getStringArray(R.array.tabs)[0]); choose(ShowcaseScenario.APPROVED)
            runOnMainSync { views(activity.window.decorView).filterIsInstance<android.widget.EditText>().first().setText("private-code") }
            click(R.string.run_scenario); await { texts().contains("GUARD_BLOCKED") }
            check(texts().contains(targetContext.getString(R.string.denied_before_model)))
            success("Created policy and authored input guard enforce without provider call")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[2]); click(R.string.export)
            await { texts().any { it.startsWith("Stored event count:") } }
            check(texts().none { it.contains("alice@example.com") }); capture("05-audit"); success("Metadata audit display")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[3]); capture("06-integration"); success("Integration page")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[5])
            check(texts().contains(targetContext.getString(R.string.tools_title)))
            for (tool in EverydayTool.entries) {
                runOnMainSync { activity.findViewById<Spinner>(R.id.everyday_tool_selector).setSelection(tool.ordinal) }
                waitForIdleSync()
                check(texts().contains(tool.description))
                click(R.string.tools_example)
                check(texts().contains(tool.example))
                runOnMainSync { check(!activity.findViewById<Button>(R.id.everyday_tool_generate).isEnabled) }
            }
            capture("12-everyday-tools"); success("All everyday tools show examples and require a loaded model")
            click(R.string.examples_open)
            check(texts().contains(targetContext.getString(R.string.examples_title)))
            click(R.string.examples_preview)
            await { texts().any { it.startsWith("Guard preview: blocked") } }
            click(R.string.examples_activate)
            await { texts().any { it.startsWith("Signed example activated") } }
            click(R.string.examples_check)
            await { texts().any { it.startsWith("Preflight: denied") && it.contains("Model calls: 0") } }
            check(texts().contains("Expected: ${GovernanceExample.SECRET.expected}"))
            capture("13-governance-examples"); success("Signed example activation and no-model denial evidence")
            if (probeNano && NanoFactory.included) {
                val client = NanoFactory.create(targetContext)
                val availability = kotlinx.coroutines.runBlocking {
                    try { kotlinx.coroutines.withTimeout(30_000) { client.status() } }
                    finally { client.close() }
                }
                sendStatus(0, Bundle().apply { putString("stream", "ML Kit availability: $availability\n") })
                success("Explicit ML Kit availability probe; no download or inference")
            }
            result = Activity.RESULT_OK; report = "PASS: $passed showcase UI checks; screenshots in cache/showcase-screenshots\n"
        } catch (_: Exception) {
            report = "FAIL: showcase UI after $passed successful checks\n"
            val failed = testStatus("UI verification", passed + 1).apply { putString("stack", "Native showcase UI verification failed") }
            sendStatus(1, failed); sendStatus(-2, failed)
        }
        finally { if (::activity.isInitialized) runOnMainSync { activity.finish() } }
        finish(result, Bundle().apply { putString("stream", report) })
    }
    private fun choose(scenario: ShowcaseScenario) {
        runOnMainSync { activity.findViewById<Spinner>(R.id.scenario_selector).setSelection(scenario.ordinal) }; waitForIdleSync()
    }
    private fun click(resource: Int) = clickText(targetContext.getString(resource))
    private fun clickText(text: String) {
        runOnMainSync {
            val button = views(activity.window.decorView).filterIsInstance<Button>().single { it.text.toString() == text }
            check(button.isEnabled); button.performClick()
        }
        waitForIdleSync()
    }
    private fun texts(): List<String> {
        var result = emptyList<String>()
        runOnMainSync { result = views(activity.window.decorView).filterIsInstance<TextView>().map { it.text.toString() } }
        return result
    }
    private fun views(view: View): List<View> = listOf(view) + if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()
    private fun await(predicate: () -> Boolean) {
        val deadline = android.os.SystemClock.elapsedRealtime() + 10_000
        while (!predicate()) { check(android.os.SystemClock.elapsedRealtime() < deadline); Thread.sleep(50) }
        waitForIdleSync()
    }
    private fun capture(name: String) {
        val directory = File(targetContext.cacheDir, "showcase-screenshots").apply { mkdirs() }
        uiAutomation.waitForIdle(200, 3000)
        val bitmap = checkNotNull(uiAutomation.takeScreenshot())
        try { File(directory, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } } finally { bitmap.recycle() }
    }
    private fun testStatus(name: String, current: Int) = Bundle().apply {
        putString("class", "com.federis.edge.sample.ShowcaseUiChecks"); putString("test", name)
        putInt("numtests", if (probeNano) 12 else 11); putInt("current", current); putString("id", "FederisEdgeShowcase")
    }
    private fun success(name: String) {
        val status = testStatus(name, passed + 1)
        sendStatus(1, status); passed++
        sendStatus(0, Bundle(status).apply { putString("stream", "PASS $name\n") })
    }
}
