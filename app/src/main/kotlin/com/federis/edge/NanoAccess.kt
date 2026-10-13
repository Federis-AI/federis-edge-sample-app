package com.federis.edge.sample

/** No client is created until a user explicitly enables ML Kit. */
interface NanoAccess {
    suspend fun status(): String
    suspend fun download(progress: (String) -> Unit)
    suspend fun load(): LoadedDeviceRuntime
    suspend fun close()
}
