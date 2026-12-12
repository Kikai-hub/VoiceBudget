package com.voicebudget.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.voicebudget.R
import com.voicebudget.utils.formatMonthYear
import java.time.YearMonth

/**
 * Prev/next month header used by both the Dashboard summary and the Statistics screen.
 * Tapping the month label jumps back to the current month when [onCurrent] is given.
 */
@Composable
fun MonthNavigator(
    month: YearMonth,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = LocalContentColor.current,
    onCurrent: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                Icons.Filled.ChevronLeft,
                contentDescription = stringResource(R.string.cd_previous_month),
                tint = contentColor,
            )
        }
        val canJumpToCurrent = onCurrent != null && month != YearMonth.now()
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (canJumpToCurrent) {
                // A real button (48dp target, ripple, Button role) with a "today" glyph so the
                // jump-back action is discoverable instead of a silent tap on plain text.
                TextButton(
                    onClick = { onCurrent() },
                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                ) {
                    Text(text = formatMonthYear(month), style = MaterialTheme.typography.titleMedium)
                    Icon(
                        Icons.Filled.Today,
                        contentDescription = stringResource(R.string.cd_current_month),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(18.dp),
                    )
                }
            } else {
                Text(
                    text = formatMonthYear(month),
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    textAlign = TextAlign.Center,
                )
            }
        }
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = stringResource(R.string.cd_next_month),
                tint = if (canGoNext) contentColor else contentColor.copy(alpha = 0.3f),
            )
        }
    }
}
