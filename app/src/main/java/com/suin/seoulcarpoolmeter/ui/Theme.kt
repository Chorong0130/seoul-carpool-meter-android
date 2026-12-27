package com.suin.seoulcarpoolmeter.ui

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF08090B)
val Panel = Color(0xFF111317)
val Edge = Color(0xFF23262B)
val Red = Color(0xFFFF3B30)
val Amber = Color(0xFFFFB000)
val Green = Color(0xFF34C759)
val White = Color(0xFFF2F3F5)
val Dim = Color(0xFF8A8F98)

@Composable
fun CarpoolMeterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Amber, onPrimary = Ink, background = Ink, onBackground = White,
        surface = Panel, onSurface = White, outline = Edge,
        secondaryContainer = Amber, onSecondaryContainer = Ink
    ), content = content)
}
