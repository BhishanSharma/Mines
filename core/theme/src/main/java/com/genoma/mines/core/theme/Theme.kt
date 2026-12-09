package com.genoma.mines.core.theme
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private fun darkColorSchemeFor(variant: MinesThemeVariant): ColorScheme = when (variant) {
    MinesThemeVariant.CLASSIC_TEAL -> darkColorScheme(
        primary = MinesTealDark,
        onPrimary = Color(0xFF00382F),
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        secondary = MinesTealDark,
        error = MinesCoral,
        errorContainer = MinesCoralContainerDark,
        onErrorContainer = Color(0xFFFFDAD3),
        background = DarkBackground,
        onBackground = DarkOnBackground,
        surface = DarkSurface,
        onSurface = DarkOnBackground,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        outline = DarkOutline,
        outlineVariant = DarkOutline
    )
    MinesThemeVariant.SANTA_CHRISTMAS -> darkColorScheme(
        primary = Color(0xFFFFB6B7),
        onPrimary = Color(0xFF590E1E),
        primaryContainer = Color(0xFF712336),
        onPrimaryContainer = Color(0xFFFFECE7),
        secondary = Color(0xFFEFB7A6),
        onSecondary = Color(0xFF4B241E),
        secondaryContainer = Color(0xFF532C27),
        onSecondaryContainer = Color(0xFFFFDACE),
        background = Color(0xFF261418),
        onBackground = Color(0xFFFFF0E9),
        surface = Color(0xFF32191F),
        onSurface = Color(0xFFFFF0E9),
        surfaceVariant = Color(0xFF49262D),
        onSurfaceVariant = Color(0xFFF1C9C5),
        surfaceContainer = Color(0xFF3C2027),
        surfaceContainerHigh = Color(0xFF4B282F),
        outline = Color(0xFFCB9697),
        outlineVariant = Color(0xFF7B5156)
    )
    MinesThemeVariant.DEEP_OCEAN -> darkColorScheme(
        primary = OceanPrimaryDark,
        onPrimary = Color(0xFF00202C),
        primaryContainer = OceanDarkPrimaryContainer,
        onPrimaryContainer = OceanDarkOnPrimaryContainer,
        secondary = OceanPrimaryDark,
        error = MinesCoral,
        errorContainer = MinesCoralContainerDark,
        onErrorContainer = Color(0xFFFFDAD3),
        background = OceanDarkBackground,
        onBackground = OceanDarkOnBackground,
        surface = OceanDarkSurface,
        onSurface = OceanDarkOnBackground,
        surfaceVariant = OceanDarkSurfaceVariant,
        onSurfaceVariant = OceanDarkOnSurfaceVariant,
        outline = OceanDarkOutline,
        outlineVariant = OceanDarkOutline
    )
}

private fun lightColorSchemeFor(variant: MinesThemeVariant): ColorScheme = when (variant) {
    MinesThemeVariant.CLASSIC_TEAL -> lightColorScheme(
        primary = MinesTealLight,
        onPrimary = Color.White,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        secondary = MinesTealLight,
        error = MinesCoral,
        errorContainer = MinesCoralContainerLight,
        onErrorContainer = Color(0xFF410E01),
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnBackground,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        outline = LightOutline,
        outlineVariant = LightOutline
    )
    MinesThemeVariant.SANTA_CHRISTMAS -> lightColorScheme(
        primary = Color(0xFFA31F36),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFFDBD9),
        onPrimaryContainer = Color(0xFF5F0B1E),
        secondary = Color(0xFF884B42),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFDAD1),
        onSecondaryContainer = Color(0xFF542923),
        background = Color(0xFFFFF4ED),
        onBackground = Color(0xFF361A20),
        surface = Color(0xFFFFFBF7),
        onSurface = Color(0xFF361A20),
        surfaceVariant = Color(0xFFF6DDD8),
        onSurfaceVariant = Color(0xFF603A40),
        surfaceContainer = Color(0xFFFFEAE5),
        surfaceContainerHigh = Color(0xFFFBE0DC),
        outline = Color(0xFF996A6C),
        outlineVariant = Color(0xFFE4BFBD)
    )
    MinesThemeVariant.DEEP_OCEAN -> lightColorScheme(
        primary = OceanPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = OceanLightPrimaryContainer,
        onPrimaryContainer = OceanLightOnPrimaryContainer,
        secondary = OceanPrimaryLight,
        error = MinesCoral,
        errorContainer = MinesCoralContainerLight,
        onErrorContainer = Color(0xFF410E01),
        background = OceanLightBackground,
        onBackground = OceanLightOnBackground,
        surface = OceanLightSurface,
        onSurface = OceanLightOnBackground,
        surfaceVariant = OceanLightSurfaceVariant,
        onSurfaceVariant = OceanLightOnSurfaceVariant,
        outline = OceanLightOutline,
        outlineVariant = OceanLightOutline
    )
}

@Composable
fun MinesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeVariant: MinesThemeVariant = MinesThemeVariant.CLASSIC_TEAL,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current

            if (darkTheme) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }

        darkTheme -> darkColorSchemeFor(themeVariant)
        else -> lightColorSchemeFor(themeVariant)
    }

    CompositionLocalProvider(LocalMinesThemeVariant provides themeVariant) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

/**
 * The equipped [MinesThemeVariant], so shared components (e.g. the
 * screen backdrop) can adapt without every screen threading it through.
 */
val LocalMinesThemeVariant = staticCompositionLocalOf { MinesThemeVariant.CLASSIC_TEAL }