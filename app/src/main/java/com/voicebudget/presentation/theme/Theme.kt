package com.voicebudget.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Emerald700,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = IncomeTextLight,
    onSecondary = Color.White,
    secondaryContainer = Emerald100,
    onSecondaryContainer = Emerald900,
    error = ExpenseTextLight,
    onError = Color.White,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = Emerald900,
    outline = OutlineLight,
)

private val DarkColors = darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald900,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnContainerDark,
    secondary = IncomeGreenDark,
    onSecondary = Emerald900,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnContainerDark,
    error = ExpenseCoralDark,
    onError = Color.Black,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
)

/**
 * Semantic colors Material's ColorScheme has no slot for. Every `*Text` / [warning] / [alert]
 * color is >= 4.5:1 on its theme's surface; [onHero] / [onHeroMuted] are >= 4.5:1 on [heroGradient].
 */
@Immutable
data class ExtendedColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val alert: Color,
    val heroGradient: Brush,
    val heroShadow: Color,
    val onHero: Color,
    val onHeroMuted: Color,
    val onHeroPill: Color,
)

/** Signature brand gradient: dark enough that white text on it passes WCAG AA (6.5:1 → 9.9:1). */
val EmeraldHeroGradient = Brush.linearGradient(listOf(Emerald800, Emerald850))

private val LightExtendedColors = ExtendedColors(
    income = IncomeTextLight,
    expense = ExpenseTextLight,
    warning = WarningLight,
    alert = AlertLight,
    heroGradient = EmeraldHeroGradient,
    heroShadow = Emerald700,
    onHero = Color.White,
    onHeroMuted = Color.White.copy(alpha = 0.9f),
    onHeroPill = Color.White.copy(alpha = 0.12f),
)

private val DarkExtendedColors = LightExtendedColors.copy(
    income = IncomeGreenDark,
    expense = ExpenseCoralDark,
    warning = WarningDark,
    alert = AlertDark,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

/** Access point for [ExtendedColors]: `VoiceBudgetColors.current.income`. */
object VoiceBudgetColors {
    val current: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}

@Composable
fun VoiceBudgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VoiceBudgetTypography,
            shapes = VoiceBudgetShapes,
            content = content,
        )
    }
}
