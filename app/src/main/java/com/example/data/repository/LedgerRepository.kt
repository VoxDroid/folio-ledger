package com.example.data.repository

import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.TaxPayment
import com.example.data.model.TaxSettings
import kotlinx.coroutines.flow.Flow

interface LedgerRepository {
    fun observeTaxSettings(userId: String): Flow<TaxSettings>
    fun observeInvoices(userId: String): Flow<List<Invoice>>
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
        invoicePrefix: String
    ): Result<Unit>

    suspend fun saveInvoice(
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
    ): Result<String>

    suspend fun updateInvoiceStatus(
        userId: String,
        invoiceId: String,
        newStatus: InvoiceStatus
    ): Result<Unit>

    suspend fun deleteInvoice(userId: String, invoiceId: String): Result<Unit>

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
