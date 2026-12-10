package com.example.domain

import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class InvoiceTotals(
    val subtotalCents: Long,
    val taxCents: Long,
    val totalCents: Long
)

data class QuarterTaxStatus(
    val taxYear: Int,
    val quarter: Int,
    val quarterId: String,
    val dueDateLabel: String,
    val estimatedQuarterTaxCents: Long,
    val paidAmountCents: Long,
    val settled: Boolean,
    val notes: String
)

data class ClientBillingSummary(
    val clientName: String,
    val totalBilledCents: Long,
    val paidCents: Long,
    val outstandingCents: Long,
    val invoiceCount: Int
)

data class TaxVaultSummary(
    val grossPaidCents: Long,
    val outstandingSentCents: Long,
    val overdueCents: Long,
    val deductibleExpensesCents: Long,
    val nonDeductibleExpensesCents: Long,
    val netProfitCents: Long,
    val selfEmploymentTaxCents: Long,
    val incomeTaxCents: Long,
    val totalEstimatedTaxCents: Long,
    val totalPaidQuarterlyCents: Long,
    val remainingTaxReserveCents: Long,
    val overpaidCreditCents: Long,
    val safeToSpendCents: Long,
    val effectiveCombinedRatePct: Double,
    val collectionRatePct: Int,
    val categoryTotals: Map<ExpenseCategory, Long>,
    val quarters: List<QuarterTaxStatus>,
    val nextDueQuarter: QuarterTaxStatus
)

object TaxCalculator {
    private const val SELF_EMPLOYMENT_NET_EARNINGS_FACTOR = 0.9235
    private const val SELF_EMPLOYMENT_RATE = 0.153

    fun computeInvoiceTotals(
        lineItems: List<InvoiceLineItem>,
        taxRatePct: Long
    ): InvoiceTotals {
        val subtotal = lineItems.sumOf { it.lineTotalCents }
        val clampedRate = taxRatePct.coerceIn(0L, 50L)
        val tax = ((subtotal * clampedRate) / 100.0).roundToLong()
        return InvoiceTotals(
            subtotalCents = subtotal,
            taxCents = tax,
            totalCents = subtotal + tax
        )
    }

    fun isInvoiceEffectivelyOverdue(
        invoice: Invoice,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return invoice.invoiceStatus == InvoiceStatus.OVERDUE ||
            (invoice.invoiceStatus == InvoiceStatus.SENT &&
                invoice.dueDateMillis > 0L &&
                invoice.dueDateMillis < nowMillis)
    }

    fun yearOfMillis(millis: Long): Int? {
        if (millis <= 0L) return null
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.YEAR)
    }

    fun availableTaxYears(
        invoices: List<Invoice>,
        expenses: List<Expense>,
        baseYear: Int = Calendar.getInstance().get(Calendar.YEAR)
    ): List<Int> {
        val years = sortedSetOf(baseYear)
        invoices.mapNotNull { yearOfMillis(it.issueDateMillis) }.forEach { years.add(it) }
        expenses.mapNotNull { yearOfMillis(it.dateMillis) }.forEach { years.add(it) }
        return years.toList().sortedDescending()
    }

    fun computeClientSummaries(invoices: List<Invoice>): List<ClientBillingSummary> {
        return invoices
            .filter { it.invoiceStatus != InvoiceStatus.DRAFT && it.clientName.isNotBlank() }
            .groupBy { it.clientName.trim() }
            .map { (client, list) ->
                val paid = list.filter { it.invoiceStatus == InvoiceStatus.PAID }.sumOf { it.totalCents }
                val outstanding = list.filter {
                    it.invoiceStatus == InvoiceStatus.SENT || it.invoiceStatus == InvoiceStatus.OVERDUE
                }.sumOf { it.totalCents }
                ClientBillingSummary(
                    clientName = client,
                    totalBilledCents = paid + outstanding,
                    paidCents = paid,
                    outstandingCents = outstanding,
                    invoiceCount = list.size
                )
            }
            .sortedByDescending { it.totalBilledCents }
    }

    fun computeSummary(
        invoices: List<Invoice>,
        expenses: List<Expense>,
        taxPayments: List<TaxPayment>,
        settings: TaxSettings,
        currentYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        currentMonthZeroBased: Int = Calendar.getInstance().get(Calendar.MONTH),
        filterByYear: Boolean = false
    ): TaxVaultSummary {
        val scopedInvoices = if (filterByYear) {
            invoices.filter { inv ->
                val y = yearOfMillis(inv.issueDateMillis)
                y == null || y == currentYear
            }
        } else {
            invoices
        }
        val scopedExpenses = if (filterByYear) {
            expenses.filter { exp ->
                val y = yearOfMillis(exp.dateMillis)
                y == null || y == currentYear
            }
        } else {
            expenses
        }

        var grossPaid = 0L
        var outstandingSent = 0L
        var overdue = 0L

        for (inv in scopedInvoices) {
            when (inv.invoiceStatus) {
                InvoiceStatus.PAID -> grossPaid += inv.totalCents
                InvoiceStatus.SENT -> outstandingSent += inv.totalCents
                InvoiceStatus.OVERDUE -> overdue += inv.totalCents
                InvoiceStatus.DRAFT -> Unit
            }
        }

        var deductible = 0L
        var nonDeductible = 0L
        val categoryTotals = linkedMapOf<ExpenseCategory, Long>()
        for (exp in scopedExpenses) {
            if (exp.deductible) {
                deductible += exp.amountCents
            } else {
                nonDeductible += exp.amountCents
            }
            val cat = exp.expenseCategory
            categoryTotals[cat] = (categoryTotals[cat] ?: 0L) + exp.amountCents
        }

        val netProfit = (grossPaid - deductible).coerceAtLeast(0L)
        val selfEmploymentTax = if (settings.includeSelfEmploymentTax && netProfit > 0L) {
            (netProfit * SELF_EMPLOYMENT_NET_EARNINGS_FACTOR * SELF_EMPLOYMENT_RATE).roundToLong()
        } else {
            0L
        }
        val taxableIncomeAfterSeDeduction = (netProfit - (selfEmploymentTax / 2L)).coerceAtLeast(0L)
        val incomeRate = settings.effectiveTaxRatePct.coerceIn(0L, 60L) / 100.0
        val incomeTax = (taxableIncomeAfterSeDeduction * incomeRate).roundToLong()
        val totalEstimatedTax = selfEmploymentTax + incomeTax

        val paymentsById = taxPayments.associateBy { it.id }
        val perQuarterEstimate = if (totalEstimatedTax > 0L) totalEstimatedTax / 4L else 0L
        val dueLabels = mapOf(
            1 to "Apr 15, $currentYear",
            2 to "Jun 15, $currentYear",
            3 to "Sep 15, $currentYear",
            4 to "Jan 15, ${currentYear + 1}"
        )

        val quarters = (1..4).map { q ->
            val qId = "$currentYear-Q$q"
            val payment = paymentsById[qId]
            QuarterTaxStatus(
                taxYear = currentYear,
                quarter = q,
                quarterId = qId,
                dueDateLabel = dueLabels[q] ?: "Q$q",
                estimatedQuarterTaxCents = perQuarterEstimate,
                paidAmountCents = payment?.paidAmountCents ?: 0L,
                settled = payment?.settled ?: false,
                notes = payment?.notes.orEmpty()
            )
        }

        val totalPaidQuarterly = quarters.filter { it.settled }.sumOf { it.paidAmountCents }
        val remainingReserve = (totalEstimatedTax - totalPaidQuarterly).coerceAtLeast(0L)
        val overpaidCredit = (totalPaidQuarterly - totalEstimatedTax).coerceAtLeast(0L)
        val safeToSpend = (netProfit - totalEstimatedTax).coerceAtLeast(0L)
        val combinedRate = if (netProfit > 0L) {
            (totalEstimatedTax.toDouble() / netProfit.toDouble()) * 100.0
        } else {
            settings.effectiveTaxRatePct.toDouble() + if (settings.includeSelfEmploymentTax) 14.1 else 0.0
        }
        val totalBilled = grossPaid + outstandingSent + overdue
        val collectionRatePct = if (totalBilled > 0L) {
            ((grossPaid.toDouble() / totalBilled.toDouble()) * 100.0).roundToLong().toInt().coerceIn(0, 100)
        } else {
            100
        }

        val currentQuarterIdx = (currentMonthZeroBased / 3) + 1
        val nextDue = quarters.firstOrNull { !it.settled && it.quarter >= currentQuarterIdx }
            ?: quarters.firstOrNull { !it.settled }
            ?: quarters.last()

        return TaxVaultSummary(
            grossPaidCents = grossPaid,
            outstandingSentCents = outstandingSent,
            overdueCents = overdue,
            deductibleExpensesCents = deductible,
            nonDeductibleExpensesCents = nonDeductible,
            netProfitCents = netProfit,
            selfEmploymentTaxCents = selfEmploymentTax,
            incomeTaxCents = incomeTax,
            totalEstimatedTaxCents = totalEstimatedTax,
            totalPaidQuarterlyCents = totalPaidQuarterly,
            remainingTaxReserveCents = remainingReserve,
            overpaidCreditCents = overpaidCredit,
            safeToSpendCents = safeToSpend,
            effectiveCombinedRatePct = combinedRate,
            collectionRatePct = collectionRatePct,
            categoryTotals = categoryTotals,
            quarters = quarters,
            nextDueQuarter = nextDue
        )
    }
}

object Formatters {
    fun formatCents(cents: Long, currencyCode: String = "USD"): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        try {
            formatter.currency = Currency.getInstance(currencyCode.uppercase(Locale.US))
        } catch (_: Exception) {
            formatter.currency = Currency.getInstance("USD")
        }
        return formatter.format(cents / 100.0)
    }

    fun formatDate(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatCompactDate(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("MMM dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatInvoiceNumber(prefix: String, number: Long): String {
        val cleanPrefix = prefix.trim().ifEmpty { "FOL" }.uppercase(Locale.US).take(10)
        return "$cleanPrefix-${number.toString().padStart(3, '0')}"
    }

    fun parseDollarsToCents(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("$", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 100_000_000.0) return null
        return (value * 100.0).roundToLong()
    }

    fun centsToEditableDollars(cents: Long): String {
        if (cents <= 0L) return ""
        val dollars = cents / 100.0
        return if (cents % 100L == 0L) {
            (cents / 100L).toString()
        } else {
            String.format(Locale.US, "%.2f", dollars)
        }
    }
}
