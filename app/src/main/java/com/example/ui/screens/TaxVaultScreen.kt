package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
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
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.components.SwissEditorialTabStrip
import com.example.ui.components.SwissSectionHeader
import com.example.ui.theme.HeroEditorialNumericStyle
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle
import java.util.Calendar
import kotlin.math.roundToLong

@Composable
fun TaxVaultScreen(
    data: FolioDashboardData,
    onSaveTaxRates: (effectiveRatePct: Long, includeSeTax: Boolean) -> Unit,
    onSaveQuarterPayment: (QuarterTaxStatus, paidAmountCents: Long, settled: Boolean, notes: String) -> Unit,
    onExportCsv: (taxYear: Int) -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val availableYears = remember(data.invoices, data.expenses, currentYear) {
        TaxCalculator.availableTaxYears(data.invoices, data.expenses, currentYear)
    }
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var editingQuarter by remember { mutableStateOf<QuarterTaxStatus?>(null) }

    val summary = remember(data.invoices, data.expenses, data.taxPayments, data.settings, selectedYear) {
        TaxCalculator.computeSummary(
            invoices = data.invoices,
            expenses = data.expenses,
            taxPayments = data.taxPayments,
            settings = data.settings,
            currentYear = selectedYear,
            filterByYear = true
        )
    }

    var sliderRate by remember(data.settings.effectiveTaxRatePct) {
        mutableFloatStateOf(data.settings.effectiveTaxRatePct.toFloat().coerceIn(0f, 50f))
    }
    var includeSe by remember(data.settings.includeSelfEmploymentTax) {
        mutableStateOf(data.settings.includeSelfEmploymentTax)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SwissSectionHeader(
                indexLabel = "01",
                title = "Live Tax Reserve Statement",
                actionLabel = "TAX YEAR $selectedYear"
            )
        }

        if (availableYears.size > 1) {
            item {
                SwissEditorialTabStrip(
                    items = availableYears.map { y -> "TY $y" to (y == selectedYear) },
                    onSelectIndex = { idx -> selectedYear = availableYears[idx] }
                )
            }
        }

        // Direct-on-paper accounting statement
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (summary.overpaidCreditCents > 0L) "TAX RESERVE COVERED (CREDIT)"
                        else "REMAINING TAX RESERVE NEEDED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.overpaidCreditCents > 0L) folioColors.positiveGreen
                        else folioColors.accentRed
                    )
                    if (summary.overpaidCreditCents > 0L) {
                        Text(
                            text = "+${Formatters.formatCents(summary.overpaidCreditCents, currency)} CREDIT",
                            style = MaterialTheme.typography.labelSmall.merge(TabularMonoStyle),
                            color = folioColors.positiveGreen
                        )
                    }
                }
                Text(
                    text = Formatters.formatCents(summary.remainingTaxReserveCents, currency),
                    style = HeroEditorialNumericStyle,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
                TaxLine("Collected Gross Revenue", Formatters.formatCents(summary.grossPaidCents, currency))
                HorizontalDivider(color = folioColors.hairlineRule)
                TaxLine("Less Deductible Expenses", "-${Formatters.formatCents(summary.deductibleExpensesCents, currency)}")
                HorizontalDivider(color = folioColors.hairlineRule)
                TaxLine("Net Taxable Profit", Formatters.formatCents(summary.netProfitCents, currency), bold = true)
                HorizontalDivider(color = folioColors.hairlineRule)
                TaxLine("Self-Employment Tax (15.3%)", Formatters.formatCents(summary.selfEmploymentTaxCents, currency))
                HorizontalDivider(color = folioColors.hairlineRule)
                TaxLine("Estimated Income Tax (${data.settings.effectiveTaxRatePct}%)", Formatters.formatCents(summary.incomeTaxCents, currency))
                HorizontalDivider(color = folioColors.hairlineRule)
                TaxLine("Quarterly Payments Settled", "-${Formatters.formatCents(summary.totalPaidQuarterlyCents, currency)}")
                HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        // Rate Calibration Controls
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("EFFECTIVE INCOME TAX RATE", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${sliderRate.roundToLong()}%",
                        style = MaterialTheme.typography.titleLarge.merge(TabularMonoStyle),
                        color = folioColors.accentRed
                    )
                }

                Slider(
                    value = sliderRate,
                    onValueChange = { sliderRate = it },
                    onValueChangeFinished = {
                        onSaveTaxRates(sliderRate.roundToLong(), includeSe)
                    },
                    valueRange = 0f..50f,
                    steps = 49,
                    colors = SliderDefaults.colors(
                        thumbColor = folioColors.accentRed,
                        activeTrackColor = folioColors.accentRed
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Include Self-Employment Tax", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Applies 15.3% SE reserve on 92.35% of net profit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includeSe,
                        onCheckedChange = { checked ->
                            includeSe = checked
                            onSaveTaxRates(sliderRate.roundToLong(), checked)
                        }
                    )
                }
            }
        }

        // 2x2 Architectural Quarterly Grid (tap cell for custom settlement editor)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwissSectionHeader(
                    indexLabel = "02",
                    title = "Quarterly Estimated Filings",
                    actionLabel = "TAP TO LOG"
                )
                val qList = summary.quarters
                if (qList.size == 4) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            QuarterGridCell(
                                quarter = qList[0],
                                currencyCode = currency,
                                onClick = { editingQuarter = qList[0] },
                                modifier = Modifier.weight(1f)
                            )
                            VerticalDivider(
                                modifier = Modifier.fillMaxHeight(),
                                color = folioColors.hairlineRule
                            )
                            QuarterGridCell(
                                quarter = qList[1],
                                currencyCode = currency,
                                onClick = { editingQuarter = qList[1] },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = folioColors.hairlineRule)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            QuarterGridCell(
                                quarter = qList[2],
                                currencyCode = currency,
                                onClick = { editingQuarter = qList[2] },
                                modifier = Modifier.weight(1f)
                            )
                            VerticalDivider(
                                modifier = Modifier.fillMaxHeight(),
                                color = folioColors.hairlineRule
                            )
                            QuarterGridCell(
                                quarter = qList[3],
                                currencyCode = currency,
                                onClick = { editingQuarter = qList[3] },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        // Accountant CSV Export & Folio Pro
        item {
            SwissSectionHeader(
                indexLabel = "03",
                title = "Export & Folio Pro"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { onExportCsv(selectedYear) },
                    shape = MaterialTheme.shapes.extraSmall,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Text(
                        text = if (data.billing.isProActive) "  ${stringResource(R.string.action_export_csv).uppercase()} ($selectedYear)"
                        else "  ${stringResource(R.string.action_export_csv).uppercase()} (PRO)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // High-contrast broadsheet Pro edition block
                Surface(
                    color = if (data.billing.isProActive) folioColors.positiveGreenSoft else MaterialTheme.colorScheme.onBackground,
                    border = BorderStroke(
                        1.5.dp,
                        if (data.billing.isProActive) folioColors.positiveGreen else MaterialTheme.colorScheme.onBackground
                    ),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (data.billing.isProActive) "EDITION PRO // ACTIVE" else "EDITION PRO // SUBSCRIPTION",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (data.billing.isProActive) folioColors.positiveGreen else folioColors.accentRed
                        )
                        Text(
                            text = if (data.billing.isProActive) {
                                "Unlimited invoices, unlimited receipt vaulting, unbranded studio PDFs, and CSV tax exports are active."
                            } else {
                                "Unlock unlimited client invoices, unbranded studio PDFs, and one-tap accountant CSV exports."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (data.billing.isProActive) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.background
                        )
                        if (!data.billing.isProActive) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Button(
                                onClick = onOpenPaywall,
                                shape = MaterialTheme.shapes.extraSmall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = folioColors.accentRed,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tax_vault_upgrade_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_upgrade_pro).uppercase(),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }

    val targetQuarter = editingQuarter
    if (targetQuarter != null) {
        QuarterSettlementDialog(
            quarter = targetQuarter,
            currencyCode = currency,
            onSave = { amountCents, settled, notes ->
                onSaveQuarterPayment(targetQuarter, amountCents, settled, notes)
                editingQuarter = null
            },
            onDismiss = { editingQuarter = null }
        )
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
    val initialCents = if (quarter.settled && quarter.paidAmountCents > 0L) {
        quarter.paidAmountCents
    } else {
        quarter.estimatedQuarterTaxCents
    }
    var amountText by remember(quarter) {
        mutableStateOf(Formatters.centsToEditableDollars(initialCents))
    }
    var notes by remember(quarter) { mutableStateOf(quarter.notes) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${quarter.taxYear} Q${quarter.quarter} // ESTIMATED PAYMENT",
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.accentRed
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Text(
                    text = "Due ${quarter.dueDateLabel}  •  Suggested estimate: ${
                        Formatters.formatCents(quarter.estimatedQuarterTaxCents, currencyCode)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.take(12) },
                    label = { Text("Amount Paid ($currencyCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quarter_amount_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Confirmation # / Filing Memo") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(
                        text = error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.accentRed
                    )
                }

                Button(
                    onClick = {
                        val cents = Formatters.parseDollarsToCents(amountText)
                        if (cents == null || cents < 0L) {
                            error = "Enter a valid non-negative payment amount."
                        } else {
                            onSave(cents, true, notes.trim())
                        }
                    },
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("quarter_mark_settled_button")
                ) {
                    Text("SAVE AS SETTLED", style = MaterialTheme.typography.labelLarge)
                }

                if (quarter.settled) {
                    OutlinedButton(
                        onClick = { onSave(0L, false, notes.trim()) },
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("quarter_reopen_button")
                    ) {
                        Text(
                            text = "REOPEN QUARTER",
                            style = MaterialTheme.typography.labelLarge,
                            color = folioColors.accentRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuarterGridCell(
    quarter: QuarterTaxStatus,
    currencyCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    Column(
        modifier = modifier
            .background(
                if (quarter.settled) folioColors.positiveGreenSoft.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.background
            )
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag("quarter_row_${quarter.quarterId}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Q${quarter.quarter}",
                style = MaterialTheme.typography.headlineLarge,
                color = if (quarter.settled) folioColors.positiveGreen else MaterialTheme.colorScheme.onBackground
            )
            Icon(
                imageVector = if (quarter.settled) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                contentDescription = if (quarter.settled) "Settled" else "Open",
                tint = if (quarter.settled) folioColors.positiveGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = Formatters.formatCents(
                if (quarter.settled) quarter.paidAmountCents else quarter.estimatedQuarterTaxCents,
                currencyCode
            ),
            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
            color = if (quarter.settled) folioColors.positiveGreen else MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (quarter.settled) "SETTLED" else "DUE ${quarter.dueDateLabel.uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = if (quarter.settled) folioColors.positiveGreen else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TaxLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                .merge(TabularMonoStyle),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
