package dev.sprig.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Paper = Color(0xFFF6F4EC)
private val PaperShade = Color(0xFFEBE8DA)
private val Leaf = Color(0xFF2F6B45)
private val Mint = Color(0xFFD3E6D3)
private val Bark = Color(0xFF23302A)
private val BarkMuted = Color(0xFF56645C)
private val Terracotta = Color(0xFF9C4A2C)

/** Like a seed packet: paper, leaf green and a little terracotta. */
@Composable
fun SprigTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Leaf,
            onPrimary = Paper,
            primaryContainer = Mint,
            onPrimaryContainer = Bark,
            secondaryContainer = Mint,
            onSecondaryContainer = Bark,
            background = Paper,
            onBackground = Bark,
            surface = Paper,
            onSurface = Bark,
            onSurfaceVariant = BarkMuted,
            surfaceContainerLow = PaperShade,
            surfaceContainer = PaperShade,
            surfaceContainerHigh = PaperShade,
            surfaceContainerHighest = PaperShade,
            error = Terracotta,
            outline = Color(0xFF8A9389),
            outlineVariant = Color(0xFFD5D3C4),
        ),
        content = content,
    )
}
