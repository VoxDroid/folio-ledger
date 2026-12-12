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
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    fun observeTaxSettings(userId: String): Flow<TaxSettings>
    fun observeClients(userId: String): Flow<List<Client>>
    fun observeInvoices(userId: String): Flow<List<Invoice>>
    fun observeRecurringTemplates(userId: String): Flow<List<RecurringTemplate>>
    fun observeTimeEntries(userId: String): Flow<List<TimeEntry>>
    fun observeExpenses(userId: String): Flow<List<Expense>>
    fun observeTaxPayments(userId: String): Flow<List<TaxPayment>>

    suspend fun ensureDefaultSettings(userId: String, defaultEmail: String): Result<Unit>

    suspend fun saveTaxSettings(
        userId: String,
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        effectiveTaxRatePct: Long,
        includeSelfEmploymentTax: Boolean,
        invoicePrefix: String,
        defaultHourlyRateCents: Long = 15000L
    ): Result<Unit>

    suspend fun saveClient(
        userId: String,
        existingClientId: String?,
        name: String,
        email: String,
        company: String,
        phone: String,
        address: String,
        defaultHourlyRateCents: Long,
        notes: String,
        archived: Boolean = false
    ): Result<String>

    suspend fun deleteClient(userId: String, clientId: String): Result<Unit>

    suspend fun saveInvoice(
        userId: String,
        existingInvoiceId: String?,
        clientId: String = "",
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
    ): Result<String>

    suspend fun updateInvoiceStatus(
        userId: String,
        invoiceId: String,
        newStatus: InvoiceStatus
    ): Result<Unit>

    suspend fun recordInvoiceReminder(
        userId: String,
        invoiceId: String,
        nextReminderCount: Long,
        sentAtMillis: Long = System.currentTimeMillis()
    ): Result<Unit>

    suspend fun deleteInvoice(userId: String, invoiceId: String): Result<Unit>

    suspend fun saveRecurringTemplate(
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
        active: Boolean = true
    ): Result<String>

    suspend fun setRecurringTemplateActive(
        userId: String,
        templateId: String,
        active: Boolean
    ): Result<Unit>

    suspend fun advanceRecurringTemplate(
        userId: String,
        templateId: String,
        nextIssueDateMillis: Long,
        lastIssuedMillis: Long
    ): Result<Unit>

    suspend fun deleteRecurringTemplate(userId: String, templateId: String): Result<Unit>

    suspend fun saveTimeEntry(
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
        billed: Boolean = false,
        invoiceId: String = ""
    ): Result<String>

    suspend fun markTimeEntriesBilled(
        userId: String,
        entryIds: List<String>,
        invoiceId: String
    ): Result<Unit>

    suspend fun deleteTimeEntry(userId: String, entryId: String): Result<Unit>

    suspend fun saveExpense(
        userId: String,
        existingExpenseId: String?,
        merchant: String,
        category: ExpenseCategory,
        amountCents: Long,
        dateMillis: Long,
        deductible: Boolean,
        receiptLocalPath: String,
        notes: String
    ): Result<String>

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit>

    suspend fun upsertTaxPayment(
        userId: String,
        quarterId: String,
        taxYear: Long,
        quarter: Long,
        paidAmountCents: Long,
        settled: Boolean,
        notes: String
    ): Result<Unit>
}
