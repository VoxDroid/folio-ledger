package com.example.data.repository

import com.example.data.model.Client
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringCadence
import com.example.data.model.RecurringTemplate
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import com.example.data.model.TimeEntry
import com.example.domain.TaxCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar
import java.util.UUID

class TestLedgerRepository(
    seedData: Boolean = true,
    userId: String = "test_user"
) : LedgerRepository {
    private val now = System.currentTimeMillis()
    private val dayMs = 86_400_000L
    private val currentYear = Calendar.getInstance().get(Calendar.YEAR).toLong()

    private val _settings = MutableStateFlow(
        TaxSettings(
            id = "settings",
            userId = userId,
            businessName = "Atelier Solis",
            businessEmail = "studio@solis.design",
            businessAddress = "420 Mercer St, New York, NY",
            currencyCode = "USD",
            effectiveTaxRatePct = 22L,
            includeSelfEmploymentTax = true,
            invoicePrefix = "FOL",
            nextInvoiceNumber = 104L,
            defaultHourlyRateCents = 16500L
        )
    )

    private val _clients = MutableStateFlow(
        if (seedData) listOf(
            Client(
                id = "cli_1",
                userId = userId,
                name = "Kino Publishing",
                email = "ap@kinopub.co",
                company = "Kino Media Group",
                phone = "+1 212 555 0140",
                address = "88 Crosby St, NY",
                defaultHourlyRateCents = 17500L,
                notes = "Net 14 preferred"
            ),
            Client(
                id = "cli_2",
                userId = userId,
                name = "Nordic Craft Studio",
                email = "billing@nordiccraft.io",
                company = "Nordic Craft AB",
                defaultHourlyRateCents = 16000L,
                notes = "Monthly design retainer"
            )
        ) else emptyList()
    )

    private val _invoices = MutableStateFlow(
        if (seedData) listOf(
            Invoice(
                id = "inv_1",
                userId = userId,
                clientId = "cli_1",
                invoiceNumber = "FOL-101",
                clientName = "Kino Publishing",
                clientEmail = "ap@kinopub.co",
                status = InvoiceStatus.PAID.name,
                issueDateMillis = now - 20 * dayMs,
                dueDateMillis = now - 6 * dayMs,
                taxRatePct = 0L,
                notes = "Wire received",
                lineItems = listOf(InvoiceLineItem("Editorial Design System", 1L, 450_000L)),
                subtotalCents = 450_000L,
                taxCents = 0L,
                totalCents = 450_000L
            ),
            Invoice(
                id = "inv_2",
                userId = userId,
                clientId = "cli_2",
                invoiceNumber = "FOL-102",
                clientName = "Nordic Craft Studio",
                clientEmail = "billing@nordiccraft.io",
                status = InvoiceStatus.SENT.name,
                issueDateMillis = now - 16 * dayMs,
                dueDateMillis = now - 2 * dayMs,
                taxRatePct = 0L,
                notes = "Net 14",
                lineItems = listOf(InvoiceLineItem("Interactive Prototype Sprint", 1L, 220_000L)),
                subtotalCents = 220_000L,
                taxCents = 0L,
                totalCents = 220_000L
            )
        ) else emptyList()
    )

    private val _recurring = MutableStateFlow(
        if (seedData) listOf(
            RecurringTemplate(
                id = "rec_1",
                userId = userId,
                title = "Monthly Art Direction Retainer",
                clientId = "cli_2",
                clientName = "Nordic Craft Studio",
                clientEmail = "billing@nordiccraft.io",
                cadence = RecurringCadence.MONTHLY.name,
                nextIssueDateMillis = now + 5 * dayMs,
                dueInDays = 14L,
                taxRatePct = 0L,
                notes = "Monthly retainer",
                lineItems = listOf(InvoiceLineItem("Monthly Art Direction Retainer", 1L, 320_000L)),
                subtotalCents = 320_000L,
                taxCents = 0L,
                totalCents = 320_000L,
                active = true
            )
        ) else emptyList()
    )

    private val _timeEntries = MutableStateFlow(
        if (seedData) listOf(
            TimeEntry(
                id = "time_1",
                userId = userId,
                clientId = "cli_1",
                clientName = "Kino Publishing",
                projectName = "Autumn Monograph",
                description = "Typography and cover layout",
                startedAtMillis = now - 7_200_000L,
                endedAtMillis = now - 1_000L,
                durationSeconds = 7_200L,
                hourlyRateCents = 17500L,
                billableCents = 35_000L,
                billed = false,
                invoiceId = ""
            )
        ) else emptyList()
    )

    private val _expenses = MutableStateFlow(
        if (seedData) listOf(
            Expense(
                id = "exp_1",
                userId = userId,
                merchant = "Figma Organization",
                category = ExpenseCategory.SOFTWARE.name,
                amountCents = 4_500L,
                dateMillis = now - 12 * dayMs,
                deductible = true,
                receiptLocalPath = "",
                notes = "Annual studio tools"
            ),
            Expense(
                id = "exp_2",
                userId = userId,
                merchant = "WeWork Studio Desk",
                category = ExpenseCategory.STUDIO.name,
                amountCents = 45_000L,
                dateMillis = now - 5 * dayMs,
                deductible = true,
                receiptLocalPath = "",
                notes = "Monthly workspace"
            )
        ) else emptyList()
    )

    private val _taxPayments = MutableStateFlow(
        if (seedData) listOf(
            TaxPayment(
                id = "$currentYear-Q1",
                userId = userId,
                taxYear = currentYear,
                quarter = 1L,
                paidAmountCents = 35_000L,
                paidDateMillis = now - 10 * dayMs,
                settled = true,
                notes = "Q1 Estimated"
            )
        ) else emptyList()
    )

    override fun observeTaxSettings(userId: String): Flow<TaxSettings> = _settings.asStateFlow()
    override fun observeClients(userId: String): Flow<List<Client>> = _clients.asStateFlow()
    override fun observeInvoices(userId: String): Flow<List<Invoice>> = _invoices.asStateFlow()
    override fun observeRecurringTemplates(userId: String): Flow<List<RecurringTemplate>> = _recurring.asStateFlow()
    override fun observeTimeEntries(userId: String): Flow<List<TimeEntry>> = _timeEntries.asStateFlow()
    override fun observeExpenses(userId: String): Flow<List<Expense>> = _expenses.asStateFlow()
    override fun observeTaxPayments(userId: String): Flow<List<TaxPayment>> = _taxPayments.asStateFlow()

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
        invoicePrefix: String,
        defaultHourlyRateCents: Long
    ): Result<Unit> {
        val cleanCurr = currencyCode.trim().uppercase().filter { it.isLetter() }.take(3).ifEmpty { "USD" }
        if (cleanCurr.length != 3) {
            return Result.failure(IllegalArgumentException("Currency code must be 3 letters (e.g. USD)."))
        }
        _settings.update {
            it.copy(
                businessName = businessName.trim().take(100),
                businessEmail = businessEmail.trim().take(120),
                businessAddress = businessAddress.trim().take(240),
                currencyCode = cleanCurr,
                effectiveTaxRatePct = effectiveTaxRatePct.coerceIn(0L, 60L),
                includeSelfEmploymentTax = includeSelfEmploymentTax,
                invoicePrefix = invoicePrefix.trim().ifEmpty { "FOL" }.take(10),
                defaultHourlyRateCents = defaultHourlyRateCents.coerceIn(0L, 100_000_000L)
            )
        }
        return Result.success(Unit)
    }

    override suspend fun saveClient(
        userId: String,
        existingClientId: String?,
        name: String,
        email: String,
        company: String,
        phone: String,
        address: String,
        defaultHourlyRateCents: Long,
        notes: String,
        archived: Boolean
    ): Result<String> {
        val cleanName = name.trim().take(120)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Client name required"))
        val id = existingClientId?.takeIf { it.isNotBlank() } ?: "cli_${UUID.randomUUID().toString().take(8)}"
        val client = Client(
            id = id,
            userId = userId,
            name = cleanName,
            email = email.trim().take(120),
            company = company.trim().take(120),
            phone = phone.trim().take(40),
            address = address.trim().take(240),
            defaultHourlyRateCents = defaultHourlyRateCents.coerceIn(0L, 100_000_000L),
            notes = notes.trim().take(500),
            archived = archived
        )
        _clients.update { list -> (list.filterNot { it.id == id } + client).sortedBy { it.name.lowercase() } }
        return Result.success(id)
    }

    override suspend fun deleteClient(userId: String, clientId: String): Result<Unit> {
        if (clientId.isBlank()) return Result.failure(IllegalArgumentException("Client ID required"))
        _clients.update { list -> list.filterNot { it.id == clientId } }
        return Result.success(Unit)
    }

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
        val cleanNumber = invoiceNumber.trim().take(32)
        val cleanClient = clientName.trim().take(120)
        if (cleanNumber.isEmpty()) return Result.failure(IllegalArgumentException("Invoice number required"))
        if (cleanClient.isEmpty()) return Result.failure(IllegalArgumentException("Client name required"))
        val cleanLines = lineItems
            .filter { it.description.isNotBlank() && it.quantity >= 1L }
            .take(25)
            .map {
                InvoiceLineItem(
                    description = it.description.trim().take(160),
                    quantity = it.quantity.coerceIn(1L, 100_000L),
                    unitPriceCents = it.unitPriceCents.coerceIn(0L, TaxCalculator.MAX_MONETARY_CENTS)
                )
            }
        if (cleanLines.isEmpty()) return Result.failure(IllegalArgumentException("Line item required"))
        val totals = TaxCalculator.computeInvoiceTotals(cleanLines, taxRatePct)
        if (totals.totalCents > TaxCalculator.MAX_MONETARY_CENTS) {
            return Result.failure(IllegalArgumentException("Invoice total exceeds maximum supported amount."))
        }
        val id = existingInvoiceId?.takeIf { it.isNotBlank() } ?: "inv_${UUID.randomUUID().toString().take(8)}"
        val prev = _invoices.value.firstOrNull { it.id == id }
        val invoice = Invoice(
            id = id,
            userId = userId,
            clientId = clientId.trim().take(128),
            invoiceNumber = cleanNumber,
            clientName = cleanClient,
            clientEmail = clientEmail.trim().take(120),
            status = status.name,
            issueDateMillis = issueDateMillis.coerceAtLeast(1L),
            dueDateMillis = dueDateMillis.coerceAtLeast(1L),
            taxRatePct = taxRatePct.coerceIn(0L, 50L),
            notes = notes.trim().take(500),
            lineItems = cleanLines,
            subtotalCents = totals.subtotalCents,
            taxCents = totals.taxCents,
            totalCents = totals.totalCents,
            reminderCount = prev?.reminderCount ?: 0L,
            lastReminderSentMillis = prev?.lastReminderSentMillis ?: 0L
        )
        _invoices.update { list -> (list.filterNot { it.id == id } + invoice).sortedByDescending { it.issueDateMillis } }
        if (existingInvoiceId.isNullOrBlank() && incrementNextSequence) {
            _settings.update { it.copy(nextInvoiceNumber = it.nextInvoiceNumber + 1L) }
        }
        return Result.success(id)
    }

    override suspend fun updateInvoiceStatus(
        userId: String,
        invoiceId: String,
        newStatus: InvoiceStatus
    ): Result<Unit> {
        if (invoiceId.isBlank()) return Result.failure(IllegalArgumentException("Invoice ID required"))
        _invoices.update { list -> list.map { if (it.id == invoiceId) it.copy(status = newStatus.name) else it } }
        return Result.success(Unit)
    }

    override suspend fun recordInvoiceReminder(
        userId: String,
        invoiceId: String,
        nextReminderCount: Long,
        sentAtMillis: Long
    ): Result<Unit> {
        if (invoiceId.isBlank()) return Result.failure(IllegalArgumentException("Invoice ID required"))
        _invoices.update { list ->
            list.map {
                if (it.id == invoiceId) it.copy(
                    reminderCount = nextReminderCount.coerceIn(0L, 1000L),
                    lastReminderSentMillis = sentAtMillis.coerceAtLeast(0L)
                ) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteInvoice(userId: String, invoiceId: String): Result<Unit> {
        if (invoiceId.isBlank()) return Result.failure(IllegalArgumentException("Invoice ID required"))
        _invoices.update { list -> list.filterNot { it.id == invoiceId } }
        return Result.success(Unit)
    }

    override suspend fun saveRecurringTemplate(
        userId: String,
        existingTemplateId: String?,
        title: String,
        clientId: String,
        clientName: String,
        clientEmail: String,
        cadence: RecurringCadence,
        nextIssueDateMillis: Long,
        dueInDays: Long,
        taxRatePct: Long,
        notes: String,
        lineItems: List<InvoiceLineItem>,
        active: Boolean
    ): Result<String> {
        val cleanTitle = title.trim().take(120)
        val cleanClient = clientName.trim().take(120)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Template title required"))
        if (cleanClient.isEmpty()) return Result.failure(IllegalArgumentException("Client name required"))
        val cleanLines = lineItems
            .filter { it.description.isNotBlank() && it.quantity >= 1L }
            .take(25)
            .map {
                InvoiceLineItem(
                    description = it.description.trim().take(160),
                    quantity = it.quantity.coerceIn(1L, 100_000L),
                    unitPriceCents = it.unitPriceCents.coerceIn(0L, TaxCalculator.MAX_MONETARY_CENTS)
                )
            }
        if (cleanLines.isEmpty()) return Result.failure(IllegalArgumentException("Line item required"))
        val totals = TaxCalculator.computeInvoiceTotals(cleanLines, taxRatePct)
        if (totals.totalCents > TaxCalculator.MAX_MONETARY_CENTS) {
            return Result.failure(IllegalArgumentException("Template total exceeds maximum supported amount."))
        }
        val id = existingTemplateId?.takeIf { it.isNotBlank() } ?: "rec_${UUID.randomUUID().toString().take(8)}"
        val prev = _recurring.value.firstOrNull { it.id == id }
        val template = RecurringTemplate(
            id = id,
            userId = userId,
            title = cleanTitle,
            clientId = clientId.trim().take(128),
            clientName = cleanClient,
            clientEmail = clientEmail.trim().take(120),
            cadence = cadence.name,
            nextIssueDateMillis = nextIssueDateMillis.coerceAtLeast(1L),
            dueInDays = dueInDays.coerceIn(0L, 180L),
            taxRatePct = taxRatePct.coerceIn(0L, 50L),
            notes = notes.trim().take(500),
            lineItems = cleanLines,
            subtotalCents = totals.subtotalCents,
            taxCents = totals.taxCents,
            totalCents = totals.totalCents,
            active = active,
            lastIssuedMillis = prev?.lastIssuedMillis ?: 0L
        )
        _recurring.update { list -> (list.filterNot { it.id == id } + template) }
        return Result.success(id)
    }

    override suspend fun setRecurringTemplateActive(
        userId: String,
        templateId: String,
        active: Boolean
    ): Result<Unit> {
        _recurring.update { list -> list.map { if (it.id == templateId) it.copy(active = active) else it } }
        return Result.success(Unit)
    }

    override suspend fun advanceRecurringTemplate(
        userId: String,
        templateId: String,
        nextIssueDateMillis: Long,
        lastIssuedMillis: Long
    ): Result<Unit> {
        _recurring.update { list ->
            list.map {
                if (it.id == templateId) it.copy(
                    nextIssueDateMillis = nextIssueDateMillis.coerceAtLeast(1L),
                    lastIssuedMillis = lastIssuedMillis.coerceAtLeast(0L)
                ) else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteRecurringTemplate(userId: String, templateId: String): Result<Unit> {
        _recurring.update { list -> list.filterNot { it.id == templateId } }
        return Result.success(Unit)
    }

    override suspend fun saveTimeEntry(
        userId: String,
        existingEntryId: String?,
        clientId: String,
        clientName: String,
        projectName: String,
        description: String,
        startedAtMillis: Long,
        endedAtMillis: Long,
        durationSeconds: Long,
        hourlyRateCents: Long,
        billed: Boolean,
        invoiceId: String
    ): Result<String> {
        val cleanProject = projectName.trim().take(120)
        if (cleanProject.isEmpty()) return Result.failure(IllegalArgumentException("Project name required"))
        val id = existingEntryId?.takeIf { it.isNotBlank() } ?: "time_${UUID.randomUUID().toString().take(8)}"
        val safeDuration = durationSeconds.coerceIn(1L, 864_000L)
        val safeRate = hourlyRateCents.coerceIn(0L, 100_000_000L)
        val entry = TimeEntry(
            id = id,
            userId = userId,
            clientId = clientId.trim().take(128),
            clientName = clientName.trim().take(120),
            projectName = cleanProject,
            description = description.trim().take(240),
            startedAtMillis = startedAtMillis.coerceAtLeast(1L),
            endedAtMillis = endedAtMillis.coerceAtLeast(0L),
            durationSeconds = safeDuration,
            hourlyRateCents = safeRate,
            billableCents = TaxCalculator.computeBillableCents(safeDuration, safeRate),
            billed = billed,
            invoiceId = invoiceId.trim().take(128)
        )
        _timeEntries.update { list -> (list.filterNot { it.id == id } + entry).sortedByDescending { it.startedAtMillis } }
        return Result.success(id)
    }

    override suspend fun markTimeEntriesBilled(
        userId: String,
        entryIds: List<String>,
        invoiceId: String
    ): Result<Unit> {
        val idSet = entryIds.toSet()
        _timeEntries.update { list ->
            list.map { if (it.id in idSet) it.copy(billed = true, invoiceId = invoiceId) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteTimeEntry(userId: String, entryId: String): Result<Unit> {
        _timeEntries.update { list -> list.filterNot { it.id == entryId } }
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
        if (merchant.isBlank() || amountCents !in 1L..TaxCalculator.MAX_MONETARY_CENTS) {
            return Result.failure(IllegalArgumentException("Invalid expense"))
        }
        val id = existingExpenseId?.takeIf { it.isNotBlank() } ?: "exp_${UUID.randomUUID().toString().take(8)}"
        val expense = Expense(
            id = id,
            userId = userId,
            merchant = merchant.trim().take(120),
            category = category.name,
            amountCents = amountCents,
            dateMillis = dateMillis.coerceAtLeast(1L),
            deductible = deductible,
            receiptLocalPath = receiptLocalPath.trim().take(400),
            notes = notes.trim().take(400)
        )
        _expenses.update { list -> (list.filterNot { it.id == id } + expense).sortedByDescending { it.dateMillis } }
        return Result.success(id)
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        _expenses.update { list -> list.filterNot { it.id == expenseId } }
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
        if (quarterId.isBlank() || taxYear !in 2020L..2100L || quarter !in 1L..4L) {
            return Result.failure(IllegalArgumentException("Invalid tax payment quarter"))
        }
        val payment = TaxPayment(
            id = quarterId,
            userId = userId,
            taxYear = taxYear,
            quarter = quarter,
            paidAmountCents = paidAmountCents.coerceIn(0L, TaxCalculator.MAX_MONETARY_CENTS),
            paidDateMillis = if (settled) System.currentTimeMillis() else 0L,
            settled = settled,
            notes = notes.trim().take(300)
        )
        _taxPayments.update { list -> list.filterNot { it.id == quarterId } + payment }
        return Result.success(Unit)
    }
}
