package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.domain.Formatters
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max

/**
 * Draws crisp 45-degree architectural diagonal hatching inside a clipped rectangle.
 */
private fun DrawScope.drawHatchedRect(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    baseColor: Color,
    stripeColor: Color,
    spacingPx: Float
) {
    if (width <= 0f || height <= 0f) return
    clipRect(left = left, top = top, right = left + width, bottom = top + height) {
        drawRect(color = baseColor, topLeft = Offset(left, top), size = Size(width, height))
        var x = left - height
        val endX = left + width + height
        while (x < endX) {
            drawLine(
                color = stripeColor,
                start = Offset(x, top + height),
                end = Offset(x + height, top),
                strokeWidth = 1.25.dp.toPx()
            )
            x += spacingPx
        }
    }
}

/**
 * Drafting-Ruler Allocation Bar: sharp architectural segments with diagonal hatched tax reserve,
 * graduated ruler ticks (0%–100%), and vertical-ruled editorial columns.
 */
@Composable
fun AtelierAllocationBar(
    safeToSpendCents: Long,
    taxReserveCents: Long,
    deductibleExpensesCents: Long,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val total = max(1L, safeToSpendCents + taxReserveCents + deductibleExpensesCents)
    val hasData = (safeToSpendCents + taxReserveCents + deductibleExpensesCents) > 0L

    var play by remember { mutableStateOf(false) }
    LaunchedEffect(safeToSpendCents, taxReserveCents, deductibleExpensesCents) { play = true }

    val safeFrac by animateFloatAsState(
        targetValue = if (play && hasData) safeToSpendCents.toFloat() / total.toFloat() else 0f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "safe_alloc"
    )
    val taxFrac by animateFloatAsState(
        targetValue = if (play && hasData) taxReserveCents.toFloat() / total.toFloat() else 0f,
        animationSpec = tween(680, easing = FastOutSlowInEasing),
        label = "tax_alloc"
    )
    val expFrac by animateFloatAsState(
        targetValue = if (play && hasData) deductibleExpensesCents.toFloat() / total.toFloat() else 0f,
        animationSpec = tween(740, easing = FastOutSlowInEasing),
        label = "exp_alloc"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        val ruleColor = folioColors.hairlineRule
        val strongRule = folioColors.ruleStrong
        val paper = MaterialTheme.colorScheme.background

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val barH = 14.dp.toPx()
            drawRect(color = trackColor, topLeft = Offset.Zero, size = Size(size.width, barH))

            if (hasData) {
                val gap = 2.dp.toPx()
                val safeW = size.width * safeFrac
                val taxW = size.width * taxFrac
                val expW = size.width * expFrac
                var cursor = 0f

                if (safeW > 0f) {
                    drawRect(
                        color = folioColors.forest,
                        topLeft = Offset(cursor, 0f),
                        size = Size((safeW - gap / 2f).coerceAtLeast(2f), barH)
                    )
                    cursor += safeW
                }
                if (taxW > 0f) {
                    drawHatchedRect(
                        left = cursor + gap / 2f,
                        top = 0f,
                        width = (taxW - gap).coerceAtLeast(2f),
                        height = barH,
                        baseColor = folioColors.terracotta,
                        stripeColor = paper.copy(alpha = 0.42f),
                        spacingPx = 5.dp.toPx()
                    )
                    cursor += taxW
                }
                if (expW > 0f) {
                    drawRect(
                        color = folioColors.ochre,
                        topLeft = Offset(cursor + gap / 2f, 0f),
                        size = Size((size.width - cursor - gap / 2f).coerceAtLeast(2f), barH)
                    )
                }
            }

            // Crisp architectural baseline + 20 graduated drafting ruler ticks
            val rulerTop = barH + 3.dp.toPx()
            drawLine(
                color = strongRule.copy(alpha = 0.3f),
                start = Offset(0f, rulerTop),
                end = Offset(size.width, rulerTop),
                strokeWidth = 0.75.dp.toPx()
            )
            val tickCount = 20
            for (i in 0..tickCount) {
                val x = (size.width / tickCount) * i
                val isMajor = i % 5 == 0
                drawLine(
                    color = if (isMajor) strongRule.copy(alpha = 0.55f) else ruleColor,
                    start = Offset(x, rulerTop),
                    end = Offset(x, rulerTop + (if (isMajor) 7.dp.toPx() else 3.5.dp.toPx())),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            AllocationColumn(
                barColor = folioColors.forest,
                label = "SAFE TO SPEND",
                amount = Formatters.formatCents(safeToSpendCents, currencyCode),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(folioColors.hairlineRule)
            )
            AllocationColumn(
                barColor = folioColors.terracotta,
                label = "TAX RESERVE",
                amount = Formatters.formatCents(taxReserveCents, currencyCode),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(folioColors.hairlineRule)
            )
            AllocationColumn(
                barColor = folioColors.ochre,
                label = "DEDUCTIBLE",
                amount = Formatters.formatCents(deductibleExpensesCents, currencyCode),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AllocationColumn(
    barColor: Color,
    label: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 8.dp, height = 3.dp)
                    .background(barColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
    }
}

data class MonthCashflowBucket(
    val label: String,
    val fullLabel: String,
    val collectedCents: Long,
    val expensesCents: Long
)

/**
 * Architectural Dual-Column Cashflow Histogram:
 * Solid forest ink columns for collected revenue, diagonal hatched terracotta columns for expenses,
 * vertical crosshair focus line, and tactile month selector strip.
 */
@Composable
fun AtelierCashflowChart(
    invoices: List<Invoice>,
    expenses: List<Expense>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val buckets = remember(invoices, expenses) { buildSixMonthBuckets(invoices, expenses) }
    val maxVal = remember(buckets) {
        max(100L, buckets.maxOfOrNull { max(it.collectedCents, it.expensesCents) } ?: 100L)
    }
    var selectedIdx by remember { mutableIntStateOf(buckets.lastIndex.coerceAtLeast(0)) }

    var animateBars by remember { mutableStateOf(false) }
    LaunchedEffect(buckets) { animateBars = true }
    val progress by animateFloatAsState(
        targetValue = if (animateBars) 1f else 0f,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "cashflow_progress"
    )

    val activeBucket = buckets.getOrNull(selectedIdx) ?: buckets.lastOrNull()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (activeBucket != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "SELECTED MONTH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = activeBucket.fullLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "INFLOW",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.forest
                        )
                        Text(
                            text = Formatters.formatCents(activeBucket.collectedCents, currencyCode),
                            style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
                            color = folioColors.forest
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "OUTFLOW",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.terracotta
                        )
                        Text(
                            text = Formatters.formatCents(activeBucket.expensesCents, currencyCode),
                            style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
                            color = folioColors.terracotta
                        )
                    }
                }
            }
        }

        val ruleColor = folioColors.hairlineRule
        val strongRule = folioColors.ruleStrong
        val forest = folioColors.forest
        val terracotta = folioColors.terracotta
        val paper = MaterialTheme.colorScheme.background
        val dimAlpha = 0.34f

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
        ) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 5f), 0f)
            val lines = 3
            for (i in 0..lines) {
                val y = size.height * (i.toFloat() / lines.toFloat())
                drawLine(
                    color = if (i == lines) strongRule.copy(alpha = 0.45f) else ruleColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (i == lines) 1.25.dp.toPx() else 0.75.dp.toPx(),
                    pathEffect = if (i == lines) null else dash
                )
            }

            if (buckets.isNotEmpty()) {
                val slotW = size.width / buckets.size
                val barW = (slotW * 0.25f).coerceIn(9.dp.toPx(), 18.dp.toPx())
                val gap = 3.dp.toPx()

                // Subtle vertical focus band for selected month
                val focusLeft = slotW * selectedIdx
                drawRect(
                    color = strongRule.copy(alpha = 0.04f),
                    topLeft = Offset(focusLeft + 2.dp.toPx(), 0f),
                    size = Size(slotW - 4.dp.toPx(), size.height)
                )

                buckets.forEachIndexed { idx, bucket ->
                    val center = slotW * idx + slotW / 2f
                    val alpha = if (idx == selectedIdx) 1f else dimAlpha
                    val incomeH = ((bucket.collectedCents.toFloat() / maxVal.toFloat()) * (size.height - 10.dp.toPx()) * progress)
                        .coerceAtLeast(if (bucket.collectedCents > 0L) 4.dp.toPx() else 2.dp.toPx())
                    val expH = ((bucket.expensesCents.toFloat() / maxVal.toFloat()) * (size.height - 10.dp.toPx()) * progress)
                        .coerceAtLeast(if (bucket.expensesCents > 0L) 4.dp.toPx() else 2.dp.toPx())

                    // Solid sharp ink bar for Collected Revenue
                    drawRect(
                        color = forest.copy(alpha = alpha),
                        topLeft = Offset(center - barW - gap / 2f, size.height - incomeH),
                        size = Size(barW, incomeH)
                    )
                    // Hatched sharp architectural bar for Expenses
                    drawHatchedRect(
                        left = center + gap / 2f,
                        top = size.height - expH,
                        width = barW,
                        height = expH,
                        baseColor = terracotta.copy(alpha = alpha),
                        stripeColor = paper.copy(alpha = if (idx == selectedIdx) 0.45f else 0.25f),
                        spacingPx = 5.dp.toPx()
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            buckets.forEachIndexed { idx, bucket ->
                val isSelected = idx == selectedIdx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedIdx = idx }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onBackground
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.dp)
                            .background(if (isSelected) folioColors.terracotta else Color.Transparent)
                    )
                }
            }
        }
    }
}

private fun buildSixMonthBuckets(
    invoices: List<Invoice>,
    expenses: List<Expense>
): List<MonthCashflowBucket> {
    val shortFmt = SimpleDateFormat("MMM", Locale.US)
    val fullFmt = SimpleDateFormat("MMMM yyyy", Locale.US)
    val nowCal = Calendar.getInstance()
    return (5 downTo 0).map { offset ->
        val cal = (nowCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -offset)
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val collected = invoices.filter { inv ->
            inv.invoiceStatus == InvoiceStatus.PAID && inv.issueDateMillis > 0L &&
                matchesYearMonth(inv.issueDateMillis, year, month)
        }.sumOf { it.totalCents }
        val spent = expenses.filter { exp ->
            exp.dateMillis > 0L && matchesYearMonth(exp.dateMillis, year, month)
        }.sumOf { it.amountCents }

        MonthCashflowBucket(
            label = shortFmt.format(cal.time).uppercase(Locale.US),
            fullLabel = fullFmt.format(cal.time),
            collectedCents = collected,
            expensesCents = spent
        )
    }
}

private fun matchesYearMonth(millis: Long, year: Int, month: Int): Boolean {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
}

/**
 * Typographic Index Category Ledger: numbered rows (01–06), hairline dividers,
 * sharp 3.dp architectural bar tracks, and left-margin terracotta selection mark.
 */
@Composable
fun AtelierCategoryBreakdown(
    categoryTotals: Map<ExpenseCategory, Long>,
    selectedCategory: ExpenseCategory?,
    onSelectCategory: (ExpenseCategory?) -> Unit,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val sorted = remember(categoryTotals) {
        categoryTotals.entries.filter { it.value > 0L }.sortedByDescending { it.value }
    }
    val total = sorted.sumOf { it.value }.coerceAtLeast(1L)

    if (sorted.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        sorted.forEachIndexed { idx, (category, cents) ->
            val fraction = (cents.toFloat() / total.toFloat()).coerceIn(0.03f, 1f)
            val isSelected = selectedCategory == category
            val pct = ((cents * 100L) / total).toInt()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectCategory(if (isSelected) null else category) }
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(14.dp)
                                .background(if (isSelected) folioColors.terracotta else folioColors.forest)
                        )
                        Text(
                            text = "0${idx + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) folioColors.terracotta else MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatCents(cents, currencyCode),
                            style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(3.dp)
                            .background(if (isSelected) folioColors.terracotta else folioColors.forest)
                    )
                }
            }
            if (idx < sorted.lastIndex) {
                HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
