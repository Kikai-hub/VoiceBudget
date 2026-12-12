package com.voicebudget.presentation.theme

import androidx.compose.ui.graphics.Color

// Brand: vibrant emerald fintech palette.
val Emerald100 = Color(0xFFD3F8E8)
val Emerald300 = Color(0xFF5CE6B3)
val Emerald400 = Color(0xFF34E0A1)
val Emerald500 = Color(0xFF00C896)
val Emerald600 = Color(0xFF00A87E)
val Emerald700 = Color(0xFF00875A)
val Emerald800 = Color(0xFF006C4C)
val Emerald850 = Color(0xFF004D36)
val Emerald900 = Color(0xFF014D40)

// Income / expense fills (charts, icons, decorative surfaces). Not for text on light backgrounds:
// #00C896 and #FF5C72 are below 3:1 on the light surface.
val IncomeGreen = Emerald500
val IncomeGreenDark = Emerald400
val ExpenseCoral = Color(0xFFFF5C72)
val ExpenseCoralDark = Color(0xFFFF8095)

// Text-safe semantic colors. Each is >= 4.5:1 on its theme's surface and surfaceVariant.
val IncomeTextLight = Color(0xFF047857) // 5.4:1 on SurfaceLight
val ExpenseTextLight = Color(0xFFC8233F) // 5.4:1 on SurfaceLight, white on it 5.6:1
val WarningLight = Color(0xFFB45309) // 4.9:1 on SurfaceLight
val AlertLight = Color(0xFFC2410C) // 5.1:1 on SurfaceLight
val WarningDark = Color(0xFFFFB74D)
val AlertDark = Color(0xFFFF8A50)

// Neutral surfaces with a faint emerald tint.
val SurfaceLight = Color(0xFFFAFDFB)
val SurfaceVariantLight = Color(0xFFE7F2EC)
val BackgroundLight = Color(0xFFF3F8F6)
val OutlineLight = Color(0xFFD2E3DA)
val OnSurfaceLight = Color(0xFF10201A)

val SurfaceDark = Color(0xFF141B18)
val SurfaceVariantDark = Color(0xFF1E2925)
val BackgroundDark = Color(0xFF0D1311)
val OutlineDark = Color(0xFF2B3935)
val OnSurfaceDark = Color(0xFFE3F1EB)

// Dark containers: muted deep emerald instead of saturated #00875A blocks. Text on them is >= 10:1
// (the old Emerald100-on-Emerald700 advice cards were 3.98:1, below WCAG AA).
val PrimaryContainerDark = Color(0xFF0F4A39)
val SecondaryContainerDark = Color(0xFF123A2F)
val OnContainerDark = Color(0xFFC9F2E0)

/** Secondary text in dark: 8:1 on SurfaceDark, clearly below primary text (16:1) in the hierarchy. */
val OnSurfaceVariantDark = Color(0xFF9DB5AB)
