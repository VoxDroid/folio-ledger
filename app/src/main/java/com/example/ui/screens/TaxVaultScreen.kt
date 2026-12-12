package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.Formatters
import com.example.domain.QuarterTaxStatus
import com.example.domain.TaxCalculator
import com.example.ui.FolioDashboardData
import com.example.ui.components.AtelierDoubleRule
import com.example.ui.components.AtelierHeroPlate
import com.example.ui.components.AtelierLedgerRow
import com.example.ui.components.AtelierSectionHeader
import com.example.ui.components.AtelierSplitCurrency
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun TaxVaultScreen(
    data: FolioDashboardData,
    onSaveTaxRates: (effectiveRatePct: Long, includeSeTax: Boolean) -> Unit,
    onSaveQuarterPayment: (quarter: QuarterTaxStatus, paidAmountCents: Long, settled: Boolean, notes: String) -> Unit,
    onExportCsv: (taxYear: Int) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    val currentCalendarYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val availableYears = remember(data.invoices, data.expenses, data.taxPayments, currentCalendarYear) {
        buildSet {
            add(currentCalendarYear)
            add(currentCalendarYear - 1)
            data.invoices.mapNotNull { TaxCalculator.yearOfMillis(it.issueDateMillis) }.forEach(::add)
            data.expenses.mapNotNull { TaxCalculator.yearOfMillis(it.dateMillis) }.forEach(::add)
            data.taxPayments.map { it.taxYear.toInt() }.filter { it > 2000 }.forEach(::add)
        }.sortedDescending()
    }

    var selectedYear by remember(currentCalendarYear) { mutableIntStateOf(currentCalendarYear) }
    var sliderRate by remember(data.settings.effectiveTaxRatePct) {
        mutableFloatStateOf(data.settings.effectiveTaxRatePct.toFloat())
    }
    var includeSe by remember(data.settings.includeSelfEmploymentTax) {
        mutableStateOf(data.settings.includeSelfEmploymentTax)
    }
    var settlingQuarter by remember { mutableStateOf<QuarterTaxStatus?>(null) }

    val previewSettings = remember(data.settings, sliderRate, includeSe) {
        data.settings.copy(
            effectiveTaxRatePct = sliderRate.roundToLong().coerceIn(0L, 60L),
            includeSelfEmploymentTax = includeSe
        )
    }

    val yearSummary = remember(data.invoices, data.expenses, data.taxPayments, previewSettings, selectedYear) {
        TaxCalculator.computeSummary(
            invoices = data.invoices,
            expenses = data.expenses,
            taxPayments = data.taxPayments,
            settings = previewSettings,
            currentYear = selectedYear,
            filterByYear = true
        )
    }

    val hasUnsavedRateChanges =
        sliderRate.roundToLong() != data.settings.effectiveTaxRatePct ||
            includeSe != data.settings.includeSelfEmploymentTax

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Editorial Ruled Year Switcher (NO FilterChip pills)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "FISCAL YEAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        availableYears.forEach { yr ->
                            val selected = selectedYear == yr
                            Column(
                                modifier = Modifier
                                    .clickable { selectedYear = yr }
                                    .padding(vertical = 2.dp)
                                    .testTag("tax_year_chip_$yr"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = yr.toString(),
                                    style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle).copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(2.5.dp)
                                        .background(if (selected) folioColors.terracotta else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)
                }
            }

            // Architectural Clipped-Corner Tax Reserve Plate
            item {
                AtelierHeroPlate(
                    eyebrow = "Remaining $selectedYear Reserve",
                    badgeLabel = String.format(Locale.US, "%.1f%% eff.", yearSummary.effectiveCombinedRatePct)
                ) {
                    AtelierSplitCurrency(
                        formattedAmount = Formatters.formatCents(yearSummary.remainingTaxReserveCents, currency),
                        color = folioColors.heroOnSurface,
                        large = true,
                        modifier = Modifier.testTag("tax_vault_remaining_reserve")
                    )

                    if (yearSummary.overpaidCreditCents > 0L) {
                        Text(
                            text = "Overpayment credit carried: ${Formatters.formatCents(yearSummary.overpaidCreditCents, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = folioColors.ochre
                        )
                    }

                    HorizontalDivider(color = folioColors.heroOnSurface.copy(alpha = 0.16f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EST. LIABILITY", style = MaterialTheme.typography.labelSmall, color = folioColors.heroMuted)
                            Text(
                                text = Formatters.formatCents(yearSummary.totalEstimatedTaxCents, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                color = folioColors.heroOnSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .width(0.75.dp)
                                .fillMaxHeight()
                                .background(folioColors.heroOnSurface.copy(alpha = 0.16f))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("QUARTERLY PAID", style = MaterialTheme.typography.labelSmall, color = folioColors.heroMuted)
                            Text(
                                text = Formatters.formatCents(yearSummary.totalPaidQuarterlyCents, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                color = folioColors.heroOnSurface
                            )
                        }
                    }
                }
            }

            // Open-paper Profit & Tax Schedule
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AtelierSectionHeader(
                        eyebrow = "01 — $selectedYear SCHEDULE",
                        title = "Profit & Tax Ledger"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TaxScheduleRow("Gross Paid Revenue", Formatters.formatCents(yearSummary.grossPaidCents, currency))
                    TaxScheduleRow("Deductible Expenses", "-${Formatters.formatCents(yearSummary.deductibleExpensesCents, currency)}", folioColors.forest)
                    AtelierDoubleRule(modifier = Modifier.padding(vertical = 8.dp))
                    TaxScheduleRow("Net Taxable Profit", Formatters.formatCents(yearSummary.netProfitCents, currency), emphasize = true)
                    TaxScheduleRow("Self-Employment Tax (15.3%)", Formatters.formatCents(yearSummary.selfEmploymentTaxCents, currency))
                    TaxScheduleRow(
                        "Income Tax (${previewSettings.effectiveTaxRatePct}% after ½ SE ded.)",
                        Formatters.formatCents(yearSummary.incomeTaxCents, currency),
                        showBottomRule = false
                    )
                }
            }

            // Recessed Linen Calibration Deck
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    AtelierDoubleRule()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "02 — RESERVE CALIBRATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = folioColors.terracotta
                                )
                                Text(
                                    text = "Income Tax Rate",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Text(
                                text = "${sliderRate.roundToLong()}%",
                                style = MaterialTheme.typography.headlineLarge.merge(TabularMonoStyle),
                                color = folioColors.terracotta
                            )
                        }

                        Slider(
                            value = sliderRate,
                            onValueChange = { sliderRate = it },
                            valueRange = 0f..60f,
                            steps = 59,
                            colors = SliderDefaults.colors(
                                thumbColor = folioColors.terracotta,
                                activeTrackColor = folioColors.terracotta,
                                inactiveTrackColor = folioColors.hairlineRule
                            ),
                            modifier = Modifier.testTag("tax_rate_slider")
                        )

                        HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "US Self-Employment Tax",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "15.3% on 92.35% net earnings with ½ SE deduction",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = includeSe,
                                onCheckedChange = { includeSe = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onTertiary,
                                    checkedTrackColor = folioColors.forest
                                ),
                                modifier = Modifier.testTag("se_tax_switch")
                            )
                        }

                        if (hasUnsavedRateChanges) {
                            Button(
                                onClick = {
                                    onSaveTaxRates(sliderRate.roundToLong().coerceIn(0L, 60L), includeSe)
                                },
                                shape = RoundedCornerShape(2.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = folioColors.forest,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_tax_rates_button")
                            ) {
                                Text("SAVE TAX RATE SETTINGS", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    HorizontalDivider(color = folioColors.hairlineRule, thickness = 1.dp)
                }
            }

            // Open-Paper Quarterly Filing Ledger (NO cards!)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AtelierSectionHeader(
                        eyebrow = "03 — QUARTERLY FILINGS",
                        title = "$selectedYear Estimated Schedule"
                    )
                    yearSummary.quarters.forEach { q ->
                        val displayCents = if (q.settled) q.paidAmountCents else q.estimatedQuarterTaxCents
                        AtelierLedgerRow(
                            accentColor = if (q.settled) folioColors.forest else folioColors.ochre,
                            indexNumber = "Q${q.quarter}",
                            onClick = { settlingQuarter = q },
                            modifier = Modifier.testTag("quarter_card_${q.quarterId}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (q.settled) "SETTLED" else "ESTIMATED DUE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (q.settled) folioColors.forest else folioColors.ochre
                                    )
                                    Text(
                                        text = "Quarter ${q.quarter} — ${q.taxYear}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Due ${q.dueDateLabel}" + if (q.notes.isNotBlank()) " • ${q.notes}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = Formatters.formatCents(displayCents, currency),
                                    style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                    color = if (q.settled) folioColors.forest else MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }

            // Open-Paper Accountant CSV Handoff Band
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AtelierDoubleRule()
                    Text(
                        text = "04 — ACCOUNTANT HANDOFF",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.forest
                    )
                    Text(
                        text = "Export $selectedYear Tax Ledger CSV",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Complete $selectedYear itemized invoices, collected totals, and deductible expense ledger formatted for CPA or bookkeeper import.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onExportCsv(selectedYear) },
                        shape = RoundedCornerShape(2.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = folioColors.heroSurface,
                            contentColor = folioColors.heroOnSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("export_tax_csv_button")
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_export_csv).uppercase(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    settlingQuarter?.let { q ->
        QuarterSettlementDialog(
            quarter = q,
            currencyCode = currency,
            onSave = { cents, settled, notes ->
                onSaveQuarterPayment(q, cents, settled, notes)
                settlingQuarter = null
            },
            onDismiss = { settlingQuarter = null }
        )
    }
}

@Composable
private fun TaxScheduleRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onBackground,
    emphasize: Boolean = false,
    showBottomRule: Boolean = true
) {
    val folioColors = LocalFolioColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                color = if (emphasize) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = (if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                    .merge(TabularMonoStyle),
                color = valueColor
            )
        }
        if (showBottomRule) {
            HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)
        }
    }
}

@Composable
private fun QuarterSettlementDialog(
    quarter: QuarterTaxStatus,
    currencyCode: String,
    onSave: (paidAmountCents: Long, settled: Boolean, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    val initialCents = if (quarter.paidAmountCents > 0L) quarter.paidAmountCents else quarter.estimatedQuarterTaxCents
    var amountInput by remember(quarter) {
        mutableStateOf(Formatters.centsToEditableDollars(initialCents))
    }
    var notes by remember(quarter) { mutableStateOf(quarter.notes) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(2.dp),
            border = BorderStroke(1.dp, folioColors.ruleStrong.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "QUARTERLY SETTLEMENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.terracotta
                        )
                        Text(
                            text = "Q${quarter.quarter} ${quarter.taxYear}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                AtelierDoubleRule()

                Text(
                    text = "Estimated quarterly payment: ${Formatters.formatCents(quarter.estimatedQuarterTaxCents, currencyCode)} (Due ${quarter.dueDateLabel})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.take(12) },
                    label = { Text("Paid Amount ($currencyCode)") },
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(240) },
                    label = { Text("Confirmation / EFTPS Notes (optional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val cents = Formatters.parseDollarsToCents(amountInput) ?: quarter.estimatedQuarterTaxCents
                        onSave(cents, true, notes.trim())
                    },
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.forest,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("confirm_quarter_settled_button")
                ) {
                    Text("MARK Q${quarter.quarter} SETTLED", style = MaterialTheme.typography.labelLarge)
                }

                if (quarter.settled) {
                    OutlinedButton(
                        onClick = { onSave(0L, false, notes.trim()) },
                        shape = RoundedCornerShape(2.dp),
                        border = BorderStroke(1.dp, folioColors.terracotta),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = folioColors.terracotta),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("REOPEN QUARTER", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
