package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun ScuolaGlassTheme(
    appearance: AppAppearance = AppAppearance.Default,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = appearance.primaryAccent,
        onPrimary = appearance.backgroundDeep,
        primaryContainer = appearance.backgroundElevated,
        onPrimaryContainer = TextPrimary,
        secondary = appearance.secondaryAccent,
        onSecondary = appearance.backgroundDeep,
        secondaryContainer = appearance.backgroundSurface,
        onSecondaryContainer = TextPrimary,
        tertiary = appearance.tertiaryAccent,
        onTertiary = appearance.backgroundDeep,
        background = appearance.backgroundDeep,
        onBackground = TextPrimary,
        surface = appearance.backgroundSurface,
        onSurface = TextPrimary,
        surfaceVariant = appearance.backgroundElevated,
        onSurfaceVariant = TextSecondary,
        outline = TextMuted.copy(alpha = 0.34f),
        error = GlassError,
        onError = appearance.backgroundDeep
    )

    CompositionLocalProvider(LocalAppAppearance provides appearance) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
