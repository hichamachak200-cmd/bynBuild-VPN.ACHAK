package com.achak.vpn.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BrandBlue = Color(0xFF258BFF)

@Composable
fun AchakTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = BrandBlue, background = Color(0xFF0A1220), surface = Color(0xFF111B2E))
    } else {
        lightColorScheme(primary = BrandBlue, background = Color(0xFFF5F8FF), surface = Color.White)
    }
    MaterialTheme(colorScheme = colors, content = content)
}
