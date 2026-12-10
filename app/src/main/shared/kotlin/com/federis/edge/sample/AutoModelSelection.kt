package com.federis.edge.sample

/** Conservative admission estimate, not a guarantee against native allocation failure. */
object AutoModelSelection {
    const val RESERVE_BYTES = 1536L * 1024 * 1024
    fun fits(fileBytes: Long, availableBytes: Long, lowMemory: Boolean): Boolean =
        !lowMemory && fileBytes in 1024..(8L * 1024 * 1024 * 1024) &&
            availableBytes >= fileBytes + fileBytes / 2 + RESERVE_BYTES
    fun identify(name: String): DeviceModel? = when (name.lowercase()) {
        "gemma-4-e2b-it.litertlm" -> DeviceModel.E2B
        "gemma-4-e4b-it.litertlm" -> DeviceModel.E4B
        else -> null
    }
}
