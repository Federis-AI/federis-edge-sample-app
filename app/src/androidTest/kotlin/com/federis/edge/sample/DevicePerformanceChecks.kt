package com.federis.edge.sample

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.os.SystemClock
import com.federis.edge.catalog.Accelerator
import kotlinx.coroutines.runBlocking

/** On-device checks for speed calibration and measurement storage; uses its own store, never the app's, and no model. */
class DevicePerformanceChecks : Instrumentation() {
    private var passed = 0
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val store = "device-performance-check"
        var result = Activity.RESULT_CANCELED; var report = "FAIL: device performance checks\n"
        try {
            val performance = DevicePerformance(targetContext, store)
            check(performance.profile() == null && performance.measured().isEmpty())
            success("Fresh store has no calibration or measurements")
            val started = SystemClock.elapsedRealtime()
            val profile = runBlocking { performance.calibrate() }
            val elapsed = SystemClock.elapsedRealtime() - started
            check(elapsed in 1_000..5_000) { "calibration took $elapsed ms" }
            check(profile.memoryBandwidthBytesPerSecond in 100_000_000L..1_000_000_000_000L)
            check(DevicePerformance(targetContext, store).profile() == profile)
            success("Calibration bounded (${elapsed} ms), plausible (${profile.memoryBandwidthBytesPerSecond / 1_000_000} MB/s) and persisted")
            val sha = "a".repeat(64)
            performance.record(sha, 1L shl 30, Accelerator.CPU, 9.0, 8)
            check(performance.measured().isEmpty())
            listOf(9.0, 30.0, 10.0, 11.0, 12.0, 13.0).forEach { performance.record(sha, 1L shl 30, Accelerator.CPU, it, 64) }
            performance.record(sha, 1L shl 30, Accelerator.CPU, Double.NaN, 64)
            val m = performance.measured().single()
            check(m.backend == Accelerator.CPU && m.artifactSizeBytes == 1L shl 30 && m.tokensPerSecond == 12.0 && performance.measuredRuns(sha, Accelerator.CPU) == DevicePerformance.KEEP)
            success("Short and invalid runs ignored; last ${DevicePerformance.KEEP} runs kept; median used")
            result = Activity.RESULT_OK; report = "PASS: $passed device performance checks\n"
        } catch (e: Throwable) {
            report = "FAIL: device performance after $passed checks: ${e.message}\n"
        } finally { targetContext.deleteSharedPreferences(store) }
        finish(result, Bundle().apply { putString("stream", report) })
    }
    private fun success(name: String) { passed++; sendStatus(0, Bundle().apply { putString("stream", "PASS $name\n") }) }
}
