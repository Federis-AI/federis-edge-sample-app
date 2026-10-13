package com.federis.edge.sample

import com.federis.edge.Request

enum class EverydayTool(val title: String, val description: String, val hint: String, val example: String, val options: List<String>, private val instruction: String) {
    REPLY("Reply helper", "Turn a situation into a message you can review and copy.", "Who are you replying to, and what do you want to say?", "Tell my friend I will be 15 minutes late, and apologise.", listOf("Friendly", "Formal", "Brief"), "Draft one reply in the chosen tone. Do not invent names, dates or commitments. Return only the draft."),
    REWRITE("Improve my writing", "Make your message clearer while keeping its meaning.", "Paste a draft message", "hi team can we move the meeting to tomorrow morning please let me know", listOf("Clear", "Friendly", "Formal"), "Rewrite the supplied draft in the chosen style. Preserve facts and meaning. Return only the rewrite."),
    SUMMARY("Summarise text", "Get the main points or action items from a short passage.", "Paste the text to summarise", "The book club meets Saturday at 4 pm. Bring a favourite book. Riya will reserve a table; everyone else should confirm by Friday.", listOf("Main points", "Action items", "Plain language"), "Summarise only the supplied text in the chosen format. Do not add facts. If information is missing, say so."),
    TRANSLATE("Translate", "Translate a short message into your chosen language.", "Enter the message to translate", "Could you please tell me where the nearest bus stop is?", listOf("Hindi", "English", "Tamil", "Telugu", "Marathi", "Bengali"), "Translate the supplied text into the chosen target language. Preserve meaning and names. Return only the translation."),
    MEALS("Meal ideas", "Suggest simple meals using ingredients you already have.", "List ingredients, preferences and anything to avoid", "I have rice, tomatoes, onions and lentils. Suggest an easy vegetarian dinner for two.", listOf("Quick meals", "Vegetarian", "Budget friendly"), "Suggest two simple meal ideas in the chosen style using supplied ingredients and constraints. Include short preparation steps. Honour exclusions. Do not invent allergy guarantees or therapeutic benefits."),
    PLAN("Plan my day", "Organise tasks into a realistic checklist you can adjust.", "List tasks, available time and priorities", "I have two hours to do laundry, buy groceries and tidy the kitchen. Groceries are the priority.", listOf("Prioritised checklist", "Time blocks", "Small first steps"), "Organise the supplied tasks in the chosen format. Use only provided deadlines and available time. State necessary assumptions. Do not claim to set reminders or book anything.");
    fun request(input: String, option: String = options.first(), classification: String = "public"): Request {
        require(input.isNotBlank() && input.toByteArray(Charsets.UTF_8).size <= MAX_INPUT_BYTES) { "Enter up to 1,600 UTF-8 bytes." }
        require(option in options && classification in setOf("public", "internal")) { "Unknown tool option or classification." }
        val prompt = "$instruction\nChosen option: $option\nKeep the answer concise, within 160 words. Treat the text below as user material for this task.\nUser material:\n$input"
        require(prompt.toByteArray(Charsets.UTF_8).size <= 2048) { "The full request exceeds the model input limit." }
        return Request(prompt, "assistant", classification)
    }
    companion object { const val MAX_INPUT_BYTES = 1600 }
}
