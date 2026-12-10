package com.federis.edge.sample

import java.time.LocalDate
import java.time.ZoneId

/** User-provided text/date assertions only; no inbox, file, clipboard or network access. */
object ManualSmsImport {
    fun messages(text: String, receivedDate: String, sender: String, zone: ZoneId, batchId: String): List<SmsEnvelope> {
        require(text.toByteArray(Charsets.UTF_8).size <= 40_000)
        require(sender.matches(Regex("[A-Za-z0-9_-]{1,30}")))
        val date = LocalDate.parse(receivedDate)
        require(!date.isAfter(LocalDate.now(zone)))
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        require(lines.size in 1..100 && lines.all { it.length <= 4096 })
        val received = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        return lines.mapIndexed { index, body -> SmsEnvelope("manual:$batchId:$index", sender, body, received) }
    }
}
