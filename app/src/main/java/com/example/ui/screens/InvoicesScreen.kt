package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.ui.FolioDashboardData
import com.example.ui.FolioViewModel
import com.example.ui.components.StatusStampBadge
import com.example.ui.components.SwissEditorialTabStrip
import com.example.ui.components.SwissSearchField
import com.example.ui.components.SwissSectionHeader
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

@Composable
fun InvoicesScreen(
    data: FolioDashboardData,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (Invoice) -> Unit,
    onQuickMarkPaid: (Invoice) -> Unit,
    modifier: Modifier = Modifier
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }
    var selectedFilter by remember { mutableStateOf<InvoiceStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(data.invoices, selectedFilter, searchQuery) {
        val q = searchQuery.trim()
        data.invoices.filter { inv ->
            val matchesStatus = when (selectedFilter) {
                null -> true
                InvoiceStatus.OVERDUE -> TaxCalculator.isInvoiceEffectivelyOverdue(inv)
                else -> inv.invoiceStatus == selectedFilter
            }
            val matchesSearch = q.isEmpty() ||
                inv.clientName.contains(q, ignoreCase = true) ||
                inv.invoiceNumber.contains(q, ignoreCase = true) ||
                inv.clientEmail.contains(q, ignoreCase = true)
            matchesStatus && matchesSearch
        }
    }

    val tabItems = remember(data.invoices, selectedFilter) {
        listOf("ALL (${data.invoices.size})" to (selectedFilter == null)) +
            InvoiceStatus.entries.map { st ->
                val count = if (st == InvoiceStatus.OVERDUE) {
                    data.invoices.count { TaxCalculator.isInvoiceEffectivelyOverdue(it) }
                } else {
                    data.invoices.count { it.invoiceStatus == st }
                }
                "${st.name} ($count)" to (selectedFilter == st)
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
                title = "Client Invoices",
                actionLabel = if (data.billing.isProActive) "${data.invoices.size} ON FILE"
                else "${data.invoices.size}/${FolioViewModel.FREE_INVOICE_LIMIT} FREE",
                onActionClick = onNewInvoice
            )
        }

        // Intersecting 2-column AR summary
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "COLLECTED • ${data.summary.collectionRatePct}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.positiveGreen
                        )
                        Text(
                            text = Formatters.formatCents(data.summary.grossPaidCents, currency),
                            style = MaterialTheme.typography.headlineMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        color = folioColors.hairlineRule
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp, horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "OUTSTANDING",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (data.summary.overdueCents > 0L) folioColors.accentRed
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatCents(
                                data.summary.outstandingSentCents + data.summary.overdueCents,
                                currency
                            ),
                            style = MaterialTheme.typography.headlineMedium.merge(TabularMonoStyle),
                            color = if (data.summary.overdueCents > 0L) folioColors.accentRed
                            else MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onBackground)
            }
        }

        item {
            SwissSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search client, email, or invoice #...",
                testTag = "invoices_search_input"
            )
        }

        item {
            SwissEditorialTabStrip(
                items = tabItems,
                onSelectIndex = { idx ->
                    selectedFilter = if (idx == 0) null else InvoiceStatus.entries[idx - 1]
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
                        text = stringResource(R.string.empty_invoices_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.empty_invoices_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onNewInvoice,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(
                            text = "  ${stringResource(R.string.action_new_invoice).uppercase()}",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    HorizontalDivider(color = folioColors.hairlineRule)
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, inv -> inv.id }) { idx, invoice ->
                val indexStr = (idx + 1).toString().padStart(2, '0')
                val effectivelyOverdue = TaxCalculator.isInvoiceEffectivelyOverdue(invoice)
                val badgeStatus = if (effectivelyOverdue && invoice.invoiceStatus == InvoiceStatus.SENT) {
                    InvoiceStatus.OVERDUE
                } else {
                    invoice.invoiceStatus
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
                            .clickable { onOpenInvoice(invoice) }
                            .padding(vertical = 14.dp)
                            .testTag("invoice_row_${invoice.invoiceNumber}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = indexStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(30.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = invoice.invoiceNumber,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusStampBadge(status = badgeStatus)
                            }
                            Text(
                                text = invoice.clientName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Due ${Formatters.formatDate(invoice.dueDateMillis)}  •  ${invoice.lineItems.size} item(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (effectivelyOverdue) folioColors.accentRed
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = Formatters.formatCents(invoice.totalCents, currency),
                                style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (invoice.invoiceStatus == InvoiceStatus.SENT || invoice.invoiceStatus == InvoiceStatus.OVERDUE) {
                                Surface(
                                    color = folioColors.positiveGreenSoft,
                                    border = BorderStroke(1.dp, folioColors.positiveGreen),
                                    shape = MaterialTheme.shapes.extraSmall,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onQuickMarkPaid(invoice) }
                                        .testTag("quick_pay_${invoice.invoiceNumber}")
                                ) {
                                    Text(
                                        text = "MARK PAID",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = folioColors.positiveGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = folioColors.hairlineRule)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
fun InvoiceDetailDialog(
    invoice: Invoice,
    currencyCode: String,
    onUpdateStatus: (InvoiceStatus) -> Unit,
    onExportPdf: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = invoice.invoiceNumber,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        StatusStampBadge(status = invoice.invoiceStatus)
                    }
                    Row {
                        IconButton(onClick = onDuplicate, modifier = Modifier.testTag("duplicate_invoice_button")) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate invoice")
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_invoice_button")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit invoice")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_invoice_button")) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete invoice",
                                tint = folioColors.accentRed
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close")
                        }
                    }
                }

                HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.onBackground)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = invoice.clientName,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (invoice.clientEmail.isNotBlank()) {
                        Text(
                            text = invoice.clientEmail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Issued ${Formatters.formatDate(invoice.issueDateMillis)}  •  Due ${Formatters.formatDate(invoice.dueDateMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                invoice.lineItems.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${item.quantity} × ${Formatters.formatCents(item.unitPriceCents, currencyCode)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = Formatters.formatCents(item.lineTotalCents, currencyCode),
                            style = MaterialTheme.typography.bodyMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SUBTOTAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatCents(invoice.subtotalCents, currencyCode), style = MaterialTheme.typography.bodyMedium.merge(TabularMonoStyle))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TAX (${invoice.taxRatePct}%)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatCents(invoice.taxCents, currencyCode), style = MaterialTheme.typography.bodyMedium.merge(TabularMonoStyle))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("TOTAL", style = MaterialTheme.typography.labelLarge)
                        Text(
                            Formatters.formatCents(invoice.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleLarge.merge(TabularMonoStyle)
                        )
                    }
                }

                if (invoice.notes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, folioColors.hairlineRule),
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = invoice.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = "UPDATE STATUS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceStatus.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { st ->
                                val active = invoice.invoiceStatus == st
                                OutlinedButton(
                                    onClick = { onUpdateStatus(st) },
                                    shape = MaterialTheme.shapes.extraSmall,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    border = BorderStroke(
                                        width = if (active) 2.dp else 1.dp,
                                        color = if (active) folioColors.accentRed else folioColors.hairlineRule
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = st.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        color = if (active) folioColors.accentRed else MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onExportPdf,
                    shape = MaterialTheme.shapes.extraSmall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("export_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = "  ${stringResource(R.string.action_export_pdf).uppercase()}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private data class EditableLineRow(
    var description: String,
    var quantityText: String,
    var rateText: String
)

@Composable
fun InvoiceComposerDialog(
    initialInvoice: Invoice?,
    duplicateFromInvoice: Invoice? = null,
    defaultInvoiceNumber: String,
    currencyCode: String,
    isSaving: Boolean,
    onSave: (
        invoiceNumber: String,
        clientName: String,
        clientEmail: String,
        status: InvoiceStatus,
        issueDateMillis: Long,
        dueDateMillis: Long,
        taxRatePct: Long,
        notes: String,
        lineItems: List<InvoiceLineItem>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val seed = initialInvoice ?: duplicateFromInvoice
    val folioColors = LocalFolioColors.current
    var invoiceNumber by remember {
        mutableStateOf(
            if (initialInvoice != null) initialInvoice.invoiceNumber else defaultInvoiceNumber
        )
    }
    var clientName by remember { mutableStateOf(seed?.clientName ?: "") }
    var clientEmail by remember { mutableStateOf(seed?.clientEmail ?: "") }
    var status by remember {
        mutableStateOf(
            when {
                initialInvoice != null -> initialInvoice.invoiceStatus
                duplicateFromInvoice != null -> InvoiceStatus.DRAFT
                else -> InvoiceStatus.SENT
            }
        )
    }
    var taxRateText by remember { mutableStateOf((seed?.taxRatePct ?: 0L).toString()) }
    var dueDays by remember { mutableIntStateOf(14) }
    var notes by remember { mutableStateOf(seed?.notes ?: "Payment due via ACH / wire transfer.") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val lineRows = remember {
        mutableStateListOf<EditableLineRow>().apply {
            val existing = seed?.lineItems.orEmpty()
            if (existing.isEmpty()) {
                add(EditableLineRow("", "1", ""))
            } else {
                existing.forEach {
                    add(
                        EditableLineRow(
                            description = it.description,
                            quantityText = it.quantity.toString(),
                            rateText = Formatters.centsToEditableDollars(it.unitPriceCents)
                        )
                    )
                }
            }
        }
    }

    val parsedLines = lineRows.mapNotNull { row ->
        val desc = row.description.trim()
        val qty = row.quantityText.toLongOrNull() ?: 0L
        val rateCents = Formatters.parseDollarsToCents(row.rateText) ?: 0L
        if (desc.isNotEmpty() && qty > 0L) InvoiceLineItem(desc, qty, rateCents) else null
    }
    val parsedTaxPct = (taxRateText.toLongOrNull() ?: 0L).coerceIn(0L, 50L)
    val liveTotals = TaxCalculator.computeInvoiceTotals(parsedLines, parsedTaxPct)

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
                .widthIn(max = 580.dp)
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
                        text = when {
                            initialInvoice != null -> "EDIT INVOICE"
                            duplicateFromInvoice != null -> "DUPLICATE INVOICE"
                            else -> "NEW INVOICE"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = folioColors.accentRed
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { invoiceNumber = it.take(32) },
                        label = { Text("Invoice #") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxRateText,
                        onValueChange = { taxRateText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Tax %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.7f)
                    )
                }

                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it.take(120) },
                    label = { Text("Client / Company Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_client_input")
                )

                OutlinedTextField(
                    value = clientEmail,
                    onValueChange = { clientEmail = it.take(120) },
                    label = { Text("Client Billing Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )

                if (initialInvoice == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(7 to "NET 7", 14 to "NET 14", 30 to "NET 30").forEach { (days, label) ->
                            FilterChip(
                                selected = dueDays == days,
                                onClick = { dueDays = days },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                shape = MaterialTheme.shapes.extraSmall
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(InvoiceStatus.DRAFT, InvoiceStatus.SENT, InvoiceStatus.PAID).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.name, style = MaterialTheme.typography.labelSmall) },
                            shape = MaterialTheme.shapes.extraSmall
                        )
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LINE ITEMS", style = MaterialTheme.typography.labelMedium)
                    if (lineRows.size < 25) {
                        TextButton(onClick = { lineRows.add(EditableLineRow("", "1", "")) }) {
                            Text("+ ADD ITEM", style = MaterialTheme.typography.labelSmall, color = folioColors.accentRed)
                        }
                    }
                }

                lineRows.forEachIndexed { index, row ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = row.description,
                            onValueChange = { updated ->
                                lineRows[index] = lineRows[index].copy(description = updated.take(160))
                            },
                            label = { Text("Deliverable / Service *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("invoice_item_desc_$index")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = row.quantityText,
                                onValueChange = { updated ->
                                    lineRows[index] = lineRows[index].copy(
                                        quantityText = updated.filter(Char::isDigit).take(5)
                                    )
                                },
                                label = { Text("Qty") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.7f)
                            )
                            OutlinedTextField(
                                value = row.rateText,
                                onValueChange = { updated ->
                                    lineRows[index] = lineRows[index].copy(rateText = updated.take(12))
                                },
                                label = { Text("Rate ($currencyCode)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("invoice_item_rate_$index")
                            )
                            if (lineRows.size > 1) {
                                IconButton(onClick = { lineRows.removeAt(index) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove line")
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Payment Terms & Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onBackground),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("INVOICE TOTAL", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = Formatters.formatCents(liveTotals.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleLarge.merge(TabularMonoStyle)
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.accentRed
                    )
                }

                Button(
                    onClick = {
                        when {
                            invoiceNumber.trim().isEmpty() -> validationError = "Enter an invoice number."
                            clientName.trim().isEmpty() -> validationError = "Enter a client name."
                            parsedLines.isEmpty() -> validationError = "Add at least one line item with a description and quantity."
                            else -> {
                                validationError = null
                                val now = System.currentTimeMillis()
                                val issue = initialInvoice?.issueDateMillis ?: now
                                val due = initialInvoice?.dueDateMillis ?: (now + dueDays * 86_400_000L)
                                onSave(
                                    invoiceNumber.trim(),
                                    clientName.trim(),
                                    clientEmail.trim(),
                                    status,
                                    issue,
                                    due,
                                    parsedTaxPct,
                                    notes.trim(),
                                    parsedLines
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_invoice_button")
                ) {
                    Text(
                        text = if (isSaving) "SAVING..." else "SAVE INVOICE",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
