package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.JarvisSettings
import com.example.ui.components.ArcReactorOrb
import com.example.ui.components.OrbState
import com.example.ui.components.hudGridBackground
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    settings: JarvisSettings,
    onBootVoiceLine: () -> Unit,
    onFinished: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val orbScale = remember { Animatable(0.65f) }
    var visibleStage by remember { mutableIntStateOf(0) }

    val bootLines = listOf(
        "[OK] ${stringResource(R.string.boot_init_core)}",
        "[OK] ${stringResource(R.string.boot_init_voice)}",
        "[OK] ${stringResource(R.string.boot_init_vault)}",
        "[ONLINE] ${settings.assistantName.uppercase()} READY FOR ${settings.userName.uppercase()}"
    )

    LaunchedEffect(Unit) {
        orbScale.animateTo(1f, animationSpec = tween(750, easing = FastOutSlowInEasing))
        for (stage in 1..bootLines.size) {
            visibleStage = stage
            if (stage == bootLines.size) {
                onBootVoiceLine()
            }
            delay(460)
        }
        delay(900)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .hudGridBackground(primary)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ArcReactorOrb(
                orbState = if (visibleStage >= bootLines.size) OrbState.SPEAKING else OrbState.THINKING,
                size = 210.dp,
                contentDescriptionText = "${settings.assistantName} initializing",
                modifier = Modifier.scale(orbScale.value)
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = settings.assistantName.uppercase(),
                style = MaterialTheme.typography.displaySmall,
                color = primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("splash_assistant_name")
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (visibleStage >= bootLines.size) MaterialTheme.colorScheme.tertiary
                            else primary
                        )
                )
                Text(
                    text = if (visibleStage >= bootLines.size) {
                        stringResource(R.string.boot_status_online)
                    } else {
                        "BOOT SEQUENCE ${visibleStage * 25}%"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            LinearProgressIndicator(
                progress = { (visibleStage.toFloat() / bootLines.size).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bootLines.forEachIndexed { index, line ->
                    AnimatedVisibility(
                        visible = visibleStage > index,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 }
                    ) {
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == bootLines.lastIndex) primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(
                onClick = onFinished,
                modifier = Modifier.testTag("splash_skip_button")
            ) {
                Text("Skip Intro", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
