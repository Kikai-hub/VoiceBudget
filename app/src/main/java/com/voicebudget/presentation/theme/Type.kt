package com.voicebudget.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val base = Typography()

val VoiceBudgetTypography = base.copy(
    displayLarge = base.displayLarge.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1).sp,
    ),
    headlineLarge = base.headlineLarge.copy(
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = base.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontWeight = FontWeight.Medium),
    labelLarge = base.labelLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
    ),
)

/** OpenType "tabular figures": every digit has the same width, so amounts line up and don't jitter. */
private const val TABULAR_FIGURES = "tnum"

/** Applies tabular figures to any text style — use for every money amount. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR_FIGURES)

/** Hero balance figure on the dashboard summary card. */
val AmountHeroStyle: TextStyle
    @Composable
    get() = MaterialTheme.typography.headlineLarge.tabular()
