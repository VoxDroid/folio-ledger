package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.model.UiState
import com.example.data.repository.LedgerRepository
import com.example.domain.ClientBillingSummary
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.domain.TaxVaultSummary
import com.example.export.InvoicePdfExporter
import com.example.export.ReceiptStorage
import com.example.export.TaxCsvExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ActiveTimerState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val clientId: String = "",
    val clientName: String = "",
    val projectName: String = "",
    val description: String = "",
    val hourlyRateCents: Long = 15000L,
    val sessionStartedAtMillis: Long = 0L,
    val currentSegmentStartMillis: Long = 0L,
    val accumulatedSeconds: Long = 0L,
    val elapsedSeconds: Long = 0L
) {
    val liveBillableCents: Long
        get() = TaxCalculator.computeBillableCents(elapsedSeconds, hourlyRateCents)
}

data class FolioDashboardData(
    val settings: TaxSettings,
    val clients: List<Client>,
    val invoices: List<Invoice>,
    val recurringTemplates: List<RecurringTemplate>,
    val timeEntries: List<TimeEntry>,
    val expenses: List<Expense>,
    val taxPayments: List<TaxPayment>,
    val summary: TaxVaultSummary,
    val clientSummaries: List<ClientBillingSummary>,
    val reminderCandidates: List<Invoice>,
    val unbilledTimeEntries: List<TimeEntry>,
    val unbilledSeconds: Long,
    val unbilledCents: Long,
    val activeRecurringCount: Int,
    val monthlyRecurringRunRateCents: Long
)

@OptIn(ExperimentalCoroutinesApi::class)
class FolioViewModel(
    private val repository: LedgerRepository,
    private val currentUserId: String,
    private val userEmail: String
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _timerState = MutableStateFlow(ActiveTimerState())
    val timerState: StateFlow<ActiveTimerState> = _timerState.asStateFlow()
    private var tickerJob: Job? = null

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                repository.ensureDefaultSettings(currentUserId, userEmail)
            }
        }
    }

    val uiState: StateFlow<UiState<FolioDashboardData>> = retryTrigger
        .flatMapLatest {
            val coreStreams = combine(
                repository.observeTaxSettings(currentUserId),
                repository.observeClients(currentUserId),
                repository.observeInvoices(currentUserId),
                repository.observeRecurringTemplates(currentUserId)
            ) { settings, clients, invoices, recurring ->
                Quad(settings, clients, invoices, recurring)
            }

            val ledgerStreams = combine(
                repository.observeTimeEntries(currentUserId),
                repository.observeExpenses(currentUserId),
                repository.observeTaxPayments(currentUserId)
            ) { timeEntries, expenses, taxPayments ->
                Triple(timeEntries, expenses, taxPayments)
            }

            combine(coreStreams, ledgerStreams) { core, ledger ->
                val (settings, clients, invoices, recurring) = core
                val (timeEntries, expenses, taxPayments) = ledger
                val summary = TaxCalculator.computeSummary(
                    invoices = invoices,
                    expenses = expenses,
                    taxPayments = taxPayments,
                    settings = settings
                )
                val clientSummaries = TaxCalculator.computeClientSummaries(
                    invoices = invoices,
                    clients = clients,
                    timeEntries = timeEntries
                )
                val reminders = TaxCalculator.computeReminderCandidates(invoices)
                val unbilled = timeEntries.filter { !it.billed }
                val activeRecurring = recurring.filter { it.active }
                val monthlyRunRate = activeRecurring.sumOf { tpl ->
                    when (tpl.recurringCadence) {
                        RecurringCadence.WEEKLY -> tpl.totalCents * 4L
                        RecurringCadence.BIWEEKLY -> tpl.totalCents * 2L
                        RecurringCadence.MONTHLY -> tpl.totalCents
                        RecurringCadence.QUARTERLY -> tpl.totalCents / 3L
                    }
                }

                UiState.Success(
                    FolioDashboardData(
                        settings = settings,
                        clients = clients,
                        invoices = invoices,
                        recurringTemplates = recurring,
                        timeEntries = timeEntries,
                        expenses = expenses,
                        taxPayments = taxPayments,
                        summary = summary,
                        clientSummaries = clientSummaries,
                        reminderCandidates = reminders,
                        unbilledTimeEntries = unbilled,
                        unbilledSeconds = unbilled.sumOf { it.durationSeconds },
                        unbilledCents = unbilled.sumOf { it.billableCents },
                        activeRecurringCount = activeRecurring.size,
                        monthlyRecurringRunRateCents = monthlyRunRate
                    )
                ) as UiState<FolioDashboardData>
            }.catch { error ->
                val firestoreErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreErr == null && error is CancellationException) throw error
                emit(
                    UiState.Error(
                        firestoreErr?.localizedMessage
                            ?: error.localizedMessage
                            ?: "Unable to sync your studio ledger. Check connection and retry."
                    )
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun triggerRetry() {
        retryTrigger.update { it + 1 }
    }

    // --- Live Studio Timer ---

    fun startTimer(
        clientId: String,
        clientName: String,
        projectName: String,
        description: String,
        hourlyRateCents: Long
    ) {
        val now = System.currentTimeMillis()
        val cleanProject = projectName.trim().ifEmpty { "Studio Session" }
        _timerState.value = ActiveTimerState(
            isActive = true,
            isPaused = false,
            clientId = clientId,
            clientName = clientName.trim(),
            projectName = cleanProject,
            description = description.trim(),
            hourlyRateCents = hourlyRateCents.coerceAtLeast(0L),
            sessionStartedAtMillis = now,
            currentSegmentStartMillis = now,
            accumulatedSeconds = 0L,
            elapsedSeconds = 0L
        )
        launchTicker()
        _messages.tryEmit("Timer started for $cleanProject.")
    }

    fun pauseTimer() {
        val state = _timerState.value
        if (!state.isActive || state.isPaused) return
        tickerJob?.cancel()
        val now = System.currentTimeMillis()
        val delta = ((now - state.currentSegmentStartMillis) / 1000L).coerceAtLeast(0L)
        val total = state.accumulatedSeconds + delta
        _timerState.value = state.copy(
            isPaused = true,
            accumulatedSeconds = total,
            elapsedSeconds = total
        )
    }

    fun resumeTimer() {
        val state = _timerState.value
        if (!state.isActive || !state.isPaused) return
        _timerState.value = state.copy(
            isPaused = false,
            currentSegmentStartMillis = System.currentTimeMillis()
        )
        launchTicker()
    }

    fun discardTimer() {
        tickerJob?.cancel()
        _timerState.value = ActiveTimerState()
        _messages.tryEmit("Active timer discarded.")
    }

    fun stopAndSaveTimer(onSuccess: () -> Unit = {}) {
        val state = _timerState.value
        if (!state.isActive || !_isSaving.compareAndSet(false, true)) return
        tickerJob?.cancel()
        val now = System.currentTimeMillis()
        val finalSeconds = if (state.isPaused) {
            state.accumulatedSeconds
        } else {
            state.accumulatedSeconds + ((now - state.currentSegmentStartMillis) / 1000L).coerceAtLeast(0L)
        }.coerceIn(60L, 864_000L) // 1 min floor, 240 hr Firestore cap

        viewModelScope.launch {
            val result = try {
                repository.saveTimeEntry(
                    userId = currentUserId,
                    existingEntryId = null,
                    clientId = state.clientId,
                    clientName = state.clientName,
                    projectName = state.projectName.ifBlank { "Studio Session" },
                    description = state.description,
                    startedAtMillis = state.sessionStartedAtMillis.coerceAtLeast(1L),
                    endedAtMillis = now,
                    durationSeconds = finalSeconds,
                    hourlyRateCents = state.hourlyRateCents
                )
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = {
                    _timerState.value = ActiveTimerState()
                    _messages.tryEmit("Logged ${Formatters.formatCompactDuration(finalSeconds)} for ${state.projectName}.")
                    onSuccess()
                },
                onFailure = {
                    _messages.tryEmit(it.localizedMessage ?: "Failed to save time session.")
                }
            )
        }
    }

    private fun launchTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val state = _timerState.value
                if (!state.isActive || state.isPaused) break
                val delta = ((System.currentTimeMillis() - state.currentSegmentStartMillis) / 1000L).coerceAtLeast(0L)
                _timerState.update { it.copy(elapsedSeconds = it.accumulatedSeconds + delta) }
                delay(1_000L)
            }
        }
    }

    fun logManualTimeEntry(
        existingEntryId: String?,
        clientId: String,
        clientName: String,
        projectName: String,
        description: String,
        durationMinutes: Long,
        hourlyRateCents: Long,
        onSuccess: () -> Unit = {}
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            val result = try {
                val now = System.currentTimeMillis()
                val clampedMinutes = durationMinutes.coerceIn(1L, 14_400L)
                val durationSeconds = clampedMinutes * 60L
                repository.saveTimeEntry(
                    userId = currentUserId,
                    existingEntryId = existingEntryId,
                    clientId = clientId,
                    clientName = clientName,
                    projectName = projectName,
                    description = description,
                    startedAtMillis = (now - durationSeconds * 1000L).coerceAtLeast(1L),
                    endedAtMillis = now,
                    durationSeconds = durationSeconds,
                    hourlyRateCents = hourlyRateCents
                )
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = {
                    _messages.tryEmit(if (existingEntryId == null) "Time session logged." else "Time session updated.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Failed to log time.") }
            )
        }
    }

    fun deleteTimeEntry(entryId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTimeEntry(currentUserId, entryId).fold(
                onSuccess = {
                    _messages.tryEmit("Time session removed.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to delete time session.") }
            )
        }
    }

    // --- Studio & Tax Settings ---

    fun saveTaxSettings(
        businessName: String,
        businessEmail: String,
        businessAddress: String,
        currencyCode: String,
        effectiveTaxRatePct: Long,
        includeSelfEmploymentTax: Boolean,
        invoicePrefix: String,
        defaultHourlyRateCents: Long
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            val result = try {
                repository.saveTaxSettings(
                    userId = currentUserId,
                    businessName = businessName,
                    businessEmail = businessEmail,
                    businessAddress = businessAddress,
                    currencyCode = currencyCode,
                    effectiveTaxRatePct = effectiveTaxRatePct,
                    includeSelfEmploymentTax = includeSelfEmploymentTax,
                    invoicePrefix = invoicePrefix,
                    defaultHourlyRateCents = defaultHourlyRateCents
                )
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = { _messages.tryEmit("Studio configuration saved.") },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Failed to save settings.") }
            )
        }
    }

    // --- Clients Hub ---

    fun saveClient(
        existingClientId: String?,
        name: String,
        email: String,
        company: String,
        phone: String,
        address: String,
        defaultHourlyRateCents: Long,
        notes: String,
        onSuccess: (String) -> Unit = {}
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            val result = try {
                repository.saveClient(
                    userId = currentUserId,
                    existingClientId = existingClientId,
                    name = name,
                    email = email,
                    company = company,
                    phone = phone,
                    address = address,
                    defaultHourlyRateCents = defaultHourlyRateCents,
                    notes = notes
                )
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = { id ->
                    _messages.tryEmit(if (existingClientId == null) "Client added to directory." else "Client updated.")
                    onSuccess(id)
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to save client.") }
            )
        }
    }

    fun deleteClient(clientId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteClient(currentUserId, clientId).fold(
                onSuccess = {
                    _messages.tryEmit("Client removed from directory.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to delete client.") }
            )
        }
    }

    // --- Invoices & Payment Reminders ---

    fun saveInvoice(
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
        markTimeEntryIdsBilled: List<String> = emptyList(),
        onSuccess: () -> Unit
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            var markBilledFailed = false
            val result = try {
                val saveRes = repository.saveInvoice(
                    userId = currentUserId,
                    existingInvoiceId = existingInvoiceId,
                    clientId = clientId,
                    invoiceNumber = invoiceNumber,
                    clientName = clientName,
                    clientEmail = clientEmail,
                    status = status,
                    issueDateMillis = issueDateMillis,
                    dueDateMillis = dueDateMillis,
                    taxRatePct = taxRatePct,
                    notes = notes,
                    lineItems = lineItems,
                    incrementNextSequence = existingInvoiceId == null
                )
                if (saveRes.isSuccess && markTimeEntryIdsBilled.isNotEmpty()) {
                    val createdId = saveRes.getOrNull().orEmpty()
                    val markResult = repository.markTimeEntriesBilled(currentUserId, markTimeEntryIdsBilled, createdId)
                    markBilledFailed = markResult.isFailure
                }
                saveRes
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = {
                    val msg = when {
                        markBilledFailed ->
                            "Invoice $invoiceNumber created, but some time logs could not be marked billed."
                        markTimeEntryIdsBilled.isNotEmpty() ->
                            "Invoice $invoiceNumber created from ${markTimeEntryIdsBilled.size} time session(s)."
                        existingInvoiceId == null -> "Invoice $invoiceNumber created."
                        else -> "Invoice $invoiceNumber updated."
                    }
                    _messages.tryEmit(msg)
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to save invoice.") }
            )
        }
    }

    fun updateInvoiceStatus(invoiceId: String, newStatus: InvoiceStatus) {
        viewModelScope.launch {
            repository.updateInvoiceStatus(currentUserId, invoiceId, newStatus).fold(
                onSuccess = { _messages.tryEmit("Invoice marked as ${newStatus.label}.") },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Status update failed.") }
            )
        }
    }

    fun sendPaymentReminder(
        context: Context,
        invoice: Invoice,
        studioName: String,
        currencyCode: String
    ) {
        val message = TaxCalculator.buildReminderMessage(
            invoice = invoice,
            studioName = studioName,
            currencyCode = currencyCode
        )
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Payment Reminder: Invoice ${invoice.invoiceNumber}")
                putExtra(Intent.EXTRA_TEXT, message)
                if (invoice.clientEmail.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(invoice.clientEmail))
                }
            }
            val chooser = Intent.createChooser(intent, "Send reminder for ${invoice.invoiceNumber}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }

        viewModelScope.launch {
            val nextCount = invoice.reminderCount + 1L
            repository.recordInvoiceReminder(
                userId = currentUserId,
                invoiceId = invoice.id,
                nextReminderCount = nextCount
            ).fold(
                onSuccess = {
                    _messages.tryEmit("Reminder #$nextCount logged for ${invoice.invoiceNumber}.")
                },
                onFailure = {
                    _messages.tryEmit(it.localizedMessage ?: "Reminder shared, but log sync failed.")
                }
            )
        }
    }

    fun deleteInvoice(invoiceId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteInvoice(currentUserId, invoiceId).fold(
                onSuccess = {
                    _messages.tryEmit("Invoice deleted.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Delete failed.") }
            )
        }
    }

    // --- Recurring Templates ---

    fun saveRecurringTemplate(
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
        active: Boolean = true,
        onSuccess: () -> Unit
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            val result = try {
                repository.saveRecurringTemplate(
                    userId = currentUserId,
                    existingTemplateId = existingTemplateId,
                    title = title,
                    clientId = clientId,
                    clientName = clientName,
                    clientEmail = clientEmail,
                    cadence = cadence,
                    nextIssueDateMillis = nextIssueDateMillis,
                    dueInDays = dueInDays,
                    taxRatePct = taxRatePct,
                    notes = notes,
                    lineItems = lineItems,
                    active = active
                )
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = {
                    _messages.tryEmit(if (existingTemplateId == null) "Recurring template created." else "Template updated.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to save template.") }
            )
        }
    }

    fun toggleRecurringTemplateActive(template: RecurringTemplate) {
        viewModelScope.launch {
            val next = !template.active
            repository.setRecurringTemplateActive(currentUserId, template.id, next).fold(
                onSuccess = {
                    _messages.tryEmit(if (next) "Template resumed." else "Template paused.")
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Update failed.") }
            )
        }
    }

    fun issueInvoiceFromTemplate(
        template: RecurringTemplate,
        settings: TaxSettings,
        onSuccess: () -> Unit = {}
    ) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            val invoiceNumber = Formatters.formatInvoiceNumber(settings.invoicePrefix, settings.nextInvoiceNumber)
            val createResult = try {
                val now = System.currentTimeMillis()
                val dueMillis = now + template.dueInDays.coerceIn(0L, 180L) * 86_400_000L
                val res = repository.saveInvoice(
                    userId = currentUserId,
                    existingInvoiceId = null,
                    clientId = template.clientId,
                    invoiceNumber = invoiceNumber,
                    clientName = template.clientName,
                    clientEmail = template.clientEmail,
                    status = InvoiceStatus.SENT,
                    issueDateMillis = now,
                    dueDateMillis = dueMillis,
                    taxRatePct = template.taxRatePct,
                    notes = template.notes,
                    lineItems = template.lineItems,
                    incrementNextSequence = true
                )
                if (res.isSuccess) {
                    val baseDate = if (template.nextIssueDateMillis > now) template.nextIssueDateMillis else now
                    val nextDate = TaxCalculator.advanceRecurringDate(baseDate, template.recurringCadence)
                    repository.advanceRecurringTemplate(
                        userId = currentUserId,
                        templateId = template.id,
                        nextIssueDateMillis = nextDate,
                        lastIssuedMillis = now
                    )
                }
                res
            } finally {
                _isSaving.value = false
            }
            createResult.fold(
                onSuccess = {
                    _messages.tryEmit("Issued $invoiceNumber from \"${template.title}\".")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to issue invoice.") }
            )
        }
    }

    fun deleteRecurringTemplate(templateId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteRecurringTemplate(currentUserId, templateId).fold(
                onSuccess = {
                    _messages.tryEmit("Recurring template deleted.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Delete failed.") }
            )
        }
    }

    // --- Expenses ---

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
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            val result = try {
                val finalReceiptPath = if (newReceiptUri != null) {
                    withContext(Dispatchers.IO) {
                        ReceiptStorage.importReceiptFromUri(context, newReceiptUri).getOrDefault(existingReceiptPath)
                    }
                } else {
                    existingReceiptPath
                }
                repository.saveExpense(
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
            } finally {
                _isSaving.value = false
            }
            result.fold(
                onSuccess = {
                    _messages.tryEmit(if (existingExpenseId == null) "Expense logged." else "Expense updated.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Unable to save expense.") }
            )
        }
    }

    fun deleteExpense(expenseId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expenseId).fold(
                onSuccess = {
                    _messages.tryEmit("Expense deleted.")
                    onSuccess()
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Delete failed.") }
            )
        }
    }

    // --- Tax Payments & Exports ---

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
                paidAmountCents = amountCents,
                settled = settled,
                notes = notes
            ).fold(
                onSuccess = {
                    _messages.tryEmit(
                        if (settled) "Q$quarter $taxYear marked settled." else "Q$quarter $taxYear reopened."
                    )
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "Tax payment update failed.") }
            )
        }
    }

    fun exportInvoicePdf(
        context: Context,
        invoice: Invoice,
        settings: TaxSettings
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                InvoicePdfExporter.generateInvoicePdf(context, invoice, settings)
            }
            result.fold(
                onSuccess = { file ->
                    InvoicePdfExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "application/pdf",
                        title = "Share Invoice ${invoice.invoiceNumber}"
                    )
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "PDF export failed.") }
            )
        }
    }

    fun exportTaxCsv(
        context: Context,
        year: Int,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        currencyCode: String
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                TaxCsvExporter.generateTaxCsv(context, year, invoices, expenses, currencyCode)
            }
            result.fold(
                onSuccess = { file ->
                    InvoicePdfExporter.shareFile(
                        context = context,
                        file = file,
                        mimeType = "text/csv",
                        title = "Export Folio Tax Ledger $year"
                    )
                },
                onFailure = { _messages.tryEmit(it.localizedMessage ?: "CSV export failed.") }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
