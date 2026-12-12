package com.voicebudget.presentation.statistics

import androidx.compose.ui.graphics.Color
import com.voicebudget.domain.model.Category

/**
 * One distinct hue per category, so no two expense categories share a color in charts or
 * list icons (the previous 8-color palette wrapped by ordinal, e.g. Food and Transport were
 * both green). Category meaning never relies on color alone: every use sits next to a label.
 */
fun colorForCategory(category: Category): Color = when (category) {
    Category.FOOD -> Color(0xFF10B981)
    Category.CAFE -> Color(0xFFEA580C)
    Category.TRANSPORT -> Color(0xFF3B82F6)
    Category.SHOPPING -> Color(0xFFF59E0B)
    Category.HEALTH -> Color(0xFFE11D48)
    Category.UTILITIES -> Color(0xFF06B6D4)
    Category.ENTERTAINMENT -> Color(0xFF8B5CF6)
    Category.SAVINGS -> Color(0xFF0D9488)
    Category.SALARY -> Color(0xFF059669)
    Category.FREELANCE -> Color(0xFF2563EB)
    Category.BONUS -> Color(0xFFD97706)
    Category.GIFT -> Color(0xFFDB2777)
    Category.OTHER_EXPENSE, Category.OTHER_INCOME, Category.TRANSFER -> OtherCategoryColor
}

/** Neutral slate for "other" buckets, including the grouped tail of the expense breakdown. */
val OtherCategoryColor = Color(0xFF64748B)
