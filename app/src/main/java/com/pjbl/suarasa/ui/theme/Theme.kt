package com.pjbl.suarasa.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color

// Konfigurasi warna untuk Tema Gelap (Dark Mode)
private val DarkColorScheme = darkColorScheme(
    primary = CokelatTua,
    secondary = CokelatTeks,
    tertiary = KremMuda,
    background = Color(0xFF2B1B17), // Cokelat sangat tua untuk dark mode
    surface = Color(0xFF2B1B17),
    onPrimary = Color.White,
    onBackground = KremMuda,
    onSurface = KremMuda
)

// Konfigurasi warna untuk Tema Terang (Light Mode)
private val LightColorScheme = lightColorScheme(
    primary = CokelatTua,
    secondary = CokelatTeks,
    tertiary = KremMuda,
    background = KremMuda,
    surface = KremMuda,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = CokelatTeks,
    onSurface = CokelatTeks
)

@Composable
fun SuaRasaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color tersedia di Android 12+ (bisa dimatikan jika ingin warna konsisten)
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}