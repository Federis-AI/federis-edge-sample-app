package com.federis.edge.sample

import com.federis.edge.EdgeException
import com.federis.edge.Reason

object NanoFactory {
    const val included = false
    fun create(context: android.content.Context): NanoAccess = object : NanoAccess {
        override suspend fun status() = "Gemini Nano (ML Kit) is not included in this build. Rebuild with -PenableGeminiNano=true to opt in."
        override suspend fun download(progress: (String) -> Unit) { throw EdgeException(Reason.PROVIDER_UNAVAILABLE) }
        override suspend fun load(): LoadedDeviceRuntime = throw EdgeException(Reason.PROVIDER_UNAVAILABLE)
        override suspend fun close() = Unit // No resources were created in this build variant.
    }
}
