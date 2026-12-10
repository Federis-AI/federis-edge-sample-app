package com.federis.edge.sample

import com.federis.edge.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Model identity is selected by the host, not inferred from an untrusted filename. */
enum class DeviceModel(val route: String, val provider: String, val modelId: String) {
    /** Any .litertlm file the user imports; one slot, identified by its recorded SHA-256, not its name. */
    IMPORTED("local", "local-file", "imported-litertlm"),
    NANO("nano", "mlkit-nano", "gemini-nano-aicore"),
    CATALOG("catalog", "hf-unloaded", "hf-unloaded")
}
interface LoadedDeviceRuntime : com.federis.edge.catalog.ManagedLocalRuntime

/** No fallback: only the explicitly activated model may execute. Changes wait for inference. */
class DeviceRuntimeRegistry(private val probe: RuntimeProbe) {
    private val lock = Mutex()
    private var runtime: LoadedDeviceRuntime? = null
    @Volatile var selected: DeviceModel? = null
        private set
    suspend fun activate(model: DeviceModel, loaded: LoadedDeviceRuntime) = lock.withLock {
        val old = runtime
        runtime = null; selected = null
        try { old?.close() } catch (e: Exception) { loaded.close(); throw e }
        runtime = loaded; selected = model
    }
    suspend fun unload() = lock.withLock {
        val old = runtime; runtime = null; selected = null; old?.close()
    }
    fun providers(): Map<String, ModelProvider> = DeviceModel.entries.associate { model ->
        model.provider to HostLocalProvider(model.provider, model.modelId, LocalRuntime { input, limits, output ->
            lock.withLock {
                val loaded = runtime ?: throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
                if (selected != model) throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
                probe.calls.incrementAndGet(); probe.lastInput = input
                loaded.generate(input, limits, output)
            }
        })
    }
    companion object {
        val limits = Limits(maxInputBytes = 2048, maxOutputBytes = 16_384, maxOutputTokens = 256, timeoutMs = 120_000, minBatteryPercent = 10)
        fun policy(revision: Long, now: Long): Policy = ShowcaseDefinition.policy(revision, now).copy(
            routes = DeviceModel.entries.map { Route(it.route, it.provider, it.modelId, ProviderKind.LOCAL) } +
                Route("cloud", "unregistered-cloud", "unregistered-model", ProviderKind.CLOUD, "https://example.com/federis-showcase"),
            limits = limits, allowNetwork = true)
        fun config() = ShowcaseDefinition.config().copy(allowedRoutes = DeviceModel.entries.map { it.route }.toSet(), limits = limits)
    }
}
