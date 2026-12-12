package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.TimeEntry
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.ui.ActiveTimerState
import com.example.ui.FolioDashboardData
import com.example.ui.components.AtelierAllocationBar
import com.example.ui.components.AtelierCashflowChart
import com.example.ui.components.AtelierDoubleRule
import com.example.ui.components.AtelierHeroPlate
import com.example.ui.components.AtelierLedgerRow
import com.example.ui.components.AtelierSectionHeader
import com.example.ui.components.AtelierSplitCurrency
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

private sealed interface StudioActivityItem {
    val timestampMillis: Long
    data class InvoiceRow(val invoice: Invoice) : StudioActivityItem {
        override val timestampMillis: Long get() = invoice.issueDateMillis
    }
    data class ExpenseRow(val expense: Expense) : StudioActivityItem {
        override val timestampMillis: Long get() = expense.dateMillis
    }
    data class TimeRow(val entry: TimeEntry) : StudioActivityItem {
        override val timestampMillis: Long get() = entry.startedAtMillis
    }
}

@Composable
fun LedgerOverviewScreen(
    data: FolioDashboardData,
    timerState: ActiveTimerState,
    onCreateInvoice: () -> Unit,
    onLogExpense: () -> Unit,
    onOpenTimeStudio: () -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopAndSaveTimer: () -> Unit,
    onDiscardTimer: () -> Unit,
    onSendReminder: (Invoice) -> Unit,
    onOpenInvoice: (Invoice) -> Unit,
    onOpenExpense: (Expense) -> Unit,
    onNavigateToTaxVault: () -> Unit,
    onNavigateToInvoices: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    val summary = data.summary

    val recentActivity = remember(data.invoices, data.expenses, data.timeEntries) {
        (data.invoices.map { StudioActivityItem.InvoiceRow(it) } +
            data.expenses.map { StudioActivityItem.ExpenseRow(it) } +
            data.timeEntries.map { StudioActivityItem.TimeRow(it) })
            .sortedByDescending { it.timestampMillis }
            .take(6)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // 1. Architectural Hero Balance Plate (clipped corner + drafting grid + split serif currency)
            item {
                AtelierHeroPlate(
                    eyebrow = "Net Safe To Spend",
                    badgeLabel = "${summary.collectionRatePct}% collected",
                    modifier = Modifier.testTag("hero_safe_to_spend_card")
                ) {
                    AtelierSplitCurrency(
                        formattedAmount = Formatters.formatCents(summary.safeToSpendCents, currency),
                        color = folioColors.heroOnSurface,
                        large = true,
                        modifier = Modifier.testTag("safe_to_spend_amount")
                    )

                    Text(
                        text = "After ${Formatters.formatCents(summary.remainingTaxReserveCents, currency)} tax reserve & ${Formatters.formatCents(summary.deductibleExpensesCents, currency)} deductible spend",
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.heroMuted
                    )

                    HorizontalDivider(color = folioColors.heroOnSurface.copy(alpha = 0.16f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        HeroPlateMetric(
                            label = "GROSS PAID",
                            value = Formatters.formatCents(summary.grossPaidCents, currency),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .width(0.75.dp)
                                .fillMaxHeight()
                                .background(folioColors.heroOnSurface.copy(alpha = 0.16f))
                        )
                        HeroPlateMetric(
                            label = "OPEN AR",
                            value = Formatters.formatCents(summary.outstandingSentCents + summary.overdueCents, currency),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onNavigateToInvoices)
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .width(0.75.dp)
                                .fillMaxHeight()
                                .background(folioColors.heroOnSurface.copy(alpha = 0.16f))
                        )
                        HeroPlateMetric(
                            label = "NEXT TAX",
                            value = "Q${summary.nextDueQuarter.quarter}",
                            modifier = Modifier
                                .weight(0.7f)
                                .clickable(onClick = onNavigateToTaxVault)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCreateInvoice,
                            shape = RoundedCornerShape(2.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = folioColors.terracotta,
                                contentColor = folioColors.heroOnSurface
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("quick_new_invoice_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("NEW INVOICE", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onLogExpense,
                            shape = RoundedCornerShape(2.dp),
                            border = BorderStroke(1.dp, folioColors.heroOnSurface.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = folioColors.heroOnSurface),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("quick_log_expense_button")
                        ) {
                            Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("LOG RECEIPT", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // 2. Mechanical Studio Chronograph Deck (Braun / Teenage Engineering recessed linen instrument)
            item {
                StudioChronographDeck(
                    timerState = timerState,
                    unbilledSeconds = data.unbilledSeconds,
                    unbilledCents = data.unbilledCents,
                    unbilledCount = data.unbilledTimeEntries.size,
                    currencyCode = currency,
                    onOpenTimeStudio = onOpenTimeStudio,
                    onPause = onPauseTimer,
                    onResume = onResumeTimer,
                    onStopAndSave = onStopAndSaveTimer,
                    onDiscard = onDiscardTimer
                )
            }

            // 3. Payment Follow-Up Register (Open-paper ruled rows, no cards!)
            if (data.reminderCandidates.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AtelierSectionHeader(
                            eyebrow = "ACTION REQUIRED • ${data.reminderCandidates.size} OPEN",
                            title = "Payment Follow-Ups",
                            actionLabel = "All Invoices",
                            onAction = onNavigateToInvoices
                        )

                        data.reminderCandidates.take(3).forEachIndexed { idx, inv ->
                            val isOverdue = TaxCalculator.isInvoiceEffectivelyOverdue(inv)
                            AtelierLedgerRow(
                                accentColor = if (isOverdue) folioColors.terracotta else folioColors.ochre,
                                indexNumber = "0${idx + 1}",
                                onClick = { onOpenInvoice(inv) },
                                showBottomRule = true
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = inv.invoiceNumber,
                                                style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle),
                                                color = if (isOverdue) folioColors.terracotta else folioColors.ochre
                                            )
                                            Text(
                                                text = if (isOverdue) "OVERDUE" else "DUE SOON",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = inv.clientName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Due ${Formatters.formatDate(inv.dueDateMillis)}" +
                                                if (inv.reminderCount > 0L) " • ${inv.reminderCount} sent" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = Formatters.formatCents(inv.totalCents, currency),
                                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        TextButton(
                                            onClick = { onSendReminder(inv) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("ledger_remind_${inv.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.NotificationsActive,
                                                contentDescription = null,
                                                tint = folioColors.terracotta,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "REMIND ->",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = folioColors.terracotta
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Open-Paper Revenue Allocation Section (Drafting Ruler Bar)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AtelierSectionHeader(
                        eyebrow = "01 — ALLOCATION",
                        title = "Capital Distribution",
                        actionLabel = "Tax Vault",
                        onAction = onNavigateToTaxVault
                    )
                    AtelierAllocationBar(
                        safeToSpendCents = summary.safeToSpendCents,
                        taxReserveCents = summary.remainingTaxReserveCents,
                        deductibleExpensesCents = summary.deductibleExpensesCents,
                        currencyCode = currency
                    )
                }
            }

            // 5. Open-Paper 6-Month Cashflow Histogram
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AtelierSectionHeader(
                        eyebrow = "02 — CASHFLOW",
                        title = "Six-Month Pulse"
                    )
                    AtelierCashflowChart(
                        invoices = data.invoices,
                        expenses = data.expenses,
                        currencyCode = currency
                    )
                }
            }

            // 6. Open-Paper Studio Activity Register
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AtelierSectionHeader(
                        eyebrow = "03 — CHRONOLOGY",
                        title = "Recent Ledger Entries"
                    )

                    if (recentActivity.isEmpty()) {
                        Text(
                            text = "No studio activity recorded yet. Issue an invoice, start the chronograph, or log a receipt.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        recentActivity.forEachIndexed { idx, entry ->
                            when (entry) {
                                is StudioActivityItem.InvoiceRow -> {
                                    val inv = entry.invoice
                                    val barColor = when (inv.invoiceStatus) {
                                        InvoiceStatus.PAID -> folioColors.forest
                                        InvoiceStatus.OVERDUE -> folioColors.terracotta
                                        InvoiceStatus.SENT -> folioColors.ochre
                                        InvoiceStatus.DRAFT -> MaterialTheme.colorScheme.outline
                                    }
                                    AtelierLedgerRow(
                                        accentColor = barColor,
                                        indexNumber = "0${idx + 1}",
                                        onClick = { onOpenInvoice(inv) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${inv.invoiceNumber} • ${inv.invoiceStatus.label.uppercase()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = barColor
                                                )
                                                Text(
                                                    text = inv.clientName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = Formatters.formatCents(inv.totalCents, currency),
                                                    style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                                    color = if (inv.invoiceStatus == InvoiceStatus.PAID) folioColors.forest
                                                    else MaterialTheme.colorScheme.onBackground
                                                )
                                                Text(
                                                    text = Formatters.formatDate(inv.issueDateMillis),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                is StudioActivityItem.ExpenseRow -> {
                                    val exp = entry.expense
                                    AtelierLedgerRow(
                                        accentColor = folioColors.terracotta,
                                        indexNumber = "0${idx + 1}",
                                        onClick = { onOpenExpense(exp) }
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "RECEIPT • ${exp.expenseCategory.label.uppercase()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = folioColors.terracotta
                                                )
                                                Text(
                                                    text = exp.merchant,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "-${Formatters.formatCents(exp.amountCents, currency)}",
                                                    style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                Text(
                                                    text = Formatters.formatDate(exp.dateMillis),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                is StudioActivityItem.TimeRow -> {
                                    val log = entry.entry
                                    AtelierLedgerRow(
                                        accentColor = if (log.billed) folioColors.forest else folioColors.ochre,
                                        indexNumber = "0${idx + 1}",
                                        onClick = onOpenTimeStudio
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "TIME • ${if (log.billed) "BILLED" else "UNBILLED"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (log.billed) folioColors.forest else folioColors.ochre
                                                )
                                                Text(
                                                    text = log.projectName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = Formatters.formatCompactDuration(log.durationSeconds),
                                                    style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                Text(
                                                    text = Formatters.formatCents(log.billableCents, currency),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun HeroPlateMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = folioColors.heroMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
            color = folioColors.heroOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioChronographDeck(
    timerState: ActiveTimerState,
    unbilledSeconds: Long,
    unbilledCents: Long,
    unbilledCount: Int,
    currencyCode: String,
    onOpenTimeStudio: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    val tickSecond = (timerState.elapsedSeconds % 60L).toInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .testTag("studio_timer_deck")
    ) {
        AtelierDoubleRule(
            accentColor = if (timerState.isActive) folioColors.terracotta else folioColors.ruleStrong
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenTimeStudio)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = if (timerState.isActive) folioColors.terracotta else folioColors.forest,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (timerState.isActive) {
                            if (timerState.isPaused) "CHRONOGRAPH PAUSED" else "CHRONOGRAPH RUNNING"
                        } else {
                            "STUDIO CHRONOGRAPH"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (timerState.isActive) folioColors.terracotta else folioColors.forest
                    )
                }

                if (unbilledCount > 0 && !timerState.isActive) {
                    Text(
                        text = "${Formatters.formatCompactDuration(unbilledSeconds)} UNBILLED ->",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.ochre
                    )
                }
            }

            if (timerState.isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = timerState.projectName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${timerState.clientName.ifBlank { "Studio Session" }} • ${Formatters.formatCents(timerState.liveBillableCents, currencyCode)} accrued",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = Formatters.formatDurationClock(timerState.elapsedSeconds),
                        style = MaterialTheme.typography.headlineLarge.merge(TabularMonoStyle),
                        color = folioColors.terracotta
                    )
                }

                // Mechanical 60-tick chronograph sweep bar
                val inactiveTick = folioColors.hairlineRule
                val activeTick = folioColors.terracotta
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                ) {
                    val count = 60
                    val step = size.width / count
                    for (i in 0 until count) {
                        val x = step * i + step / 2f
                        val isMajor = i % 5 == 0
                        val filled = i <= tickSecond
                        drawLine(
                            color = if (filled) activeTick else inactiveTick,
                            start = Offset(x, if (isMajor) 0f else 4.dp.toPx()),
                            end = Offset(x, size.height),
                            strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = if (timerState.isPaused) onResume else onPause,
                        shape = RoundedCornerShape(2.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (timerState.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (timerState.isPaused) "RESUME" else "PAUSE",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Button(
                        onClick = onStopAndSave,
                        shape = RoundedCornerShape(2.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = folioColors.forest,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("STOP & LOG", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = onDiscard) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Discard timer",
                            tint = folioColors.terracotta
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (unbilledCount > 0) {
                                "${Formatters.formatCents(unbilledCents, currencyCode)} ready to invoice"
                            } else {
                                "Track billable studio hours"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (unbilledCount > 0) {
                                "$unbilledCount unbilled session(s) • Tap to convert into an invoice"
                            } else {
                                "Start stopwatch or log time directly into itemized invoices"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = onOpenTimeStudio,
                        shape = RoundedCornerShape(2.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("open_time_studio_button")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TIME", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        HorizontalDivider(color = folioColors.hairlineRule, thickness = 1.dp)
    }
}
