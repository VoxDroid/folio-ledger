package com.example

import com.example.data.model.Client
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringCadence
import com.example.data.model.TaxSettings
import com.example.data.model.TimeEntry
import com.example.data.model.UiState
import com.example.data.repository.LedgerRepository
import com.example.data.repository.TestLedgerRepository
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.export.TaxCsvExporter
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
class FolioBreakTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testUserId = "break_test_user"
    private val testUserEmail = "qa@atelier.studio"

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // --- 1. Integer Overflow & Monetary Boundary Break Tests ---

    @Test
    fun `lineTotalCents and computeInvoiceTotals never overflow Long on extreme inputs`() {
        val extremeLine = InvoiceLineItem(
            description = "Extreme",
            quantity = Long.MAX_VALUE,
            unitPriceCents = 10_000_000_000L
        )
        assertEquals(Long.MAX_VALUE, extremeLine.lineTotalCents)

        val negativeLine = InvoiceLineItem(
            description = "Negative",
            quantity = -10L,
            unitPriceCents = -5000L
        )
        assertEquals(0L, negativeLine.lineTotalCents)

        val totals = TaxCalculator.computeInvoiceTotals(
            lineItems = listOf(extremeLine, extremeLine),
            taxRatePct = 50L
        )
        assertTrue(totals.subtotalCents > 0L)
        assertTrue(totals.taxCents >= 0L)
        assertTrue(totals.totalCents >= totals.subtotalCents)
    }

    @Test
    fun `computeBillableCents handles zero, negative, sub-minute, and extreme durations safely`() {
        assertEquals(0L, TaxCalculator.computeBillableCents(-500L, 15_000L))
        assertEquals(0L, TaxCalculator.computeBillableCents(3600L, -100L))
        assertEquals(0L, TaxCalculator.computeBillableCents(0L, 0L))
        // 1 second @ $3600/hr = $1.00 = 100 cents
        assertEquals(100L, TaxCalculator.computeBillableCents(1L, 360_000L))
        // Extreme duration capped cleanly at MAX_MONETARY_CENTS without overflow
        val capped = TaxCalculator.computeBillableCents(Long.MAX_VALUE, 100_000_000L)
        assertTrue(capped in 0L..TaxCalculator.MAX_MONETARY_CENTS)
    }

    @Test
    fun `parseDollarsToCents rejects NaN, Infinity, negatives, and out-of-range values`() {
        assertNull(Formatters.parseDollarsToCents("NaN"))
        assertNull(Formatters.parseDollarsToCents("Infinity"))
        assertNull(Formatters.parseDollarsToCents("-Infinity"))
        assertNull(Formatters.parseDollarsToCents("-0.01"))
        assertNull(Formatters.parseDollarsToCents("100000001"))
        assertNull(Formatters.parseDollarsToCents("   "))
        assertEquals(0L, Formatters.parseDollarsToCents("0"))
        assertEquals(0L, Formatters.parseDollarsToCents("0.00"))
        assertEquals(123456789L, Formatters.parseDollarsToCents("$1,234,567.89"))
    }

    @Test
    fun `formatCents gracefully falls back on invalid currency codes`() {
        val formatted = Formatters.formatCents(12_345L, "ZZZ")
        assertTrue(formatted.contains("123.45"))
        val blankFormatted = Formatters.formatCents(5_000L, "")
        assertTrue(blankFormatted.contains("50.00"))
    }

    @Test
    fun `enum deserializers never throw on unknown or corrupt Firestore values`() {
        assertEquals(InvoiceStatus.DRAFT, InvoiceStatus.fromRaw(null))
        assertEquals(InvoiceStatus.DRAFT, InvoiceStatus.fromRaw(""))
        assertEquals(InvoiceStatus.DRAFT, InvoiceStatus.fromRaw("LEGACY_UNKNOWN"))

        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromRaw(null))
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromRaw("CRYPTO"))

        assertEquals(RecurringCadence.MONTHLY, RecurringCadence.fromRaw(null))
        assertEquals(RecurringCadence.MONTHLY, RecurringCadence.fromRaw("YEARLY"))
    }

    // --- 2. Tax Summary, Overdue Consistency & Year-Scoping Break Tests ---

    @Test
    fun `computeSummary aligns past-due SENT invoices into overdueCents and excludes undated rows when filterByYear is true`() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 15, 12, 0, 0) }.timeInMillis
        val day = 86_400_000L
        val invoices = listOf(
            Invoice(
                id = "sent_overdue",
                status = InvoiceStatus.SENT.name,
                issueDateMillis = now - 20 * day,
                dueDateMillis = now - 5 * day,
                totalCents = 150_000L
            ),
            Invoice(
                id = "sent_future",
                status = InvoiceStatus.SENT.name,
                issueDateMillis = now - 2 * day,
                dueDateMillis = now + 10 * day,
                totalCents = 80_000L
            ),
            Invoice(
                id = "undated_corrupt",
                status = InvoiceStatus.PAID.name,
                issueDateMillis = 0L,
                dueDateMillis = 0L,
                totalCents = 999_000L
            )
        )
        val expenses = listOf(
            Expense(id = "undated_exp", amountCents = 50_000L, dateMillis = 0L, deductible = true)
        )

        val summary = TaxCalculator.computeSummary(
            invoices = invoices,
            expenses = expenses,
            taxPayments = emptyList(),
            settings = TaxSettings(effectiveTaxRatePct = 22L),
            currentYear = 2026,
            currentMonthZeroBased = Calendar.JUNE,
            filterByYear = true,
            nowMillis = now
        )

        assertEquals(0L, summary.grossPaidCents)
        assertEquals(80_000L, summary.outstandingSentCents)
        assertEquals(150_000L, summary.overdueCents)
        assertEquals(0L, summary.deductibleExpensesCents)
    }

    @Test
    fun `computeSummary on completely empty ledger returns clean non-NaN defaults`() {
        val summary = TaxCalculator.computeSummary(
            invoices = emptyList(),
            expenses = emptyList(),
            taxPayments = emptyList(),
            settings = TaxSettings(),
            currentYear = 2026,
            currentMonthZeroBased = 0
        )
        assertEquals(0L, summary.grossPaidCents)
        assertEquals(0L, summary.netProfitCents)
        assertEquals(0L, summary.safeToSpendCents)
        assertEquals(100, summary.collectionRatePct)
        assertEquals(4, summary.quarters.size)
        assertEquals("2026-Q1", summary.nextDueQuarter.quarterId)
        assertTrue(summary.effectiveCombinedRatePct.isFinite())
    }

    @Test
    fun `convertTimeEntriesToLineItems caps at 25 items, filters zero duration, and enforces 160-char descriptions`() {
        val entries = (1..35).map { idx ->
            TimeEntry(
                id = "t_$idx",
                projectName = "Very Long Project Name ".repeat(10),
                description = "Detailed deliverables note ".repeat(10),
                durationSeconds = if (idx == 1) 0L else 1800L,
                hourlyRateCents = 10_000L,
                billableCents = 5_000L
            )
        }
        val lines = TaxCalculator.convertTimeEntriesToLineItems(entries, "USD")
        assertEquals(25, lines.size)
        assertTrue(lines.all { it.description.length <= 160 })
        assertTrue(lines.all { it.unitPriceCents == 5_000L })
    }

    @Test
    fun `computeClientSummaries excludes archived directory clients and prevents double counting`() {
        val clients = listOf(
            Client(id = "c1", name = "Active Studio", archived = false),
            Client(id = "c2", name = "Archived Studio", archived = true)
        )
        val invoices = listOf(
            Invoice(id = "i1", clientId = "c1", clientName = "Active Studio", status = InvoiceStatus.PAID.name, totalCents = 100_000L),
            Invoice(id = "i2", clientId = "", clientName = "active studio", status = InvoiceStatus.SENT.name, totalCents = 50_000L),
            Invoice(id = "i3", clientId = "c1", clientName = "Active Studio", status = InvoiceStatus.DRAFT.name, totalCents = 999_000L)
        )
        val summaries = TaxCalculator.computeClientSummaries(invoices, clients, emptyList())
        assertEquals(1, summaries.size)
        assertEquals("Active Studio", summaries[0].clientName)
        assertEquals(150_000L, summaries[0].totalBilledCents)
        assertEquals(100_000L, summaries[0].paidCents)
        assertEquals(50_000L, summaries[0].outstandingCents)
        assertEquals(2, summaries[0].invoiceCount)
    }

    // --- 3. CSV Injection & Export Sanitization Break Tests ---

    @Test
    fun `escapeCsv neutralizes all spreadsheet formula injection payloads including tabs and leading spaces`() {
        val payloads = listOf(
            "=CMD|' /C calc'!A0",
            "+SUM(1,2)",
            "-2+3",
            "@SUM(A1:A2)",
            "\t=HYPERLINK(\"http://evil.example\")",
            "   =1+1",
            "\r\n+1+1"
        )
        for (payload in payloads) {
            val escaped = TaxCsvExporter.escapeCsv(payload)
            val unquoted = escaped.removeSurrounding("\"")
            assertTrue("Expected formula prefix neutralization for [$payload], got [$escaped]", unquoted.startsWith("'"))
            assertFalse("No raw newlines allowed in CSV cell: [$escaped]", escaped.contains("\n") || escaped.contains("\r"))
            assertFalse("No raw tabs allowed in CSV cell: [$escaped]", escaped.contains("\t"))
        }
    }

    @Test
    fun `buildYearSummaryCsv excludes undated 0L records when filterYear is specified`() {
        val y2026 = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 10, 12, 0) }.timeInMillis
        val csv = TaxCsvExporter.buildYearSummaryCsv(
            invoices = listOf(
                Invoice(id = "ok", invoiceNumber = "FOL-200", clientName = "Valid", issueDateMillis = y2026, totalCents = 10_000L),
                Invoice(id = "bad", invoiceNumber = "FOL-000", clientName = "Undated", issueDateMillis = 0L, totalCents = 99_000L)
            ),
            expenses = listOf(
                Expense(id = "e_bad", merchant = "GhostExp", dateMillis = 0L, amountCents = 5_000L)
            ),
            currencyCode = "USD",
            filterYear = 2026
        )
        assertTrue(csv.contains("FOL-200"))
        assertFalse(csv.contains("FOL-000"))
        assertFalse(csv.contains("GhostExp"))
    }

    // --- 4. ViewModel Concurrency, State Machine & Validation Break Tests ---

    @Test
    fun `live timer state machine ignores invalid transitions and saves minimum 60s on quick stop`() = runTest(testDispatcher) {
        val repo = TestLedgerRepository(seedData = false, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // Calling pause/resume/stop while inactive must be safe no-ops
        vm.pauseTimer()
        vm.resumeTimer()
        vm.stopAndSaveTimer()
        assertFalse(vm.timerState.value.isActive)

        vm.startTimer(
            clientId = "",
            clientName = "Solo",
            projectName = "  ",
            description = "Quick check",
            hourlyRateCents = -500L // negative rate coerced to 0
        )
        assertTrue(vm.timerState.value.isActive)
        assertEquals("Studio Session", vm.timerState.value.projectName)
        assertEquals(0L, vm.timerState.value.hourlyRateCents)

        vm.pauseTimer()
        assertTrue(vm.timerState.value.isPaused)
        vm.resumeTimer()
        assertFalse(vm.timerState.value.isPaused)

        var saved = false
        vm.stopAndSaveTimer { saved = true }
        advanceUntilIdle()

        assertTrue(saved)
        assertFalse(vm.timerState.value.isActive)
        val data = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        assertEquals(1, data.timeEntries.size)
        assertEquals(60L, data.timeEntries.first().durationSeconds)
        collectJob.cancel()
    }

    @Test
    fun `double-tapping issueInvoiceFromTemplate while saving does not create duplicate invoices`() = runTest(testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val delegate = TestLedgerRepository(seedData = true, userId = testUserId)
        var saveInvoiceCallCount = 0
        val gatedRepo = object : LedgerRepository by delegate {
            override suspend fun saveInvoice(
                userId: String,
                existingInvoiceId: String?,
                clientId: String,
                invoiceNumber: String,
                clientName: String,
                clientEmail: String,
                status: InvoiceStatus,
                issueDateMillis: Long,
                dueDateMillis: Long,
                taxRatePct: Long,
                notes: String,
                lineItems: List<InvoiceLineItem>,
                incrementNextSequence: Boolean
            ): Result<String> {
                saveInvoiceCallCount++
                gate.await()
                return delegate.saveInvoice(
                    userId, existingInvoiceId, clientId, invoiceNumber, clientName,
                    clientEmail, status, issueDateMillis, dueDateMillis, taxRatePct,
                    notes, lineItems, incrementNextSequence
                )
            }
        }

        val vm = FolioViewModel(gatedRepo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        val data = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        val tpl = data.recurringTemplates.first()

        // Simulate rapid double-tap before first write completes
        vm.issueInvoiceFromTemplate(tpl, data.settings)
        vm.issueInvoiceFromTemplate(tpl, data.settings)
        testDispatcher.scheduler.runCurrent()

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, saveInvoiceCallCount)
        val updated = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        assertEquals(3, updated.invoices.size)
        collectJob.cancel()
    }

    @Test
    fun `logManualTimeEntry clamps extreme negative and huge minutes within Firestore rules bounds`() = runTest(testDispatcher) {
        val repo = TestLedgerRepository(seedData = false, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.logManualTimeEntry(
            existingEntryId = null,
            clientId = "",
            clientName = "",
            projectName = "Negative Test",
            description = "",
            durationMinutes = -999L,
            hourlyRateCents = 10_000L
        )
        advanceUntilIdle()

        vm.logManualTimeEntry(
            existingEntryId = null,
            clientId = "",
            clientName = "",
            projectName = "Huge Test",
            description = "",
            durationMinutes = 999_999L,
            hourlyRateCents = 10_000L
        )
        advanceUntilIdle()

        val data = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        val negEntry = data.timeEntries.first { it.projectName == "Negative Test" }
        val hugeEntry = data.timeEntries.first { it.projectName == "Huge Test" }
        assertEquals(60L, negEntry.durationSeconds)
        assertEquals(864_000L, hugeEntry.durationSeconds)
        assertTrue(hugeEntry.startedAtMillis > 0L)
        assertTrue(hugeEntry.endedAtMillis >= hugeEntry.startedAtMillis)
        collectJob.cancel()
    }

    @Test
    fun `saveInvoice exceeding 10B cents ceiling fails gracefully without incrementing sequence`() = runTest(testDispatcher) {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        val messages = mutableListOf<String>()
        val msgJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.messages.collect { messages.add(it) }
        }
        advanceUntilIdle()

        val before = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        var succeeded = false
        vm.saveInvoice(
            existingInvoiceId = null,
            clientId = "",
            invoiceNumber = "FOL-104",
            clientName = "Mega Corp",
            clientEmail = "",
            status = InvoiceStatus.SENT,
            issueDateMillis = System.currentTimeMillis(),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L,
            taxRatePct = 20L,
            notes = "",
            lineItems = listOf(InvoiceLineItem("Huge Contract", 10L, 5_000_000_000L)),
            onSuccess = { succeeded = true }
        )
        advanceUntilIdle()

        assertFalse(succeeded)
        val after = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        assertEquals(before.settings.nextInvoiceNumber, after.settings.nextInvoiceNumber)
        assertEquals(before.invoices.size, after.invoices.size)
        assertTrue(
            "Expected maximum amount error in messages, actual=$messages",
            messages.any { it.contains("maximum", ignoreCase = true) }
        )

        msgJob.cancel()
        collectJob.cancel()
    }

    @Test
    fun `saveTaxSettings rejects invalid currency codes and preserves existing valid settings`() = runTest(testDispatcher) {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        val messages = mutableListOf<String>()
        val msgJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.messages.collect { messages.add(it) }
        }
        advanceUntilIdle()

        vm.saveTaxSettings(
            businessName = "Atelier Solis",
            businessEmail = "studio@solis.design",
            businessAddress = "",
            currencyCode = "US",
            effectiveTaxRatePct = 22L,
            includeSelfEmploymentTax = true,
            invoicePrefix = "FOL",
            defaultHourlyRateCents = 15_000L
        )
        advanceUntilIdle()

        val data = (vm.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>).data
        assertEquals("USD", data.settings.currencyCode)
        assertTrue(
            "Expected 3-letter currency error in messages, actual=$messages",
            messages.any { it.contains("3 letters", ignoreCase = true) }
        )

        msgJob.cancel()
        collectJob.cancel()
    }

    @Test
    fun `partial failure when marking time entries billed surfaces clear warning message`() = runTest(testDispatcher) {
        val delegate = TestLedgerRepository(seedData = true, userId = testUserId)
        val partialFailRepo = object : LedgerRepository by delegate {
            override suspend fun markTimeEntriesBilled(
                userId: String,
                entryIds: List<String>,
                invoiceId: String
            ): Result<Unit> = Result.failure(IllegalStateException("Batch write offline"))
        }
        val vm = FolioViewModel(partialFailRepo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        val messages = mutableListOf<String>()
        val msgJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.messages.collect { messages.add(it) }
        }
        advanceUntilIdle()

        var created = false
        vm.saveInvoice(
            existingInvoiceId = null,
            clientId = "cli_1",
            invoiceNumber = "FOL-104",
            clientName = "Kino Publishing",
            clientEmail = "ap@kinopub.co",
            status = InvoiceStatus.SENT,
            issueDateMillis = System.currentTimeMillis(),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L,
            taxRatePct = 0L,
            notes = "",
            lineItems = listOf(InvoiceLineItem("Session", 1L, 35_000L)),
            markTimeEntryIdsBilled = listOf("time_1"),
            onSuccess = { created = true }
        )
        advanceUntilIdle()

        assertTrue(created)
        assertTrue(messages.any { it.contains("could not be marked billed", ignoreCase = true) })

        msgJob.cancel()
        collectJob.cancel()
    }
}
