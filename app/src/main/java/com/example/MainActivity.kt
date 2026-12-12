package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.Client
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringTemplate
import com.example.data.model.TimeEntry
import com.example.data.model.UiState
import com.example.data.repository.FirestoreLedgerRepository
import com.example.domain.ClientBillingSummary
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.components.AtelierBottomBar
import com.example.ui.components.AtelierMasthead
import com.example.ui.components.AtelierNavigationRail
import com.example.ui.components.AtelierPaperBackdrop
import com.example.ui.components.StudioProfileDialog
import com.example.ui.screens.ClientComposerDialog
import com.example.ui.screens.ClientDossierDialog
import com.example.ui.screens.ExpenseComposerDialog
import com.example.ui.screens.ExpenseDetailDialog
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InvoiceComposerDialog
import com.example.ui.screens.InvoiceDetailDialog
import com.example.ui.screens.InvoicesHubSegment
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.LedgerOverviewScreen
import com.example.ui.screens.RecurringTemplateComposerDialog
import com.example.ui.screens.TaxVaultScreen
import com.example.ui.screens.TimeStudioDialog
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.LocalFolioColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class FolioTab(
    val labelRes: Int,
    val headerLabel: String
) {
    LEDGER(R.string.nav_ledger, "STUDIO LEDGER"),
    INVOICES(R.string.nav_invoices, "INVOICES & CLIENTS"),
    EXPENSES(R.string.nav_expenses, "RECEIPT VAULT"),
    TAX_VAULT(R.string.nav_tax_vault, "TAX RESERVE VAULT")
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FolioTheme {
                FolioAppRoot()
            }
        }
    }
}

@Composable
fun FolioAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var autoSignInAttempted by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && auth.currentUser == null) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = CredentialManager.create(context),
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            FolioAuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty()
            )
        }
    }
}

private sealed interface ActiveSheet {
    data object NewInvoice : ActiveSheet
    data class EditInvoice(val invoice: Invoice) : ActiveSheet
    data class DuplicateInvoice(val template: Invoice) : ActiveSheet
    data class InvoiceFromClient(val client: Client) : ActiveSheet
    data class InvoiceFromTimeEntries(val entries: List<TimeEntry>, val client: Client?) : ActiveSheet
    data class ViewInvoice(val invoiceId: String) : ActiveSheet
    data object NewClient : ActiveSheet
    data class EditClient(val client: Client) : ActiveSheet
    data class ViewClientDossier(val clientKey: String, val clientId: String) : ActiveSheet
    data object NewRecurring : ActiveSheet
    data class EditRecurring(val template: RecurringTemplate) : ActiveSheet
    data class TimeStudio(val initialClient: Client? = null) : ActiveSheet
    data object NewExpense : ActiveSheet
    data class EditExpense(val expense: Expense) : ActiveSheet
    data class ViewExpense(val expenseId: String) : ActiveSheet
    data object StudioProfile : ActiveSheet
}

@Composable
fun FolioAuthenticatedShell(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val folioColors = LocalFolioColors.current

    val viewModel: FolioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FolioViewModel(
                    repository = FirestoreLedgerRepository(db),
                    currentUserId = currentUserId,
                    userEmail = userEmail
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var selectedTab by remember { mutableStateOf(FolioTab.LEDGER) }
    var invoicesSegment by remember { mutableStateOf(InvoicesHubSegment.INVOICES) }
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    BackHandler(enabled = activeSheet != null || selectedTab != FolioTab.LEDGER) {
        if (activeSheet != null) {
            activeSheet = null
        } else if (selectedTab != FolioTab.LEDGER) {
            selectedTab = FolioTab.LEDGER
        }
    }

    val dashboardData = (uiState as? UiState.Success<FolioDashboardData>)?.data

    AtelierPaperBackdrop {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        AtelierBottomBar(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        )
                    }
                },
                floatingActionButton = {
                    if (dashboardData != null && (selectedTab == FolioTab.INVOICES || selectedTab == FolioTab.EXPENSES)) {
                        val fabContentDesc = when {
                            selectedTab == FolioTab.EXPENSES -> stringResource(R.string.action_log_expense)
                            invoicesSegment == InvoicesHubSegment.CLIENTS -> stringResource(R.string.action_new_client)
                            invoicesSegment == InvoicesHubSegment.RECURRING -> stringResource(R.string.action_new_recurring)
                            else -> stringResource(R.string.action_new_invoice)
                        }
                        FloatingActionButton(
                            onClick = {
                                activeSheet = when {
                                    selectedTab == FolioTab.EXPENSES -> ActiveSheet.NewExpense
                                    invoicesSegment == InvoicesHubSegment.CLIENTS -> ActiveSheet.NewClient
                                    invoicesSegment == InvoicesHubSegment.RECURRING -> ActiveSheet.NewRecurring
                                    else -> ActiveSheet.NewInvoice
                                }
                            },
                            containerColor = folioColors.heroSurface,
                            contentColor = folioColors.heroOnSurface,
                            shape = CutCornerShape(topEnd = 12.dp, topStart = 2.dp, bottomStart = 2.dp, bottomEnd = 2.dp),
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
                            modifier = Modifier.testTag("fab_primary_action")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = fabContentDesc
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        AtelierNavigationRail(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AtelierMasthead(
                            sectionLabel = selectedTab.headerLabel,
                            sectionIndex = "0${selectedTab.ordinal + 1}",
                            timerState = timerState,
                            onTimerPillClick = { activeSheet = ActiveSheet.TimeStudio() },
                            onAccountClick = { activeSheet = ActiveSheet.StudioProfile }
                        )

                    when (val state = uiState) {
                        UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = folioColors.forest)
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = folioColors.terracottaSoft,
                                    border = BorderStroke(1.dp, folioColors.terracotta),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "SYNC ERROR",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = folioColors.terracotta
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Button(
                                            onClick = { viewModel.triggerRetry() },
                                            shape = MaterialTheme.shapes.small,
                                            colors = ButtonDefaults.buttonColors(containerColor = folioColors.forest)
                                        ) {
                                            Text(stringResource(R.string.error_retry))
                                        }
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            val currency = data.settings.currencyCode.ifBlank { "USD" }
                            val studioName = data.settings.businessName.ifBlank { "Independent Studio" }

                            Crossfade(
                                targetState = selectedTab,
                                animationSpec = tween(180),
                                label = "tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    FolioTab.LEDGER -> LedgerOverviewScreen(
                                        data = data,
                                        timerState = timerState,
                                        onCreateInvoice = { activeSheet = ActiveSheet.NewInvoice },
                                        onLogExpense = { activeSheet = ActiveSheet.NewExpense },
                                        onOpenTimeStudio = { activeSheet = ActiveSheet.TimeStudio() },
                                        onPauseTimer = { viewModel.pauseTimer() },
                                        onResumeTimer = { viewModel.resumeTimer() },
                                        onStopAndSaveTimer = { viewModel.stopAndSaveTimer() },
                                        onDiscardTimer = { viewModel.discardTimer() },
                                        onSendReminder = { inv ->
                                            viewModel.sendPaymentReminder(context, inv, studioName, currency)
                                        },
                                        onOpenInvoice = { activeSheet = ActiveSheet.ViewInvoice(it.id) },
                                        onOpenExpense = { activeSheet = ActiveSheet.ViewExpense(it.id) },
                                        onNavigateToTaxVault = { selectedTab = FolioTab.TAX_VAULT },
                                        onNavigateToInvoices = { selectedTab = FolioTab.INVOICES }
                                    )

                                    FolioTab.INVOICES -> InvoicesScreen(
                                        data = data,
                                        selectedSegment = invoicesSegment,
                                        onSelectSegment = { invoicesSegment = it },
                                        onNewInvoice = { activeSheet = ActiveSheet.NewInvoice },
                                        onOpenInvoice = { activeSheet = ActiveSheet.ViewInvoice(it.id) },
                                        onQuickMarkPaid = { inv ->
                                            viewModel.updateInvoiceStatus(inv.id, InvoiceStatus.PAID)
                                        },
                                        onSendReminder = { inv ->
                                            viewModel.sendPaymentReminder(context, inv, studioName, currency)
                                        },
                                        onNewRecurring = { activeSheet = ActiveSheet.NewRecurring },
                                        onEditRecurring = { activeSheet = ActiveSheet.EditRecurring(it) },
                                        onToggleRecurringActive = { viewModel.toggleRecurringTemplateActive(it) },
                                        onIssueRecurringNow = { tpl ->
                                            viewModel.issueInvoiceFromTemplate(tpl, data.settings)
                                        },
                                        onNewClient = { activeSheet = ActiveSheet.NewClient },
                                        onOpenClientDossier = { summary: ClientBillingSummary ->
                                            activeSheet = ActiveSheet.ViewClientDossier(
                                                clientKey = summary.clientName,
                                                clientId = summary.clientId
                                            )
                                        }
                                    )

                                    FolioTab.EXPENSES -> ExpensesScreen(
                                        data = data,
                                        onLogExpense = { activeSheet = ActiveSheet.NewExpense },
                                        onOpenExpense = { activeSheet = ActiveSheet.ViewExpense(it.id) }
                                    )

                                    FolioTab.TAX_VAULT -> TaxVaultScreen(
                                        data = data,
                                        onSaveTaxRates = { rate, se ->
                                            viewModel.saveTaxSettings(
                                                businessName = data.settings.businessName,
                                                businessEmail = data.settings.businessEmail,
                                                businessAddress = data.settings.businessAddress,
                                                currencyCode = data.settings.currencyCode,
                                                effectiveTaxRatePct = rate,
                                                includeSelfEmploymentTax = se,
                                                invoicePrefix = data.settings.invoicePrefix,
                                                defaultHourlyRateCents = data.settings.defaultHourlyRateCents
                                            )
                                        },
                                        onSaveQuarterPayment = { q, paidAmountCents, settled, notes ->
                                            viewModel.toggleQuarterSettled(
                                                quarterId = q.quarterId,
                                                taxYear = q.taxYear,
                                                quarter = q.quarter,
                                                amountCents = paidAmountCents,
                                                settled = settled,
                                                notes = notes
                                            )
                                        },
                                        onExportCsv = { selectedYear ->
                                            viewModel.exportTaxCsv(
                                                context = context,
                                                year = selectedYear,
                                                invoices = data.invoices,
                                                expenses = data.expenses,
                                                currencyCode = currency
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Active Modals & Sheets
    val data = dashboardData ?: return
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    val studioName = data.settings.businessName.ifBlank { "Independent Studio" }
    val nextInvoiceNum = Formatters.formatInvoiceNumber(
        data.settings.invoicePrefix,
        data.settings.nextInvoiceNumber
    )

    when (val sheet = activeSheet) {
        null -> Unit

        ActiveSheet.NewInvoice -> {
            InvoiceComposerDialog(
                initialInvoice = null,
                clients = data.clients,
                defaultInvoiceNumber = nextInvoiceNum,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { clientId, num, clientName, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = null,
                        clientId = clientId,
                        invoiceNumber = num,
                        clientName = clientName,
                        clientEmail = email,
                        status = st,
                        issueDateMillis = issue,
                        dueDateMillis = due,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.EditInvoice -> {
            InvoiceComposerDialog(
                initialInvoice = sheet.invoice,
                clients = data.clients,
                defaultInvoiceNumber = sheet.invoice.invoiceNumber,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { clientId, num, clientName, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = sheet.invoice.id,
                        clientId = clientId,
                        invoiceNumber = num,
                        clientName = clientName,
                        clientEmail = email,
                        status = st,
                        issueDateMillis = issue,
                        dueDateMillis = due,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.DuplicateInvoice -> {
            InvoiceComposerDialog(
                initialInvoice = null,
                duplicateFromInvoice = sheet.template,
                clients = data.clients,
                defaultInvoiceNumber = nextInvoiceNum,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { clientId, num, clientName, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = null,
                        clientId = clientId,
                        invoiceNumber = num,
                        clientName = clientName,
                        clientEmail = email,
                        status = st,
                        issueDateMillis = issue,
                        dueDateMillis = due,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.InvoiceFromClient -> {
            InvoiceComposerDialog(
                initialInvoice = null,
                prefillClient = sheet.client,
                clients = data.clients,
                defaultInvoiceNumber = nextInvoiceNum,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { clientId, num, clientName, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = null,
                        clientId = clientId,
                        invoiceNumber = num,
                        clientName = clientName,
                        clientEmail = email,
                        status = st,
                        issueDateMillis = issue,
                        dueDateMillis = due,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.InvoiceFromTimeEntries -> {
            val lineItems = remember(sheet.entries, currency) {
                TaxCalculator.convertTimeEntriesToLineItems(sheet.entries, currency)
            }
            val inferredClient = sheet.client ?: sheet.entries.firstOrNull()?.let { first ->
                data.clients.firstOrNull { c ->
                    (first.clientId.isNotBlank() && c.id == first.clientId) ||
                        (first.clientName.isNotBlank() && c.name.equals(first.clientName, ignoreCase = true))
                } ?: if (first.clientName.isNotBlank()) {
                    Client(id = first.clientId, name = first.clientName)
                } else null
            }
            InvoiceComposerDialog(
                initialInvoice = null,
                prefillClient = inferredClient,
                prefillLineItems = lineItems,
                clients = data.clients,
                defaultInvoiceNumber = nextInvoiceNum,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { clientId, num, clientName, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = null,
                        clientId = clientId,
                        invoiceNumber = num,
                        clientName = clientName,
                        clientEmail = email,
                        status = st,
                        issueDateMillis = issue,
                        dueDateMillis = due,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        markTimeEntryIdsBilled = sheet.entries.map { it.id },
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.ViewInvoice -> {
            val current = data.invoices.firstOrNull { it.id == sheet.invoiceId }
            if (current == null) {
                activeSheet = null
            } else {
                InvoiceDetailDialog(
                    invoice = current,
                    currencyCode = currency,
                    onUpdateStatus = { newStatus ->
                        viewModel.updateInvoiceStatus(current.id, newStatus)
                    },
                    onSendReminder = {
                        viewModel.sendPaymentReminder(context, current, studioName, currency)
                    },
                    onExportPdf = {
                        viewModel.exportInvoicePdf(
                            context = context,
                            invoice = current,
                            settings = data.settings
                        )
                    },
                    onDuplicate = { activeSheet = ActiveSheet.DuplicateInvoice(current) },
                    onEdit = { activeSheet = ActiveSheet.EditInvoice(current) },
                    onDelete = {
                        viewModel.deleteInvoice(current.id) { activeSheet = null }
                    },
                    onDismiss = { activeSheet = null }
                )
            }
        }

        ActiveSheet.NewClient -> {
            ClientComposerDialog(
                initialClient = null,
                defaultHourlyRateCents = data.settings.defaultHourlyRateCents,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { name, email, company, phone, address, rateCents, notes ->
                    viewModel.saveClient(
                        existingClientId = null,
                        name = name,
                        email = email,
                        company = company,
                        phone = phone,
                        address = address,
                        defaultHourlyRateCents = rateCents,
                        notes = notes,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.EditClient -> {
            ClientComposerDialog(
                initialClient = sheet.client,
                defaultHourlyRateCents = data.settings.defaultHourlyRateCents,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { name, email, company, phone, address, rateCents, notes ->
                    viewModel.saveClient(
                        existingClientId = sheet.client.id,
                        name = name,
                        email = email,
                        company = company,
                        phone = phone,
                        address = address,
                        defaultHourlyRateCents = rateCents,
                        notes = notes,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.ViewClientDossier -> {
            val summary = data.clientSummaries.firstOrNull {
                (sheet.clientId.isNotBlank() && it.clientId == sheet.clientId) ||
                    it.clientName.equals(sheet.clientKey, ignoreCase = true)
            }
            if (summary == null) {
                activeSheet = null
            } else {
                val clientRecord = data.clients.firstOrNull {
                    (summary.clientId.isNotBlank() && it.id == summary.clientId) ||
                        it.name.equals(summary.clientName, ignoreCase = true)
                }
                val clientInvoices = data.invoices.filter { inv ->
                    (summary.clientId.isNotBlank() && inv.clientId == summary.clientId) ||
                        inv.clientName.equals(summary.clientName, ignoreCase = true)
                }
                val unbilledLogs = data.unbilledTimeEntries.filter { entry ->
                    (summary.clientId.isNotBlank() && entry.clientId == summary.clientId) ||
                        entry.clientName.equals(summary.clientName, ignoreCase = true)
                }
                val prefillClientObj = clientRecord ?: Client(
                    id = summary.clientId,
                    name = summary.clientName,
                    email = summary.clientEmail,
                    company = summary.company,
                    defaultHourlyRateCents = summary.defaultHourlyRateCents.takeIf { it > 0L }
                        ?: data.settings.defaultHourlyRateCents
                )

                ClientDossierDialog(
                    summary = summary,
                    clientRecord = clientRecord,
                    clientInvoices = clientInvoices,
                    unbilledTimeEntries = unbilledLogs,
                    currencyCode = currency,
                    onCreateInvoiceForClient = {
                        activeSheet = ActiveSheet.InvoiceFromClient(prefillClientObj)
                    },
                    onStartTimerForClient = {
                        activeSheet = ActiveSheet.TimeStudio(initialClient = prefillClientObj)
                    },
                    onConvertUnbilledTime = { entries ->
                        activeSheet = ActiveSheet.InvoiceFromTimeEntries(entries, prefillClientObj)
                    },
                    onOpenInvoice = { inv -> activeSheet = ActiveSheet.ViewInvoice(inv.id) },
                    onEditClient = {
                        if (clientRecord != null) {
                            activeSheet = ActiveSheet.EditClient(clientRecord)
                        }
                    },
                    onDeleteClient = {
                        if (clientRecord != null) {
                            viewModel.deleteClient(clientRecord.id) { activeSheet = null }
                        }
                    },
                    onDismiss = { activeSheet = null }
                )
            }
        }

        ActiveSheet.NewRecurring -> {
            RecurringTemplateComposerDialog(
                initialTemplate = null,
                clients = data.clients,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { title, clientId, clientName, email, cadence, nextDate, dueInDays, taxPct, notes, lines ->
                    viewModel.saveRecurringTemplate(
                        existingTemplateId = null,
                        title = title,
                        clientId = clientId,
                        clientName = clientName,
                        clientEmail = email,
                        cadence = cadence,
                        nextIssueDateMillis = nextDate,
                        dueInDays = dueInDays,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        active = true,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.EditRecurring -> {
            RecurringTemplateComposerDialog(
                initialTemplate = sheet.template,
                clients = data.clients,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { title, clientId, clientName, email, cadence, nextDate, dueInDays, taxPct, notes, lines ->
                    viewModel.saveRecurringTemplate(
                        existingTemplateId = sheet.template.id,
                        title = title,
                        clientId = clientId,
                        clientName = clientName,
                        clientEmail = email,
                        cadence = cadence,
                        nextIssueDateMillis = nextDate,
                        dueInDays = dueInDays,
                        taxRatePct = taxPct,
                        notes = notes,
                        lineItems = lines,
                        active = sheet.template.active,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDelete = {
                    viewModel.deleteRecurringTemplate(sheet.template.id) { activeSheet = null }
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.TimeStudio -> {
            TimeStudioDialog(
                timerState = timerState,
                clients = data.clients,
                timeEntries = data.timeEntries,
                defaultHourlyRateCents = data.settings.defaultHourlyRateCents,
                currencyCode = currency,
                initialClient = sheet.initialClient,
                isSaving = isSaving,
                onStartTimer = { clientId, clientName, project, desc, rateCents ->
                    viewModel.startTimer(clientId, clientName, project, desc, rateCents)
                },
                onPauseTimer = { viewModel.pauseTimer() },
                onResumeTimer = { viewModel.resumeTimer() },
                onStopAndSaveTimer = { viewModel.stopAndSaveTimer() },
                onDiscardTimer = { viewModel.discardTimer() },
                onLogManualTime = { clientId, clientName, project, desc, minutes, rateCents ->
                    viewModel.logManualTimeEntry(
                        existingEntryId = null,
                        clientId = clientId,
                        clientName = clientName,
                        projectName = project,
                        description = desc,
                        durationMinutes = minutes,
                        hourlyRateCents = rateCents
                    )
                },
                onConvertToInvoice = { entries ->
                    activeSheet = ActiveSheet.InvoiceFromTimeEntries(entries, sheet.initialClient)
                },
                onDeleteTimeEntry = { entryId -> viewModel.deleteTimeEntry(entryId) },
                onDismiss = { activeSheet = null }
            )
        }

        ActiveSheet.NewExpense -> {
            ExpenseComposerDialog(
                initialExpense = null,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { merchant, cat, cents, date, ded, uri, notes ->
                    viewModel.saveExpense(
                        context = context,
                        existingExpenseId = null,
                        merchant = merchant,
                        category = cat,
                        amountCents = cents,
                        dateMillis = date,
                        deductible = ded,
                        existingReceiptPath = "",
                        newReceiptUri = uri,
                        notes = notes,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.EditExpense -> {
            ExpenseComposerDialog(
                initialExpense = sheet.expense,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { merchant, cat, cents, date, ded, uri, notes ->
                    viewModel.saveExpense(
                        context = context,
                        existingExpenseId = sheet.expense.id,
                        merchant = merchant,
                        category = cat,
                        amountCents = cents,
                        dateMillis = date,
                        deductible = ded,
                        existingReceiptPath = sheet.expense.receiptLocalPath,
                        newReceiptUri = uri,
                        notes = notes,
                        onSuccess = { activeSheet = null }
                    )
                },
                onDismiss = { activeSheet = null }
            )
        }

        is ActiveSheet.ViewExpense -> {
            val current = data.expenses.firstOrNull { it.id == sheet.expenseId }
            if (current == null) {
                activeSheet = null
            } else {
                ExpenseDetailDialog(
                    expense = current,
                    currencyCode = currency,
                    onEdit = { activeSheet = ActiveSheet.EditExpense(current) },
                    onDelete = {
                        viewModel.deleteExpense(current.id) { activeSheet = null }
                    },
                    onDismiss = { activeSheet = null }
                )
            }
        }

        ActiveSheet.StudioProfile -> {
            StudioProfileDialog(
                userEmail = userEmail,
                settings = data.settings,
                onSaveStudio = { name, email, addr, curr, prefix, defaultRateCents ->
                    viewModel.saveTaxSettings(
                        businessName = name,
                        businessEmail = email,
                        businessAddress = addr,
                        currencyCode = curr,
                        effectiveTaxRatePct = data.settings.effectiveTaxRatePct,
                        includeSelfEmploymentTax = data.settings.includeSelfEmploymentTax,
                        invoicePrefix = prefix,
                        defaultHourlyRateCents = defaultRateCents
                    )
                },
                onSignOut = {
                    activeSheet = null
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                onDismiss = { activeSheet = null }
            )
        }
    }
}
