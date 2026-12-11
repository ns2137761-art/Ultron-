package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AiProvider
import com.example.data.preferences.JarvisSettings
import com.example.data.preferences.LanguageMode
import com.example.permissions.PermissionManager
import com.example.ui.ConsoleUiState
import com.example.ui.components.ArcReactorOrb
import com.example.ui.components.OrbState
import com.example.ui.components.hudGridBackground

private data class QuickChipAction(
    val label: String,
    val icon: ImageVector,
    val promptToFill: String,
    val autoExecute: Boolean = false
)

@Composable
fun HomeConsoleScreen(
    settings: JarvisSettings,
    consoleState: ConsoleUiState,
    orbState: OrbState,
    partialTranscript: String,
    audioLevel: Float,
    hasApiKey: Boolean,
    onOrbClick: (hasMicPermission: Boolean, requestMic: () -> Unit) -> Unit,
    onSubmitText: (String) -> Unit,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit,
    onCycleLanguage: () -> Unit,
    onStopAllVoice: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenDebugLogs: () -> Unit
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    var textInput by rememberSaveable { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onOrbClick(true) {}
        }
    }

    val quickActions = remember {
        listOf(
            QuickChipAction("Call", Icons.Default.Call, "Call "),
            QuickChipAction("Message", Icons.Default.Sms, "Send message to "),
            QuickChipAction("Open App", Icons.Default.Apps, "Open "),
            QuickChipAction("Alarm", Icons.Default.Alarm, "Set alarm for 6:30 AM", autoExecute = true),
            QuickChipAction("Weather", Icons.Default.WbSunny, "Weather in Chennai", autoExecute = true),
            QuickChipAction("Search", Icons.Default.Search, "Search "),
            QuickChipAction("Flashlight", Icons.Default.FlashlightOn, "Flashlight on", autoExecute = true),
            QuickChipAction("Emergency", Icons.Default.Warning, "Emergency", autoExecute = true)
        )
    }

    val engineLabel = when {
        settings.aiProvider == AiProvider.OFFLINE_ONLY -> "OFFLINE CORE"
        !hasApiKey -> "OFFLINE CORE (ADD KEY)"
        settings.aiProvider == AiProvider.GEMINI -> "GEMINI LIVE"
        else -> "OPENAI COMPAT"
    }

    val langShort = when (settings.languageMode) {
        LanguageMode.AUTO_TANGLISH -> "AUTO"
        LanguageMode.ENGLISH_IN -> "EN-IN"
        LanguageMode.TAMIL_IN -> "தமிழ்"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .hudGridBackground(primary),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top Futuristic HUD Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                        Text(
                            text = settings.assistantName.uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = primary,
                            modifier = Modifier.testTag("home_assistant_title")
                        )
                    }
                    Text(
                        text = "$engineLabel  •  ${settings.userName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onCycleLanguage,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .testTag("home_language_pill")
                    ) {
                        Text(
                            text = langShort,
                            style = MaterialTheme.typography.labelMedium,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier.testTag("home_permissions_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "Permission Setup",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenDebugLogs,
                        modifier = Modifier.testTag("home_debug_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "Activity Log and Debug Inspector",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Center Scrollable Console Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                ArcReactorOrb(
                    orbState = orbState,
                    audioLevel = audioLevel,
                    size = 216.dp,
                    contentDescriptionText = stringResource(R.string.mic_content_description),
                    onClick = {
                        val granted = PermissionManager.isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO)
                        onOrbClick(granted) {
                            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                val statusText = when (orbState) {
                    OrbState.LISTENING -> if (partialTranscript.isNotBlank()) "\"$partialTranscript\"" else "LISTENING..."
                    OrbState.THINKING -> "PROCESSING NEURAL COMMAND..."
                    OrbState.SPEAKING -> "SPEAKING — TAP ORB TO INTERRUPT"
                    OrbState.IDLE -> "TAP ORB TO SPEAK  •  \"${settings.wakePhrase}\""
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (orbState == OrbState.IDLE) MaterialTheme.colorScheme.onSurfaceVariant else primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .testTag("home_orb_status")
                )

                if (orbState == OrbState.SPEAKING || orbState == OrbState.LISTENING) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onStopAllVoice,
                        modifier = Modifier.testTag("home_kill_voice_button")
                    ) {
                        Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop")
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Security Confirmation Card for Sensitive Actions
                AnimatedVisibility(visible = consoleState.pendingConfirmation != null) {
                    consoleState.pendingConfirmation?.let { pending ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .border(1.5.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(18.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "${stringResource(R.string.confirm_action_title)}: ${pending.action.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    text = "Target: ${pending.target.ifBlank { "System" }}" +
                                        if (pending.extra.isNotBlank()) "\nMessage: ${pending.extra}" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onCancelAction,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cancel_action_button")
                                    ) {
                                        Text(stringResource(R.string.cancel_button))
                                    }
                                    Button(
                                        onClick = onConfirmAction,
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("confirm_action_button")
                                    ) {
                                        Text(stringResource(R.string.confirm_button))
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Subtitle & Telemetry Display Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (consoleState.lastUserUtterance.isNotBlank()) {
                            Text(
                                text = "${settings.userName.uppercase()}: ${consoleState.lastUserUtterance}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = consoleState.lastAssistantReply.ifBlank {
                                "Vanakkam ${settings.userName}! I am ${settings.assistantName}. Tap the orb or type a command below — try \"Set alarm 6:30 AM\", \"Remember that my exam is Friday\", or \"Change your name to Friday\"."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("home_subtitle_reply")
                        )

                        if (consoleState.lastActionBadge.isNotBlank()) {
                            Surface(
                                color = primary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = consoleState.lastActionBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        consoleState.errorBanner?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // Quick Action Chips Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickActions.forEach { chip ->
                    AssistChip(
                        onClick = {
                            if (chip.autoExecute) {
                                onSubmitText(chip.promptToFill)
                            } else {
                                textInput = chip.promptToFill
                            }
                        },
                        label = { Text(chip.label, style = MaterialTheme.typography.labelLarge) },
                        leadingIcon = {
                            Icon(
                                imageVector = chip.icon,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("quick_chip_${chip.label.lowercase().replace(" ", "_")}")
                    )
                }
            }

            // Command Text Input Dock
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.input_placeholder),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (textInput.isNotBlank()) {
                                onSubmitText(textInput)
                                textInput = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_command_input")
                )

                IconButton(
                    onClick = {
                        if (textInput.isNotBlank()) {
                            onSubmitText(textInput)
                            textInput = ""
                        } else {
                            val granted = PermissionManager.isRuntimeGranted(context, Manifest.permission.RECORD_AUDIO)
                            onOrbClick(granted) { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("home_send_or_mic_button")
                ) {
                    Icon(
                        imageVector = if (textInput.isNotBlank()) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                        contentDescription = stringResource(R.string.send_command_description)
                    )
                }
            }
        }
    }
}
