package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AiProvider
import com.example.data.preferences.HudThemeAccent
import com.example.data.preferences.JarvisSettings
import com.example.data.preferences.LanguageMode
import com.example.data.preferences.PersonalityTone
import com.example.permissions.PermissionManager
import com.example.ui.components.hudGridBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CrimsonCore
import com.example.ui.theme.MatrixEmerald
import com.example.ui.theme.StarkGold
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    initialGeminiKey: String,
    initialOpenAiKey: String,
    onSaveIdentity: (name: String, aliasesCsv: String, userName: String, tone: PersonalityTone) -> Unit,
    onSelectProvider: (AiProvider) -> Unit,
    onSaveAiConfig: (geminiKey: String, geminiModel: String, openAiKey: String, openAiBaseUrl: String, openAiModel: String) -> Unit,
    onSelectLanguage: (LanguageMode) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onWakeSensitivityChange: (Float) -> Unit,
    onTestWakeWord: (String) -> Boolean,
    onToggleContinuous: (Boolean) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onSelectTheme: (HudThemeAccent) -> Unit,
    onSaveEmergencyContact: (name: String, phone: String) -> Unit,
    onOpenPermissionDashboard: () -> Unit,
    onOpenDebugLogs: () -> Unit,
    onClearAllData: () -> Unit
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val permSummary = remember { PermissionManager.getSummary(context) }

    var assistantName by remember(settings.assistantName) { mutableStateOf(settings.assistantName) }
    var aliasesCsv by remember(settings.aliases) { mutableStateOf(settings.aliases.joinToString(", ")) }
    var userName by remember(settings.userName) { mutableStateOf(settings.userName) }
    var selectedTone by remember(settings.personalityTone) { mutableStateOf(settings.personalityTone) }

    var geminiKey by remember(initialGeminiKey) { mutableStateOf(initialGeminiKey) }
    var geminiModel by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
    var openAiKey by remember(initialOpenAiKey) { mutableStateOf(initialOpenAiKey) }
    var openAiBaseUrl by remember(settings.openAiBaseUrl) { mutableStateOf(settings.openAiBaseUrl) }
    var openAiModel by remember(settings.openAiModel) { mutableStateOf(settings.openAiModel) }
    var showKeys by remember { mutableStateOf(false) }
    var aiSavedNotice by remember { mutableStateOf<String?>(null) }

    var wakeTestInput by remember(settings.assistantName) { mutableStateOf("Hey ${settings.assistantName}") }
    var wakeTestResult by remember { mutableStateOf<String?>(null) }

    var emergencyName by remember(settings.emergencyContactName) { mutableStateOf(settings.emergencyContactName) }
    var emergencyPhone by remember(settings.emergencyContactPhone) { mutableStateOf(settings.emergencyContactPhone) }
    var emergencySaved by remember { mutableStateOf(false) }

    var showClearDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .hudGridBackground(primary),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SYSTEM SETTINGS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary
                    )
                    Text(
                        text = "Changes to assistant name, voice, and theme apply live immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Custom Assistant Name & SOUL Identity
            item {
                SettingsSectionCard(title = "Assistant Identity & Name", icon = Icons.Default.Person) {
                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = { assistantName = it },
                        label = { Text("Assistant Name (default: Jarvis)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_assistant_name_input")
                    )
                    OutlinedTextField(
                        value = aliasesCsv,
                        onValueChange = { aliasesCsv = it },
                        label = { Text("Nickname Aliases (comma separated)") },
                        placeholder = { Text("Friday, Ultron") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it },
                        label = { Text("Call Me (e.g. Boss, Naresh)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_call_me_input")
                    )

                    Text(
                        text = "SOUL Personality Tone",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PersonalityTone.entries.forEach { tone ->
                            FilterChip(
                                selected = selectedTone == tone,
                                onClick = { selectedTone = tone },
                                label = { Text(tone.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Button(
                        onClick = { onSaveIdentity(assistantName, aliasesCsv, userName, selectedTone) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_identity_button")
                    ) {
                        Text("Save Identity & Confirm by Voice")
                    }
                }
            }

            // 2. AI Brain & Encrypted API Vault
            item {
                SettingsSectionCard(title = "AI Brain & Encrypted Key Vault", icon = Icons.Default.Key) {
                    Text(
                        text = "Keys are encrypted on device with Android Keystore AES-256-GCM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = settings.aiProvider == provider,
                                onClick = { onSelectProvider(provider) },
                                label = {
                                    Text(
                                        text = when (provider) {
                                            AiProvider.GEMINI -> "Gemini"
                                            AiProvider.OPENAI_COMPATIBLE -> "OpenAI API"
                                            AiProvider.OFFLINE_ONLY -> "Offline"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    if (settings.aiProvider == AiProvider.GEMINI) {
                        OutlinedTextField(
                            value = geminiKey,
                            onValueChange = { geminiKey = it },
                            label = { Text("Gemini API Key") },
                            placeholder = { Text("Paste your AI Studio Gemini key") },
                            singleLine = true,
                            visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKeys = !showKeys }) {
                                    Icon(
                                        imageVector = if (showKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_gemini_key_input")
                        )
                        OutlinedTextField(
                            value = geminiModel,
                            onValueChange = { geminiModel = it },
                            label = { Text("Gemini Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (settings.aiProvider == AiProvider.OPENAI_COMPATIBLE) {
                        OutlinedTextField(
                            value = openAiBaseUrl,
                            onValueChange = { openAiBaseUrl = it },
                            label = { Text("OpenAI-Compatible Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = openAiModel,
                            onValueChange = { openAiModel = it },
                            label = { Text("Model Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = openAiKey,
                            onValueChange = { openAiKey = it },
                            label = { Text("Provider API Key") },
                            singleLine = true,
                            visualTransformation = if (showKeys) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKeys = !showKeys }) {
                                    Icon(
                                        imageVector = if (showKeys) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "API Guard: ${settings.dailyApiCalls} / ${settings.dailyApiLimit} calls",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                onSaveAiConfig(geminiKey, geminiModel, openAiKey, openAiBaseUrl, openAiModel)
                                aiSavedNotice = "Encrypted & saved locally."
                            },
                            modifier = Modifier.testTag("settings_save_ai_button")
                        ) {
                            Text("Save Vault")
                        }
                    }

                    aiSavedNotice?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }

            // 3. Voice, Language & Wake Word
            item {
                SettingsSectionCard(title = "Voice, Language & Wake Word", icon = Icons.Default.RecordVoiceOver) {
                    Text(
                        text = "Language Mode",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.languageMode == mode,
                                onClick = { onSelectLanguage(mode) },
                                label = {
                                    Text(
                                        text = when (mode) {
                                            LanguageMode.AUTO_TANGLISH -> "Auto"
                                            LanguageMode.ENGLISH_IN -> "EN-IN"
                                            LanguageMode.TAMIL_IN -> "தமிழ்"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }

                    ToggleRow(
                        title = "Wake Word (\"${settings.wakePhrase}\")",
                        subtitle = "Runs persistent Kill-Switch notification service",
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = onToggleWakeWord,
                        tag = "settings_wake_word_switch"
                    )

                    Text(
                        text = "Wake Word Sensitivity: ${(settings.wakeWordSensitivity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.wakeWordSensitivity,
                        onValueChange = onWakeSensitivityChange,
                        valueRange = 0.2f..1.0f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = wakeTestInput,
                            onValueChange = { wakeTestInput = it },
                            label = { Text("Test phrase") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val matched = onTestWakeWord(wakeTestInput)
                                wakeTestResult = if (matched) {
                                    "Matched wake phrase for ${settings.assistantName}!"
                                } else {
                                    "Did not match \"${settings.wakePhrase}\" or aliases."
                                }
                            },
                            modifier = Modifier.testTag("settings_test_wake_button")
                        ) {
                            Text("Test Wake")
                        }
                    }
                    wakeTestResult?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = primary)
                    }

                    ToggleRow(
                        title = "Continuous Conversation Mode",
                        subtitle = "Stay ready after each reply without re-tapping",
                        checked = settings.continuousMode,
                        onCheckedChange = onToggleContinuous,
                        tag = "settings_continuous_switch"
                    )

                    Text(
                        text = String.format(Locale.ROOT, "Voice Speed: %.2fx", settings.voiceSpeed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.voiceSpeed,
                        onValueChange = onVoiceSpeedChange,
                        valueRange = 0.5f..1.8f
                    )

                    Text(
                        text = String.format(Locale.ROOT, "Voice Pitch: %.2fx", settings.voicePitch),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = settings.voicePitch,
                        onValueChange = onVoicePitchChange,
                        valueRange = 0.6f..1.6f
                    )

                    OutlinedButton(
                        onClick = onTestVoice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_test_voice_button")
                    ) {
                        Text("Test Voice Output")
                    }
                }
            }

            // 4. HUD Theme Accent
            item {
                SettingsSectionCard(title = "HUD Theme Accent", icon = Icons.Default.Palette) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val swatches = listOf(
                            HudThemeAccent.ARC_CYAN to ArcCyan,
                            HudThemeAccent.STARK_GOLD to StarkGold,
                            HudThemeAccent.EMERALD_MATRIX to MatrixEmerald,
                            HudThemeAccent.CRIMSON_CORE to CrimsonCore
                        )
                        swatches.forEach { (accent, color) ->
                            val selected = settings.themeAccent == accent
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectTheme(accent) }
                                    .padding(8.dp)
                                    .testTag("theme_swatch_${accent.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                            shape = CircleShape
                                        )
                                )
                                Text(
                                    text = accent.label.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 5. Emergency Contact
            item {
                SettingsSectionCard(title = "Emergency Protocol Contact", icon = Icons.Default.Warning) {
                    OutlinedTextField(
                        value = emergencyName,
                        onValueChange = { emergencyName = it; emergencySaved = false },
                        label = { Text("Emergency Contact Name (e.g. Amma)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = emergencyPhone,
                        onValueChange = { emergencyPhone = it; emergencySaved = false },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveEmergencyContact(emergencyName, emergencyPhone)
                            emergencySaved = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (emergencySaved) "Emergency Contact Saved" else "Save Emergency Contact")
                    }
                }
            }

            // 6. Permission Status Dashboard & Diagnostics
            item {
                SettingsSectionCard(title = "Permissions & Diagnostics", icon = Icons.Default.Security) {
                    Text(
                        text = "Runtime granted: ${permSummary.runtimeGranted} / ${permSummary.runtimeTotal}  •  Special access: ${permSummary.specialGranted} / ${permSummary.specialTotal}",
                        style = MaterialTheme.typography.labelMedium,
                        color = primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenPermissionDashboard,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_fix_permissions_button")
                        ) {
                            Text("Fix Permissions")
                        }
                        OutlinedButton(
                            onClick = onOpenDebugLogs,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_open_debug_button")
                        ) {
                            Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Logs & Debug")
                        }
                    }
                }
            }

            // 7. Danger Zone: Clear All Data
            item {
                OutlinedButton(
                    onClick = { showClearDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_clear_all_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear All Local Data & Reset")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Wipe All Local Data?") },
            text = {
                Text("This permanently clears all chat history, saved memories, activity logs, encrypted API keys, and resets settings back to defaults.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Erase Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
