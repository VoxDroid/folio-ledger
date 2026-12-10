package com.example.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.domain.TaxCalculator
import com.example.domain.TaxVaultSummary
import com.example.export.InvoicePdfExporter
import com.example.export.ReceiptStorage
import com.example.export.TaxCsvExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FolioDashboardData(
    val settings: TaxSettings,
    val invoices: List<Invoice>,
    val expenses: List<Expense>,
    val taxPayments: List<TaxPayment>,
    val summary: TaxVaultSummary,
    val billing: BillingUiState,
    val canCreateFreeInvoice: Boolean,
    val canCreateFreeExpense: Boolean
)

class FolioViewModel(
    private val repository: LedgerRepository,
    private val currentUserId: String,
    userEmail: String,
    private val billingManager: BillingGateway
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _retryTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            repository.ensureDefaultSettings(currentUserId, userEmail)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<FolioDashboardData>> = _retryTrigger.flatMapLatest {
        combine(
            repository.observeTaxSettings(currentUserId),
            repository.observeInvoices(currentUserId),
            repository.observeExpenses(currentUserId),
            repository.observeTaxPayments(currentUserId),
            billingManager.billingState
        ) { settings, invoices, expenses, taxPayments, billing ->
            val summary = TaxCalculator.computeSummary(
                invoices = invoices,
                expenses = expenses,
                taxPayments = taxPayments,
                settings = settings
            )
            val isPro = billing.isProActive
            UiState.Success(
                FolioDashboardData(
                    settings = settings,
                    invoices = invoices,
                    expenses = expenses,
                    taxPayments = taxPayments,
                    summary = summary,
                    billing = billing,
                    canCreateFreeInvoice = isPro || invoices.size < FREE_INVOICE_LIMIT,
                    canCreateFreeExpense = isPro || expenses.size < FREE_EXPENSE_LIMIT
                )
            ) as UiState<FolioDashboardData>
        }.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            runCatching { Log.w(TAG, "Error observing Folio cloud ledger", rootError) }
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to sync your cloud ledger."))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    fun saveInvoice(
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
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.update { true }
            val result = repository.saveInvoice(
                userId = currentUserId,
                existingInvoiceId = existingInvoiceId,
                invoiceNumber = invoiceNumber,
                clientName = clientName,
                clientEmail = clientEmail,
                status = status,
                issueDateMillis = issueDateMillis,
                dueDateMillis = dueDateMillis,
                taxRatePct = taxRatePct,
                notes = notes,
                lineItems = lineItems,
                incrementNextSequence = existingInvoiceId.isNullOrBlank()
            )
            _isSaving.update { false }
            result.onSuccess {
                _messages.tryEmit(
                    if (existingInvoiceId.isNullOrBlank()) "Invoice $invoiceNumber created"
                    else "Invoice $invoiceNumber updated"
                )
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save invoice.")
            }
        }
    }

    fun updateInvoiceStatus(invoiceId: String, status: InvoiceStatus) {
        viewModelScope.launch {
            repository.updateInvoiceStatus(currentUserId, invoiceId, status)
                .onSuccess { _messages.tryEmit("Marked invoice ${status.label}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update status.") }
        }
    }

    fun deleteInvoice(invoiceId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteInvoice(currentUserId, invoiceId)
                .onSuccess {
                    _messages.tryEmit("Invoice deleted")
                    onDeleted()
                }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete invoice.") }
        }
    }

    fun saveExpense(
        context: Context,
        existingExpenseId: String?,
        merchant: String,
        category: ExpenseCategory,
        amountCents: Long,
        dateMillis: Long,
        deductible: Boolean,
        existingReceiptPath: String,
        newReceiptUri: Uri?,
        notes: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.update { true }
            val finalReceiptPath = if (newReceiptUri != null) {
                ReceiptStorage.copyUriToAppReceipts(context, newReceiptUri).getOrElse { err ->
                    _isSaving.update { false }
                    _messages.tryEmit(err.localizedMessage ?: "Could not attach receipt image.")
                    return@launch
                }
            } else {
                existingReceiptPath
            }

            val result = repository.saveExpense(
                userId = currentUserId,
                existingExpenseId = existingExpenseId,
                merchant = merchant,
                category = category,
                amountCents = amountCents,
                dateMillis = dateMillis,
                deductible = deductible,
                receiptLocalPath = finalReceiptPath,
                notes = notes
            )
            _isSaving.update { false }
            result.onSuccess {
                _messages.tryEmit("Expense logged")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save expense.")
            }
        }
    }

    fun deleteExpense(expenseId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expenseId)
                .onSuccess {
                    _messages.tryEmit("Expense deleted")
                    onDeleted()
                }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete expense.") }
        }
    }

    fun saveTaxSettings(
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        effectiveTaxRatePct: Long,
        includeSelfEmploymentTax: Boolean,
        invoicePrefix: String
    ) {
        viewModelScope.launch {
            _isSaving.update { true }
            val result = repository.saveTaxSettings(
                userId = currentUserId,
                businessName = businessName,
                businessEmail = businessEmail,
                businessAddress = businessAddress,
                currencyCode = currencyCode,
                effectiveTaxRatePct = effectiveTaxRatePct,
                includeSelfEmploymentTax = includeSelfEmploymentTax,
                invoicePrefix = invoicePrefix
            )
            _isSaving.update { false }
            result.onSuccess {
                _messages.tryEmit("Tax & studio settings saved")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to save settings.")
            }
        }
    }

    fun toggleQuarterSettled(
        quarterId: String,
        taxYear: Int,
        quarter: Int,
        amountCents: Long,
        settled: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            repository.upsertTaxPayment(
                userId = currentUserId,
                quarterId = quarterId,
                taxYear = taxYear.toLong(),
                quarter = quarter.toLong(),
                paidAmountCents = if (settled) amountCents else 0L,
                settled = settled,
                notes = notes
            ).onSuccess {
                _messages.tryEmit(
                    if (settled) "Q$quarter marked settled" else "Q$quarter marked open"
                )
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Could not update quarter status.")
            }
        }
    }

    fun exportInvoicePdf(
        context: Context,
        invoice: Invoice,
        settings: TaxSettings,
        isPro: Boolean
    ) {
        InvoicePdfExporter.exportAndShareInvoice(context, invoice, settings, isPro)
            .onFailure { _messages.tryEmit(it.localizedMessage ?: "Unable to export PDF.") }
    }

    fun exportTaxCsv(
        context: Context,
        year: Int,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        currencyCode: String
    ) {
        TaxCsvExporter.exportAndShareYearSummary(context, year, invoices, expenses, currencyCode)
            .onFailure { _messages.tryEmit(it.localizedMessage ?: "Unable to export CSV.") }
    }

    fun launchSubscription(activity: Activity, offer: SubscriptionPlanOffer) {
        billingManager.launchSubscriptionFlow(activity, offer)
    }

    fun refreshSubscription() {
        billingManager.refreshPurchases()
        _messages.tryEmit("Checked Google Play subscription status")
    }

    fun clearBillingMessage() {
        billingManager.clearStatusNote()
    }

    fun triggerRetry() {
        _retryTrigger.update { it + 1 }
    }

    override fun onCleared() {
        super.onCleared()
        billingManager.release()
    }

    companion object {
        private const val TAG = "FolioVM"
        const val FREE_INVOICE_LIMIT = 3
        const val FREE_EXPENSE_LIMIT = 10
    }
}
