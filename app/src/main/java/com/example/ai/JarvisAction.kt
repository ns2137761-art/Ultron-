package com.example.ai

import org.json.JSONObject

enum class ActionType(val requiresConfirmation: Boolean = false) {
    NONE(false),
    CALL(true),
    SMS(true),
    OPEN_APP(false),
    SET_ALARM(false),
    SET_TIMER(false),
    FLASHLIGHT(false),
    NAVIGATE(false),
    WEB_SEARCH(false),
    WEATHER(false),
    REMEMBER(false),
    FORGET(true),
    RENAME_ASSISTANT(false),
    SPEAK_TIME(false),
    EMERGENCY(true)
}

data class JarvisActionResult(
    val reply: String,
    val action: ActionType = ActionType.NONE,
    val target: String = "",
    val extra: String = "",
    val source: String = "Offline Core",
    val rawJson: String = "",
    val debugPrompt: String = ""
) {
    val needsConfirmation: Boolean
        get() = action.requiresConfirmation
}

object JarvisActionParser {

    fun parseStructuredReply(rawText: String, source: String, debugPrompt: String): JarvisActionResult {
        val trimmed = rawText.trim()
        val jsonCandidate = extractJsonObject(trimmed)
        if (jsonCandidate != null) {
            try {
                val obj = JSONObject(jsonCandidate)
                val reply = obj.optString("reply").ifBlank { trimmed }
                val actionRaw = obj.optString("action", "NONE").uppercase().trim()
                val action = runCatching { ActionType.valueOf(actionRaw) }.getOrDefault(ActionType.NONE)
                val target = obj.optString("target", "").trim()
                val extra = obj.optString("extra", "").trim()
                return JarvisActionResult(
                    reply = reply,
                    action = action,
                    target = target,
                    extra = extra,
                    source = source,
                    rawJson = jsonCandidate,
                    debugPrompt = debugPrompt
                )
            } catch (_: Exception) {
                // Fall back to clean plain text reply
            }
        }
        return JarvisActionResult(
            reply = trimmed,
            action = ActionType.NONE,
            source = source,
            rawJson = trimmed,
            debugPrompt = debugPrompt
        )
    }

    private fun extractJsonObject(text: String): String? {
        val cleaned = text
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return cleaned.substring(start, end + 1)
        }
        return null
    }
}
