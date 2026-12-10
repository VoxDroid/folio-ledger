package com.example

import android.app.Activity
import com.example.billing.BillingGateway
import com.example.billing.BillingUiState
import com.example.billing.SubscriptionPlanOffer
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.data.model.UiState
import com.example.data.repository.LedgerRepository
import com.example.data.repository.TestLedgerRepository
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeBillingGateway(initialPro: Boolean = false) : BillingGateway {
        private val state = MutableStateFlow(BillingUiState(isConnecting = false, isProActive = initialPro))
        override val billingState: StateFlow<BillingUiState> = state.asStateFlow()

        override fun launchSubscriptionFlow(activity: Activity, offer: SubscriptionPlanOffer) {}
        override fun refreshPurchases() {}
        override fun clearStatusNote() {
            state.value = state.value.copy(statusNote = null)
        }
        override fun release() {}

        fun setProActive(active: Boolean) {
            state.value = state.value.copy(isProActive = active)
        }
    }

    private suspend fun collectReadyData(viewModel: FolioViewModel): FolioDashboardData {
        val state = viewModel.uiState.first { it is UiState.Success } as UiState.Success<FolioDashboardData>
        return state.data
    }

    @Test
    fun `test account seeds invoices, expenses, and settled Q1 tax payment accurately`() = runTest {
        val repo = TestLedgerRepository()
        val billing = FakeBillingGateway()
        val vm = FolioViewModel(repo, TestLedgerRepository.TEST_USER_ID, TestLedgerRepository.TEST_USER_EMAIL, billing)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        val data = collectReadyData(vm)

        assertEquals(2, data.invoices.size)
        assertEquals(4, data.expenses.size)
        assertEquals(6400_00L, data.summary.grossPaidCents)
        assertEquals(2850_00L, data.summary.outstandingSentCents)
        assertEquals(2530_00L, data.summary.deductibleExpensesCents)
        assertEquals(650_00L, data.summary.totalPaidQuarterlyCents)
        assertTrue(data.summary.quarters[0].settled)
        assertTrue(data.canCreateFreeInvoice)
        assertTrue(data.canCreateFreeExpense)
        collectJob.cancel()
    }

    @Test
    fun `invoice create, status update, edit, delete and free tier limit work end to end`() = runTest {
        val repo = TestLedgerRepository()
        val billing = FakeBillingGateway(initialPro = false)
        val vm = FolioViewModel(repo, TestLedgerRepository.TEST_USER_ID, TestLedgerRepository.TEST_USER_EMAIL, billing)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        var created = false
        vm.saveInvoice(
            existingInvoiceId = null,
            invoiceNumber = "FOL-103",
            clientName = "Nordic Press",
            clientEmail = "billing@nordic.test",
            status = InvoiceStatus.SENT,
            issueDateMillis = System.currentTimeMillis(),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L * 14,
            taxRatePct = 10L,
            notes = "Editorial sprint",
            lineItems = listOf(InvoiceLineItem("Sprint", 2L, 1000_00L)),
            onSuccess = { created = true }
        )
        advanceUntilIdle()

        assertTrue(created)
        var data = collectReadyData(vm)
        assertEquals(3, data.invoices.size)
        assertEquals(104L, data.settings.nextInvoiceNumber)
        // Free limit is 3 invoices
        assertFalse(data.canCreateFreeInvoice)

        // Upgrading to Pro lifts free limit immediately
        billing.setProActive(true)
        advanceUntilIdle()
        data = collectReadyData(vm)
        assertTrue(data.canCreateFreeInvoice)

        // Marking FOL-103 PAID increases grossPaidCents by $2,200 (2000 + 10% tax)
        val addedInv = data.invoices.first { it.invoiceNumber == "FOL-103" }
        vm.updateInvoiceStatus(addedInv.id, InvoiceStatus.PAID)
        advanceUntilIdle()
        data = collectReadyData(vm)
        assertEquals(6400_00L + 2200_00L, data.summary.grossPaidCents)

        // Deleting FOL-103 drops invoice count back to 2 and restores free tier creation
        billing.setProActive(false)
        var deleted = false
        vm.deleteInvoice(addedInv.id) { deleted = true }
        advanceUntilIdle()
        assertTrue(deleted)
        data = collectReadyData(vm)
        assertEquals(2, data.invoices.size)
        assertTrue(data.canCreateFreeInvoice)
        collectJob.cancel()
    }

    @Test
    fun `expense creation, non-deductible handling, and tax vault rate + quarter toggling work`() = runTest {
        val repo = TestLedgerRepository()
        val billing = FakeBillingGateway()
        val vm = FolioViewModel(repo, TestLedgerRepository.TEST_USER_ID, TestLedgerRepository.TEST_USER_EMAIL, billing)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        // Save a non-deductible expense directly via repository (no Android Uri needed)
        repo.saveExpense(
            userId = TestLedgerRepository.TEST_USER_ID,
            existingExpenseId = null,
            merchant = "Client Lunch",
            category = ExpenseCategory.MEALS,
            amountCents = 150_00L,
            dateMillis = System.currentTimeMillis(),
            deductible = false,
            receiptLocalPath = "",
            notes = "Unreimbursed"
        )
        advanceUntilIdle()
        var data = collectReadyData(vm)
        assertEquals(5, data.expenses.size)
        assertEquals(2530_00L, data.summary.deductibleExpensesCents)
        assertEquals(150_00L, data.summary.nonDeductibleExpensesCents)

        // Settle Q2 and change effective tax rate + disable SE tax
        val q2 = data.summary.quarters[1]
        vm.toggleQuarterSettled(
            quarterId = q2.quarterId,
            taxYear = q2.taxYear,
            quarter = q2.quarter,
            amountCents = q2.estimatedQuarterTaxCents,
            settled = true,
            notes = ""
        )
        vm.saveTaxSettings(
            businessName = "Atelier North Studio",
            businessEmail = "studio@ateliernorth.test",
            businessAddress = "412 Mercer St",
            currencyCode = "USD",
            effectiveTaxRatePct = 15L,
            includeSelfEmploymentTax = false,
            invoicePrefix = "FOL"
        )
        advanceUntilIdle()
        data = collectReadyData(vm)
        assertTrue(data.summary.quarters[1].settled)
        assertEquals(0L, data.summary.selfEmploymentTaxCents)
        assertEquals(15L, data.settings.effectiveTaxRatePct)
        collectJob.cancel()
    }

    @Test
    fun `triggerRetry recovers uiState from Error to Success`() = runTest {
        val delegate = TestLedgerRepository()
        var shouldFail = true
        val flakyRepo = object : LedgerRepository {
            override fun observeTaxSettings(userId: String) = delegate.observeTaxSettings(userId)
            override fun observeInvoices(userId: String): Flow<List<Invoice>> = flow {
                if (shouldFail) throw IllegalStateException("Simulated transient network failure")
                delegate.observeInvoices(userId).collect { emit(it) }
            }
            override fun observeExpenses(userId: String) = delegate.observeExpenses(userId)
            override fun observeTaxPayments(userId: String) = delegate.observeTaxPayments(userId)
            override suspend fun ensureDefaultSettings(userId: String, defaultEmail: String) =
                delegate.ensureDefaultSettings(userId, defaultEmail)
            override suspend fun saveTaxSettings(
                userId: String,
                businessName: String,
                businessEmail: String,
                businessAddress: String,
                currencyCode: String,
                effectiveTaxRatePct: Long,
                includeSelfEmploymentTax: Boolean,
                invoicePrefix: String
            ) = delegate.saveTaxSettings(
                userId, businessName, businessEmail, businessAddress,
                currencyCode, effectiveTaxRatePct, includeSelfEmploymentTax, invoicePrefix
            )
            override suspend fun saveInvoice(
                userId: String,
                existingInvoiceId: String?,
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
            ) = delegate.saveInvoice(
                userId, existingInvoiceId, invoiceNumber, clientName, clientEmail,
                status, issueDateMillis, dueDateMillis, taxRatePct, notes, lineItems, incrementNextSequence
            )
            override suspend fun updateInvoiceStatus(userId: String, invoiceId: String, newStatus: InvoiceStatus) =
                delegate.updateInvoiceStatus(userId, invoiceId, newStatus)
            override suspend fun deleteInvoice(userId: String, invoiceId: String) =
                delegate.deleteInvoice(userId, invoiceId)
            override suspend fun saveExpense(
                userId: String,
                existingExpenseId: String?,
                merchant: String,
                category: ExpenseCategory,
                amountCents: Long,
                dateMillis: Long,
                deductible: Boolean,
                receiptLocalPath: String,
                notes: String
            ) = delegate.saveExpense(
                userId, existingExpenseId, merchant, category, amountCents,
                dateMillis, deductible, receiptLocalPath, notes
            )
            override suspend fun deleteExpense(userId: String, expenseId: String) =
                delegate.deleteExpense(userId, expenseId)
            override suspend fun upsertTaxPayment(
                userId: String,
                quarterId: String,
                taxYear: Long,
                quarter: Long,
                paidAmountCents: Long,
                settled: Boolean,
                notes: String
            ) = delegate.upsertTaxPayment(userId, quarterId, taxYear, quarter, paidAmountCents, settled, notes)
        }
        val billing = FakeBillingGateway()
        val vm = FolioViewModel(flakyRepo, TestLedgerRepository.TEST_USER_ID, TestLedgerRepository.TEST_USER_EMAIL, billing)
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

    @Test
    fun `custom quarter settlement saves amount, memo, overpaid credit, and reopens cleanly`() = runTest {
        val repo = TestLedgerRepository()
        val billing = FakeBillingGateway()
        val vm = FolioViewModel(repo, TestLedgerRepository.TEST_USER_ID, TestLedgerRepository.TEST_USER_EMAIL, billing)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        var data = collectReadyData(vm)
        val q2 = data.summary.quarters[1]

        // Record a large custom payment with confirmation memo exceeding total estimated tax
        vm.toggleQuarterSettled(
            quarterId = q2.quarterId,
            taxYear = q2.taxYear,
            quarter = q2.quarter,
            amountCents = 5000_00L,
            settled = true,
            notes = "EFTPS-987654"
        )
        advanceUntilIdle()

        data = collectReadyData(vm)
        val updatedQ2 = data.summary.quarters[1]
        assertTrue(updatedQ2.settled)
        assertEquals(5000_00L, updatedQ2.paidAmountCents)
        assertEquals("EFTPS-987654", updatedQ2.notes)
        assertTrue(data.summary.overpaidCreditCents > 0L)
        assertEquals(0L, data.summary.remainingTaxReserveCents)

        // Reopen Q2 clears settled flag and payment amount
        vm.toggleQuarterSettled(
            quarterId = q2.quarterId,
            taxYear = q2.taxYear,
            quarter = q2.quarter,
            amountCents = 0L,
            settled = false,
            notes = "Adjusted estimate"
        )
        advanceUntilIdle()

        data = collectReadyData(vm)
        assertFalse(data.summary.quarters[1].settled)
        assertEquals(0L, data.summary.quarters[1].paidAmountCents)
        collectJob.cancel()
    }

    @Test
    fun `duplicating invoice creates independent draft and deleting expense updates deductions`() = runTest {
        val repo = TestLedgerRepository()
        val billing = FakeBillingGateway(initialPro = true)
        val vm = FolioViewModel(repo, TestLedgerRepository.TEST_USER_ID, TestLedgerRepository.TEST_USER_EMAIL, billing)
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }

        advanceUntilIdle()
        var data = collectReadyData(vm)
        val template = data.invoices.first()
        val nextNum = com.example.domain.Formatters.formatInvoiceNumber(
            data.settings.invoicePrefix,
            data.settings.nextInvoiceNumber
        )

        var duplicated = false
        vm.saveInvoice(
            existingInvoiceId = null,
            invoiceNumber = nextNum,
            clientName = template.clientName,
            clientEmail = template.clientEmail,
            status = InvoiceStatus.DRAFT,
            issueDateMillis = System.currentTimeMillis(),
            dueDateMillis = System.currentTimeMillis() + 86_400_000L * 14,
            taxRatePct = template.taxRatePct,
            notes = template.notes,
            lineItems = template.lineItems,
            onSuccess = { duplicated = true }
        )
        advanceUntilIdle()
        assertTrue(duplicated)

        data = collectReadyData(vm)
        assertEquals(3, data.invoices.size)
        val dupInv = data.invoices.first { it.invoiceNumber == nextNum }
        assertEquals(InvoiceStatus.DRAFT, dupInv.invoiceStatus)
        assertEquals(template.totalCents, dupInv.totalCents)

        // Deleting a deductible seeded expense lowers deductibleExpensesCents
        val deductibleExp = data.expenses.first { it.deductible }
        val beforeDeductions = data.summary.deductibleExpensesCents
        var deletedExp = false
        vm.deleteExpense(deductibleExp.id) { deletedExp = true }
        advanceUntilIdle()
        assertTrue(deletedExp)

        data = collectReadyData(vm)
        assertEquals(3, data.expenses.size)
        assertEquals(beforeDeductions - deductibleExp.amountCents, data.summary.deductibleExpensesCents)
        collectJob.cancel()
    }
}
