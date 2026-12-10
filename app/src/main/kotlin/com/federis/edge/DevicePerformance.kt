package com.federis.edge.sample

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.federis.edge.android.AndroidPerformanceCalibrator
import com.federis.edge.catalog.Accelerator
import com.federis.edge.catalog.DevicePerformanceProfile
import com.federis.edge.catalog.MeasuredThroughput

/**
 * Local store for the device-speed calibration and for decode speeds measured during real governed
 * runs. Everything is keyed to Build.FINGERPRINT; an OS update or a different device starts fresh.
 * No network, no model weights; values are bounded (last [KEEP] runs per artifact and backend).
 */
class DevicePerformance(context: Context, store: String = "device-performance") {
    private val prefs = context.applicationContext.getSharedPreferences(store, Context.MODE_PRIVATE)
    private val power = context.applicationContext.getSystemService(PowerManager::class.java)
    private val fingerprint = Build.FINGERPRINT.orEmpty().ifBlank { "unknown" }

    init { if (prefs.getString("fingerprint", null) != fingerprint) prefs.edit().clear().putString("fingerprint", fingerprint).apply() }

    fun profile(): DevicePerformanceProfile? {
        val bandwidth = prefs.getLong("bandwidth", 0); val at = prefs.getLong("calibratedAt", 0)
        return if (bandwidth > 0) DevicePerformanceProfile(fingerprint, bandwidth, at) else null
    }

    suspend fun calibrate(): DevicePerformanceProfile {
        val result = AndroidPerformanceCalibrator.measure()
        prefs.edit().putLong("bandwidth", result.memoryBandwidthBytesPerSecond).putLong("calibratedAt", result.measuredAtMillis).apply()
        return profile()!!
    }

    /** Records one governed run; ignored when the runtime reported too few decode tokens to be meaningful. */
    fun record(sha256: String, sizeBytes: Long, backend: Accelerator, tokensPerSecond: Double?, decodeTokens: Int) {
        if (tokensPerSecond == null || !tokensPerSecond.isFinite() || tokensPerSecond <= 0 || decodeTokens < MIN_DECODE_TOKENS) return
        val key = "m|$sha256|$sizeBytes|${backend.name}"
        val runs = (prefs.getString(key, "").orEmpty().split(',').mapNotNull(String::toDoubleOrNull) + tokensPerSecond).takeLast(KEEP)
        prefs.edit().putString(key, runs.joinToString(",")).apply()
    }

    /** Median measured decode speed per artifact and backend. */
    fun measured(): List<MeasuredThroughput> = prefs.all.keys.filter { it.startsWith("m|") }.mapNotNull { key ->
        val parts = key.split('|'); if (parts.size != 4) return@mapNotNull null
        val runs = prefs.getString(key, "").orEmpty().split(',').mapNotNull(String::toDoubleOrNull).sorted()
        val backend = Accelerator.entries.firstOrNull { it.name == parts[3] }; val size = parts[2].toLongOrNull()
        if (runs.isEmpty() || backend == null || size == null) null
        else runCatching { MeasuredThroughput(parts[1], size, backend, runs[runs.size / 2]) }.getOrNull()
    }

    fun measuredRuns(sha256: String, backend: Accelerator): Int = prefs.all.entries
        .firstOrNull { it.key.startsWith("m|$sha256|") && it.key.endsWith("|${backend.name}") }?.value.toString().split(',').count { it.toDoubleOrNull() != null }

    /** THERMAL_STATUS_MODERATE or worse; unknown before API 29. */
    fun throttled(): Boolean = Build.VERSION.SDK_INT >= 29 && power.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE

    companion object { const val KEEP = 5; const val MIN_DECODE_TOKENS = 16 }
}
