package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.HudThemeAccent

private val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun buildColorScheme(accent: HudThemeAccent) = when (accent) {
    HudThemeAccent.ARC_CYAN -> darkColorScheme(
        primary = ArcCyan,
        onPrimary = ObsidianVoid,
        primaryContainer = ArcCyanContainer,
        onPrimaryContainer = ArcCyan,
        secondary = ArcAzure,
        onSecondary = Color.White,
        secondaryContainer = ElevatedPanel,
        onSecondaryContainer = HudTextPrimary,
        tertiary = SignalGreen,
        background = ObsidianVoid,
        onBackground = HudTextPrimary,
        surface = DeepHull,
        onSurface = HudTextPrimary,
        surfaceVariant = GlassPanel,
        onSurfaceVariant = HudTextSecondary,
        outline = HudOutline,
        outlineVariant = Color(0xFF132640),
        error = DangerRed,
        onError = Color.White
    )
    HudThemeAccent.STARK_GOLD -> darkColorScheme(
        primary = StarkGold,
        onPrimary = ObsidianVoid,
        primaryContainer = StarkGoldContainer,
        onPrimaryContainer = StarkGold,
        secondary = StarkAmber,
        onSecondary = ObsidianVoid,
        secondaryContainer = ElevatedPanel,
        onSecondaryContainer = HudTextPrimary,
        tertiary = ArcCyan,
        background = ObsidianVoid,
        onBackground = HudTextPrimary,
        surface = DeepHull,
        onSurface = HudTextPrimary,
        surfaceVariant = GlassPanel,
        onSurfaceVariant = HudTextSecondary,
        outline = Color(0xFF4D3911),
        outlineVariant = Color(0xFF281F0A),
        error = DangerRed,
        onError = Color.White
    )
    HudThemeAccent.EMERALD_MATRIX -> darkColorScheme(
        primary = MatrixEmerald,
        onPrimary = ObsidianVoid,
        primaryContainer = MatrixContainer,
        onPrimaryContainer = MatrixEmerald,
        secondary = MatrixTeal,
        onSecondary = ObsidianVoid,
        secondaryContainer = ElevatedPanel,
        onSecondaryContainer = HudTextPrimary,
        tertiary = ArcCyan,
        background = ObsidianVoid,
        onBackground = HudTextPrimary,
        surface = DeepHull,
        onSurface = HudTextPrimary,
        surfaceVariant = GlassPanel,
        onSurfaceVariant = HudTextSecondary,
        outline = Color(0xFF104B34),
        outlineVariant = Color(0xFF0A2A1E),
        error = DangerRed,
        onError = Color.White
    )
    HudThemeAccent.CRIMSON_CORE -> darkColorScheme(
        primary = CrimsonCore,
        onPrimary = Color.White,
        primaryContainer = CrimsonContainer,
        onPrimaryContainer = CrimsonCore,
        secondary = CrimsonRose,
        onSecondary = ObsidianVoid,
        secondaryContainer = ElevatedPanel,
        onSecondaryContainer = HudTextPrimary,
        tertiary = StarkGold,
        background = ObsidianVoid,
        onBackground = HudTextPrimary,
        surface = DeepHull,
        onSurface = HudTextPrimary,
        surfaceVariant = GlassPanel,
        onSurfaceVariant = HudTextSecondary,
        outline = Color(0xFF5A1D29),
        outlineVariant = Color(0xFF321118),
        error = WarningAmber,
        onError = ObsidianVoid
    )
}

@Composable
fun JarvisTheme(
    accent: HudThemeAccent = HudThemeAccent.ARC_CYAN,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = buildColorScheme(accent),
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
