package com.example

import android.app.Application
import com.example.ai.AiBrainClient
import com.example.ai.PhoneActionExecutor
import com.example.data.local.JarvisDatabase
import com.example.data.preferences.JarvisSettingsRepository
import com.example.data.preferences.SecureApiKeyStore
import com.example.data.repository.JarvisRepository
import com.example.voice.JarvisVoiceManager

class JarvisContainer(application: Application) {
    private val database: JarvisDatabase by lazy { JarvisDatabase.getInstance(application) }
    private val settingsRepository: JarvisSettingsRepository by lazy { JarvisSettingsRepository(application) }
    val keyStore: SecureApiKeyStore by lazy { SecureApiKeyStore(application) }
    val repository: JarvisRepository by lazy { JarvisRepository(database, settingsRepository, keyStore) }
    val voiceManager: JarvisVoiceManager by lazy { JarvisVoiceManager(application) }
    val aiBrainClient: AiBrainClient by lazy { AiBrainClient(keyStore) }
    val phoneExecutor: PhoneActionExecutor by lazy { PhoneActionExecutor(application) }
}

class JarvisApplication : Application() {
    lateinit var container: JarvisContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = JarvisContainer(this)
    }
}
