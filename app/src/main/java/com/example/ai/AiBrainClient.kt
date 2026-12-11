package com.example.ai

import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.preferences.AiProvider
import com.example.data.preferences.JarvisSettings
import com.example.data.preferences.LanguageMode
import com.example.data.preferences.PersonalityTone
import com.example.data.preferences.SecureApiKeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AiBrainClient(private val keyStore: SecureApiKeyStore) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun hasActiveApiKey(settings: JarvisSettings): Boolean {
        return when (settings.aiProvider) {
            AiProvider.GEMINI -> keyStore.getGeminiApiKey().isNotBlank()
            AiProvider.OPENAI_COMPATIBLE -> keyStore.getOpenAiApiKey().isNotBlank()
            AiProvider.OFFLINE_ONLY -> false
        }
    }

    suspend fun generateReply(
        userMessage: String,
        settings: JarvisSettings,
        memories: List<MemoryFactEntity>,
        recentHistory: List<ChatMessageEntity>
    ): Result<JarvisActionResult> = withContext(Dispatchers.IO) {
        val systemPrompt = buildSystemPrompt(settings, memories)
        val debugPrompt = "$systemPrompt\n\nUSER: $userMessage"

        when (settings.aiProvider) {
            AiProvider.OFFLINE_ONLY -> {
                Result.failure(IllegalStateException("Offline Core Only mode is active."))
            }
            AiProvider.GEMINI -> {
                val apiKey = keyStore.getGeminiApiKey()
                if (apiKey.isBlank()) {
                    Result.failure(IllegalStateException("Gemini API key not set. Open Settings to paste your key, or use offline voice commands."))
                } else {
                    callGeminiRest(apiKey, settings.geminiModel, systemPrompt, recentHistory, userMessage, debugPrompt)
                }
            }
            AiProvider.OPENAI_COMPATIBLE -> {
                val apiKey = keyStore.getOpenAiApiKey()
                if (apiKey.isBlank()) {
                    Result.failure(IllegalStateException("OpenAI-compatible API key not set. Open Settings to configure your endpoint."))
                } else {
                    callOpenAiCompatible(
                        apiKey = apiKey,
                        baseUrl = settings.openAiBaseUrl,
                        model = settings.openAiModel,
                        systemPrompt = systemPrompt,
                        recentHistory = recentHistory,
                        userMessage = userMessage,
                        debugPrompt = debugPrompt
                    )
                }
            }
        }
    }

    fun buildSystemPrompt(settings: JarvisSettings, memories: List<MemoryFactEntity>): String {
        val toneGuide = when (settings.personalityTone) {
            PersonalityTone.WITTY_BUTLER -> "You are a witty, loyal, ultra-polite personal AI butler."
            PersonalityTone.FRIENDLY_BUDDY -> "You are a warm, helpful Tanglish-speaking tech buddy."
            PersonalityTone.FORMAL_PRO -> "You are a sharp, concise executive personal assistant."
        }
        val langGuide = when (settings.languageMode) {
            LanguageMode.AUTO_TANGLISH -> "Match the user's language automatically: reply in Tamil if spoken in Tamil, English if English, and natural Tanglish if mixed."
            LanguageMode.ENGLISH_IN -> "Reply in natural Indian English."
            LanguageMode.TAMIL_IN -> "Reply in clear natural Tamil."
        }
        val memoryBlock = if (memories.isEmpty()) {
            "No saved long-term memories yet."
        } else {
            memories.joinToString("\n") { "- [${it.category}] ${it.fact}" }
        }
        val aliasesLine = if (settings.aliases.isNotEmpty()) {
            "You also respond to nicknames: ${settings.aliases.joinToString(", ")}."
        } else ""

        return """
            Your name is ${settings.assistantName}. $aliasesLine
            Address the user as "${settings.userName}".
            $toneGuide
            $langGuide
            Keep spoken replies concise (1 to 3 crisp sentences) and NEVER use markdown formatting (*, **, #, backticks).
            
            Long-term memory about ${settings.userName}:
            $memoryBlock
            
            Always respond ONLY with a valid JSON object matching this exact schema:
            {"reply":"spoken response without markdown","action":"NONE|CALL|SMS|OPEN_APP|SET_ALARM|SET_TIMER|FLASHLIGHT|NAVIGATE|WEB_SEARCH|WEATHER|REMEMBER|FORGET|RENAME_ASSISTANT|SPEAK_TIME|EMERGENCY","target":"main target or empty string","extra":"optional secondary info like SMS body or ON/OFF or alarm HH:MM"}
        """.trimIndent()
    }

    private fun callGeminiRest(
        apiKey: String,
        model: String,
        systemPrompt: String,
        recentHistory: List<ChatMessageEntity>,
        userMessage: String,
        debugPrompt: String
    ): Result<JarvisActionResult> {
        return try {
            val safeModel = model.ifBlank { "gemini-2.5-flash" }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"

            val contents = JSONArray()
            recentHistory.takeLast(18).forEach { msg ->
                val geminiRole = if (msg.role == "user") "user" else "model"
                contents.put(
                    JSONObject().apply {
                        put("role", geminiRole)
                        put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    }
                )
            }
            contents.put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
                }
            )

            val payload = JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
                put("contents", contents)
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.6)
                        put("responseMimeType", "application/json")
                    }
                )
            }

            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = extractApiError(body) ?: "Gemini HTTP ${response.code}"
                    return Result.failure(IllegalStateException(errMsg))
                }
                val root = JSONObject(body)
                val text = root
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Gemini returned an empty response."))
                } else {
                    Result.success(
                        JarvisActionParser.parseStructuredReply(
                            rawText = text,
                            source = "Gemini ($safeModel)",
                            debugPrompt = debugPrompt
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun callOpenAiCompatible(
        apiKey: String,
        baseUrl: String,
        model: String,
        systemPrompt: String,
        recentHistory: List<ChatMessageEntity>,
        userMessage: String,
        debugPrompt: String
    ): Result<JarvisActionResult> {
        return try {
            val cleanBase = baseUrl.trimEnd('/')
            val url = "$cleanBase/chat/completions"
            val messages = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                recentHistory.takeLast(18).forEach { msg ->
                    put(JSONObject().put("role", if (msg.role == "user") "user" else "assistant").put("content", msg.text))
                }
                put(JSONObject().put("role", "user").put("content", userMessage))
            }

            val payload = JSONObject().apply {
                put("model", model.ifBlank { "gpt-4o-mini" })
                put("messages", messages)
                put("temperature", 0.6)
            }

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = extractApiError(body) ?: "API HTTP ${response.code}"
                    return Result.failure(IllegalStateException(errMsg))
                }
                val root = JSONObject(body)
                val text = root
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("AI endpoint returned an empty response."))
                } else {
                    Result.success(
                        JarvisActionParser.parseStructuredReply(
                            rawText = text,
                            source = "OpenAI-Compat ($model)",
                            debugPrompt = debugPrompt
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractApiError(rawBody: String): String? {
        return try {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
