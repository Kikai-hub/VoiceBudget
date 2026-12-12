package com.voicebudget.presentation.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.voicebudget.R
import com.voicebudget.presentation.components.categoryLabel
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.voicebudget.presentation.theme.PillShape
import com.voicebudget.utils.formatMonthShort
import kotlin.math.roundToInt
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.LineComponent
import com.voicebudget.presentation.components.EmptyState
import com.voicebudget.presentation.components.LoadingState
import com.voicebudget.presentation.components.MonthNavigator
import com.voicebudget.presentation.goals.GoalsSection
import com.voicebudget.presentation.theme.VoiceBudgetColors
import com.voicebudget.presentation.theme.VoiceBudgetTheme
import com.voicebudget.presentation.theme.tabular
import com.voicebudget.utils.formatAmount
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.LaunchedEffect

@Composable
fun StatisticsScreen(
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    StatisticsContent(
        uiState = uiState,
        onPreviousMonth = viewModel::selectPreviousMonth,
        onNextMonth = viewModel::selectNextMonth,
        onCurrentMonth = viewModel::selectCurrentMonth,
        modifier = modifier,
    )
}

@Composable
private fun StatisticsContent(
    uiState: StatisticsUiState,
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onCurrentMonth: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        LoadingState(modifier = modifier)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MonthNavigator(
            month = uiState.selectedMonth,
            canGoNext = uiState.canGoToNextMonth,
            onPrevious = onPreviousMonth,
            onNext = onNextMonth,
            onCurrent = onCurrentMonth,
        )

        uiState.yearSummary?.let { YearSummaryCard(it, uiState.currencySymbol) }

        GoalsSection()

        StatisticsSection(title = stringResource(R.string.stats_expense_breakdown)) {
            if (uiState.categoryBreakdown.isEmpty()) {
                EmptyState(message = stringResource(R.string.stats_no_expenses), modifier = Modifier.height(200.dp))
            } else {
                ExpenseBreakdownChart(
                    breakdown = uiState.categoryBreakdown,
                    currencySymbol = uiState.currencySymbol,
                )
            }
        }

        StatisticsSection(title = stringResource(R.string.stats_income_vs_expenses)) {
            MonthlyTrendChart(trend = uiState.monthlyTrend)
        }
    }
}

@Composable
private fun StatisticsSection(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** Categories shown by name in the breakdown; the rest collapse into one "everything else" row. */
private const val BREAKDOWN_TOP_N = 5

private data class BreakdownRow(val label: String, val amount: Double, val color: Color)

/**
 * Horizontal bars with share-of-total, largest first. Replaces the pie chart: slices are hard
 * to compare beyond ~5 categories, and bars carry the label, amount and percent in plain text.
 */
@Composable
private fun ExpenseBreakdownChart(
    breakdown: List<com.voicebudget.domain.model.CategoryAmount>,
    currencySymbol: String,
    modifier: Modifier = Modifier,
) {
    val sorted = breakdown.sortedByDescending { it.amount }
    val total = sorted.sumOf { it.amount }.takeIf { it > 0.0 } ?: return
    val otherLabel = stringResource(R.string.stats_other_categories)
    val rows = buildList {
        sorted.take(BREAKDOWN_TOP_N).forEach {
            add(BreakdownRow(categoryLabel(it.category), it.amount, colorForCategory(it.category)))
        }
        val rest = sorted.drop(BREAKDOWN_TOP_N)
        if (rest.isNotEmpty()) {
            add(BreakdownRow(otherLabel, rest.sumOf { it.amount }, OtherCategoryColor))
        }
    }

    Column(
        modifier = modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        rows.forEach { row ->
            val share = (row.amount / total).toFloat()
            Column {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        row.label,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${(share * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Text(
                        formatAmount(row.amount, currencySymbol),
                        style = MaterialTheme.typography.bodyLarge.tabular(),
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(PillShape)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(share.coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(PillShape)
                            .background(row.color),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyTrendChart(
    trend: List<com.voicebudget.domain.model.MonthlyTrendPoint>,
    modifier: Modifier = Modifier,
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val incomeColor = VoiceBudgetColors.current.income
    val expenseColor = VoiceBudgetColors.current.expense
    val axisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant

    LaunchedEffect(trend) {
        modelProducer.runTransaction {
            columnModel {
                series(trend.map { it.income })
                series(trend.map { it.expense })
            }
        }
    }

    // Month names instead of the raw 0..5 series index on the x axis.
    val monthLabels = remember(trend) { trend.map { formatMonthShort(it.yearMonth) } }
    val bottomFormatter = remember(monthLabels) {
        object : CartesianValueFormatter {
            override fun format(
                context: CartesianMeasuringContext,
                value: Double,
                verticalAxisPosition: Axis.Position.Vertical?,
            ): CharSequence = monthLabels.getOrNull(value.roundToInt()) ?: ""
        }
    }

    val columnLayer = rememberColumnCartesianLayer(
        columnProvider = ColumnCartesianLayer.ColumnProvider.series(
            LineComponent(fill = Fill(SolidColor(incomeColor)), thickness = TrendColumnThickness, shape = TrendColumnShape),
            LineComponent(fill = Fill(SolidColor(expenseColor)), thickness = TrendColumnThickness, shape = TrendColumnShape),
        ),
    )
    val axisLabel = rememberAxisLabelComponent(style = TextStyle(color = axisLabelColor))
    val chart = rememberCartesianChart(
        columnLayer,
        startAxis = VerticalAxis.rememberStart(label = axisLabel),
        bottomAxis = HorizontalAxis.rememberBottom(label = axisLabel, valueFormatter = bottomFormatter),
    )

    Column(modifier = modifier) {
        CartesianChartHost(
            chart,
            modelProducer,
            Modifier
                .fillMaxWidth()
                .height(220.dp),
        )
        // Legend: series are otherwise told apart by color alone.
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LegendEntry(color = incomeColor, label = stringResource(R.string.income))
            LegendEntry(color = expenseColor, label = stringResource(R.string.expenses))
        }
    }
}

private val TrendColumnThickness = 10.dp
private val TrendColumnShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)

@Composable
private fun LegendEntry(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

private val sampleBreakdown = listOf(
    com.voicebudget.domain.model.CategoryAmount(com.voicebudget.domain.model.Category.CAFE, 500.0),
    com.voicebudget.domain.model.CategoryAmount(com.voicebudget.domain.model.Category.TRANSPORT, 850.0),
    com.voicebudget.domain.model.CategoryAmount(com.voicebudget.domain.model.Category.FOOD, 2500.0),
)

private val sampleTrend = (0 until 6).map { offset ->
    com.voicebudget.domain.model.MonthlyTrendPoint(
        yearMonth = java.time.YearMonth.now().minusMonths((5 - offset).toLong()),
        income = if (offset == 5) 120000.0 else 0.0,
        expense = 1000.0 + offset * 200,
    )
}

@Preview(showBackground = true)
@Composable
private fun StatisticsScreenPreview() {
    VoiceBudgetTheme {
        StatisticsContent(
            uiState = StatisticsUiState(isLoading = false, categoryBreakdown = sampleBreakdown, monthlyTrend = sampleTrend),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StatisticsScreenEmptyPreview() {
    VoiceBudgetTheme {
        StatisticsContent(uiState = StatisticsUiState(isLoading = false, monthlyTrend = sampleTrend))
    }
}

@Composable
private fun YearSummaryCard(summary: com.voicebudget.domain.usecase.YearSummary, currencySymbol: String) {
    StatisticsSection(title = stringResource(R.string.stats_year_title, summary.year)) {
        if (summary.totals.isEmpty) {
            Text(
                stringResource(R.string.stats_year_empty, summary.year),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            return@StatisticsSection
        }
        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YearRow(
                label = stringResource(R.string.income),
                value = formatAmount(summary.totals.income, currencySymbol),
                change = summary.incomeChangePercent(),
                previousYear = summary.year - 1,
                higherIsGood = true,
            )
            YearRow(
                label = stringResource(R.string.expenses),
                value = formatAmount(summary.totals.expense, currencySymbol),
                change = summary.expenseChangePercent(),
                previousYear = summary.year - 1,
                higherIsGood = false,
            )
            YearRow(
                label = stringResource(R.string.stats_year_saved),
                value = formatAmount(summary.totals.saved, currencySymbol),
                change = null,
                previousYear = summary.year - 1,
                higherIsGood = true,
                valueColor = if (summary.totals.saved < 0) MaterialTheme.colorScheme.error else null,
            )
            summary.topExpenseCategory?.let { category ->
                Text(
                    stringResource(R.string.stats_year_top_category, com.voicebudget.presentation.components.categoryLabel(category)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun YearRow(
    label: String,
    value: String,
    change: Int?,
    previousYear: Int,
    higherIsGood: Boolean,
    valueColor: androidx.compose.ui.graphics.Color? = null,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            )
            if (change != null) {
                val good = if (higherIsGood) change >= 0 else change <= 0
                Text(
                    stringResource(R.string.stats_year_change, (if (change > 0) "+" else "") + "$change%", previousYear),
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = if (good) VoiceBudgetColors.current.income else VoiceBudgetColors.current.expense,
                )
            }
        }
    }
}
