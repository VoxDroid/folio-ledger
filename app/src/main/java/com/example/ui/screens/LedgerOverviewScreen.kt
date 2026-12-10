package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.ui.FolioDashboardData
import com.example.ui.components.StatusStampBadge
import com.example.ui.components.SwissMonthlyCashflowChart
import com.example.ui.components.SwissRevenueAllocationBar
import com.example.ui.components.SwissSectionHeader
import com.example.ui.theme.HeroEditorialNumericStyle
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle
import java.util.Locale

private sealed interface LedgerEntry {
    val sortTimeMillis: Long
    val idKey: String

    data class InvoiceEntry(val invoice: Invoice) : LedgerEntry {
        override val sortTimeMillis: Long = invoice.issueDateMillis
        override val idKey: String = "inv_${invoice.id}"
    }

    data class ExpenseEntry(val expense: Expense) : LedgerEntry {
        override val sortTimeMillis: Long = expense.dateMillis
        override val idKey: String = "exp_${expense.id}"
    }
}

@Composable
fun LedgerOverviewScreen(
    data: FolioDashboardData,
    onCreateInvoice: () -> Unit,
    onLogExpense: () -> Unit,
    onOpenInvoice: (Invoice) -> Unit,
    onOpenExpense: (Expense) -> Unit,
    onNavigateToTaxVault: () -> Unit,
    onNavigateToInvoices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    val summary = data.summary

    val recentEntries = remember(data.invoices, data.expenses) {
        (data.invoices.map { LedgerEntry.InvoiceEntry(it) } +
            data.expenses.map { LedgerEntry.ExpenseEntry(it) })
            .sortedByDescending { it.sortTimeMillis }
            .take(8)
    }
    val topClients = remember(data.invoices) {
        TaxCalculator.computeClientSummaries(data.invoices).take(3)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 01: Broadsheet Safe-to-Spend Hero directly on paper (no generic card)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "01 / SAFE TO SPEND (AFTER TAX)",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.positiveGreen
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, folioColors.hairlineRule),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = "EST. TAX ${String.format(Locale.US, "%.1f", summary.effectiveCombinedRatePct)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = Formatters.formatCents(summary.safeToSpendCents, currency),
                    style = HeroEditorialNumericStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "Collected ${Formatters.formatCents(summary.grossPaidCents, currency)}  −  Costs ${Formatters.formatCents(summary.deductibleExpensesCents, currency)}  −  Tax Vault ${Formatters.formatCents(summary.totalEstimatedTaxCents, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(2.dp))

                SwissRevenueAllocationBar(
                    safeToSpendCents = summary.safeToSpendCents,
                    taxReserveCents = summary.totalEstimatedTaxCents,
                    deductibleCents = summary.deductibleExpensesCents,
                    currencyCode = currency
                )
            }
        }

        // Intersecting 3-column architectural metric strip
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onNavigateToTaxVault)
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "TAX DUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.accentRed
                        )
                        Text(
                            text = Formatters.formatCents(summary.remainingTaxReserveCents, currency),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = folioColors.accentRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = summary.nextDueQuarter.dueDateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        color = folioColors.hairlineRule
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onNavigateToInvoices)
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "OPEN AR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatCents(
                                summary.outstandingSentCents + summary.overdueCents,
                                currency
                            ),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val hasEffectiveOverdue = remember(data.invoices) {
                            data.invoices.any { TaxCalculator.isInvoiceEffectivelyOverdue(it) }
                        }
                        Text(
                            text = if (hasEffectiveOverdue) "Overdue alert" else "Awaiting pay",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasEffectiveOverdue) folioColors.accentRed
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }

                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        color = folioColors.hairlineRule
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "WRITE-OFFS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatCents(summary.deductibleExpensesCents, currency),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${data.expenses.size} receipts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        // Sharp Action Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreateInvoice,
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("overview_new_invoice_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_new_invoice).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = onLogExpense,
                    shape = MaterialTheme.shapes.extraSmall,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("overview_log_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_log_expense).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // 02: 6-Month Cashflow Chart
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwissSectionHeader(
                    indexLabel = "02",
                    title = "Cashflow Pulse"
                )
                SwissMonthlyCashflowChart(
                    invoices = data.invoices,
                    expenses = data.expenses
                )
            }
        }

        // 03: Top Clients Breakdown (when billed clients exist)
        if (topClients.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwissSectionHeader(
                        indexLabel = "03",
                        title = "Client Ledger",
                        actionLabel = "${summary.collectionRatePct}% COLLECTED",
                        onActionClick = onNavigateToInvoices
                    )
                    topClients.forEach { client ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = client.clientName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${client.invoiceCount} invoice(s)" +
                                        if (client.outstandingCents > 0L)
                                            "  •  ${Formatters.formatCents(client.outstandingCents, currency)} open"
                                        else "  •  Settled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (client.outstandingCents > 0L) folioColors.accentRed
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Formatters.formatCents(client.totalBilledCents, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        HorizontalDivider(color = folioColors.hairlineRule)
                    }
                }
            }
        }

        // Chronological Index Ledger
        item {
            SwissSectionHeader(
                indexLabel = if (topClients.isNotEmpty()) "04" else "03",
                title = "Recent Ledger Entries"
            )
        }

        if (recentEntries.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "00 / NO ENTRIES ON FILE",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.accentRed
                    )
                    Text(
                        text = "Issue your first client invoice or log a deductible expense above. Your live cashflow plot and quarterly tax reserve update automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(color = folioColors.hairlineRule)
                }
            }
        } else {
            itemsIndexed(recentEntries, key = { _, item -> item.idKey }) { idx, entry ->
                val indexStr = (idx + 1).toString().padStart(2, '0')
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    when (entry) {
                        is LedgerEntry.InvoiceEntry -> {
                            val inv = entry.invoice
                            val pastDue = TaxCalculator.isInvoiceEffectivelyOverdue(inv)
                            val badgeStatus = if (pastDue && inv.invoiceStatus == InvoiceStatus.SENT) {
                                InvoiceStatus.OVERDUE
                            } else {
                                inv.invoiceStatus
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenInvoice(inv) }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = indexStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(30.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = inv.invoiceNumber,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        StatusStampBadge(status = badgeStatus)
                                    }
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
                                        text = "+${Formatters.formatCents(inv.totalCents, currency)}",
                                        style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                        color = folioColors.positiveGreen
                                    )
                                    Text(
                                        text = Formatters.formatCompactDate(inv.issueDateMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        is LedgerEntry.ExpenseEntry -> {
                            val exp = entry.expense
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenExpense(exp) }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = indexStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(30.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "EXPENSE  •  ${exp.expenseCategory.label.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        text = Formatters.formatCompactDate(exp.dateMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = folioColors.hairlineRule)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}
