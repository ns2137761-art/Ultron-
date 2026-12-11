package com.example.ai

import com.example.data.preferences.JarvisSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Instant, zero-latency offline command matcher supporting English, Tamil, and Tanglish.
 * Handles core device commands, assistant renaming, memory capture, and quick queries without internet.
 */
object OfflineCommandEngine {

    fun matchCommand(rawInput: String, settings: JarvisSettings): JarvisActionResult? {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.ROOT)
        val name = settings.assistantName
        val boss = settings.userName

        // 1. Emergency command
        if (lower.contains("emergency") || lower.contains("sos") || lower.contains("avasaram")) {
            return JarvisActionResult(
                reply = "Emergency protocol armed, $boss. Confirm to alert your emergency contact immediately.",
                action = ActionType.EMERGENCY,
                target = settings.emergencyContactPhone.ifBlank { settings.emergencyContactName },
                extra = "EMERGENCY: I need help right now.",
                source = "Offline Safety Core",
                rawJson = """{"action":"EMERGENCY","target":"${settings.emergencyContactPhone}"}"""
            )
        }

        // 2. Rename Assistant by voice: "Change your name to Friday" / "Un pera Friday nu mathu"
        val renameRegex = Regex(
            "(?:change your name to|rename yourself to|call yourself|un pera|your new name is)\\s+([a-zA-Z0-9\\u0B80-\\u0BFF]+)",
            RegexOption.IGNORE_CASE
        )
        renameRegex.find(text)?.let { match ->
            val newName = match.groupValues[1].trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            return JarvisActionResult(
                reply = "Okay $boss, from now on call me $newName.",
                action = ActionType.RENAME_ASSISTANT,
                target = newName,
                source = "Offline Core",
                rawJson = """{"action":"RENAME_ASSISTANT","target":"$newName"}"""
            )
        }

        // 3. Remember fact: "Remember that ..." / "Remember ..." / "Nyabagam vechiko ..."
        val rememberRegex = Regex(
            "(?:remember that|remember this|remember|nyabagam vechiko|note that)\\s+(.+)",
            RegexOption.IGNORE_CASE
        )
        rememberRegex.find(text)?.let { match ->
            val fact = match.groupValues[1].trim()
            if (fact.length >= 3) {
                return JarvisActionResult(
                    reply = "Locked into memory, $boss. I will remember that $fact.",
                    action = ActionType.REMEMBER,
                    target = fact,
                    source = "Offline Memory Core",
                    rawJson = """{"action":"REMEMBER","target":"$fact"}"""
                )
            }
        }

        // 4. Forget fact
        val forgetRegex = Regex("(?:forget about|forget|marandhuru)\\s+(.+)", RegexOption.IGNORE_CASE)
        forgetRegex.find(text)?.let { match ->
            val keyword = match.groupValues[1].trim()
            if (keyword.isNotEmpty()) {
                return JarvisActionResult(
                    reply = "Confirm if you want me to erase memories related to $keyword, $boss.",
                    action = ActionType.FORGET,
                    target = keyword,
                    source = "Offline Memory Core",
                    rawJson = """{"action":"FORGET","target":"$keyword"}"""
                )
            }
        }

        // 5. Flashlight on / off
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("light")) {
            val turnOn = lower.contains("on") || lower.contains("podu") || lower.contains("enable")
            val turnOff = lower.contains("off") || lower.contains("niruthu") || lower.contains("disable")
            if (turnOn || turnOff) {
                val state = if (turnOn && !turnOff) "ON" else "OFF"
                return JarvisActionResult(
                    reply = if (state == "ON") "Torch activated, $boss." else "Torch switched off, $boss.",
                    action = ActionType.FLASHLIGHT,
                    target = state,
                    extra = state,
                    source = "Offline Hardware Core",
                    rawJson = """{"action":"FLASHLIGHT","target":"$state"}"""
                )
            }
        }

        // 6. Call command: "Call Amma", "Amma ku call pannu"
        val callPrefix = Regex("^(?:call|dial|phone)\\s+(.+)", RegexOption.IGNORE_CASE).find(text)
        val callTanglish = Regex("^(.+?)\\s+(?:ku|kku)\\s+call\\s*(?:pannu|podu)?$", RegexOption.IGNORE_CASE).find(text)
        val callTarget = (callPrefix?.groupValues?.get(1) ?: callTanglish?.groupValues?.get(1))?.trim()
        if (!callTarget.isNullOrBlank()) {
            return JarvisActionResult(
                reply = "Ready to call $callTarget, $boss. Please confirm.",
                action = ActionType.CALL,
                target = callTarget,
                source = "Offline Phone Core",
                rawJson = """{"action":"CALL","target":"$callTarget"}"""
            )
        }

        // 7. SMS command: "Send message to Anu saying I'll be late"
        val smsRegex = Regex(
            "(?:send (?:sms|message) to|message|sms)\\s+([a-zA-Z0-9+ ]+?)(?:\\s+(?:saying|that|:)\\s+(.+))?$",
            RegexOption.IGNORE_CASE
        )
        smsRegex.find(text)?.let { match ->
            val recipient = match.groupValues[1].trim()
            val body = match.groupValues.getOrNull(2)?.trim().orEmpty()
            if (recipient.isNotEmpty()) {
                val summary = if (body.isNotEmpty()) "message $recipient saying \"$body\"" else "open SMS for $recipient"
                return JarvisActionResult(
                    reply = "Prepared to $summary, $boss. Confirm to proceed.",
                    action = ActionType.SMS,
                    target = recipient,
                    extra = body,
                    source = "Offline Phone Core",
                    rawJson = """{"action":"SMS","target":"$recipient","extra":"$body"}"""
                )
            }
        }

        // 8. Open App: "Open WhatsApp" / "YouTube open pannu"
        val openPrefix = Regex("^(?:open|launch|start)\\s+(.+)", RegexOption.IGNORE_CASE).find(text)
        val openTanglish = Regex("^(.+?)\\s+open\\s+pannu$", RegexOption.IGNORE_CASE).find(text)
        val appTarget = (openPrefix?.groupValues?.get(1) ?: openTanglish?.groupValues?.get(1))?.trim()
        if (!appTarget.isNullOrBlank()) {
            return JarvisActionResult(
                reply = "Launching $appTarget, $boss.",
                action = ActionType.OPEN_APP,
                target = appTarget,
                source = "Offline App Core",
                rawJson = """{"action":"OPEN_APP","target":"$appTarget"}"""
            )
        }

        // 9. Alarm: "Set alarm for 6:30 AM" / "alarm 7 am"
        if (lower.contains("alarm")) {
            val timeRegex = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE)
            val match = timeRegex.find(lower)
            val hourRaw = match?.groupValues?.get(1)?.toIntOrNull() ?: 7
            val minute = match?.groupValues?.get(2)?.toIntOrNull() ?: 0
            val amPm = match?.groupValues?.get(3)?.lowercase(Locale.ROOT).orEmpty()
            val hour24 = when {
                amPm == "pm" && hourRaw < 12 -> hourRaw + 12
                amPm == "am" && hourRaw == 12 -> 0
                else -> hourRaw.coerceIn(0, 23)
            }
            val formatted = String.format(Locale.ROOT, "%02d:%02d", hour24, minute.coerceIn(0, 59))
            return JarvisActionResult(
                reply = "Setting your alarm for $formatted, $boss.",
                action = ActionType.SET_ALARM,
                target = formatted,
                extra = "$name Alarm",
                source = "Offline Clock Core",
                rawJson = """{"action":"SET_ALARM","target":"$formatted"}"""
            )
        }

        // 10. Timer: "Set timer for 5 minutes"
        if (lower.contains("timer")) {
            val numMatch = Regex("(\\d+)\\s*(second|sec|minute|min|hour|hr)?", RegexOption.IGNORE_CASE).find(lower)
            val value = numMatch?.groupValues?.get(1)?.toIntOrNull() ?: 5
            val unit = numMatch?.groupValues?.get(2)?.lowercase(Locale.ROOT).orEmpty()
            val seconds = when {
                unit.startsWith("sec") -> value
                unit.startsWith("h") -> value * 3600
                else -> value * 60
            }
            return JarvisActionResult(
                reply = "Starting a timer for $value ${if (unit.isBlank()) "minutes" else unit}, $boss.",
                action = ActionType.SET_TIMER,
                target = seconds.toString(),
                extra = "$name Timer",
                source = "Offline Clock Core",
                rawJson = """{"action":"SET_TIMER","target":"$seconds"}"""
            )
        }

        // 11. Navigation: "Take me to Chennai Central" / "Navigate to ..."
        val navRegex = Regex("(?:take me to|navigate to|directions to|route to)\\s+(.+)", RegexOption.IGNORE_CASE)
        navRegex.find(text)?.let { match ->
            val destination = match.groupValues[1].trim()
            return JarvisActionResult(
                reply = "Plotting navigation route to $destination, $boss.",
                action = ActionType.NAVIGATE,
                target = destination,
                source = "Offline Navigation Core",
                rawJson = """{"action":"NAVIGATE","target":"$destination"}"""
            )
        }

        // 12. Weather
        if (lower.contains("weather") || lower.contains("வானிலை")) {
            val city = Regex("weather(?:\\s+in)?\\s+(.+)", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.get(1)?.trim().orEmpty()
            val query = if (city.isNotEmpty()) "weather in $city" else "weather today"
            return JarvisActionResult(
                reply = "Fetching live weather telemetry${if (city.isNotEmpty()) " for $city" else ""}, $boss.",
                action = ActionType.WEATHER,
                target = query,
                source = "Offline Web Core",
                rawJson = """{"action":"WEATHER","target":"$query"}"""
            )
        }

        // 13. Web search: "Search ..." / "Google ..."
        val searchRegex = Regex("^(?:search for|search|google|look up)\\s+(.+)", RegexOption.IGNORE_CASE)
        searchRegex.find(text)?.let { match ->
            val query = match.groupValues[1].trim()
            return JarvisActionResult(
                reply = "Searching the web for $query, $boss.",
                action = ActionType.WEB_SEARCH,
                target = query,
                source = "Offline Web Core",
                rawJson = """{"action":"WEB_SEARCH","target":"$query"}"""
            )
        }

        // 14. Current time / date
        if (lower.contains("what time") || lower == "time" || lower.contains("time enna") || lower.contains("mani enna")) {
            val now = SimpleDateFormat("h:mm a, EEEE MMM d", Locale.getDefault()).format(Date())
            return JarvisActionResult(
                reply = "It is currently $now, $boss.",
                action = ActionType.SPEAK_TIME,
                target = now,
                source = "Offline Clock Core",
                rawJson = """{"action":"SPEAK_TIME","target":"$now"}"""
            )
        }

        // 15. Quick calculator: "25 * 4", "calculate 150 + 350"
        val calcRegex = Regex("(?:calculate|calc|what is)?\\s*(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x×÷])\\s*(-?\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
        calcRegex.find(text)?.let { match ->
            val a = match.groupValues[1].toDoubleOrNull()
            val op = match.groupValues[2]
            val b = match.groupValues[3].toDoubleOrNull()
            if (a != null && b != null) {
                val res = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "*", "x", "×" -> a * b
                    "/", "÷" -> if (b != 0.0) a / b else Double.NaN
                    else -> Double.NaN
                }
                if (!res.isNaN()) {
                    val pretty = if (res % 1.0 == 0.0) res.toLong().toString() else String.format(Locale.ROOT, "%.2f", res)
                    return JarvisActionResult(
                        reply = "The result is $pretty, $boss.",
                        action = ActionType.NONE,
                        source = "Offline Math Core",
                        rawJson = """{"action":"NONE","result":"$pretty"}"""
                    )
                }
            }
        }

        // 16. Greetings & Identity check (works seamlessly offline)
        if (lower in setOf("hi", "hello", "hey", "vanakkam", "வணக்கம்", "hi ${name.lowercase()}", "hey ${name.lowercase()}", "who are you", "status")) {
            val reply = when {
                lower.contains("vanakkam") || lower.contains("வணக்கம்") ->
                    "Vanakkam $boss! Naan $name. Enna help venum sollunga."
                lower.contains("who are you") ->
                    "I am $name, your personal AI assistant, $boss. All local systems are online and ready."
                else ->
                    "Online and at your service, $boss. $name is ready for your command."
            }
            return JarvisActionResult(
                reply = reply,
                action = ActionType.NONE,
                source = "Offline Core",
                rawJson = """{"action":"NONE","assistant":"$name"}"""
            )
        }

        return null
    }
}
