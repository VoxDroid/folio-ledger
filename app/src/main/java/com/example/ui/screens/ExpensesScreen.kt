package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Expense
import com.example.data.model.ExpenseCategory
import com.example.domain.Formatters
import com.example.export.ReceiptStorage
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import com.example.ui.components.SwissEditorialTabStrip
import com.example.ui.components.SwissExpenseCategoryBars
import com.example.ui.components.SwissSearchField
import com.example.ui.components.SwissSectionHeader
import com.example.ui.theme.HeroEditorialNumericStyle
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

@Composable
fun ExpensesScreen(
    data: FolioDashboardData,
    onLogExpense: () -> Unit,
    onOpenExpense: (Expense) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var deductibleOnly by remember { mutableStateOf(false) }

    val filtered = remember(data.expenses, selectedCategory, searchQuery, deductibleOnly) {
        val q = searchQuery.trim()
        data.expenses.filter { exp ->
            val matchesCat = selectedCategory == null || exp.expenseCategory == selectedCategory
            val matchesDed = !deductibleOnly || exp.deductible
            val matchesSearch = q.isEmpty() ||
                exp.merchant.contains(q, ignoreCase = true) ||
                exp.notes.contains(q, ignoreCase = true) ||
                exp.expenseCategory.label.contains(q, ignoreCase = true)
            matchesCat && matchesDed && matchesSearch
        }
    }

    val categoryTabs = remember(selectedCategory) {
        listOf("ALL" to (selectedCategory == null)) +
            ExpenseCategory.entries.map { cat ->
                cat.label.uppercase() to (selectedCategory == cat)
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SwissSectionHeader(
                indexLabel = "01",
                title = "Expense & Receipt Vault",
                actionLabel = if (data.billing.isProActive) "${data.expenses.size} LOGGED"
                else "${data.expenses.size}/${FolioViewModel.FREE_EXPENSE_LIMIT} FREE",
                onActionClick = onLogExpense
            )
        }

        // Direct-on-paper deductible total + receipt count
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TOTAL DEDUCTIBLE WRITE-OFFS",
                        style = MaterialTheme.typography.labelSmall,
                        color = folioColors.positiveGreen
                    )
                    Text(
                        text = "${data.expenses.count { it.receiptLocalPath.isNotBlank() }} RECEIPTS VAULTED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = Formatters.formatCents(data.summary.deductibleExpensesCents, currency),
                    style = HeroEditorialNumericStyle,
                    color = MaterialTheme.colorScheme.onBackground
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        // Category bar matrix when data exists (tap to filter)
        if (data.summary.categoryTotals.isNotEmpty()) {
            item {
                SwissExpenseCategoryBars(
                    categoryTotals = data.summary.categoryTotals,
                    totalExpensesCents = data.summary.deductibleExpensesCents + data.summary.nonDeductibleExpensesCents,
                    currencyCode = currency,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { cat ->
                        selectedCategory = if (selectedCategory == cat) null else cat
                    }
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SwissSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search merchant, category, or memo...",
                    testTag = "expenses_search_input"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = deductibleOnly,
                        onClick = { deductibleOnly = !deductibleOnly },
                        label = { Text("DEDUCTIBLE ONLY", style = MaterialTheme.typography.labelSmall) },
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("deductible_only_chip")
                    )
                    Text(
                        text = "${filtered.size} SHOWING",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            SwissEditorialTabStrip(
                items = categoryTabs,
                onSelectIndex = { idx ->
                    selectedCategory = if (idx == 0) null else ExpenseCategory.entries[idx - 1]
                }
            )
        }

        if (filtered.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.empty_expenses_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.empty_expenses_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onLogExpense,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(
                            text = "  ${stringResource(R.string.action_log_expense).uppercase()}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    HorizontalDivider(color = folioColors.hairlineRule)
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, exp -> exp.id }) { idx, expense ->
                val indexStr = (idx + 1).toString().padStart(2, '0')
                val receiptFile = remember(expense.receiptLocalPath) {
                    ReceiptStorage.resolveReceiptFile(context, expense.receiptLocalPath)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { onOpenExpense(expense) }
                            .padding(vertical = 12.dp)
                            .testTag("expense_row_${expense.merchant}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = indexStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(30.dp)
                        )

                        if (receiptFile != null) {
                            Surface(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground),
                                shape = MaterialTheme.shapes.extraSmall,
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(38.dp)
                            ) {
                                AsyncImage(
                                    model = receiptFile,
                                    contentDescription = stringResource(R.string.cd_receipt_preview),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = expense.expenseCategory.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (expense.deductible) folioColors.positiveGreen
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (expense.receiptLocalPath.isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.Outlined.AttachFile,
                                        contentDescription = "Receipt attached",
                                        tint = folioColors.accentRed,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = expense.merchant,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatDate(expense.dateMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatCents(expense.amountCents, currency),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    HorizontalDivider(color = folioColors.hairlineRule)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
fun ExpenseDetailDialog(
    expense: Expense,
    currencyCode: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val folioColors = LocalFolioColors.current
    val receiptFile = remember(expense.receiptLocalPath) {
        ReceiptStorage.resolveReceiptFile(context, expense.receiptLocalPath)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = expense.expenseCategory.label.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.accentRed
                    )
                    Row {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit expense")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_expense_button")) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete expense",
                                tint = folioColors.accentRed
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close")
                        }
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Text(
                    text = expense.merchant,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = Formatters.formatCents(expense.amountCents, currencyCode),
                    style = HeroEditorialNumericStyle,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${Formatters.formatDate(expense.dateMillis)}  •  ${if (expense.deductible) "Tax Deductible" else "Non-Deductible"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (expense.notes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, folioColors.hairlineRule),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = expense.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (receiptFile != null) {
                    Text(
                        text = "VAULTED RECEIPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AsyncImage(
                        model = receiptFile,
                        contentDescription = stringResource(R.string.cd_receipt_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                    )
                }
            }
        }
    }
}

@Composable
fun ExpenseComposerDialog(
    initialExpense: Expense?,
    currencyCode: String,
    isSaving: Boolean,
    onSave: (
        merchant: String,
        category: ExpenseCategory,
        amountCents: Long,
        dateMillis: Long,
        deductible: Boolean,
        newReceiptUri: Uri?,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var merchant by remember { mutableStateOf(initialExpense?.merchant ?: "") }
    var amountText by remember {
        mutableStateOf(
            initialExpense?.let { Formatters.centsToEditableDollars(it.amountCents) } ?: ""
        )
    }
    var category by remember { mutableStateOf(initialExpense?.expenseCategory ?: ExpenseCategory.SOFTWARE) }
    var deductible by remember { mutableStateOf(initialExpense?.deductible ?: true) }
    var notes by remember { mutableStateOf(initialExpense?.notes ?: "") }
    var selectedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) selectedReceiptUri = uri }
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onBackground),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initialExpense == null) "LOG EXPENSE" else "EDIT EXPENSE",
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.accentRed
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it.take(120) },
                    label = { Text("Merchant / Vendor *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_merchant_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.take(12) },
                    label = { Text("Amount ($currencyCode) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                Text("CATEGORY", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label.uppercase(), style = MaterialTheme.typography.labelSmall) },
                            shape = MaterialTheme.shapes.extraSmall
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tax Deductible", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Subtracts from taxable freelance net profit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = deductible,
                        onCheckedChange = { deductible = it }
                    )
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("attach_receipt_button")
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null)
                    Text(
                        text = when {
                            selectedReceiptUri != null -> "  RECEIPT SELECTED (TAP TO REPLACE)"
                            !initialExpense?.receiptLocalPath.isNullOrBlank() -> "  REPLACE ATTACHED RECEIPT"
                            else -> "  ATTACH RECEIPT PHOTO"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                if (selectedReceiptUri != null) {
                    AsyncImage(
                        model = selectedReceiptUri,
                        contentDescription = stringResource(R.string.cd_receipt_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Memo / Business Purpose") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.accentRed
                    )
                }

                Button(
                    onClick = {
                        val cents = Formatters.parseDollarsToCents(amountText)
                        when {
                            merchant.trim().isEmpty() -> validationError = "Enter a merchant name."
                            cents == null || cents <= 0L -> validationError = "Enter an amount greater than 0."
                            else -> {
                                validationError = null
                                onSave(
                                    merchant.trim(),
                                    category,
                                    cents,
                                    initialExpense?.dateMillis ?: System.currentTimeMillis(),
                                    deductible,
                                    selectedReceiptUri,
                                    notes.trim()
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_expense_button")
                ) {
                    Text(
                        text = if (isSaving) "SAVING..." else "SAVE EXPENSE",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
