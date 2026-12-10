package com.example

import android.app.Activity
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.billing.PlayBillingManager
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.InvoiceStatus
import com.example.data.model.UiState
import com.example.data.repository.FirestoreLedgerRepository
import com.example.domain.Formatters
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.components.AccountAndStudioDialog
import com.example.ui.components.EditorialMasthead
import com.example.ui.components.FolioPaywallDialog
import com.example.ui.components.SwissBottomIndexBar
import com.example.ui.components.SwissNavigationRail
import com.example.ui.screens.ExpenseComposerDialog
import com.example.ui.screens.ExpenseDetailDialog
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.InvoiceComposerDialog
import com.example.ui.screens.InvoiceDetailDialog
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.LedgerOverviewScreen
import com.example.ui.screens.TaxVaultScreen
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
    LEDGER(R.string.nav_ledger, "LEDGER OVERVIEW"),
    INVOICES(R.string.nav_invoices, "CLIENT INVOICES"),
    EXPENSES(R.string.nav_expenses, "EXPENSE VAULT"),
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
    if (user != null) {
        key(user.uid) {
            FolioAuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty()
            )
        }
    } else {
        AuthScreen(onAuthSuccess = {})
    }
}

private sealed interface ActiveSheet {
    data object NewInvoice : ActiveSheet
    data class EditInvoice(val invoice: Invoice) : ActiveSheet
    data class DuplicateInvoice(val template: Invoice) : ActiveSheet
    data class ViewInvoice(val invoiceId: String) : ActiveSheet
    data object NewExpense : ActiveSheet
    data class EditExpense(val expense: Expense) : ActiveSheet
    data class ViewExpense(val expenseId: String) : ActiveSheet
    data object Paywall : ActiveSheet
    data object AccountAndStudio : ActiveSheet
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
                    userEmail = userEmail,
                    billingManager = PlayBillingManager(app)
                )
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSubscription()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var selectedTab by remember { mutableStateOf(FolioTab.LEDGER) }
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    BackHandler(enabled = activeSheet != null || selectedTab != FolioTab.LEDGER) {
        if (activeSheet != null) {
            activeSheet = null
        } else if (selectedTab != FolioTab.LEDGER) {
            selectedTab = FolioTab.LEDGER
        }
    }

    val dashboardData = (uiState as? UiState.Success<FolioDashboardData>)?.data

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                )
            },
            bottomBar = {
                if (!useRail) {
                    SwissBottomIndexBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            },
            floatingActionButton = {
                if (dashboardData != null && (selectedTab == FolioTab.INVOICES || selectedTab == FolioTab.EXPENSES)) {
                    FloatingActionButton(
                        onClick = {
                            if (selectedTab == FolioTab.INVOICES) {
                                if (dashboardData.canCreateFreeInvoice) activeSheet = ActiveSheet.NewInvoice
                                else activeSheet = ActiveSheet.Paywall
                            } else {
                                if (dashboardData.canCreateFreeExpense) activeSheet = ActiveSheet.NewExpense
                                else activeSheet = ActiveSheet.Paywall
                            }
                        },
                        containerColor = folioColors.accentRed,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        shape = MaterialTheme.shapes.small,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                        modifier = Modifier.testTag("fab_primary_action")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = if (selectedTab == FolioTab.INVOICES) {
                                stringResource(R.string.action_new_invoice)
                            } else {
                                stringResource(R.string.action_log_expense)
                            }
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
                    SwissNavigationRail(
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
                    EditorialMasthead(
                        sectionLabel = selectedTab.headerLabel,
                        isPro = dashboardData?.billing?.isProActive == true,
                        onTierBadgeClick = { activeSheet = ActiveSheet.Paywall },
                        onAccountClick = { activeSheet = ActiveSheet.AccountAndStudio }
                    )

                    when (val state = uiState) {
                        UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = folioColors.accentRed)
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
                                    color = folioColors.accentRedSoft,
                                    border = BorderStroke(1.dp, folioColors.accentRed),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "SYNC ERROR",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = folioColors.accentRed
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Button(
                                            onClick = { viewModel.triggerRetry() },
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(stringResource(R.string.error_retry).uppercase())
                                        }
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            Crossfade(
                                targetState = selectedTab,
                                animationSpec = tween(180),
                                label = "tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    FolioTab.LEDGER -> LedgerOverviewScreen(
                                        data = data,
                                        onCreateInvoice = {
                                            activeSheet = if (data.canCreateFreeInvoice) ActiveSheet.NewInvoice
                                            else ActiveSheet.Paywall
                                        },
                                        onLogExpense = {
                                            activeSheet = if (data.canCreateFreeExpense) ActiveSheet.NewExpense
                                            else ActiveSheet.Paywall
                                        },
                                        onOpenInvoice = { activeSheet = ActiveSheet.ViewInvoice(it.id) },
                                        onOpenExpense = { activeSheet = ActiveSheet.ViewExpense(it.id) },
                                        onNavigateToTaxVault = { selectedTab = FolioTab.TAX_VAULT },
                                        onNavigateToInvoices = { selectedTab = FolioTab.INVOICES }
                                    )

                                    FolioTab.INVOICES -> InvoicesScreen(
                                        data = data,
                                        onNewInvoice = {
                                            activeSheet = if (data.canCreateFreeInvoice) ActiveSheet.NewInvoice
                                            else ActiveSheet.Paywall
                                        },
                                        onOpenInvoice = { activeSheet = ActiveSheet.ViewInvoice(it.id) },
                                        onQuickMarkPaid = { inv ->
                                            viewModel.updateInvoiceStatus(inv.id, InvoiceStatus.PAID)
                                        }
                                    )

                                    FolioTab.EXPENSES -> ExpensesScreen(
                                        data = data,
                                        onLogExpense = {
                                            activeSheet = if (data.canCreateFreeExpense) ActiveSheet.NewExpense
                                            else ActiveSheet.Paywall
                                        },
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
                                                invoicePrefix = data.settings.invoicePrefix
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
                                            if (data.billing.isProActive) {
                                                viewModel.exportTaxCsv(
                                                    context = context,
                                                    year = selectedYear,
                                                    invoices = data.invoices,
                                                    expenses = data.expenses,
                                                    currencyCode = data.settings.currencyCode.ifBlank { "USD" }
                                                )
                                            } else {
                                                activeSheet = ActiveSheet.Paywall
                                            }
                                        },
                                        onOpenPaywall = { activeSheet = ActiveSheet.Paywall }
                                    )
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

    when (val sheet = activeSheet) {
        null -> Unit
        ActiveSheet.NewInvoice -> {
            InvoiceComposerDialog(
                initialInvoice = null,
                defaultInvoiceNumber = Formatters.formatInvoiceNumber(
                    data.settings.invoicePrefix,
                    data.settings.nextInvoiceNumber
                ),
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { num, client, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = null,
                        invoiceNumber = num,
                        clientName = client,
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
                defaultInvoiceNumber = sheet.invoice.invoiceNumber,
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { num, client, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = sheet.invoice.id,
                        invoiceNumber = num,
                        clientName = client,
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
                defaultInvoiceNumber = Formatters.formatInvoiceNumber(
                    data.settings.invoicePrefix,
                    data.settings.nextInvoiceNumber
                ),
                currencyCode = currency,
                isSaving = isSaving,
                onSave = { num, client, email, st, issue, due, taxPct, notes, lines ->
                    viewModel.saveInvoice(
                        existingInvoiceId = null,
                        invoiceNumber = num,
                        clientName = client,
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
                    onExportPdf = {
                        viewModel.exportInvoicePdf(
                            context = context,
                            invoice = current,
                            settings = data.settings,
                            isPro = data.billing.isProActive
                        )
                    },
                    onDuplicate = {
                        activeSheet = if (data.canCreateFreeInvoice) {
                            ActiveSheet.DuplicateInvoice(current)
                        } else {
                            ActiveSheet.Paywall
                        }
                    },
                    onEdit = { activeSheet = ActiveSheet.EditInvoice(current) },
                    onDelete = {
                        viewModel.deleteInvoice(current.id) { activeSheet = null }
                    },
                    onDismiss = { activeSheet = null }
                )
            }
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

        ActiveSheet.Paywall -> {
            FolioPaywallDialog(
                billing = data.billing,
                onSelectPlan = { offer ->
                    val activity = context as? Activity
                    if (activity != null) {
                        viewModel.launchSubscription(activity, offer)
                    }
                },
                onRestorePurchases = { viewModel.refreshSubscription() },
                onDismiss = {
                    viewModel.clearBillingMessage()
                    activeSheet = null
                }
            )
        }

        ActiveSheet.AccountAndStudio -> {
            AccountAndStudioDialog(
                userEmail = userEmail,
                isPro = data.billing.isProActive,
                settings = data.settings,
                onSaveStudio = { name, email, addr, curr, prefix ->
                    viewModel.saveTaxSettings(
                        businessName = name,
                        businessEmail = email,
                        businessAddress = addr,
                        currencyCode = curr,
                        effectiveTaxRatePct = data.settings.effectiveTaxRatePct,
                        includeSelfEmploymentTax = data.settings.includeSelfEmploymentTax,
                        invoicePrefix = prefix
                    )
                },
                onOpenUpgrade = { activeSheet = ActiveSheet.Paywall },
                onSignOut = {
                    activeSheet = null
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                onDismiss = { activeSheet = null }
            )
        }
    }
}
