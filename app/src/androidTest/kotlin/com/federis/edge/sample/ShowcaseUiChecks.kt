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
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); probeNano = arguments?.getString("probeNano") == "true"; start() }
    override fun onStart() {
        var result = Activity.RESULT_CANCELED
        var report = "FAIL: showcase UI initialization\n"
        try {
            activity = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            await { texts().contains(targetContext.getString(R.string.ready)) }
            check(targetContext.getString(R.string.code_generate).contains("\"assistant\""))
            success("Startup and real code snippets")
            check(texts().contains(targetContext.getString(R.string.models_title)))
            check(texts().any { it.contains("No model loaded") })
            check(texts().contains("Not checked")); capture("01-model-settings"); success("Explicit runtime selection; no automatic ML Kit client")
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
            clickText(targetContext.resources.getStringArray(R.array.tabs)[2]); click(R.string.export)
            await { texts().any { it.startsWith("Stored event count:") } }
            check(texts().none { it.contains("alice@example.com") }); capture("05-audit"); success("Metadata audit display")
            clickText(targetContext.resources.getStringArray(R.array.tabs)[3]); capture("06-integration"); success("Integration page")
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
        putInt("numtests", if (probeNano) 9 else 8); putInt("current", current); putString("id", "FederisEdgeShowcase")
    }
    private fun success(name: String) {
        val status = testStatus(name, passed + 1)
        sendStatus(1, status); passed++
        sendStatus(0, Bundle(status).apply { putString("stream", "PASS $name\n") })
    }
}
