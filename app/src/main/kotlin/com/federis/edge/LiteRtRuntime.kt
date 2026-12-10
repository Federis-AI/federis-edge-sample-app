package com.federis.edge.sample

import com.federis.edge.*
import com.federis.edge.catalog.Accelerator
import com.federis.edge.catalog.LocalModelLoader
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * App-owned LiteRT-LM engine behind the SDK LocalRuntime contract. The community SDK ships no engine:
 * this adapter is reached only through HostLocalProvider after policy, context, guard and audit preflight.
 * It runs a preloaded model offline, honours SDK cancellation and the signed byte/token limits, and
 * buffers output only through the SDK OutputSink.
 */
@OptIn(ExperimentalApi::class)
class LiteRtRuntime private constructor(private val engine: Engine) : LoadedDeviceRuntime {
    /** LiteRT-reported decode statistics of the last completed generation, for on-device speed measurement. */
    data class DecodeStats(val tokens: Int, val tokensPerSecond: Double)
    @Volatile var lastDecode: DecodeStats? = null
        private set

    private val lock = Mutex()
    private var closed = false

    override suspend fun generate(input: String, limits: Limits, output: OutputSink): Int = lock.withLock {
        if (closed) throw EdgeException(Reason.CLOSED)
        lastDecode = null
        val conversation = engine.createConversation(ConversationConfig(
            maxOutputToken = limits.maxOutputTokens, automaticToolCalling = false,
            thinkingConfig = ThinkingConfig(enableThinking = false),
            samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.2)))
        val chunks = Channel<String>(8)
        val bytes = AtomicInteger()
        try {
            conversation.sendMessageAsync(input, object : MessageCallback {
                override fun onMessage(message: Message) {
                    val text = message.toString()
                    if (text.length > limits.maxOutputBytes || bytes.addAndGet(text.toByteArray(Charsets.UTF_8).size) > limits.maxOutputBytes ||
                        chunks.trySend(text).isFailure) {
                        chunks.close(EdgeException(Reason.RESOURCE_LIMIT)); conversation.cancelProcess()
                    }
                }
                override fun onDone() { chunks.close() }
                override fun onError(throwable: Throwable) { chunks.close(EdgeException(Reason.PROVIDER_UNAVAILABLE)) }
            })
            for (chunk in chunks) { currentCoroutineContext().ensureActive(); output.append(chunk) }
            currentCoroutineContext().ensureActive()
            val benchmark = conversation.getBenchmarkInfo()
            lastDecode = DecodeStats(benchmark.lastDecodeTokenCount, benchmark.lastDecodeTokensPerSecond)
            benchmark.lastDecodeTokenCount.also {
                if (it !in 0..limits.maxOutputTokens) throw EdgeException(Reason.RESOURCE_LIMIT)
            }
        } finally {
            conversation.cancelProcess(); chunks.cancel()
            withContext(NonCancellable + Dispatchers.IO) { conversation.close() }
        }
    }

    override suspend fun close() = lock.withLock {
        if (!closed) { closed = true; withContext(Dispatchers.IO) { engine.close() } }
    }

    companion object {
        /** Loads resources only; never sends a prompt. The caller owns the returned runtime and must close it. */
        suspend fun load(path: String, cachePath: String, gpu: Boolean): LiteRtRuntime = withContext(Dispatchers.IO) {
            Engine.setNativeMinLogSeverity(LogSeverity.ERROR)
            ExperimentalFlags.enableBenchmark = true
            val engine = Engine(EngineConfig(modelPath = path, backend = if (gpu) Backend.GPU() else Backend.CPU(threadCount = 4),
                maxNumTokens = 4096, cacheDir = cachePath))
            try { engine.initialize(); currentCoroutineContext().ensureActive(); LiteRtRuntime(engine) }
            catch (e: Throwable) { engine.close(); throw e }
        }

        /** Catalog contract: ModelProvisioner verifies fit and the exact hash before calling this loader. */
        fun loader(cacheRoot: File): LocalModelLoader = LocalModelLoader { config ->
            val cache = File(cacheRoot, "hf-${config.artifact.sha256.take(12)}").apply { mkdirs() }
            load(config.file.absolutePath, cache.absolutePath, config.backend == Accelerator.GPU)
        }
    }
}
