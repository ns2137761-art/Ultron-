package com.example

import com.example.ai.ActionType
import com.example.ai.JarvisActionParser
import com.example.ai.OfflineCommandEngine
import com.example.data.preferences.JarvisSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class JarvisCoreUnitTest {

    private val defaultSettings = JarvisSettings(assistantName = "Jarvis", userName = "Naresh")

    @Test
    fun parsesStructuredJsonAction() {
        val raw = """```json
            {"reply":"Calling Amma now, Naresh.","action":"CALL","target":"Amma","extra":""}
        ```""".trimIndent()
        val parsed = JarvisActionParser.parseStructuredReply(raw, "Gemini", "prompt")
        assertEquals(ActionType.CALL, parsed.action)
        assertEquals("Amma", parsed.target)
        assertTrue(parsed.needsConfirmation)
    }

    @Test
    fun offlineEngineMatchesRenameAndTanglishCall() {
        val rename = OfflineCommandEngine.matchCommand("Change your name to Friday", defaultSettings)
        assertNotNull(rename)
        assertEquals(ActionType.RENAME_ASSISTANT, rename!!.action)
        assertEquals("Friday", rename.target)

        val call = OfflineCommandEngine.matchCommand("Amma ku call pannu", defaultSettings)
        assertNotNull(call)
        assertEquals(ActionType.CALL, call!!.action)
        assertEquals("Amma", call.target)
        assertTrue(call.needsConfirmation)
    }

    @Test
    fun offlineEngineMatchesAlarmAndMemory() {
        val alarm = OfflineCommandEngine.matchCommand("Set alarm for 6:30 PM", defaultSettings)
        assertNotNull(alarm)
        assertEquals(ActionType.SET_ALARM, alarm!!.action)
        assertEquals("18:30", alarm.target)

        val memory = OfflineCommandEngine.matchCommand("Remember that my Mechatronics exam is Monday", defaultSettings)
        assertNotNull(memory)
        assertEquals(ActionType.REMEMBER, memory!!.action)
        assertEquals("my Mechatronics exam is Monday", memory.target)
    }
}
