package com.example.data.repository

import com.example.data.local.ActivityLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.MemoryFactEntity
import com.example.data.preferences.JarvisSettings
import com.example.data.preferences.JarvisSettingsRepository
import com.example.data.preferences.SecureApiKeyStore
import kotlinx.coroutines.flow.Flow

class JarvisRepository(
    private val database: JarvisDatabase,
    val settings: JarvisSettingsRepository,
    val keyStore: SecureApiKeyStore
) {
    val settingsFlow: Flow<JarvisSettings> = settings.settingsFlow
    val chatMessagesFlow: Flow<List<ChatMessageEntity>> = database.chatDao().observeAllMessages()
    val memoryFactsFlow: Flow<List<MemoryFactEntity>> = database.memoryDao().observeAllFacts()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = database.activityLogDao().observeRecentLogs()

    fun searchChatMessages(query: String): Flow<List<ChatMessageEntity>> =
        if (query.isBlank()) chatMessagesFlow else database.chatDao().searchMessages(query.trim())

    suspend fun getRecentChatContext(limit: Int = 20): List<ChatMessageEntity> =
        database.chatDao().getRecentMessages(limit).reversed()

    suspend fun saveChatMessage(
        role: String,
        text: String,
        actionType: String = "NONE",
        actionTarget: String = "",
        rawJson: String = ""
    ) {
        database.chatDao().insertMessage(
            ChatMessageEntity(
                role = role,
                text = text,
                actionType = actionType,
                actionTarget = actionTarget,
                rawJson = rawJson
            )
        )
    }

    suspend fun deleteChatMessage(id: Long) = database.chatDao().deleteMessage(id)

    suspend fun getMemorySnapshot(): List<MemoryFactEntity> = database.memoryDao().getAllFactsSnapshot()

    suspend fun addMemoryFact(fact: String, category: String = "General") {
        val cleaned = fact.trim()
        if (cleaned.isNotEmpty()) {
            database.memoryDao().insertFact(
                MemoryFactEntity(category = category, fact = cleaned)
            )
        }
    }

    suspend fun updateMemoryFact(entity: MemoryFactEntity, newFact: String, newCategory: String) {
        val cleaned = newFact.trim()
        if (cleaned.isNotEmpty()) {
            database.memoryDao().updateFact(
                entity.copy(
                    fact = cleaned,
                    category = newCategory,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteMemoryFact(id: Long) = database.memoryDao().deleteFact(id)

    suspend fun forgetMatchingFact(keyword: String): Int = database.memoryDao().deleteMatchingFacts(keyword.trim())

    suspend fun logActivity(actionType: String, summary: String, status: String) {
        database.activityLogDao().insertLog(
            ActivityLogEntity(actionType = actionType, summary = summary, status = status)
        )
    }

    suspend fun clearAllUserData() {
        database.chatDao().clearAll()
        database.memoryDao().clearAll()
        database.activityLogDao().clearAll()
        settings.clearAll()
        keyStore.clearAll()
    }
}
