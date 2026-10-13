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
                val loaded = com.federis.edge.litert.LiteRtRuntime.load(file.file.absolutePath, cache.absolutePath, gpu = false)
                registry.activate(selected, LiteRtLoadedRuntime(loaded))
                controller = ShowcaseAndroidFactory.create(targetContext, registry, probe)
                controller.selectRoute(selected.route)
                stage = "meme"
                val memeCompletion = controller.run(ShowcaseScenario.APPROVED, MemeCreator.request("When the meeting could have been an email")).completion
                val meme = MemeCreator.result(memeCompletion)
                if (meme is MemeResult.InvalidFormat && memeCompletion is Completion.Approved) {
                    sendStatus(0, Bundle().apply { putString("stream", "Synthetic meme response (approved): ${memeCompletion.text}\n") })
                }
                check(meme is MemeResult.Ready) { "Meme format failed: ${meme::class.simpleName}" }
                val bitmap = MemeRenderer.render(meme.captions, 0)
                check(bitmap.width == 960 && bitmap.height == 960); bitmap.recycle()
                sendStatus(0, Bundle().apply { putString("stream", "PASS real governed meme captions and 960x960 rendering\n") })
                val blocked = controller.run(ShowcaseScenario.INPUT_BLOCKED)
                check(blocked.completion is Completion.Denied && blocked.completion.reason == Reason.GUARD_BLOCKED && blocked.modelCalls == 0)
                val outputDenied = controller.run(ShowcaseScenario.TERMINAL_AUDIT_FAILURE)
                check(outputDenied.completion is Completion.Denied && outputDenied.completion.reason == Reason.AUDIT_UNAVAILABLE && outputDenied.modelCalls == 1)
                report = "PASS: 3 physical ${selected.modelId} checks: meme captions/rendering, input denial before provider, terminal audit denial without output delivery\n"
                result = Activity.RESULT_OK
            } catch (e: EdgeException) { report = "FAIL: physical ${selected.modelId} test: ${e.reason}\n" }
            catch (e: Exception) { report = "FAIL: physical ${selected.modelId} test at $stage (${e.javaClass.simpleName})\n" }
            finally { withContext(NonCancellable) { try { controller?.close() } finally { registry.unload() } } }
        }
        runOnMainSync { activity.finish() }
        finish(result, Bundle().apply { putString("stream", report) })
    }
}
