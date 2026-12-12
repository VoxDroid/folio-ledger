package com.example

import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.export.TaxCsvExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaxCalculatorTest {

    @Test
    fun `computeInvoiceTotals calculates subtotal, tax, and grand total accurately in cents`() {
        val lines = listOf(
            InvoiceLineItem(description = "Design Sprint", quantity = 2L, unitPriceCents = 150000L),
            InvoiceLineItem(description = "Prototype", quantity = 1L, unitPriceCents = 50000L)
        )
        val totals = TaxCalculator.computeInvoiceTotals(lines, taxRatePct = 10L)
        assertEquals(350000L, totals.subtotalCents)
        assertEquals(35000L, totals.taxCents)
        assertEquals(385000L, totals.totalCents)
    }

    @Test
    fun `computeInvoiceTotals clamps tax rate to 0 to 50 percent`() {
        val lines = listOf(InvoiceLineItem("Audit", 1L, 100_00L))
        assertEquals(0L, TaxCalculator.computeInvoiceTotals(lines, taxRatePct = -5L).taxCents)
        assertEquals(50_00L, TaxCalculator.computeInvoiceTotals(lines, taxRatePct = 90L).taxCents)
    }

    @Test
    fun `computeSummary deducts expenses and settled quarters from tax reserve`() {
        val invoices = listOf(
            Invoice(id = "1", status = InvoiceStatus.PAID.name, totalCents = 1_000_000L),
            Invoice(id = "2", status = InvoiceStatus.SENT.name, totalCents = 250_000L),
            Invoice(id = "3", status = InvoiceStatus.OVERDUE.name, totalCents = 120_000L),
            Invoice(id = "4", status = InvoiceStatus.DRAFT.name, totalCents = 999_000L)
        )
        val expenses = listOf(
            Expense(id = "e1", category = ExpenseCategory.SOFTWARE.name, amountCents = 200_000L, deductible = true),
            Expense(id = "e2", category = ExpenseCategory.MEALS.name, amountCents = 50_000L, deductible = false)
        )
        val settings = TaxSettings(effectiveTaxRatePct = 20L, includeSelfEmploymentTax = true)
        val payments = listOf(
            TaxPayment(id = "2026-Q1", taxYear = 2026L, quarter = 1L, paidAmountCents = 100_000L, settled = true)
        )

        val summary = TaxCalculator.computeSummary(
            invoices = invoices,
            expenses = expenses,
            taxPayments = payments,
            settings = settings,
            currentYear = 2026,
            currentMonthZeroBased = 4
        )

        assertEquals(1_000_000L, summary.grossPaidCents)
        assertEquals(250_000L, summary.outstandingSentCents)
        assertEquals(120_000L, summary.overdueCents)
        assertEquals(200_000L, summary.deductibleExpensesCents)
        assertEquals(50_000L, summary.nonDeductibleExpensesCents)
        assertEquals(800_000L, summary.netProfitCents)
        assertEquals(100_000L, summary.totalPaidQuarterlyCents)
        assertEquals(summary.totalEstimatedTaxCents - 100_000L, summary.remainingTaxReserveCents)
        assertTrue(summary.quarters[0].settled)
        assertFalse(summary.quarters[1].settled)
        assertEquals("2026-Q2", summary.nextDueQuarter.quarterId)
    }

    @Test
    fun `computeSummary clamps net profit and taxes at zero when deductions exceed revenue`() {
        val summary = TaxCalculator.computeSummary(
            invoices = listOf(Invoice(id = "1", status = InvoiceStatus.PAID.name, totalCents = 50_000L)),
            expenses = listOf(Expense(id = "e1", amountCents = 120_000L, deductible = true)),
            taxPayments = emptyList(),
            settings = TaxSettings(effectiveTaxRatePct = 25L, includeSelfEmploymentTax = true),
            currentYear = 2026,
            currentMonthZeroBased = 0
        )

        assertEquals(0L, summary.netProfitCents)
        assertEquals(0L, summary.selfEmploymentTaxCents)
        assertEquals(0L, summary.incomeTaxCents)
        assertEquals(0L, summary.totalEstimatedTaxCents)
        assertEquals(0L, summary.safeToSpendCents)
    }

    @Test
    fun `computeSummary omits self employment tax when disabled`() {
        val summary = TaxCalculator.computeSummary(
            invoices = listOf(Invoice(id = "1", status = InvoiceStatus.PAID.name, totalCents = 1_000_000L)),
            expenses = emptyList(),
            taxPayments = emptyList(),
            settings = TaxSettings(effectiveTaxRatePct = 20L, includeSelfEmploymentTax = false),
            currentYear = 2026,
            currentMonthZeroBased = 0
        )

        assertEquals(0L, summary.selfEmploymentTaxCents)
        assertEquals(200_000L, summary.incomeTaxCents)
        assertEquals(200_000L, summary.totalEstimatedTaxCents)
        assertEquals(800_000L, summary.safeToSpendCents)
    }

    @Test
    fun `parseDollarsToCents and formatters handle valid and invalid inputs safely`() {
        assertEquals(125050L, Formatters.parseDollarsToCents("$1,250.50"))
        assertEquals(9900L, Formatters.parseDollarsToCents("99"))
        assertNull(Formatters.parseDollarsToCents(""))
        assertNull(Formatters.parseDollarsToCents("-10"))
        assertNull(Formatters.parseDollarsToCents("abc"))
        assertEquals("FOL-105", Formatters.formatInvoiceNumber("fol", 105L))
        assertEquals("12.50", Formatters.centsToEditableDollars(1250L))
        assertEquals("50", Formatters.centsToEditableDollars(5000L))
        assertEquals("$6,400.00", Formatters.formatCents(640000L, "USD"))
    }

    @Test
    fun `tax csv exporter formats large amounts without extra commas and escapes special values`() {
        val csv = TaxCsvExporter.buildYearSummaryCsv(
            invoices = listOf(
                Invoice(
                    id = "inv1",
                    invoiceNumber = "FOL-101",
                    clientName = "Acme, Inc.",
                    status = InvoiceStatus.PAID.name,
                    issueDateMillis = 1_760_000_000_000L,
                    subtotalCents = 6400_00L,
                    taxCents = 0L,
                    totalCents = 6400_00L,
                    notes = "=SUM(A1:A2)"
                )
            ),
            expenses = listOf(
                Expense(
                    id = "exp1",
                    merchant = "Studio \"North\"",
                    category = ExpenseCategory.STUDIO.name,
                    amountCents = 1240_50L,
                    dateMillis = 1_760_000_000_000L,
                    deductible = true,
                    notes = "Line1\nLine2"
                )
            ),
            currencyCode = "USD"
        )

        val lines = csv.trim().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[1].contains("\"Acme, Inc.\""))
        assertTrue(lines[1].contains(",6400.00,0.00,6400.00,USD,"))
        assertTrue(lines[1].contains("'=SUM(A1:A2)"))
        assertTrue(lines[2].contains("\"Studio \"\"North\"\" (STUDIO)\""))
        assertTrue(lines[2].contains(",1240.50,0.00,1240.50,USD,Line1 Line2"))
    }

    @Test
    fun `isInvoiceEffectivelyOverdue detects past-due SENT invoices while ignoring PAID and DRAFT`() {
        val now = 1_760_000_000_000L
        val pastDue = now - 86_400_000L
        val futureDue = now + 86_400_000L

        assertTrue(TaxCalculator.isInvoiceEffectivelyOverdue(Invoice(status = InvoiceStatus.OVERDUE.name, dueDateMillis = futureDue), now))
        assertTrue(TaxCalculator.isInvoiceEffectivelyOverdue(Invoice(status = InvoiceStatus.SENT.name, dueDateMillis = pastDue), now))
        assertFalse(TaxCalculator.isInvoiceEffectivelyOverdue(Invoice(status = InvoiceStatus.SENT.name, dueDateMillis = futureDue), now))
        assertFalse(TaxCalculator.isInvoiceEffectivelyOverdue(Invoice(status = InvoiceStatus.PAID.name, dueDateMillis = pastDue), now))
        assertFalse(TaxCalculator.isInvoiceEffectivelyOverdue(Invoice(status = InvoiceStatus.DRAFT.name, dueDateMillis = pastDue), now))
    }

    @Test
    fun `computeClientSummaries aggregates paid and open balances and excludes drafts`() {
        val clients = TaxCalculator.computeClientSummaries(
            listOf(
                Invoice(id = "1", clientName = "Meridian", status = InvoiceStatus.PAID.name, totalCents = 400_000L),
                Invoice(id = "2", clientName = "Meridian", status = InvoiceStatus.SENT.name, totalCents = 150_000L),
                Invoice(id = "3", clientName = "Kino Labs", status = InvoiceStatus.OVERDUE.name, totalCents = 900_000L),
                Invoice(id = "4", clientName = "Draft Client", status = InvoiceStatus.DRAFT.name, totalCents = 500_000L)
            )
        )

        assertEquals(2, clients.size)
        assertEquals("Kino Labs", clients[0].clientName)
        assertEquals(900_000L, clients[0].outstandingCents)
        assertEquals("Meridian", clients[1].clientName)
        assertEquals(550_000L, clients[1].totalBilledCents)
        assertEquals(400_000L, clients[1].paidCents)
        assertEquals(150_000L, clients[1].outstandingCents)
        assertEquals(2, clients[1].invoiceCount)
    }

    @Test
    fun `computeSummary scopes by year, computes collection rate, and tracks overpaid credit`() {
        val jan2025 = java.util.Calendar.getInstance().apply { set(2025, 0, 15, 12, 0) }.timeInMillis
        val mar2026 = java.util.Calendar.getInstance().apply { set(2026, 2, 10, 12, 0) }.timeInMillis

        val invoices = listOf(
            Invoice(id = "old", status = InvoiceStatus.PAID.name, issueDateMillis = jan2025, totalCents = 500_000L),
            Invoice(id = "cur1", status = InvoiceStatus.PAID.name, issueDateMillis = mar2026, totalCents = 300_000L),
            Invoice(id = "cur2", status = InvoiceStatus.SENT.name, issueDateMillis = mar2026, totalCents = 100_000L)
        )
        val expenses = listOf(
            Expense(id = "eOld", amountCents = 50_000L, dateMillis = jan2025, deductible = true),
            Expense(id = "eCur", amountCents = 100_000L, dateMillis = mar2026, deductible = true)
        )
        val payments = listOf(
            TaxPayment(id = "2026-Q1", taxYear = 2026L, quarter = 1L, paidAmountCents = 120_000L, settled = true)
        )
        val settings = TaxSettings(effectiveTaxRatePct = 20L, includeSelfEmploymentTax = false)

        val years = TaxCalculator.availableTaxYears(invoices, expenses, baseYear = 2026)
        assertEquals(listOf(2026, 2025), years)

        val summary2026 = TaxCalculator.computeSummary(
            invoices = invoices,
            expenses = expenses,
            taxPayments = payments,
            settings = settings,
            currentYear = 2026,
            currentMonthZeroBased = 2,
            filterByYear = true
        )

        // Net 2026 profit = 300k - 100k = 200k; 20% tax = 40k; paid = 120k -> 0 reserve + 80k credit
        assertEquals(300_000L, summary2026.grossPaidCents)
        assertEquals(100_000L, summary2026.deductibleExpensesCents)
        assertEquals(200_000L, summary2026.netProfitCents)
        assertEquals(40_000L, summary2026.totalEstimatedTaxCents)
        assertEquals(0L, summary2026.remainingTaxReserveCents)
        assertEquals(80_000L, summary2026.overpaidCreditCents)
        assertEquals(75, summary2026.collectionRatePct)
    }

    @Test
    fun `tax csv exporter scopes records to filterYear when provided`() {
        val y2025 = java.util.Calendar.getInstance().apply { set(2025, 5, 1, 12, 0) }.timeInMillis
        val y2026 = java.util.Calendar.getInstance().apply { set(2026, 5, 1, 12, 0) }.timeInMillis

        val csv = TaxCsvExporter.buildYearSummaryCsv(
            invoices = listOf(
                Invoice(id = "1", invoiceNumber = "FOL-099", clientName = "Old Client", issueDateMillis = y2025, totalCents = 100_00L),
                Invoice(id = "2", invoiceNumber = "FOL-105", clientName = "New Client", issueDateMillis = y2026, totalCents = 200_00L)
            ),
            expenses = listOf(
                Expense(id = "e1", merchant = "Old Exp", dateMillis = y2025, amountCents = 50_00L),
                Expense(id = "e2", merchant = "New Exp", dateMillis = y2026, amountCents = 80_00L)
            ),
            currencyCode = "USD",
            filterYear = 2026
        )

        val lines = csv.trim().lines()
        assertEquals(3, lines.size)
        assertTrue(lines[1].contains("FOL-105"))
        assertTrue(lines[2].contains("New Exp"))
        assertFalse(csv.contains("Old Client"))
        assertFalse(csv.contains("Old Exp"))
    }

    @Test
    fun `computeBillableCents and convertTimeEntriesToLineItems convert tracked sessions accurately`() {
        // 1.5 hours @ $160/hr = $240.00 (24,000 cents)
        assertEquals(24_000L, TaxCalculator.computeBillableCents(5400L, 16_000L))
        assertEquals(0L, TaxCalculator.computeBillableCents(0L, 16_000L))

        val entries = listOf(
            com.example.data.model.TimeEntry(
                id = "t1",
                projectName = "Brand Guidelines",
                description = "Color system",
                durationSeconds = 5400L,
                hourlyRateCents = 16_000L,
                billableCents = 24_000L
            )
        )
        val lines = TaxCalculator.convertTimeEntriesToLineItems(entries, "USD")
        assertEquals(1, lines.size)
        assertTrue(lines[0].description.contains("Brand Guidelines"))
        assertTrue(lines[0].description.contains("1h 30m"))
        assertEquals(24_000L, lines[0].unitPriceCents)
    }

    @Test
    fun `advanceRecurringDate advances correctly across all cadences`() {
        val base = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JANUARY, 15, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val weekly = java.util.Calendar.getInstance().apply {
            timeInMillis = TaxCalculator.advanceRecurringDate(base, com.example.data.model.RecurringCadence.WEEKLY)
        }
        assertEquals(22, weekly.get(java.util.Calendar.DAY_OF_MONTH))

        val monthly = java.util.Calendar.getInstance().apply {
            timeInMillis = TaxCalculator.advanceRecurringDate(base, com.example.data.model.RecurringCadence.MONTHLY)
        }
        assertEquals(java.util.Calendar.FEBRUARY, monthly.get(java.util.Calendar.MONTH))

        val quarterly = java.util.Calendar.getInstance().apply {
            timeInMillis = TaxCalculator.advanceRecurringDate(base, com.example.data.model.RecurringCadence.QUARTERLY)
        }
        assertEquals(java.util.Calendar.APRIL, quarterly.get(java.util.Calendar.MONTH))
    }

    @Test
    fun `computeReminderCandidates selects overdue and due-soon invoices and builds reminder message`() {
        val now = 1_760_000_000_000L
        val day = 86_400_000L
        val invoices = listOf(
            Invoice(id = "paid", status = InvoiceStatus.PAID.name, dueDateMillis = now - 3 * day),
            Invoice(id = "overdue", invoiceNumber = "FOL-201", clientName = "Kino", status = InvoiceStatus.SENT.name, dueDateMillis = now - 2 * day, totalCents = 150_000L),
            Invoice(id = "soon", invoiceNumber = "FOL-202", clientName = "Solis", status = InvoiceStatus.SENT.name, dueDateMillis = now + 3 * day, totalCents = 90_000L),
            Invoice(id = "far", invoiceNumber = "FOL-203", clientName = "Later", status = InvoiceStatus.SENT.name, dueDateMillis = now + 20 * day, totalCents = 50_000L)
        )
        val candidates = TaxCalculator.computeReminderCandidates(invoices, nowMillis = now)
        assertEquals(listOf("overdue", "soon"), candidates.map { it.id })

        val msg = TaxCalculator.buildReminderMessage(candidates.first(), "Atelier Solis", "USD", nowMillis = now)
        assertTrue(msg.contains("FOL-201"))
        assertTrue(msg.contains("Kino"))
        assertTrue(msg.contains("Atelier Solis"))
    }
}
