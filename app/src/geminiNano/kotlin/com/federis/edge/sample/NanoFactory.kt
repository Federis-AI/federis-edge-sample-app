package com.federis.edge.sample

import com.federis.edge.catalog.ManagedLocalRuntime
import com.federis.edge.mlkit.GeminiNanoAdapter
import com.federis.edge.mlkit.GeminiNanoStatus

/** Built only with -PenableGeminiNano=true; delegates to the optional SDK adapter com.federis.edge:mlkit. */
object NanoFactory {
    const val included = true
    fun create(context: android.content.Context): NanoAccess = NanoClient(GeminiNanoAdapter.create(context))
}
private class NanoClient(private val adapter: GeminiNanoAdapter) : NanoAccess {
    override suspend fun status(): String = when (adapter.status()) {
        GeminiNanoStatus.AVAILABLE -> "Available · Gemini Nano is ready on this device"
        GeminiNanoStatus.DOWNLOADABLE -> "Downloadable · explicit download required"
        GeminiNanoStatus.DOWNLOADING -> "Downloading · AICore is preparing the model"
        GeminiNanoStatus.UNAVAILABLE -> "Unavailable · device or AICore configuration does not support Prompt API"
    }
    override suspend fun download(progress: (String) -> Unit) {
        adapter.download { bytes -> progress(if (bytes == 0L) "Download started" else "Downloaded ${bytes / 1_048_576} MiB") }
        progress("Download complete")
    }
    // The SDK runtime is the LocalRuntime; LoadedDeviceRuntime only marks it for the app's registry.
    override suspend fun load(): LoadedDeviceRuntime {
        val runtime = adapter.load()
        return object : LoadedDeviceRuntime, ManagedLocalRuntime by runtime {}
    }
    override suspend fun close() { adapter.close() }
}
