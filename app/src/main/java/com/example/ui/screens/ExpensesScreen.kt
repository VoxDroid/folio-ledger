package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierCategoryBreakdown
import com.example.ui.components.AtelierDoubleRule
import com.example.ui.components.AtelierEmptyState
import com.example.ui.components.AtelierLedgerRow
import com.example.ui.components.AtelierSectionHeader
import com.example.ui.components.AtelierSplitCurrency
import com.example.ui.components.AtelierStatusBadge
import com.example.ui.components.AtelierVoucherSlip
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

@Composable
fun ExpensesScreen(
    data: FolioDashboardData,
    onLogExpense: () -> Unit,
    onOpenExpense: (Expense) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var deductibleOnly by remember { mutableStateOf(false) }

    val filtered = remember(data.expenses, searchQuery, selectedCategory, deductibleOnly) {
        data.expenses.filter { exp ->
            val matchCat = selectedCategory == null || exp.expenseCategory == selectedCategory
            val matchDed = !deductibleOnly || exp.deductible
            val q = searchQuery.trim()
            val matchQuery = q.isEmpty() ||
                exp.merchant.contains(q, ignoreCase = true) ||
                exp.notes.contains(q, ignoreCase = true) ||
                exp.expenseCategory.label.contains(q, ignoreCase = true)
            matchCat && matchDed && matchQuery
        }
    }

    val totalSpendCents = data.summary.deductibleExpensesCents + data.summary.nonDeductibleExpensesCents

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Open-paper architectural metric band (NO rounded KPI cards)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "TAX DEDUCTIBLE",
                                style = MaterialTheme.typography.labelSmall,
                                color = folioColors.forest
                            )
                            AtelierSplitCurrency(
                                formattedAmount = Formatters.formatCents(data.summary.deductibleExpensesCents, currency),
                                color = folioColors.forest,
                                large = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .width(0.75.dp)
                                .fillMaxHeight()
                                .background(folioColors.hairlineRule)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "TOTAL VAULTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AtelierSplitCurrency(
                                formattedAmount = Formatters.formatCents(totalSpendCents, currency),
                                color = MaterialTheme.colorScheme.onBackground,
                                large = false
                            )
                        }
                    }
                    AtelierDoubleRule()
                }
            }

            // Open-paper Typographic Category Index
            if (data.summary.categoryTotals.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AtelierSectionHeader(
                            eyebrow = "01 — ALLOCATION",
                            title = "Expense Breakdown",
                            actionLabel = if (selectedCategory != null) "Reset" else null,
                            onAction = if (selectedCategory != null) {
                                { selectedCategory = null }
                            } else null
                        )
                        AtelierCategoryBreakdown(
                            categoryTotals = data.summary.categoryTotals,
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            currencyCode = currency
                        )
                    }
                }
            }

            // Crisp architectural search + underlined index filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Filter by merchant, category, or note") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expenses_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        EditorialFilterTab(
                            label = "DEDUCTIBLE ONLY",
                            selected = deductibleOnly,
                            onClick = { deductibleOnly = !deductibleOnly }
                        )
                        ExpenseCategory.entries.forEach { cat ->
                            EditorialFilterTab(
                                label = cat.label.uppercase(),
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategory = if (selectedCategory == cat) null else cat
                                }
                            )
                        }
                    }
                    HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)
                }
            }

            // Ruled Receipt Register (NO stacked cards)
            if (filtered.isEmpty()) {
                item {
                    AtelierEmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = stringResource(R.string.empty_expenses_title),
                        body = stringResource(R.string.empty_expenses_body),
                        ctaLabel = stringResource(R.string.action_log_expense),
                        onCtaClick = onLogExpense
                    )
                }
            } else {
                itemsIndexed(filtered, key = { _, item -> item.id }) { idx, expense ->
                    ExpenseRegisterRow(
                        indexNumber = (idx + 1).toString().padStart(2, '0'),
                        expense = expense,
                        currencyCode = currency,
                        onClick = { onOpenExpense(expense) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }
}

@Composable
private fun EditorialFilterTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) folioColors.terracotta else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(2.dp)
                .background(if (selected) folioColors.terracotta else Color.Transparent)
        )
    }
}

@Composable
private fun ExpenseRegisterRow(
    indexNumber: String,
    expense: Expense,
    currencyCode: String,
    onClick: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    val context = LocalContext.current
    val receiptFile = remember(expense.receiptLocalPath) {
        ReceiptStorage.resolveReceiptFile(context, expense.receiptLocalPath)
    }

    AtelierLedgerRow(
        accentColor = if (expense.deductible) folioColors.forest else MaterialTheme.colorScheme.outline,
        indexNumber = indexNumber,
        onClick = onClick,
        modifier = Modifier.testTag("expense_card_${expense.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (receiptFile != null) {
                    AsyncImage(
                        model = receiptFile,
                        contentDescription = stringResource(R.string.cd_receipt_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${expense.expenseCategory.label.uppercase()} • ${if (expense.deductible) "DEDUCTIBLE" else "PERSONAL"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (expense.deductible) folioColors.forest else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = expense.merchant,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatDate(expense.dateMillis) +
                            if (receiptFile != null) " • Receipt attached" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "-${Formatters.formatCents(expense.amountCents, currencyCode)}",
                style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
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
    val folioColors = LocalFolioColors.current
    val context = LocalContext.current
    val receiptFile = remember(expense.receiptLocalPath) {
        ReceiptStorage.resolveReceiptFile(context, expense.receiptLocalPath)
    }
    var confirmDelete by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(2.dp),
            border = BorderStroke(1.dp, folioColors.ruleStrong.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ARCHIVAL VOUCHER • ${expense.expenseCategory.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.terracotta
                        )
                        Text(
                            text = expense.merchant,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                // Perforated Canvas Voucher Slip
                AtelierVoucherSlip {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "VOUCHER TOTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AtelierSplitCurrency(
                                formattedAmount = Formatters.formatCents(expense.amountCents, currencyCode),
                                color = MaterialTheme.colorScheme.onSurface,
                                large = false
                            )
                        }
                        AtelierStatusBadge(
                            label = if (expense.deductible) "Deductible" else "Personal",
                            containerColor = if (expense.deductible) folioColors.forestSoft else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (expense.deductible) folioColors.forest else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = folioColors.hairlineRule)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("DATE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatDate(expense.dateMillis), style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle))
                    }
                    if (expense.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = expense.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (receiptFile != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "VAULTED RECEIPT SCAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AsyncImage(
                            model = receiptFile,
                            contentDescription = stringResource(R.string.cd_receipt_preview),
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("EDIT VOUCHER", style = MaterialTheme.typography.labelLarge)
                }

                if (confirmDelete) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { confirmDelete = false },
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("CANCEL")
                        }
                        Button(
                            onClick = onDelete,
                            shape = RoundedCornerShape(2.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = folioColors.terracotta),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("DELETE")
                        }
                    }
                } else {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = folioColors.terracotta, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("DELETE EXPENSE", style = MaterialTheme.typography.labelSmall, color = folioColors.terracotta)
                    }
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
    val context = LocalContext.current
    val now = remember { System.currentTimeMillis() }

    var merchant by remember(initialExpense) { mutableStateOf(initialExpense?.merchant.orEmpty()) }
    var category by remember(initialExpense) { mutableStateOf(initialExpense?.expenseCategory ?: ExpenseCategory.SOFTWARE) }
    var amountInput by remember(initialExpense) {
        mutableStateOf(
            if (initialExpense != null) Formatters.centsToEditableDollars(initialExpense.amountCents) else ""
        )
    }
    var dateMillis by remember(initialExpense) { mutableLongStateOf(initialExpense?.dateMillis ?: now) }
    var deductible by remember(initialExpense) { mutableStateOf(initialExpense?.deductible ?: true) }
    var notes by remember(initialExpense) { mutableStateOf(initialExpense?.notes.orEmpty()) }
    var pickedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val existingReceiptFile = remember(initialExpense?.receiptLocalPath) {
        initialExpense?.receiptLocalPath?.let { ReceiptStorage.resolveReceiptFile(context, it) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedReceiptUri = uri
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(2.dp),
            border = BorderStroke(1.dp, folioColors.ruleStrong.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (initialExpense == null) "NEW VOUCHER" else "EDIT VOUCHER",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.terracotta
                        )
                        Text(
                            text = "Receipt Vault",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                AtelierDoubleRule()

                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it.take(120) },
                    label = { Text("Merchant / Vendor") },
                    placeholder = { Text("e.g. Figma, Linear, WeWork") },
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_merchant_input")
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.take(12) },
                    label = { Text("Amount ($currencyCode)") },
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_amount_input")
                )

                Text(
                    text = "CATEGORY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                            label = { Text(cat.label) },
                            shape = RoundedCornerShape(2.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Today" to now,
                        "Yesterday" to (now - 86_400_000L),
                        "3 days ago" to (now - 3 * 86_400_000L),
                        "7 days ago" to (now - 7 * 86_400_000L)
                    ).forEach { (label, millis) ->
                        val sameDay = Formatters.formatDate(dateMillis) == Formatters.formatDate(millis)
                        FilterChip(
                            selected = sameDay,
                            onClick = { dateMillis = millis },
                            label = { Text(label) },
                            shape = RoundedCornerShape(2.dp)
                        )
                    }
                }

                AtelierCard(contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tax Deductible Business Expense",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Reduces your taxable net profit in Tax Vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = deductible,
                            onCheckedChange = { deductible = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onTertiary,
                                checkedTrackColor = folioColors.forest
                            ),
                            modifier = Modifier.testTag("expense_deductible_switch")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("attach_receipt_button")
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pickedReceiptUri != null || existingReceiptFile != null) {
                            "REPLACE RECEIPT PHOTO"
                        } else {
                            "ATTACH RECEIPT PHOTO"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                val previewModel: Any? = pickedReceiptUri ?: existingReceiptFile
                if (previewModel != null) {
                    AsyncImage(
                        model = previewModel,
                        contentDescription = stringResource(R.string.cd_receipt_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(400) },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.terracotta
                    )
                }

                Button(
                    onClick = {
                        val cents = Formatters.parseDollarsToCents(amountInput)
                        when {
                            merchant.trim().isEmpty() -> error = "Please enter a merchant or vendor."
                            cents == null || cents <= 0L -> error = "Please enter an amount greater than 0."
                            else -> {
                                error = null
                                onSave(
                                    merchant.trim(),
                                    category,
                                    cents,
                                    dateMillis,
                                    deductible,
                                    pickedReceiptUri,
                                    notes.trim()
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.terracotta,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_expense_button")
                ) {
                    Text(
                        text = if (isSaving) "SAVING..." else "SAVE VOUCHER",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
