package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

enum class AppThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

private val DarkColorScheme = darkColorScheme(
    primary = PhotosBlueDark,
    onPrimary = PhotosOnBlueDark,
    primaryContainer = PhotosBlueContainerDark,
    onPrimaryContainer = PhotosOnBlueContainerDark,
    secondary = PhotosSecondaryDark,
    secondaryContainer = PhotosSecondaryContainerDark,
    onSecondaryContainer = PhotosOnSecondaryContainerDark,
    tertiary = PhotosTertiaryDark,
    tertiaryContainer = PhotosTertiaryContainerDark,
    onTertiaryContainer = PhotosOnTertiaryContainerDark,
    background = PhotosBackgroundDark,
    onBackground = PhotosOnSurfaceDark,
    surface = PhotosSurfaceDark,
    onSurface = PhotosOnSurfaceDark,
    surfaceVariant = PhotosSurfaceVariantDark,
    onSurfaceVariant = PhotosOnSurfaceVariantDark,
    outline = PhotosOutlineDark
)

private val LightColorScheme = lightColorScheme(
    primary = PhotosBlueLight,
    onPrimary = PhotosOnBlueLight,
    primaryContainer = PhotosBlueContainerLight,
    onPrimaryContainer = PhotosOnBlueContainerLight,
    secondary = PhotosSecondaryLight,
    secondaryContainer = PhotosSecondaryContainerLight,
    onSecondaryContainer = PhotosOnSecondaryContainerLight,
    tertiary = PhotosTertiaryLight,
    tertiaryContainer = PhotosTertiaryContainerLight,
    onTertiaryContainer = PhotosOnTertiaryContainerLight,
    background = PhotosBackgroundLight,
    onBackground = PhotosOnSurfaceLight,
    surface = PhotosSurfaceLight,
    onSurface = PhotosOnSurfaceLight,
    surfaceVariant = PhotosSurfaceVariantLight,
    onSurfaceVariant = PhotosOnSurfaceVariantLight,
    outline = PhotosOutlineLight
)

@Composable
fun LocalPhotosTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
