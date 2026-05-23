package com.example.luxuryhotelmanager.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LuxuryDarkColorScheme = darkColorScheme(
    primary = LuxuryGold,
    onPrimary = RichBlack,
    primaryContainer = LuxuryGoldDark,
    onPrimaryContainer = LuxuryGoldLight,
    secondary = LuxuryGoldMuted,
    onSecondary = RichBlack,
    secondaryContainer = Charcoal,
    onSecondaryContainer = WarmWhite,
    tertiary = LuxuryBlue,
    onTertiary = RichBlack,
    tertiaryContainer = Color(0xFF1A3A5C),
    onTertiaryContainer = LuxuryBlue,
    error = LuxuryRed,
    onError = RichBlack,
    errorContainer = Color(0xFF3C1A1A),
    onErrorContainer = LuxuryRed,
    background = RichBlack,
    onBackground = OffWhite,
    surface = DarkCharcoal,
    onSurface = OffWhite,
    surfaceVariant = Charcoal,
    onSurfaceVariant = CoolGray,
    outline = LightCharcoal,
    outlineVariant = MediumCharcoal,
    inverseSurface = OffWhite,
    inverseOnSurface = RichBlack,
    inversePrimary = LuxuryGoldDark,
    surfaceTint = LuxuryGold
)

@Composable
fun LuxuryHotelManagerTheme(
    content: @Composable () -> Unit
) {
    val colorScheme = LuxuryDarkColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = RichBlack.toArgb()
            window.navigationBarColor = RichBlack.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LuxuryTypography,
        shapes = LuxuryShapes,
        content = content
    )
}
