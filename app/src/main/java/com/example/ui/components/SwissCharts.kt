package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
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

@Composable
fun SwissRevenueAllocationBar(
    safeToSpendCents: Long,
    taxReserveCents: Long,
    deductibleCents: Long,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val ink = MaterialTheme.colorScheme.onBackground
    val rule = folioColors.hairlineRule
    val total = (safeToSpendCents + taxReserveCents + deductibleCents).coerceAtLeast(1L)
    val hasData = (safeToSpendCents + taxReserveCents + deductibleCents) > 0L

    val targetSafe = if (hasData) safeToSpendCents.toFloat() / total else 0.52f
    val targetTax = if (hasData) taxReserveCents.toFloat() / total else 0.28f
    val targetCost = if (hasData) deductibleCents.toFloat() / total else 0.20f

    val animSpec = remember { spring<Float>(stiffness = Spring.StiffnessMediumLow) }
    val safeRatio by animateFloatAsState(targetValue = targetSafe, animationSpec = animSpec, label = "safe_ratio")
    val taxRatio by animateFloatAsState(targetValue = targetTax, animationSpec = animSpec, label = "tax_ratio")
    val costRatio by animateFloatAsState(targetValue = targetCost, animationSpec = animSpec, label = "cost_ratio")

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "GROSS DOLLAR ALLOCATION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (hasData) "LIVE RATIO" else "BASELINE PREVIEW",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasData) folioColors.positiveGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val w = size.width
            val h = size.height
            val barTop = 6.dp.toPx()
            val barHeight = h - barTop

            for (i in 0..4) {
                val x = (w / 4f) * i
                drawLine(
                    color = rule,
                    start = Offset(x, 0f),
                    end = Offset(x, barTop),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val gap = 2.dp.toPx()
            val usableW = (w - gap * 2f).coerceAtLeast(1f)
            val safeW = usableW * safeRatio
            val taxW = usableW * taxRatio
            val costW = (usableW - safeW - taxW).coerceAtLeast(0f)

            val alpha = if (hasData) 1f else 0.28f
            var cursor = 0f
            if (safeW > 0f) {
                drawRect(
                    color = folioColors.positiveGreen.copy(alpha = alpha),
                    topLeft = Offset(cursor, barTop),
                    size = Size(safeW, barHeight)
                )
                cursor += safeW + gap
            }
            if (taxW > 0f) {
                drawRect(
                    color = folioColors.accentRed.copy(alpha = alpha),
                    topLeft = Offset(cursor, barTop),
                    size = Size(taxW, barHeight)
                )
                cursor += taxW + gap
            }
            if (costW > 0f) {
                drawRect(
                    color = ink.copy(alpha = alpha),
                    topLeft = Offset(cursor, barTop),
                    size = Size(costW, barHeight)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AllocationLegendItem(
                dotColor = folioColors.positiveGreen,
                label = "TAKE-HOME",
                pct = "${(targetSafe * 100).toInt()}%",
                amount = Formatters.formatCents(safeToSpendCents, currencyCode)
            )
            AllocationLegendItem(
                dotColor = folioColors.accentRed,
                label = "TAX VAULT",
                pct = "${(targetTax * 100).toInt()}%",
                amount = Formatters.formatCents(taxReserveCents, currencyCode)
            )
            AllocationLegendItem(
                dotColor = ink,
                label = "EXPENSES",
                pct = "${(targetCost * 100).toInt()}%",
                amount = Formatters.formatCents(deductibleCents, currencyCode)
            )
        }
    }
}

@Composable
private fun AllocationLegendItem(
    dotColor: Color,
    label: String,
    pct: String,
    amount: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(7.dp)) {
                drawRect(color = dotColor, size = size)
            }
            Text(
                text = "$label $pct",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.labelLarge.merge(TabularMonoStyle),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun SwissMonthlyCashflowChart(
    invoices: List<Invoice>,
    expenses: List<Expense>,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val ink = MaterialTheme.colorScheme.onBackground
    val rule = folioColors.hairlineRule

    val buckets = remember(invoices, expenses) { buildSixMonthBuckets(invoices, expenses) }
    val maxVal = buckets.maxOfOrNull { maxOf(it.invoicedCents, it.expenseCents) }
        ?.coerceAtLeast(100_00L) ?: 100_00L

    var revealTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { revealTarget = 1f }
    val revealProgress by animateFloatAsState(
        targetValue = revealTarget,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cashflow_reveal"
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "6-MONTH INVOICED VS. COSTS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "IN: INK  •  OUT: VERMILION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
        ) {
            val w = size.width
            val h = size.height
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

            for (lineIdx in 0..2) {
                val y = (h / 2f) * lineIdx
                drawLine(
                    color = rule,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (lineIdx < 2) dashEffect else null
                )
            }

            val groupW = w / buckets.size.toFloat()
            val barW = (groupW * 0.24f).coerceAtMost(14.dp.toPx())
            val barGap = 3.dp.toPx()

            buckets.forEachIndexed { index, bucket ->
                val centerX = groupW * index + groupW / 2f
                val targetInH = ((bucket.invoicedCents.toFloat() / maxVal) * (h - 6.dp.toPx())).coerceAtLeast(
                    if (bucket.invoicedCents > 0L) 4.dp.toPx() else 2.dp.toPx()
                )
                val targetOutH = ((bucket.expenseCents.toFloat() / maxVal) * (h - 6.dp.toPx())).coerceAtLeast(
                    if (bucket.expenseCents > 0L) 4.dp.toPx() else 2.dp.toPx()
                )
                val inH = targetInH * revealProgress
                val outH = targetOutH * revealProgress

                drawRect(
                    color = if (bucket.invoicedCents > 0L) ink else rule,
                    topLeft = Offset(centerX - barW - barGap / 2f, h - inH),
                    size = Size(barW, inH)
                )
                drawRect(
                    color = if (bucket.expenseCents > 0L) folioColors.accentRed else rule.copy(alpha = 0.6f),
                    topLeft = Offset(centerX + barGap / 2f, h - outH),
                    size = Size(barW, outH)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            buckets.forEach { bucket ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class MonthBucket(
    val label: String,
    val invoicedCents: Long,
    val expenseCents: Long
)

private fun buildSixMonthBuckets(
    invoices: List<Invoice>,
    expenses: List<Expense>
): List<MonthBucket> {
    val sdf = SimpleDateFormat("MMM", Locale.US)
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    cal.add(Calendar.MONTH, -5)

    return (0 until 6).map {
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val label = sdf.format(cal.time).uppercase(Locale.US)

        val invoicedSum = invoices.filter { inv ->
            inv.invoiceStatus != InvoiceStatus.DRAFT && isSameMonth(inv.issueDateMillis, year, month)
        }.sumOf { it.totalCents }

        val expenseSum = expenses.filter { exp ->
            isSameMonth(exp.dateMillis, year, month)
        }.sumOf { it.amountCents }

        cal.add(Calendar.MONTH, 1)
        MonthBucket(label, invoicedSum, expenseSum)
    }
}

private fun isSameMonth(millis: Long, targetYear: Int, targetMonth: Int): Boolean {
    if (millis <= 0L) return false
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return c.get(Calendar.YEAR) == targetYear && c.get(Calendar.MONTH) == targetMonth
}

@Composable
fun SwissExpenseCategoryBars(
    categoryTotals: Map<ExpenseCategory, Long>,
    totalExpensesCents: Long,
    currencyCode: String,
    selectedCategory: ExpenseCategory? = null,
    onSelectCategory: ((ExpenseCategory) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val ink = MaterialTheme.colorScheme.onBackground
    val entries = remember(categoryTotals) {
        categoryTotals.entries
            .filter { it.value > 0L }
            .sortedByDescending { it.value }
            .take(5)
    }

    if (entries.isEmpty()) return
    val denom = totalExpensesCents.coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CATEGORY DISTRIBUTION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onSelectCategory != null) {
                Text(
                    text = if (selectedCategory == null) "TAP TO FILTER" else "CLEAR FILTER",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedCategory != null) folioColors.accentRed
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        entries.forEachIndexed { idx, (category, amount) ->
            val targetRatio = (amount.toFloat() / denom).coerceIn(0.03f, 1f)
            val animatedRatio by animateFloatAsState(
                targetValue = targetRatio,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "cat_ratio_${category.name}"
            )
            val isHighlighted = selectedCategory == category || (selectedCategory == null && idx == 0)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onSelectCategory != null) {
                            Modifier.clickable { onSelectCategory(category) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selectedCategory == category) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedCategory == category) folioColors.accentRed
                        else MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${Formatters.formatCents(amount, currencyCode)}  (${(targetRatio * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelSmall.merge(TabularMonoStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                ) {
                    drawRect(
                        color = folioColors.hairlineRule.copy(alpha = 0.55f),
                        size = size
                    )
                    drawRect(
                        color = if (isHighlighted) folioColors.accentRed else ink,
                        size = Size(size.width * animatedRatio, size.height)
                    )
                }
            }
        }
        HorizontalDivider(color = folioColors.hairlineRule)
    }
}
