package com.federis.edge.sample

import com.federis.edge.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** This scripted runtime is a showcase adapter, not AI inference. All SDK controls are real. */
class ScriptedShowcaseRuntime(private val probe: RuntimeProbe) : LocalRuntime {
    override suspend fun generate(input: String, limits: Limits, output: OutputSink): Int {
        probe.calls.incrementAndGet(); probe.lastInput = input
        if (input.contains("demo-slow")) repeat(50) {
            delay(100)
            if (probe.cancelRequested.get()) throw CancellationException("Showcase cancellation")
        }
        if (probe.cancelRequested.get()) throw CancellationException("Showcase cancellation")
        val text = when {
            input.contains("demo-block-output") -> "demo-restricted-output"
            input.contains("[redacted email]") -> "Scripted local completion: $input"
            input.contains("support", ignoreCase = true) -> "Scripted reply: Thank you for contacting support. We will help you resolve the issue."
            else -> "Scripted reminder: Your appointment is tomorrow. Please bring any required documents."
        }
        output.append(text)
        return 24 // Fixed usage units for this deterministic fake, not real model token accounting.
    }
}
