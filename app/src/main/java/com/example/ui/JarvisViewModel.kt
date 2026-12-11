package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.JarvisContainer
import com.example.ai.ActionType
import com.example.ai.AiBrainClient
import com.example.ai.JarvisActionResult
import com.example.ai.OfflineCommandEngine
import com.example.ai.PhoneActionExecutor
import com.example.data.local.ActivityLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.preferences.AiProvider
import com.example.data.preferences.HudThemeAccent
import com.example.data.preferences.JarvisSettings
import com.example.data.preferences.LanguageMode
import com.example.data.preferences.PersonalityTone
import com.example.data.repository.JarvisRepository
import com.example.service.JarvisVoiceService
import com.example.ui.components.OrbState
import com.example.voice.JarvisVoiceManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

data class ConsoleUiState(
    val isThinking: Boolean = false,
    val lastUserUtterance: String = "",
    val lastAssistantReply: String = "",
    val lastEngineSource: String = "Offline Core",
    val lastActionBadge: String = "",
    val pendingConfirmation: JarvisActionResult? = null,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val debugLastPrompt: String = "",
    val debugLastRawJson: String = "",
    val debugLastResult: String = ""
)

class JarvisViewModel(
    private val repository: JarvisRepository,
    private val voiceManager: JarvisVoiceManager,
    private val aiBrainClient: AiBrainClient,
    private val phoneExecutor: PhoneActionExecutor
) : ViewModel() {

    val settings: StateFlow<JarvisSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JarvisSettings()
    )

    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val chatMessages: StateFlow<List<ChatMessageEntity>> = _historyQuery
        .flatMapLatest { q -> repository.searchChatMessages(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memoryFacts: StateFlow<List<MemoryFactEntity>> = repository.memoryFactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.activityLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val partialTranscript: StateFlow<String> = voiceManager.partialText
    val audioLevel: StateFlow<Float> = voiceManager.audioLevel

    private val _consoleState = MutableStateFlow(ConsoleUiState())
    val consoleState: StateFlow<ConsoleUiState> = _consoleState.asStateFlow()

    val orbState: StateFlow<OrbState> = combine(
        isListening,
        isSpeaking,
        consoleState
    ) { listening, speaking, console ->
        when {
            listening -> OrbState.LISTENING
            console.isThinking -> OrbState.THINKING
            speaking -> OrbState.SPEAKING
            else -> OrbState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrbState.IDLE)

    fun hasActiveApiKey(): Boolean = aiBrainClient.hasActiveApiKey(settings.value)

    fun getSavedGeminiKey(): String = repository.keyStore.getGeminiApiKey()

    fun getSavedOpenAiKey(): String = repository.keyStore.getOpenAiApiKey()

    fun speakBootGreeting() {
        val current = settings.value
        val line = "${current.assistantName} online. Systems calibrated and ready, ${current.userName}."
        voiceManager.speak(line, current)
    }

    fun onOrbClicked(hasMicPermission: Boolean, requestMicPermission: () -> Unit) {
        if (isSpeaking.value) {
            // Instant barge-in interrupt
            voiceManager.stopSpeaking()
            _consoleState.update { it.copy(statusBanner = "Interrupted speech.") }
            return
        }
        if (isListening.value) {
            voiceManager.stopListening()
            return
        }
        if (!hasMicPermission) {
            requestMicPermission()
            return
        }
        startVoiceCapture()
    }

    fun startVoiceCapture() {
        val currentSettings = settings.value
        _consoleState.update { it.copy(errorBanner = null, statusBanner = "Listening (${currentSettings.languageMode.label})...") }
        voiceManager.startListening(
            settings = currentSettings,
            onResult = { spoken ->
                _consoleState.update { it.copy(statusBanner = null) }
                submitCommand(spoken)
            },
            onError = { err ->
                _consoleState.update { it.copy(statusBanner = null, errorBanner = err) }
            }
        )
    }

    fun stopAllVoice() {
        voiceManager.stopAll()
        _consoleState.update { it.copy(statusBanner = "All voice operations halted.") }
    }

    fun speakText(text: String) {
        voiceManager.speak(text, settings.value)
    }

    fun submitCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        val currentSettings = settings.value
        _consoleState.update {
            it.copy(
                isThinking = true,
                lastUserUtterance = text,
                errorBanner = null,
                statusBanner = null,
                pendingConfirmation = null
            )
        }

        viewModelScope.launch {
            repository.saveChatMessage(role = "user", text = text)

            // 1. Check fast offline core first for instant local commands & zero latency
            val offlineMatch = OfflineCommandEngine.matchCommand(text, currentSettings)
            if (offlineMatch != null) {
                handleActionResult(offlineMatch, currentSettings)
                return@launch
            }

            // 2. Route to AI Brain (Gemini or OpenAI-compatible) if configured and within daily limit
            if (currentSettings.aiProvider != AiProvider.OFFLINE_ONLY && aiBrainClient.hasActiveApiKey(currentSettings)) {
                if (currentSettings.dailyApiCalls >= currentSettings.dailyApiLimit) {
                    val limitMsg = "Daily API call limit (${currentSettings.dailyApiLimit}) reached, ${currentSettings.userName}. You can raise it in Settings or use offline commands."
                    finishReplyOnly(limitMsg, "Cost Guard", "")
                    return@launch
                }

                val memories = repository.getMemorySnapshot()
                val history = repository.getRecentChatContext(limit = 20)
                val result = aiBrainClient.generateReply(text, currentSettings, memories, history)
                result.fold(
                    onSuccess = { actionResult ->
                        repository.settings.incrementDailyApiCalls()
                        handleActionResult(actionResult, currentSettings)
                    },
                    onFailure = { error ->
                        val msg = error.localizedMessage ?: "AI request failed."
                        _consoleState.update {
                            it.copy(
                                isThinking = false,
                                errorBanner = msg,
                                debugLastResult = "ERROR: $msg"
                            )
                        }
                        repository.logActivity("AI_ERROR", msg, "FAILED")
                    }
                )
            } else {
                // Honest guidance when no API key is configured yet (no fake AI hallucination!)
                val guide = "Offline Core didn't match \"$text\", ${currentSettings.userName}. Paste your Gemini or OpenAI-compatible API key in Settings for full AI conversation, or try commands like 'Set alarm 6:30 AM', 'Flashlight on', 'Remember that...', or 'Change your name to Friday'."
                finishReplyOnly(guide, "Offline Core", """{"action":"NONE","mode":"offline_help"}""")
            }
        }
    }

    private suspend fun handleActionResult(actionResult: JarvisActionResult, currentSettings: JarvisSettings) {
        if (actionResult.needsConfirmation) {
            _consoleState.update {
                it.copy(
                    isThinking = false,
                    lastAssistantReply = actionResult.reply,
                    lastEngineSource = actionResult.source,
                    lastActionBadge = "AWAITING CONFIRMATION: ${actionResult.action.name}",
                    pendingConfirmation = actionResult,
                    debugLastPrompt = actionResult.debugPrompt,
                    debugLastRawJson = actionResult.rawJson,
                    debugLastResult = "Paused for user confirmation"
                )
            }
            repository.saveChatMessage(
                role = "assistant",
                text = actionResult.reply,
                actionType = actionResult.action.name,
                actionTarget = actionResult.target,
                rawJson = actionResult.rawJson
            )
            voiceManager.speak(actionResult.reply, currentSettings)
            return
        }

        executeVerifiedAction(actionResult, currentSettings)
    }

    fun confirmPendingAction() {
        val pending = _consoleState.value.pendingConfirmation ?: return
        val currentSettings = settings.value
        _consoleState.update { it.copy(pendingConfirmation = null) }
        viewModelScope.launch {
            executeVerifiedAction(pending, currentSettings)
        }
    }

    fun cancelPendingAction() {
        val pending = _consoleState.value.pendingConfirmation ?: return
        _consoleState.update {
            it.copy(
                pendingConfirmation = null,
                lastActionBadge = "CANCELLED: ${pending.action.name}",
                statusBanner = "Action cancelled safely.",
                debugLastResult = "Cancelled by user"
            )
        }
        viewModelScope.launch {
            repository.logActivity(pending.action.name, "Cancelled: ${pending.target}", "CANCELLED")
        }
        voiceManager.speak("Cancelled, ${settings.value.userName}.", settings.value)
    }

    private suspend fun executeVerifiedAction(actionResult: JarvisActionResult, currentSettings: JarvisSettings) {
        var finalReply = actionResult.reply
        var outcomeText = "Completed"
        var succeeded = true

        when (actionResult.action) {
            ActionType.RENAME_ASSISTANT -> {
                if (actionResult.target.isNotBlank()) {
                    repository.settings.setAssistantName(actionResult.target)
                    outcomeText = "Renamed assistant to ${actionResult.target}"
                }
            }
            ActionType.REMEMBER -> {
                if (actionResult.target.isNotBlank()) {
                    repository.addMemoryFact(actionResult.target, category = "Voice Note")
                    outcomeText = "Saved to local Room memory"
                }
            }
            ActionType.FORGET -> {
                val removed = repository.forgetMatchingFact(actionResult.target)
                outcomeText = if (removed > 0) "Deleted $removed matching memory item(s)" else "No matching memory found"
                finalReply = if (removed > 0) {
                    "Done, ${currentSettings.userName}. I've erased memories about ${actionResult.target}."
                } else {
                    "I couldn't find any saved memory about ${actionResult.target}, ${currentSettings.userName}."
                }
            }
            else -> {
                val outcome = phoneExecutor.execute(actionResult)
                succeeded = outcome.success
                outcomeText = outcome.message
                if (!outcome.success) {
                    finalReply = "${actionResult.reply} (${outcome.message})"
                }
            }
        }

        if (actionResult.action != ActionType.NONE) {
            repository.logActivity(
                actionType = actionResult.action.name,
                summary = "${actionResult.target.ifBlank { actionResult.action.name }} — $outcomeText",
                status = if (succeeded) "EXECUTED" else "FAILED"
            )
        }

        repository.saveChatMessage(
            role = "assistant",
            text = finalReply,
            actionType = actionResult.action.name,
            actionTarget = actionResult.target,
            rawJson = actionResult.rawJson
        )

        _consoleState.update {
            it.copy(
                isThinking = false,
                lastAssistantReply = finalReply,
                lastEngineSource = actionResult.source,
                lastActionBadge = if (actionResult.action != ActionType.NONE) "${actionResult.action.name}: $outcomeText" else "",
                debugLastPrompt = actionResult.debugPrompt,
                debugLastRawJson = actionResult.rawJson,
                debugLastResult = outcomeText
            )
        }

        voiceManager.speak(finalReply, currentSettings)
    }

    private suspend fun finishReplyOnly(reply: String, source: String, rawJson: String) {
        repository.saveChatMessage(role = "assistant", text = reply, rawJson = rawJson)
        _consoleState.update {
            it.copy(
                isThinking = false,
                lastAssistantReply = reply,
                lastEngineSource = source,
                lastActionBadge = "",
                debugLastRawJson = rawJson,
                debugLastResult = "Reply spoken"
            )
        }
        voiceManager.speak(reply, settings.value)
    }

    // --- Settings & Identity Actions ---

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.settings.setOnboardingCompleted(true)
        }
    }

    fun saveAssistantIdentity(
        newName: String,
        aliasesCsv: String,
        userName: String,
        tone: PersonalityTone,
        speakConfirmation: Boolean = true
    ) {
        val cleanedName = newName.trim().ifBlank { "Jarvis" }
        val cleanedUser = userName.trim().ifBlank { "Boss" }
        val previousName = settings.value.assistantName
        viewModelScope.launch {
            repository.settings.setAssistantName(cleanedName)
            repository.settings.setAliases(aliasesCsv)
            repository.settings.setUserName(cleanedUser)
            repository.settings.setPersonalityTone(tone)
            if (speakConfirmation) {
                val msg = if (!cleanedName.equals(previousName, ignoreCase = true)) {
                    "Okay $cleanedUser, from now on call me $cleanedName."
                } else {
                    "Identity profile updated, $cleanedUser."
                }
                voiceManager.speak(msg, settings.value.copy(assistantName = cleanedName, userName = cleanedUser))
            }
        }
    }

    fun updateLanguageMode(mode: LanguageMode) {
        viewModelScope.launch { repository.settings.setLanguageMode(mode) }
    }

    fun cycleLanguageMode() {
        val modes = LanguageMode.entries
        val next = modes[(modes.indexOf(settings.value.languageMode) + 1) % modes.size]
        updateLanguageMode(next)
    }

    fun setWakeWordEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch {
            repository.settings.setWakeWordEnabled(enabled)
            if (enabled) {
                try {
                    JarvisVoiceService.start(context, settings.value.assistantName)
                } catch (_: Exception) {
                }
            } else {
                JarvisVoiceService.stop(context)
            }
        }
    }

    fun setWakeWordSensitivity(value: Float) {
        viewModelScope.launch { repository.settings.setWakeWordSensitivity(value) }
    }

    fun testWakeWordSample(sampleTranscript: String): Boolean {
        val matched = voiceManager.matchesWakeWord(sampleTranscript, settings.value)
        if (matched) {
            voiceManager.speak("Yes ${settings.value.userName}, ${settings.value.assistantName} is listening.", settings.value)
        }
        return matched
    }

    fun setContinuousMode(enabled: Boolean) {
        viewModelScope.launch { repository.settings.setContinuousMode(enabled) }
    }

    fun setVoiceSpeed(speed: Float) {
        viewModelScope.launch { repository.settings.setVoiceSpeed(speed) }
    }

    fun setVoicePitch(pitch: Float) {
        viewModelScope.launch { repository.settings.setVoicePitch(pitch) }
    }

    fun testVoiceNow() {
        val s = settings.value
        val sample = when (s.languageMode) {
            LanguageMode.TAMIL_IN -> "வணக்கம் ${s.userName}, நான் ${s.assistantName}. உங்கள் கட்டளைக்கு தயாராக உள்ளேன்."
            LanguageMode.ENGLISH_IN -> "Hello ${s.userName}, this is ${s.assistantName}. Voice calibration complete."
            LanguageMode.AUTO_TANGLISH -> "Vanakkam ${s.userName}! I am ${s.assistantName}. Voice speed and pitch check complete."
        }
        voiceManager.speak(sample, s)
    }

    fun setAiProvider(provider: AiProvider) {
        viewModelScope.launch { repository.settings.setAiProvider(provider) }
    }

    fun saveAiConfig(
        geminiKey: String,
        geminiModel: String,
        openAiKey: String,
        openAiBaseUrl: String,
        openAiModel: String
    ) {
        viewModelScope.launch {
            repository.keyStore.saveGeminiApiKey(geminiKey)
            repository.keyStore.saveOpenAiApiKey(openAiKey)
            repository.settings.setGeminiModel(geminiModel)
            repository.settings.setOpenAiConfig(openAiBaseUrl, openAiModel)
            _consoleState.update { it.copy(statusBanner = "AI configuration encrypted & saved.") }
        }
    }

    fun setThemeAccent(accent: HudThemeAccent) {
        viewModelScope.launch { repository.settings.setThemeAccent(accent) }
    }

    fun saveEmergencyContact(name: String, phone: String) {
        viewModelScope.launch {
            repository.settings.setEmergencyContact(name, phone)
        }
    }

    // --- History & Memory CRUD ---

    fun updateHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun deleteChatMessage(id: Long) {
        viewModelScope.launch { repository.deleteChatMessage(id) }
    }

    fun addMemory(fact: String, category: String) {
        viewModelScope.launch { repository.addMemoryFact(fact, category) }
    }

    fun updateMemory(entity: MemoryFactEntity, newFact: String, newCategory: String) {
        viewModelScope.launch { repository.updateMemoryFact(entity, newFact, newCategory) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemoryFact(id) }
    }

    fun clearAllData(context: Context) {
        viewModelScope.launch {
            voiceManager.stopAll()
            JarvisVoiceService.stop(context)
            repository.clearAllUserData()
            _consoleState.value = ConsoleUiState(statusBanner = "All local data, keys, and memory wiped.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.stopAll()
    }

    class Factory(private val container: JarvisContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return JarvisViewModel(
                repository = container.repository,
                voiceManager = container.voiceManager,
                aiBrainClient = container.aiBrainClient,
                phoneExecutor = container.phoneExecutor
            ) as T
        }
    }
}
