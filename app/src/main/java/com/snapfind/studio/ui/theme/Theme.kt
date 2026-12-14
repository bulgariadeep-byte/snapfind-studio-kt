package com.snapfind.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SnapDarkColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF04101D),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF03150E),
    background = Color(0xFF060B14),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0E1729),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF162442),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF23355A)
)

@Composable
fun SnapFindStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SnapDarkColors,
        content = content
    )
}
