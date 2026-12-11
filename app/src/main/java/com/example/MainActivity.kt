package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.JarvisViewModel
import com.example.ui.screens.DebugAndLogsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeConsoleScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.OnboardingPermissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.JarvisTheme

private const val ROUTE_SPLASH = "splash"
private const val ROUTE_ONBOARDING = "onboarding"
private const val ROUTE_MAIN = "main"
private const val ROUTE_PERMISSIONS = "permissions_manage"
private const val ROUTE_DEBUG_LOGS = "debug_logs"

private data class MainTabItem(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb())
        )
        val container = (application as JarvisApplication).container
        setContent {
            val viewModel: JarvisViewModel = viewModel(factory = JarvisViewModel.Factory(container))
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            JarvisTheme(accent = settings.themeAccent) {
                JarvisAppNavigation(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun JarvisAppNavigation(viewModel: JarvisViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val consoleState by viewModel.consoleState.collectAsStateWithLifecycle()
    val orbState by viewModel.orbState.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
    val memoryFacts by viewModel.memoryFacts.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = ROUTE_SPLASH
    ) {
        composable(ROUTE_SPLASH) {
            SplashScreen(
                settings = settings,
                onBootVoiceLine = { viewModel.speakBootGreeting() },
                onFinished = {
                    val target = if (settings.onboardingCompleted) ROUTE_MAIN else ROUTE_ONBOARDING
                    navController.navigate(target) {
                        popUpTo(ROUTE_SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(ROUTE_ONBOARDING) {
            OnboardingPermissionsScreen(
                settings = settings,
                isFromSettings = false,
                onSaveIdentity = { newAssistantName, newUserName ->
                    viewModel.saveAssistantIdentity(
                        newName = newAssistantName,
                        aliasesCsv = settings.aliases.joinToString(", "),
                        userName = newUserName,
                        tone = settings.personalityTone,
                        speakConfirmation = false
                    )
                },
                onContinue = {
                    viewModel.completeOnboarding()
                    navController.navigate(ROUTE_MAIN) {
                        popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(ROUTE_PERMISSIONS) {
            OnboardingPermissionsScreen(
                settings = settings,
                isFromSettings = true,
                onSaveIdentity = { _, _ -> },
                onContinue = { navController.popBackStack() }
            )
        }

        composable(ROUTE_DEBUG_LOGS) {
            DebugAndLogsScreen(
                consoleState = consoleState,
                logs = activityLogs,
                onBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_MAIN) {
            var selectedTab by rememberSaveable { mutableIntStateOf(0) }
            val tabs = listOf(
                MainTabItem(R.string.nav_home, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_home"),
                MainTabItem(R.string.nav_history, Icons.Filled.Forum, Icons.Outlined.Forum, "nav_history"),
                MainTabItem(R.string.nav_memory, Icons.Filled.Psychology, Icons.Outlined.Psychology, "nav_memory"),
                MainTabItem(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                tabs.forEachIndexed { index, tab ->
                                    val selected = selectedTab == index
                                    val label = stringResource(tab.labelRes)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                tabs.forEachIndexed { index, tab ->
                                    val selected = selectedTab == index
                                    val label = stringResource(tab.labelRes)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTab = index },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        when (selectedTab) {
                            0 -> HomeConsoleScreen(
                                settings = settings,
                                consoleState = consoleState,
                                orbState = orbState,
                                partialTranscript = partialTranscript,
                                audioLevel = audioLevel,
                                hasApiKey = viewModel.hasActiveApiKey(),
                                onOrbClick = { granted, req -> viewModel.onOrbClicked(granted, req) },
                                onSubmitText = { viewModel.submitCommand(it) },
                                onConfirmAction = { viewModel.confirmPendingAction() },
                                onCancelAction = { viewModel.cancelPendingAction() },
                                onCycleLanguage = { viewModel.cycleLanguageMode() },
                                onStopAllVoice = { viewModel.stopAllVoice() },
                                onOpenPermissions = { navController.navigate(ROUTE_PERMISSIONS) },
                                onOpenDebugLogs = { navController.navigate(ROUTE_DEBUG_LOGS) }
                            )
                            1 -> HistoryScreen(
                                settings = settings,
                                query = historyQuery,
                                messages = chatMessages,
                                onQueryChange = { viewModel.updateHistoryQuery(it) },
                                onSpeakReplay = { viewModel.speakText(it) },
                                onDeleteMessage = { viewModel.deleteChatMessage(it) }
                            )
                            2 -> MemoryScreen(
                                settings = settings,
                                memories = memoryFacts,
                                onAddMemory = { fact, cat -> viewModel.addMemory(fact, cat) },
                                onUpdateMemory = { e, f, c -> viewModel.updateMemory(e, f, c) },
                                onDeleteMemory = { viewModel.deleteMemory(it) }
                            )
                            3 -> SettingsScreen(
                                settings = settings,
                                initialGeminiKey = viewModel.getSavedGeminiKey(),
                                initialOpenAiKey = viewModel.getSavedOpenAiKey(),
                                onSaveIdentity = { n, a, u, t -> viewModel.saveAssistantIdentity(n, a, u, t) },
                                onSelectProvider = { viewModel.setAiProvider(it) },
                                onSaveAiConfig = { gk, gm, ok, ob, om -> viewModel.saveAiConfig(gk, gm, ok, ob, om) },
                                onSelectLanguage = { viewModel.updateLanguageMode(it) },
                                onToggleWakeWord = { viewModel.setWakeWordEnabled(context, it) },
                                onWakeSensitivityChange = { viewModel.setWakeWordSensitivity(it) },
                                onTestWakeWord = { viewModel.testWakeWordSample(it) },
                                onToggleContinuous = { viewModel.setContinuousMode(it) },
                                onVoiceSpeedChange = { viewModel.setVoiceSpeed(it) },
                                onVoicePitchChange = { viewModel.setVoicePitch(it) },
                                onTestVoice = { viewModel.testVoiceNow() },
                                onSelectTheme = { viewModel.setThemeAccent(it) },
                                onSaveEmergencyContact = { n, p -> viewModel.saveEmergencyContact(n, p) },
                                onOpenPermissionDashboard = { navController.navigate(ROUTE_PERMISSIONS) },
                                onOpenDebugLogs = { navController.navigate(ROUTE_DEBUG_LOGS) },
                                onClearAllData = { viewModel.clearAllData(context) }
                            )
                        }
                    }
                }
            }
        }
    }
}
