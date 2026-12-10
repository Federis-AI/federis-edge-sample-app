package com.federis.edge.sample

import android.content.Context
import com.federis.edge.LocalRuntime

/** Host-owned integration seam. No runtime, weights, downloads or credentials are supplied here. */
interface HostRuntimeFactory {
    suspend fun open(context: Context): HostRuntimeHandle
}
interface HostRuntimeHandle {
    val providerId: String
    val modelId: String
    val runtime: LocalRuntime
    suspend fun close()
}
