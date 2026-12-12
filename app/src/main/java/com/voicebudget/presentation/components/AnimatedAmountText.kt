package com.voicebudget.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import com.voicebudget.presentation.theme.tabular
import com.voicebudget.utils.formatAmount
import kotlin.math.roundToLong

private const val AMOUNT_ANIMATION_MS = 450

/**
 * Money amount that counts from its previous value to the new one when it changes (e.g. on a
 * month switch), so the change reads as a change. The first value shows without animation;
 * with system animations off the value just swaps. Intermediate frames show whole units and
 * the final frame the exact amount; TalkBack always hears the final amount.
 */
@Composable
fun AnimatedAmountText(
    amount: Double,
    currencySymbol: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val reducedMotion = rememberReducedMotion()
    val animatable = remember { Animatable(amount.toFloat()) }

    LaunchedEffect(amount) {
        val target = amount.toFloat()
        if (reducedMotion) {
            animatable.snapTo(target)
        } else {
            animatable.animateTo(target, tween(AMOUNT_ANIMATION_MS, easing = FastOutSlowInEasing))
        }
    }

    val finalText = formatAmount(amount, currencySymbol)
    val shownText = if (animatable.isRunning) {
        formatAmount(animatable.value.toDouble().roundToLong().toDouble(), currencySymbol)
    } else {
        finalText
    }

    Text(
        text = shownText,
        style = style.tabular(),
        color = color,
        modifier = modifier.semantics { contentDescription = finalText },
    )
}
