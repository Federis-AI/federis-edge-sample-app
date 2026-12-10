package com.federis.edge.sample

/** Conservative admission estimate, not a guarantee against native allocation failure. */
object AutoModelSelection {
    const val RESERVE_BYTES = 1536L * 1024 * 1024
    fun fits(fileBytes: Long, availableBytes: Long, lowMemory: Boolean): Boolean =
        !lowMemory && fileBytes in 1024..(8L * 1024 * 1024 * 1024) &&
            availableBytes >= fileBytes + fileBytes / 2 + RESERVE_BYTES
    /** Any LiteRT-LM file is a candidate; the filename is not trusted as a model identity. */
    fun identify(name: String): DeviceModel? =
        if (name.lowercase().endsWith(".litertlm") && name.length > ".litertlm".length) DeviceModel.IMPORTED else null
}
