package com.example

import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringCadence
import com.example.data.model.UiState
import com.example.data.repository.LedgerRepository
import com.example.data.repository.TestLedgerRepository
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FolioFeatureFlowTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testUserId = "test_user"
    private val testUserEmail = "studio@solis.design"

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun collectReadyData(viewModel: FolioViewModel): FolioDashboardData {
        val state = viewModel.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>
        return state.data
    }

    @Test
    fun `seeded studio ledger loads clients, invoices, recurring templates, time logs, and tax summary`() = runTest {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        val data = collectReadyData(vm)

        assertEquals(2, data.clients.size)
        assertEquals(2, data.invoices.size)
        assertEquals(1, data.recurringTemplates.size)
        assertEquals(1, data.unbilledTimeEntries.size)
        assertEquals(2, data.expenses.size)
        assertEquals(450_000L, data.summary.grossPaidCents)
        assertEquals(0L, data.summary.outstandingSentCents)
        assertEquals(220_000L, data.summary.overdueCents)
        assertEquals(49_500L, data.summary.deductibleExpensesCents)
        assertEquals(35_000L, data.summary.totalPaidQuarterlyCents)
        assertEquals(1, data.reminderCandidates.size)
        assertEquals(320_000L, data.monthlyRecurringRunRateCents)
        assertTrue(data.summary.quarters[0].settled)
        collectJob.cancel()
    }

    @Test
    fun `clients hub CRUD and unlocked invoice lifecycle work end to end`() = runTest {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()

        var createdClientId = ""
        vm.saveClient(
            existingClientId = null,
            name = "Atelier Vernier",
            email = "ap@vernier.co",
            company = "Vernier Editions",
            phone = "+1 555 0199",
            address = "12 Bond St",
            defaultHourlyRateCents = 19_000L,
            notes = "Net 14",
            onSuccess = { createdClientId = it }
        )
        advanceUntilIdle()
        assertTrue(createdClientId.isNotBlank())

        var invoiceCreated = false
        vm.saveInvoice(
            existingInvoiceId = null,
            clientId = createdClientId,
            invoiceNumber = "FOL-104",
            clientName = "Atelier Vernier",
            clientEmail = "ap@vernier.co",
            status = InvoiceStatus.SENT,
            issueDateMillis = System.currentTimeMillis(),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L * 14,
            taxRatePct = 10L,
            notes = "Editorial sprint",
            lineItems = listOf(InvoiceLineItem("Sprint", 2L, 100_000L)),
            onSuccess = { invoiceCreated = true }
        )
        advanceUntilIdle()

        assertTrue(invoiceCreated)
        var data = collectReadyData(vm)
        assertEquals(3, data.clients.size)
        assertEquals(3, data.invoices.size)
        assertEquals(105L, data.settings.nextInvoiceNumber)

        val addedInv = data.invoices.first { it.invoiceNumber == "FOL-104" }
        vm.updateInvoiceStatus(addedInv.id, InvoiceStatus.PAID)
        advanceUntilIdle()
        data = collectReadyData(vm)
        assertEquals(450_000L + 220_000L, data.summary.grossPaidCents)

        var deleted = false
        vm.deleteInvoice(addedInv.id) { deleted = true }
        advanceUntilIdle()
        assertTrue(deleted)
        data = collectReadyData(vm)
        assertEquals(2, data.invoices.size)
        collectJob.cancel()
    }

    @Test
    fun `manual time logging and converting unbilled time entries marks sessions billed`() = runTest {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        var logged = false
        vm.logManualTimeEntry(
            existingEntryId = null,
            clientId = "cli_1",
            clientName = "Kino Publishing",
            projectName = "Type Specimen",
            description = "Grid studies",
            durationMinutes = 90L,
            hourlyRateCents = 17_500L,
            onSuccess = { logged = true }
        )
        advanceUntilIdle()
        assertTrue(logged)

        var data = collectReadyData(vm)
        assertEquals(2, data.unbilledTimeEntries.size)

        val toBill = data.unbilledTimeEntries.map { it.id }
        var converted = false
        vm.saveInvoice(
            existingInvoiceId = null,
            clientId = "cli_1",
            invoiceNumber = "FOL-104",
            clientName = "Kino Publishing",
            clientEmail = "ap@kinopub.co",
            status = InvoiceStatus.SENT,
            issueDateMillis = System.currentTimeMillis(),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L * 14,
            taxRatePct = 0L,
            notes = "Time billing",
            lineItems = listOf(InvoiceLineItem("Tracked hours", 1L, data.unbilledCents)),
            markTimeEntryIdsBilled = toBill,
            onSuccess = { converted = true }
        )
        advanceUntilIdle()
        assertTrue(converted)

        data = collectReadyData(vm)
        assertEquals(0, data.unbilledTimeEntries.size)
        assertTrue(data.timeEntries.all { it.billed && it.invoiceId.isNotBlank() })
        collectJob.cancel()
    }

    @Test
    fun `recurring template creation, pause toggle, and issuing invoice advance schedule`() = runTest {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        var data = collectReadyData(vm)
        val tpl = data.recurringTemplates.first()
        val originalNextDate = tpl.nextIssueDateMillis

        var issued = false
        vm.issueInvoiceFromTemplate(tpl, data.settings) { issued = true }
        advanceUntilIdle()
        assertTrue(issued)

        data = collectReadyData(vm)
        assertEquals(3, data.invoices.size)
        assertEquals(105L, data.settings.nextInvoiceNumber)
        val updatedTpl = data.recurringTemplates.first { it.id == tpl.id }
        assertTrue(updatedTpl.nextIssueDateMillis > originalNextDate)
        assertTrue(updatedTpl.lastIssuedMillis > 0L)

        vm.toggleRecurringTemplateActive(updatedTpl)
        advanceUntilIdle()
        data = collectReadyData(vm)
        assertFalse(data.recurringTemplates.first { it.id == tpl.id }.active)
        assertEquals(0, data.activeRecurringCount)

        // Create a second recurring template
        var createdTpl = false
        vm.saveRecurringTemplate(
            existingTemplateId = null,
            title = "Quarterly Brand Audit",
            clientId = "cli_1",
            clientName = "Kino Publishing",
            clientEmail = "ap@kinopub.co",
            cadence = RecurringCadence.QUARTERLY,
            nextIssueDateMillis = System.currentTimeMillis() + 86_400_000L * 10,
            dueInDays = 14L,
            taxRatePct = 0L,
            notes = "Quarterly retainer",
            lineItems = listOf(InvoiceLineItem("Quarterly Audit", 1L, 300_000L)),
            onSuccess = { createdTpl = true }
        )
        advanceUntilIdle()
        assertTrue(createdTpl)
        data = collectReadyData(vm)
        assertEquals(2, data.recurringTemplates.size)
        assertEquals(1, data.activeRecurringCount)
        assertEquals(100_000L, data.monthlyRecurringRunRateCents)
        collectJob.cancel()
    }

    @Test
    fun `expense creation, tax vault rate changes, and quarter settlement work end to end`() = runTest {
        val repo = TestLedgerRepository(seedData = true, userId = testUserId)
        val vm = FolioViewModel(repo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        repo.saveExpense(
            userId = testUserId,
            existingExpenseId = null,
            merchant = "Client Dinner",
            category = ExpenseCategory.MEALS,
            amountCents = 15_000L,
            dateMillis = System.currentTimeMillis(),
            deductible = false,
            receiptLocalPath = "",
            notes = "Personal"
        )
        advanceUntilIdle()
        var data = collectReadyData(vm)
        assertEquals(3, data.expenses.size)
        assertEquals(49_500L, data.summary.deductibleExpensesCents)
        assertEquals(15_000L, data.summary.nonDeductibleExpensesCents)

        val q2 = data.summary.quarters[1]
        vm.toggleQuarterSettled(
            quarterId = q2.quarterId,
            taxYear = q2.taxYear,
            quarter = q2.quarter,
            amountCents = 500_000L,
            settled = true,
            notes = "EFTPS-987654"
        )
        vm.saveTaxSettings(
            businessName = "Atelier Solis",
            businessEmail = "studio@solis.design",
            businessAddress = "420 Mercer St",
            currencyCode = "USD",
            effectiveTaxRatePct = 15L,
            includeSelfEmploymentTax = false,
            invoicePrefix = "FOL",
            defaultHourlyRateCents = 18_000L
        )
        advanceUntilIdle()
        data = collectReadyData(vm)
        assertTrue(data.summary.quarters[1].settled)
        assertEquals("EFTPS-987654", data.summary.quarters[1].notes)
        assertEquals(0L, data.summary.selfEmploymentTaxCents)
        assertEquals(15L, data.settings.effectiveTaxRatePct)
        assertEquals(18_000L, data.settings.defaultHourlyRateCents)
        assertTrue(data.summary.overpaidCreditCents > 0L)
        collectJob.cancel()
    }

    @Test
    fun `triggerRetry recovers uiState from Error to Success`() = runTest {
        val delegate = TestLedgerRepository(seedData = true, userId = testUserId)
        var shouldFail = true
        val flakyRepo = object : LedgerRepository by delegate {
            override fun observeInvoices(userId: String): Flow<List<Invoice>> = flow {
                if (shouldFail) throw IllegalStateException("Simulated transient network failure")
                delegate.observeInvoices(userId).collect { emit(it) }
            }
        }

        val vm = FolioViewModel(flakyRepo, testUserId, testUserEmail)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        val errState = vm.uiState.first { it is UiState.Error }
        assertTrue(errState is UiState.Error)

        shouldFail = false
        vm.triggerRetry()
        advanceUntilIdle()

        val recovered = vm.uiState.first { it is UiState.Success }
        assertTrue(recovered is UiState.Success)
        collectJob.cancel()
    }
}
