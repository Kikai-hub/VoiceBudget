package com.voicebudget.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.voicebudget.R

/**
 * Inter (SIL OFL 1.1, license in the font files' metadata): neutral, highly legible UI face with
 * true tabular figures. Two cuts are bundled; Medium/Bold/ExtraBold map to the SemiBold file so
 * Android never synthesizes a fake bold. Scripts Inter lacks (Arabic, Devanagari, Bengali, Thai,
 * CJK) fall back to the system font glyph by glyph.
 */
val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_semibold, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_semibold, FontWeight.Bold),
    Font(R.font.inter_semibold, FontWeight.ExtraBold),
)

private val base = Typography()

private fun TextStyle.inter(weight: FontWeight, letterSpacing: Float? = null): TextStyle = copy(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    letterSpacing = letterSpacing?.sp ?: this.letterSpacing,
)

/**
 * Hierarchy by size and weight: headings and titles 600, body 400, labels 500 (rendered from the
 * SemiBold cut). Large sizes get slight negative tracking, which Inter needs at display sizes.
 */
val VoiceBudgetTypography = Typography(
    displayLarge = base.displayLarge.inter(FontWeight.SemiBold, letterSpacing = -1.5f),
    displayMedium = base.displayMedium.inter(FontWeight.SemiBold, letterSpacing = -1f),
    displaySmall = base.displaySmall.inter(FontWeight.SemiBold, letterSpacing = -0.5f),
    headlineLarge = base.headlineLarge.inter(FontWeight.SemiBold, letterSpacing = -0.5f),
    headlineMedium = base.headlineMedium.inter(FontWeight.SemiBold, letterSpacing = -0.25f),
    headlineSmall = base.headlineSmall.inter(FontWeight.SemiBold),
    titleLarge = base.titleLarge.inter(FontWeight.SemiBold),
    titleMedium = base.titleMedium.inter(FontWeight.SemiBold, letterSpacing = 0f),
    titleSmall = base.titleSmall.inter(FontWeight.SemiBold, letterSpacing = 0f),
    bodyLarge = base.bodyLarge.inter(FontWeight.Normal, letterSpacing = 0f),
    bodyMedium = base.bodyMedium.inter(FontWeight.Normal, letterSpacing = 0f),
    bodySmall = base.bodySmall.inter(FontWeight.Normal, letterSpacing = 0.1f),
    labelLarge = base.labelLarge.inter(FontWeight.Medium, letterSpacing = 0.1f),
    labelMedium = base.labelMedium.inter(FontWeight.Medium, letterSpacing = 0.2f),
    labelSmall = base.labelSmall.inter(FontWeight.Medium, letterSpacing = 0.2f),
)

/** OpenType "tabular figures": every digit has the same width, so amounts line up and don't jitter. */
private const val TABULAR_FIGURES = "tnum"

/** Applies tabular figures to any text style — use for every money amount. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR_FIGURES)

/** Hero balance figure on the dashboard summary card. */
val AmountHeroStyle: TextStyle
    @Composable
    get() = MaterialTheme.typography.headlineLarge.tabular()
