package dev.orrery.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

private val Space = Color(0xFF10141C)
private val SpaceRaised = Color(0xFF1A202C)
private val SpaceHighest = Color(0xFF262E3D)
private val Ink = Color(0xFFE9EDF4)
private val InkMuted = Color(0xFFAEB7C6)

/** Always dark, so panels sit quietly next to a lit planet. [accent] follows the planet. */
@Composable
fun OrreryTheme(accent: Color, content: @Composable () -> Unit) {
    val primary by animateColorAsState(accent, label = "accent")
    val container = primary.copy(alpha = 0.22f).compositeOver(Space)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = primary,
            onPrimary = Space,
            primaryContainer = container,
            onPrimaryContainer = Ink,
            secondaryContainer = container,
            onSecondaryContainer = Ink,
            background = Space,
            onBackground = Ink,
            surface = Space,
            onSurface = Ink,
            onSurfaceVariant = InkMuted,
            surfaceContainer = SpaceRaised,
            surfaceContainerHigh = SpaceRaised,
            surfaceContainerHighest = SpaceHighest,
            outline = Color(0xFF6C778A),
            outlineVariant = Color(0xFF2E3747),
        ),
        content = content,
    )
}
