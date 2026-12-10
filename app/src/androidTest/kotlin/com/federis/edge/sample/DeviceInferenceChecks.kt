package com.federis.edge.sample

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import com.federis.edge.*
import kotlinx.coroutines.*
import java.io.File

/** Explicit device-only test: uses an already imported model; never downloads weights. */
class DeviceInferenceChecks : Instrumentation() {
    private val selected = DeviceModel.IMPORTED
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }
    override fun onStart() {
        var report = "FAIL: physical model test"
        var result = Activity.RESULT_CANCELED
        // Keep an activity foreground: this device kills headless instrumentation as cached.
        val activity = startActivitySync(android.content.Intent(targetContext, MainActivity::class.java)
            .putExtra("skipAutoLoad", true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        var stage = "load"
        runBlocking {
            val probe = RuntimeProbe(); val registry = DeviceRuntimeRegistry(probe)
            var controller: ShowcaseController? = null
            try {
                val file = ModelFiles(targetContext).verify(selected)
                val cache = File(targetContext.cacheDir, "device-inference-${selected.name}").apply { mkdirs() }
                registry.activate(selected, LiteRtRuntime.load(file.file.absolutePath, cache.absolutePath, gpu = false))
                controller = ShowcaseAndroidFactory.create(targetContext, registry, probe)
                controller.selectRoute(selected.route)
                stage = "approved"
                val approved = controller.run(ShowcaseScenario.APPROVED)
                check(approved.completion is Completion.Approved && approved.modelCalls == 1) { "Approved generation failed" }
                sendStatus(0, Bundle().apply { putString("stream", "PASS real governed approved completion\n") })
                val blocked = controller.run(ShowcaseScenario.INPUT_BLOCKED)
                check(blocked.completion is Completion.Denied && blocked.completion.reason == Reason.GUARD_BLOCKED && blocked.modelCalls == 0)
                val outputDenied = controller.run(ShowcaseScenario.TERMINAL_AUDIT_FAILURE)
                check(outputDenied.completion is Completion.Denied && outputDenied.completion.reason == Reason.AUDIT_UNAVAILABLE && outputDenied.modelCalls == 1)
                report = "PASS: 3 physical ${selected.modelId} checks: approved completion, input denial before provider, terminal audit denial without output delivery\n"
                result = Activity.RESULT_OK
            } catch (e: EdgeException) { report = "FAIL: physical ${selected.modelId} test: ${e.reason}\n" }
            catch (e: Exception) { report = "FAIL: physical ${selected.modelId} test at $stage (${e.javaClass.simpleName})\n" }
            finally { withContext(NonCancellable) { try { controller?.close() } finally { registry.unload() } } }
        }
        runOnMainSync { activity.finish() }
        finish(result, Bundle().apply { putString("stream", report) })
    }
}
