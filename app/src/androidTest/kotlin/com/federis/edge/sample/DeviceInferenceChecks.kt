package com.federis.edge.sample

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import com.federis.edge.*
import kotlinx.coroutines.*
import java.io.File

/** Explicit device-only test: uses an already imported model; never downloads weights. */
class DeviceInferenceChecks : Instrumentation() {
    private var selected = DeviceModel.E2B
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        selected = when (arguments?.getString("model")) { "e2b" -> DeviceModel.E2B; "e4b" -> DeviceModel.E4B; else -> throw IllegalArgumentException("Explicit model selection required") }
        start()
    }
    override fun onStart() {
        var report = "FAIL: physical model test"
        var result = Activity.RESULT_CANCELED
        runBlocking {
            val probe = RuntimeProbe(); val registry = DeviceRuntimeRegistry(probe)
            var controller: ShowcaseController? = null
            try {
                val file = ModelFiles(targetContext).verify(selected)
                val cache = File(targetContext.cacheDir, "device-inference-${selected.name}").apply { mkdirs() }
                val loaded = com.federis.edge.litert.LiteRtRuntime.load(file.file.absolutePath, cache.absolutePath, gpu = false)
                registry.activate(selected, LiteRtLoadedRuntime(loaded))
                controller = ShowcaseAndroidFactory.create(targetContext, registry, probe)
                controller.selectRoute(selected.route)
                val approved = controller.run(ShowcaseScenario.APPROVED)
                check(approved.completion is Completion.Approved && approved.completion.text.isNotBlank() && approved.modelCalls == 1)
                check(approved.completion.modelId == selected.modelId)
                sendStatus(0, Bundle().apply { putString("stream", "PASS ${selected.modelId} real governed completion: ${approved.elapsedMs} ms; SHA-256 ${file.sha256}\n") })
                val blocked = controller.run(ShowcaseScenario.INPUT_BLOCKED)
                check(blocked.completion is Completion.Denied && blocked.completion.reason == Reason.GUARD_BLOCKED && blocked.modelCalls == 0)
                val outputDenied = controller.run(ShowcaseScenario.TERMINAL_AUDIT_FAILURE)
                check(outputDenied.completion is Completion.Denied && outputDenied.completion.reason == Reason.AUDIT_UNAVAILABLE && outputDenied.modelCalls == 1)
                report = "PASS: 3 physical ${selected.modelId} checks: real completion, input denial before provider, terminal audit denial without output delivery\n"
                result = Activity.RESULT_OK
            } catch (e: EdgeException) { report = "FAIL: physical ${selected.modelId} test: ${e.reason}\n" }
            catch (_: Exception) { report = "FAIL: physical ${selected.modelId} test; no output released by test runner\n" }
            finally { withContext(NonCancellable) { try { controller?.close() } finally { registry.unload() } } }
        }
        finish(result, Bundle().apply { putString("stream", report) })
    }
}
