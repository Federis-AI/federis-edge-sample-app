package com.federis.edge.sample

import com.federis.edge.*
import com.federis.edge.litert.LiteRtRuntime

class LiteRtLoadedRuntime(private val runtime: LiteRtRuntime) : LoadedDeviceRuntime {
    override suspend fun generate(input: String, limits: Limits, output: OutputSink) = runtime.generate(input, limits, output)
    override suspend fun close() = runtime.close()
}
