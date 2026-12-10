package com.example.data.repository

import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.domain.TaxCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar
import java.util.UUID

class TestLedgerRepository(
    userId: String = TEST_USER_ID,
    userEmail: String = TEST_USER_EMAIL
) : LedgerRepository {

    private val now = System.currentTimeMillis()
    private val dayMs = 86_400_000L

    private fun daysAgo(days: Long): Long = (now - days * dayMs).coerceAtLeast(1L)

    private fun monthsAgoMid(months: Int): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.MONTH, -months)
            set(Calendar.DAY_OF_MONTH, 12)
        }
        return cal.timeInMillis
    }

    private val currentYear = Calendar.getInstance().get(Calendar.YEAR).toLong()

    private val settingsFlow = MutableStateFlow(
        TaxSettings(
            id = "settings",
            userId = userId,
            businessName = "Atelier North Studio",
            businessEmail = userEmail,
            businessAddress = "412 Mercer St, Suite 4B, New York, NY",
            currencyCode = "USD",
            effectiveTaxRatePct = 22L,
            includeSelfEmploymentTax = true,
            invoicePrefix = "FOL",
            nextInvoiceNumber = 103L
        )
    )

    private val invoicesFlow = MutableStateFlow(
        listOf(
            Invoice(
                id = "test_inv_102",
                userId = userId,
                invoiceNumber = "FOL-102",
                clientName = "Vespera Botanicals",
                clientEmail = "accounts@vesperabotanicals.com",
                status = InvoiceStatus.SENT.name,
                issueDateMillis = daysAgo(4),
                dueDateMillis = now + 10 * dayMs,
                taxRatePct = 0L,
                notes = "Brand Identity & Packaging Grid — Net 14",
                lineItems = listOf(
                    InvoiceLineItem("Editorial Identity System", 1L, 2100_00L),
                    InvoiceLineItem("Packaging Print Specs", 1L, 750_00L)
                ),
                subtotalCents = 2850_00L,
                taxCents = 0L,
                totalCents = 2850_00L
            ),
            Invoice(
                id = "test_inv_101",
                userId = userId,
                invoiceNumber = "FOL-101",
                clientName = "Kestrel Architecture",
                clientEmail = "finance@kestrelarch.co",
                status = InvoiceStatus.PAID.name,
                issueDateMillis = monthsAgoMid(1),
                dueDateMillis = monthsAgoMid(1) + 14 * dayMs,
                taxRatePct = 0L,
                notes = "Q1 Monograph & Digital Index",
                lineItems = listOf(
                    InvoiceLineItem("Design Direction (40 hrs)", 40L, 140_00L),
                    InvoiceLineItem("Typeface Licensing Pass-through", 1L, 800_00L)
                ),
                subtotalCents = 6400_00L,
                taxCents = 0L,
                totalCents = 6400_00L
            )
        )
    )

    private val expensesFlow = MutableStateFlow(
        listOf(
            Expense(
                id = "test_exp_1",
                userId = userId,
                merchant = "B&H Photo Video",
                category = ExpenseCategory.EQUIPMENT.name,
                amountCents = 1240_00L,
                dateMillis = daysAgo(6),
                deductible = true,
                receiptLocalPath = "",
                notes = "Color-calibrated studio display upgrade"
            ),
            Expense(
                id = "test_exp_2",
                userId = userId,
                merchant = "Figma & Adobe CC",
                category = ExpenseCategory.SOFTWARE.name,
                amountCents = 380_00L,
                dateMillis = monthsAgoMid(1),
                deductible = true,
                receiptLocalPath = "",
                notes = "Annual studio design tooling"
            ),
            Expense(
                id = "test_exp_3",
                userId = userId,
                merchant = "Amtrak Acela",
                category = ExpenseCategory.TRAVEL.name,
                amountCents = 420_00L,
                dateMillis = monthsAgoMid(2),
                deductible = true,
                receiptLocalPath = "",
                notes = "Client print press-check in Boston"
            ),
            Expense(
                id = "test_exp_4",
                userId = userId,
                merchant = "Bond & Co. Studio",
                category = ExpenseCategory.STUDIO.name,
                amountCents = 490_00L,
                dateMillis = monthsAgoMid(2),
                deductible = true,
                receiptLocalPath = "",
                notes = "Shared studio desk & print proofs"
            )
        )
    )

    private val taxPaymentsFlow = MutableStateFlow(
        listOf(
            TaxPayment(
                id = "${currentYear}-Q1",
                userId = userId,
                taxYear = currentYear,
                quarter = 1L,
                paidAmountCents = 650_00L,
                paidDateMillis = monthsAgoMid(1),
                settled = true,
                notes = "IRS Direct Pay Q1 estimate"
            )
        )
    )

    override fun observeTaxSettings(userId: String): Flow<TaxSettings> = settingsFlow.asStateFlow()

    override fun observeInvoices(userId: String): Flow<List<Invoice>> = invoicesFlow.asStateFlow()

    override fun observeExpenses(userId: String): Flow<List<Expense>> = expensesFlow.asStateFlow()

    override fun observeTaxPayments(userId: String): Flow<List<TaxPayment>> = taxPaymentsFlow.asStateFlow()

    override suspend fun ensureDefaultSettings(userId: String, defaultEmail: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun saveTaxSettings(
        userId: String,
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        effectiveTaxRatePct: Long,
        includeSelfEmploymentTax: Boolean,
        invoicePrefix: String
    ): Result<Unit> {
        val cleanPrefix = invoicePrefix.trim().ifEmpty { "FOL" }.take(10)
        val cleanCurrency = currencyCode.trim().uppercase().take(3).ifEmpty { "USD" }
        val clampedTax = effectiveTaxRatePct.coerceIn(0L, 60L)
        settingsFlow.update { current ->
            current.copy(
                businessName = businessName.trim().take(100),
                businessEmail = businessEmail.trim().take(120),
                businessAddress = businessAddress.trim().take(240),
                currencyCode = cleanCurrency,
                effectiveTaxRatePct = clampedTax,
                includeSelfEmploymentTax = includeSelfEmploymentTax,
                invoicePrefix = cleanPrefix
            )
        }
        return Result.success(Unit)
    }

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
    ): Result<String> {
        val cleanNumber = invoiceNumber.trim().take(32)
        val cleanClient = clientName.trim().take(120)
        if (cleanNumber.isEmpty()) return Result.failure(IllegalArgumentException("Invoice number is required."))
        if (cleanClient.isEmpty()) return Result.failure(IllegalArgumentException("Client name is required."))
        val cleanLines = lineItems
            .filter { it.description.trim().isNotEmpty() && it.quantity >= 1L }
            .take(25)
            .map {
                InvoiceLineItem(
                    description = it.description.trim().take(160),
                    quantity = it.quantity.coerceIn(1L, 100_000L),
                    unitPriceCents = it.unitPriceCents.coerceIn(0L, 10_000_000_000L)
                )
            }
        if (cleanLines.isEmpty()) return Result.failure(IllegalArgumentException("At least one line item is required."))

        val clampedTax = taxRatePct.coerceIn(0L, 50L)
        val totals = TaxCalculator.computeInvoiceTotals(cleanLines, clampedTax)
        val targetId = existingInvoiceId?.takeIf { it.isNotBlank() } ?: "test_inv_${UUID.randomUUID()}"

        val newInvoice = Invoice(
            id = targetId,
            userId = userId,
            invoiceNumber = cleanNumber,
            clientName = cleanClient,
            clientEmail = clientEmail.trim().take(120),
            status = status.name,
            issueDateMillis = issueDateMillis.coerceAtLeast(1L),
            dueDateMillis = dueDateMillis.coerceAtLeast(1L),
            taxRatePct = clampedTax,
            notes = notes.trim().take(500),
            lineItems = cleanLines,
            subtotalCents = totals.subtotalCents,
            taxCents = totals.taxCents,
            totalCents = totals.totalCents
        )

        invoicesFlow.update { current ->
            val updated = current.filterNot { it.id == targetId } + newInvoice
            updated.sortedByDescending { it.issueDateMillis }
        }
        if (existingInvoiceId.isNullOrBlank() && incrementNextSequence) {
            settingsFlow.update { it.copy(nextInvoiceNumber = it.nextInvoiceNumber + 1L) }
        }
        return Result.success(targetId)
    }

    override suspend fun updateInvoiceStatus(
        userId: String,
        invoiceId: String,
        newStatus: InvoiceStatus
    ): Result<Unit> {
        invoicesFlow.update { list ->
            list.map { if (it.id == invoiceId) it.copy(status = newStatus.name) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteInvoice(userId: String, invoiceId: String): Result<Unit> {
        invoicesFlow.update { list -> list.filterNot { it.id == invoiceId } }
        return Result.success(Unit)
    }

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
    ): Result<String> {
        val cleanMerchant = merchant.trim().take(120)
        if (cleanMerchant.isEmpty()) return Result.failure(IllegalArgumentException("Merchant name is required."))
        if (amountCents !in 1L..10_000_000_000L) {
            return Result.failure(IllegalArgumentException("Amount must be greater than zero."))
        }

        val targetId = existingExpenseId?.takeIf { it.isNotBlank() } ?: "test_exp_${UUID.randomUUID()}"
        val expense = Expense(
            id = targetId,
            userId = userId,
            merchant = cleanMerchant,
            category = category.name,
            amountCents = amountCents,
            dateMillis = dateMillis.coerceAtLeast(1L),
            deductible = deductible,
            receiptLocalPath = receiptLocalPath.trim().take(400),
            notes = notes.trim().take(400)
        )

        expensesFlow.update { current ->
            val updated = current.filterNot { it.id == targetId } + expense
            updated.sortedByDescending { it.dateMillis }
        }
        return Result.success(targetId)
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        expensesFlow.update { list -> list.filterNot { it.id == expenseId } }
        return Result.success(Unit)
    }

    override suspend fun upsertTaxPayment(
        userId: String,
        quarterId: String,
        taxYear: Long,
        quarter: Long,
        paidAmountCents: Long,
        settled: Boolean,
        notes: String
    ): Result<Unit> {
        val cleanPaid = paidAmountCents.coerceIn(0L, 10_000_000_000L)
        val paidDate = if (settled) System.currentTimeMillis() else 0L
        val payment = TaxPayment(
            id = quarterId,
            userId = userId,
            taxYear = taxYear,
            quarter = quarter,
            paidAmountCents = cleanPaid,
            paidDateMillis = paidDate,
            settled = settled,
            notes = notes.trim().take(300)
        )
        taxPaymentsFlow.update { current ->
            current.filterNot { it.id == quarterId } + payment
        }
        return Result.success(Unit)
    }

    companion object {
        const val TEST_USER_ID = "local_test_studio"
        const val TEST_USER_EMAIL = "studio@ateliernorth.test"
    }
}
