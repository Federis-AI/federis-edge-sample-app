package com.federis.edge.sample

import com.federis.edge.Completion
import com.federis.edge.Request

/** Captions only come from a completion approved by the governed pipeline. */
data class MemeCaptions(val top: String, val bottom: String)
sealed interface MemeResult {
    data class Ready(val captions: MemeCaptions) : MemeResult
    data class Denied(val reason: String) : MemeResult
    data object InvalidFormat : MemeResult
}
object MemeCreator {
    const val MAX_IDEA_BYTES = 1200
    fun request(idea: String): Request {
        require(idea.isNotBlank() && idea.toByteArray(Charsets.UTF_8).size <= MAX_IDEA_BYTES)
        return Request("Create one funny, friendly meme about the idea below. " +
            "Write a setup and a punchline, each under 80 characters. No explanation. " +
            "Reply using these two lines exactly:\nTOP: your setup\nBOTTOM: your punchline\n" +
            "Avoid personal attacks.\nUser idea: $idea", "assistant", "public")
    }

    fun result(completion: Completion): MemeResult = when (completion) {
        is Completion.Denied -> MemeResult.Denied(completion.reason.name)
        is Completion.Approved -> parse(completion.text)?.let { MemeResult.Ready(it) } ?: MemeResult.InvalidFormat
    }
    fun parse(text: String): MemeCaptions? {
        // Models may add markdown, blank lines, mixed-case labels or an introduction.
        // Extract only from already approved text; never invent replacement captions.
        val lines = text.trim().lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("```") }
        val label = Regex("^(?:[-*]\\s+|\\d+[.)]\\s+)?\\*{0,2}(top|bottom)(?: caption)?\\*{0,2}\\s*:\\s*\\*{0,2}(.*)$", RegexOption.IGNORE_CASE)
        val labeled = lines.mapNotNull { label.matchEntire(it) }
        if (labeled.isNotEmpty()) {
            if (label.matchEntire(lines.last()) == null) return null
            if (labeled.size != 2 || !labeled[0].groupValues[1].equals("top", true) || !labeled[1].groupValues[1].equals("bottom", true)) return null
            return captions(labeled[0].groupValues[2], labeled[1].groupValues[2])
        }
        // A plain two-line answer is also a valid pair, but prose/extra lines stay invalid.
        if (lines.size == 2) return captions(lines[0], lines[1])
        return null
    }
    private fun captions(first: String, second: String): MemeCaptions? {
        fun clean(value: String): String = value.trim().trim('*', '"', '\'').trim()
        val values = listOf(clean(first), clean(second))
        if (values.any { it.isBlank() || it.any(Char::isISOControl) }) return null
        // Fit verbose approved captions instead of failing the entire meme.
        fun fit(value: String): String = if (value.length <= 80) value else {
            var end = 79
            if (value[end - 1].isHighSurrogate()) end--
            value.take(end).trimEnd() + "…"
        }
        return MemeCaptions(fit(values[0]), fit(values[1]))
    }

    suspend fun create(controller: ShowcaseController, idea: String): MemeResult =
        result(controller.run(ShowcaseScenario.APPROVED, request(idea)).completion)
}
