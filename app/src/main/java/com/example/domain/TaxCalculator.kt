package com.example.domain

import com.example.data.model.Client
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringCadence
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.data.model.TimeEntry
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Currency
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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
    val clientId: String,
    val clientName: String,
    val clientEmail: String,
    val company: String,
    val defaultHourlyRateCents: Long,
    val totalBilledCents: Long,
    val paidCents: Long,
    val outstandingCents: Long,
    val unbilledSeconds: Long,
    val unbilledCents: Long,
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
    const val MAX_MONETARY_CENTS = 10_000_000_000L
    private const val SELF_EMPLOYMENT_NET_EARNINGS_FACTOR = 0.9235
    private const val SELF_EMPLOYMENT_RATE = 0.153
    private const val MILLIS_PER_DAY = 86_400_000L

    private fun saturatingAdd(a: Long, b: Long): Long {
        if (b > 0L && a > Long.MAX_VALUE - b) return Long.MAX_VALUE
        if (b < 0L && a < Long.MIN_VALUE - b) return Long.MIN_VALUE
        return a + b
    }

    fun computeInvoiceTotals(
        lineItems: List<InvoiceLineItem>,
        taxRatePct: Long
    ): InvoiceTotals {
        var subtotal = 0L
        for (item in lineItems) {
            subtotal = saturatingAdd(subtotal, item.lineTotalCents.coerceAtLeast(0L))
        }
        val clampedRate = taxRatePct.coerceIn(0L, 50L)
        val tax = ((subtotal.toDouble() * clampedRate.toDouble()) / 100.0).roundToLong()
            .coerceAtLeast(0L)
        val total = saturatingAdd(subtotal, tax)
        return InvoiceTotals(
            subtotalCents = subtotal,
            taxCents = tax,
            totalCents = total
        )
    }

    fun computeBillableCents(durationSeconds: Long, hourlyRateCents: Long): Long {
        val safeSeconds = durationSeconds.coerceAtLeast(0L)
        val safeRate = hourlyRateCents.coerceAtLeast(0L)
        if (safeSeconds == 0L || safeRate == 0L) return 0L
        val raw = (safeSeconds.toDouble() / 3600.0) * safeRate.toDouble()
        if (!raw.isFinite() || raw < 0.0) return 0L
        return raw.roundToLong().coerceIn(0L, MAX_MONETARY_CENTS)
    }

    fun convertTimeEntriesToLineItems(
        entries: List<TimeEntry>,
        currencyCode: String = "USD"
    ): List<InvoiceLineItem> {
        return entries
            .filter { it.durationSeconds > 0L }
            .take(25)
            .map { entry ->
                val durationLabel = Formatters.formatCompactDuration(entry.durationSeconds)
                val rateLabel = Formatters.formatCents(entry.hourlyRateCents, currencyCode)
                val detail = entry.description.trim()
                val title = buildString {
                    append(entry.projectName.ifBlank { "Studio Session" })
                    if (detail.isNotEmpty()) {
                        append(" — ")
                        append(detail)
                    }
                    append(" (")
                    append(durationLabel)
                    if (entry.hourlyRateCents > 0L) {
                        append(" @ ")
                        append(rateLabel)
                        append("/hr")
                    }
                    append(")")
                }.take(160)
                val amount = if (entry.billableCents > 0L) {
                    entry.billableCents
                } else {
                    computeBillableCents(entry.durationSeconds, entry.hourlyRateCents)
                }
                InvoiceLineItem(
                    description = title,
                    quantity = 1L,
                    unitPriceCents = amount
                )
            }
    }

    fun advanceRecurringDate(fromMillis: Long, cadence: RecurringCadence): Long {
        val base = if (fromMillis > 0L) fromMillis else System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = base }
        when (cadence) {
            RecurringCadence.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            RecurringCadence.BIWEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 14)
            RecurringCadence.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurringCadence.QUARTERLY -> cal.add(Calendar.MONTH, 3)
        }
        return cal.timeInMillis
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

    fun computeReminderCandidates(
        invoices: List<Invoice>,
        nowMillis: Long = System.currentTimeMillis(),
        upcomingWindowDays: Int = 5
    ): List<Invoice> {
        val windowEnd = nowMillis + upcomingWindowDays * MILLIS_PER_DAY
        return invoices
            .filter { inv ->
                val status = inv.invoiceStatus
                (status == InvoiceStatus.OVERDUE) ||
                    (status == InvoiceStatus.SENT && inv.dueDateMillis > 0L && inv.dueDateMillis <= windowEnd)
            }
            .sortedBy { it.dueDateMillis }
    }

    fun buildReminderMessage(
        invoice: Invoice,
        studioName: String,
        currencyCode: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val amount = Formatters.formatCents(invoice.totalCents, currencyCode)
        val dueDate = Formatters.formatDate(invoice.dueDateMillis)
        val sender = studioName.ifBlank { "Studio" }
        val overdue = isInvoiceEffectivelyOverdue(invoice, nowMillis)
        return if (overdue) {
            "Hi ${invoice.clientName},\n\nFriendly follow-up regarding invoice ${invoice.invoiceNumber} for $amount, which was due on $dueDate. Please let me know if you need the PDF resent or have any questions.\n\nWarmly,\n$sender"
        } else {
            "Hi ${invoice.clientName},\n\nQuick reminder that invoice ${invoice.invoiceNumber} for $amount is coming due on $dueDate. Thank you as always!\n\nWarmly,\n$sender"
        }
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

    fun computeClientSummaries(
        invoices: List<Invoice>,
        clients: List<Client> = emptyList(),
        timeEntries: List<TimeEntry> = emptyList()
    ): List<ClientBillingSummary> {
        val summaries = mutableListOf<ClientBillingSummary>()
        val matchedInvoiceIds = mutableSetOf<String>()
        val matchedTimeIds = mutableSetOf<String>()

        for (client in clients.filter { !it.archived }) {
            val clientInvoices = invoices.filter { inv ->
                inv.invoiceStatus != InvoiceStatus.DRAFT && (
                    (inv.clientId.isNotBlank() && inv.clientId == client.id) ||
                        (inv.clientId.isBlank() && inv.clientName.equals(client.name, ignoreCase = true))
                    )
            }
            clientInvoices.forEach { matchedInvoiceIds.add(it.id) }

            val unbilledLogs = timeEntries.filter { entry ->
                !entry.billed && (
                    (entry.clientId.isNotBlank() && entry.clientId == client.id) ||
                        (entry.clientId.isBlank() && entry.clientName.equals(client.name, ignoreCase = true))
                    )
            }
            unbilledLogs.forEach { matchedTimeIds.add(it.id) }

            val paid = clientInvoices.filter { it.invoiceStatus == InvoiceStatus.PAID }.sumOf { it.totalCents }
            val outstanding = clientInvoices.filter {
                it.invoiceStatus == InvoiceStatus.SENT || it.invoiceStatus == InvoiceStatus.OVERDUE
            }.sumOf { it.totalCents }

            summaries.add(
                ClientBillingSummary(
                    clientId = client.id,
                    clientName = client.name,
                    clientEmail = client.email,
                    company = client.company,
                    defaultHourlyRateCents = client.defaultHourlyRateCents,
                    totalBilledCents = paid + outstanding,
                    paidCents = paid,
                    outstandingCents = outstanding,
                    unbilledSeconds = unbilledLogs.sumOf { it.durationSeconds },
                    unbilledCents = unbilledLogs.sumOf { it.billableCents },
                    invoiceCount = clientInvoices.size
                )
            )
        }

        // Also include ad-hoc clients that appear on invoices but aren't saved in the directory yet
        invoices
            .filter { it.invoiceStatus != InvoiceStatus.DRAFT && it.clientName.isNotBlank() && it.id !in matchedInvoiceIds }
            .groupBy { it.clientName.trim() }
            .forEach { (clientName, list) ->
                val paid = list.filter { it.invoiceStatus == InvoiceStatus.PAID }.sumOf { it.totalCents }
                val outstanding = list.filter {
                    it.invoiceStatus == InvoiceStatus.SENT || it.invoiceStatus == InvoiceStatus.OVERDUE
                }.sumOf { it.totalCents }
                val unbilledLogs = timeEntries.filter {
                    !it.billed && it.id !in matchedTimeIds && it.clientName.equals(clientName, ignoreCase = true)
                }
                summaries.add(
                    ClientBillingSummary(
                        clientId = "",
                        clientName = clientName,
                        clientEmail = list.firstOrNull { it.clientEmail.isNotBlank() }?.clientEmail.orEmpty(),
                        company = "",
                        defaultHourlyRateCents = 0L,
                        totalBilledCents = paid + outstanding,
                        paidCents = paid,
                        outstandingCents = outstanding,
                        unbilledSeconds = unbilledLogs.sumOf { it.durationSeconds },
                        unbilledCents = unbilledLogs.sumOf { it.billableCents },
                        invoiceCount = list.size
                    )
                )
            }

        return summaries.sortedWith(
            compareByDescending<ClientBillingSummary> { it.totalBilledCents + it.unbilledCents }
                .thenBy { it.clientName.lowercase(Locale.US) }
        )
    }

    fun computeSummary(
        invoices: List<Invoice>,
        expenses: List<Expense>,
        taxPayments: List<TaxPayment>,
        settings: TaxSettings,
        currentYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        currentMonthZeroBased: Int = Calendar.getInstance().get(Calendar.MONTH),
        filterByYear: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): TaxVaultSummary {
        val scopedInvoices = if (filterByYear) {
            invoices.filter { inv ->
                yearOfMillis(inv.issueDateMillis) == currentYear
            }
        } else {
            invoices
        }
        val scopedExpenses = if (filterByYear) {
            expenses.filter { exp ->
                yearOfMillis(exp.dateMillis) == currentYear
            }
        } else {
            expenses
        }

        var grossPaid = 0L
        var outstandingSent = 0L
        var overdue = 0L

        for (inv in scopedInvoices) {
            val safeTotal = inv.totalCents.coerceAtLeast(0L)
            when {
                inv.invoiceStatus == InvoiceStatus.PAID -> grossPaid = saturatingAdd(grossPaid, safeTotal)
                isInvoiceEffectivelyOverdue(inv, nowMillis) -> overdue = saturatingAdd(overdue, safeTotal)
                inv.invoiceStatus == InvoiceStatus.SENT -> outstandingSent = saturatingAdd(outstandingSent, safeTotal)
                else -> Unit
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

    fun formatDurationClock(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val hours = clamped / 3600L
        val minutes = (clamped % 3600L) / 60L
        val seconds = clamped % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatCompactDuration(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val hours = clamped / 3600L
        val minutes = (clamped % 3600L) / 60L
        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            minutes > 0L -> "${minutes}m"
            else -> "${clamped}s"
        }
    }

    fun formatRelativeDue(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (dueMillis <= 0L) return "No due date"
        val diffDays = ((dueMillis - nowMillis) / 86_400_000.0).roundToLong()
        return when {
            diffDays < 0L -> "${abs(diffDays)}d overdue"
            diffDays == 0L -> "Due today"
            diffDays == 1L -> "Due tomorrow"
            else -> "Due in ${diffDays}d"
        }
    }

    fun formatRelativePast(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return "Never"
        val diffDays = ((nowMillis - millis) / 86_400_000.0).roundToLong()
        return when {
            diffDays <= 0L -> "Today"
            diffDays == 1L -> "Yesterday"
            else -> "${diffDays}d ago"
        }
    }

    fun parseDollarsToCents(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("$", "")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < 0.0 || value > 100_000_000.0) return null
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
