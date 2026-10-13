package com.federis.edge.sample

import com.federis.edge.*
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect

object NanoFactory {
    const val included = true
    fun create(context: android.content.Context): NanoAccess {
        com.google.mlkit.common.MlKit.initialize(context.applicationContext)
        return NanoClient()
    }
}
private class NanoClient : NanoAccess {
    private val model = Generation.getClient()
    override suspend fun status(): String = when (model.checkStatus()) {
        FeatureStatus.AVAILABLE -> "Available · Gemini Nano is ready on this device"
        FeatureStatus.DOWNLOADABLE -> "Downloadable · explicit download required"
        FeatureStatus.DOWNLOADING -> "Downloading · AICore is preparing the model"
        else -> "Unavailable · device or AICore configuration does not support Prompt API"
    }
    override suspend fun download(progress: (String) -> Unit) {
        if (model.checkStatus() != FeatureStatus.DOWNLOADABLE) throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
        model.download().collect { state ->
            when (state) {
                is DownloadStatus.DownloadStarted -> progress("Download started")
                is DownloadStatus.DownloadProgress -> progress("Downloaded ${state.totalBytesDownloaded / 1_048_576} MiB")
                is DownloadStatus.DownloadCompleted -> progress("Download complete")
                is DownloadStatus.DownloadFailed -> throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
            }
        }
    }
    override suspend fun load(): LoadedDeviceRuntime {
        if (model.checkStatus() != FeatureStatus.AVAILABLE) throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
        // Each activation owns a separate client; closing it cannot invalidate the settings client.
        return NanoRuntime()
    }
    override suspend fun close() { model.close() }
}
private class NanoRuntime : LoadedDeviceRuntime {
    private val model = Generation.getClient()
    override suspend fun generate(input: String, limits: Limits, output: OutputSink): Int {
        if (model.checkStatus() != FeatureStatus.AVAILABLE) throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
        val request = generateContentRequest(TextPart(input)) {
            maxOutputTokens = limits.maxOutputTokens; candidateCount = 1; temperature = 0.2f; enableThinking = false
        }
        val response = model.generateContent(request)
        currentCoroutineContext().ensureActive()
        val candidate = response.candidates.singleOrNull() ?: throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
        if (candidate.finishReason != Candidate.FinishReason.STOP && candidate.finishReason != Candidate.FinishReason.MAX_TOKENS) throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
        val text = candidate.text
        // Re-tokenization is measured by AICore; generation itself is capped by maxOutputTokens.
        val tokens = model.countTokens(generateContentRequest(TextPart(text)) {}).totalTokens
        if (tokens !in 0..limits.maxOutputTokens) throw EdgeException(Reason.RESOURCE_LIMIT)
        output.append(text)
        return tokens
    }
    override suspend fun close() { model.close() }
}
