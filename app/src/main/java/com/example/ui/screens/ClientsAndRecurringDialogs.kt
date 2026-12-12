package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.Client
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.RecurringCadence
import com.example.data.model.RecurringTemplate
import com.example.data.model.TimeEntry
import com.example.domain.ClientBillingSummary
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.ui.components.AtelierCard
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

@Composable
fun ClientComposerDialog(
    initialClient: Client?,
    defaultHourlyRateCents: Long,
    currencyCode: String,
    isSaving: Boolean,
    onSave: (
        name: String,
        email: String,
        company: String,
        phone: String,
        address: String,
        defaultHourlyRateCents: Long,
        notes: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var name by remember(initialClient) { mutableStateOf(initialClient?.name.orEmpty()) }
    var email by remember(initialClient) { mutableStateOf(initialClient?.email.orEmpty()) }
    var company by remember(initialClient) { mutableStateOf(initialClient?.company.orEmpty()) }
    var phone by remember(initialClient) { mutableStateOf(initialClient?.phone.orEmpty()) }
    var address by remember(initialClient) { mutableStateOf(initialClient?.address.orEmpty()) }
    var rateInput by remember(initialClient, defaultHourlyRateCents) {
        val base = initialClient?.defaultHourlyRateCents?.takeIf { it > 0L } ?: defaultHourlyRateCents
        mutableStateOf(Formatters.centsToEditableDollars(base))
    }
    var notes by remember(initialClient) { mutableStateOf(initialClient?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, folioColors.hairlineRule),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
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
                            text = if (initialClient == null) "NEW CLIENT" else "EDIT CLIENT",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.forest
                        )
                        Text(
                            text = if (initialClient == null) "Client Directory" else initialClient.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Client Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_name_input")
                )
                OutlinedTextField(
                    value = company,
                    onValueChange = { company = it.take(120) },
                    label = { Text("Company / Studio (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text("Billing Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { rateInput = it.take(8) },
                        label = { Text("Hourly Rate ($currencyCode)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(40) },
                        label = { Text("Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(240) },
                    label = { Text("Billing Address (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Billing Terms & Notes") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = folioColors.terracotta)
                }

                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            error = "Client name is required."
                        } else {
                            val rateCents = Formatters.parseDollarsToCents(rateInput) ?: 0L
                            onSave(
                                name.trim(),
                                email.trim(),
                                company.trim(),
                                phone.trim(),
                                address.trim(),
                                rateCents,
                                notes.trim()
                            )
                        }
                    },
                    enabled = !isSaving,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.forest,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_client_button")
                ) {
                    Text(if (initialClient == null) "Save Client" else "Update Client", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun ClientDossierDialog(
    summary: ClientBillingSummary,
    clientRecord: Client?,
    clientInvoices: List<Invoice>,
    unbilledTimeEntries: List<TimeEntry>,
    currencyCode: String,
    onCreateInvoiceForClient: () -> Unit,
    onStartTimerForClient: () -> Unit,
    onConvertUnbilledTime: (List<TimeEntry>) -> Unit,
    onOpenInvoice: (Invoice) -> Unit,
    onEditClient: () -> Unit,
    onDeleteClient: () -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    var confirmDelete by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, folioColors.hairlineRule),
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
                            text = "CLIENT DOSSIER",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.forest
                        )
                        Text(
                            text = summary.clientName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary.company.isNotBlank() || summary.clientEmail.isNotBlank()) {
                            Text(
                                text = listOfNotNull(
                                    summary.company.takeIf { it.isNotBlank() },
                                    summary.clientEmail.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                // Financial KPI strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AtelierCard(contentPadding = 12.dp, modifier = Modifier.weight(1f)) {
                        Text("PAID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Formatters.formatCents(summary.paidCents, currencyCode),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = folioColors.forest
                        )
                    }
                    AtelierCard(contentPadding = 12.dp, modifier = Modifier.weight(1f)) {
                        Text("OPEN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Formatters.formatCents(summary.outstandingCents, currencyCode),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = if (summary.outstandingCents > 0L) folioColors.terracotta else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Quick actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCreateInvoiceForClient,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = folioColors.terracotta,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Invoice", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onStartTimerForClient,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Track Time", style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (unbilledTimeEntries.isNotEmpty()) {
                    AtelierCard(
                        containerColor = folioColors.ochreSoft,
                        borderColor = folioColors.ochre.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "UNBILLED TIME READY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = folioColors.ochre
                                )
                                Text(
                                    text = "${Formatters.formatCompactDuration(summary.unbilledSeconds)} • ${Formatters.formatCents(summary.unbilledCents, currencyCode)}",
                                    style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle)
                                )
                            }
                            Button(
                                onClick = { onConvertUnbilledTime(unbilledTimeEntries) },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(containerColor = folioColors.forest)
                            ) {
                                Text("Bill Hours", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Billing History
                Text(
                    text = "INVOICE HISTORY (${clientInvoices.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (clientInvoices.isEmpty()) {
                    Text(
                        text = "No invoices issued to this client yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    AtelierCard(contentPadding = 12.dp) {
                        clientInvoices.forEachIndexed { idx, inv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenInvoice(inv) }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${inv.invoiceNumber} • ${inv.invoiceStatus.label}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = Formatters.formatDate(inv.issueDateMillis),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = Formatters.formatCents(inv.totalCents, currencyCode),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle)
                                )
                            }
                            if (idx < clientInvoices.lastIndex) {
                                HorizontalDivider(color = folioColors.hairlineRule)
                            }
                        }
                    }
                }

                if (clientRecord != null) {
                    HorizontalDivider(color = folioColors.hairlineRule)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onEditClient, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Client")
                        }
                        if (confirmDelete) {
                            Button(
                                onClick = onDeleteClient,
                                colors = ButtonDefaults.buttonColors(containerColor = folioColors.terracotta),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Confirm Delete")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { confirmDelete = true },
                                border = BorderStroke(1.dp, folioColors.terracotta),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = folioColors.terracotta),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class RecurringLineDraft(
    val description: String = "",
    val qtyText: String = "1",
    val rateDollars: String = ""
)

@Composable
fun RecurringTemplateComposerDialog(
    initialTemplate: RecurringTemplate?,
    clients: List<Client>,
    currencyCode: String,
    isSaving: Boolean,
    onSave: (
        title: String,
        clientId: String,
        clientName: String,
        clientEmail: String,
        cadence: RecurringCadence,
        nextIssueDateMillis: Long,
        dueInDays: Long,
        taxRatePct: Long,
        notes: String,
        lineItems: List<InvoiceLineItem>
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current
    val now = remember { System.currentTimeMillis() }

    var title by remember(initialTemplate) { mutableStateOf(initialTemplate?.title.orEmpty()) }
    var clientId by remember(initialTemplate) { mutableStateOf(initialTemplate?.clientId.orEmpty()) }
    var clientName by remember(initialTemplate) { mutableStateOf(initialTemplate?.clientName.orEmpty()) }
    var clientEmail by remember(initialTemplate) { mutableStateOf(initialTemplate?.clientEmail.orEmpty()) }
    var cadence by remember(initialTemplate) { mutableStateOf(initialTemplate?.recurringCadence ?: RecurringCadence.MONTHLY) }
    var dueInDays by remember(initialTemplate) { mutableLongStateOf(initialTemplate?.dueInDays ?: 14L) }
    var taxRateInput by remember(initialTemplate) { mutableStateOf((initialTemplate?.taxRatePct ?: 0L).toString()) }
    var notes by remember(initialTemplate) { mutableStateOf(initialTemplate?.notes ?: "Recurring studio retainer.") }
    var error by remember { mutableStateOf<String?>(null) }

    val lineRows = remember(initialTemplate) {
        val initial = initialTemplate?.lineItems?.takeIf { it.isNotEmpty() }
            ?: listOf(InvoiceLineItem("", 1L, 0L))
        mutableStateListOf<RecurringLineDraft>().apply {
            initial.forEach {
                add(
                    RecurringLineDraft(
                        description = it.description,
                        qtyText = it.quantity.coerceAtLeast(1L).toString(),
                        rateDollars = Formatters.centsToEditableDollars(it.unitPriceCents)
                    )
                )
            }
        }
    }

    val parsedLines = lineRows.mapNotNull { row ->
        val d = row.description.trim()
        val q = row.qtyText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
        val r = Formatters.parseDollarsToCents(row.rateDollars) ?: 0L
        if (d.isEmpty()) null else InvoiceLineItem(d, q, r)
    }
    val taxPct = (taxRateInput.toLongOrNull() ?: 0L).coerceIn(0L, 50L)
    val totals = TaxCalculator.computeInvoiceTotals(parsedLines, taxPct)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, folioColors.hairlineRule),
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
                            text = if (initialTemplate == null) "NEW RECURRING TEMPLATE" else "EDIT TEMPLATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.ochre
                        )
                        Text(
                            text = "Retainer Billing",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Template Title") },
                    placeholder = { Text("e.g. Monthly Design Retainer") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_title_input")
                )

                if (clients.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        clients.filter { !it.archived }.forEach { cli ->
                            FilterChip(
                                selected = clientId == cli.id,
                                onClick = {
                                    clientId = cli.id
                                    clientName = cli.name
                                    clientEmail = cli.email
                                },
                                label = { Text(cli.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = clientName,
                    onValueChange = { next ->
                        clientName = next.take(120)
                        if (clientId.isNotBlank()) {
                            val matched = clients.firstOrNull { it.id == clientId }
                            if (matched == null || !matched.name.equals(next.trim(), ignoreCase = true)) {
                                clientId = ""
                            }
                        }
                    },
                    label = { Text("Client Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = clientEmail,
                    onValueChange = { clientEmail = it.take(120) },
                    label = { Text("Client Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("BILLING CADENCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurringCadence.entries.forEach { cad ->
                        FilterChip(
                            selected = cadence == cad,
                            onClick = { cadence = cad },
                            label = { Text(cad.shortLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7L to "Net 7", 14L to "Net 14", 30L to "Net 30").forEach { (d, lbl) ->
                        FilterChip(
                            selected = dueInDays == d,
                            onClick = { dueInDays = d },
                            label = { Text(lbl) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("LINE ITEMS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { if (lineRows.size < 25) lineRows.add(RecurringLineDraft()) }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Line")
                    }
                }

                lineRows.forEachIndexed { idx, row ->
                    AtelierCard(contentPadding = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = row.description,
                                onValueChange = { lineRows[idx] = row.copy(description = it.take(160)) },
                                label = { Text("Service") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (lineRows.size > 1) {
                                IconButton(onClick = { lineRows.removeAt(idx) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = row.qtyText,
                                onValueChange = { lineRows[idx] = row.copy(qtyText = it.filter { c -> c.isDigit() }.take(5)) },
                                label = { Text("Qty") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.6f)
                            )
                            OutlinedTextField(
                                value = row.rateDollars,
                                onValueChange = { lineRows[idx] = row.copy(rateDollars = it.take(10)) },
                                label = { Text("Rate ($currencyCode)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = taxRateInput,
                        onValueChange = { taxRateInput = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Tax %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.6f)
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(500) },
                        label = { Text("Invoice Notes") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }

                AtelierCard(containerColor = folioColors.forestSoft, borderColor = folioColors.forest.copy(alpha = 0.25f), contentPadding = 12.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Per-Cycle Total", style = MaterialTheme.typography.titleSmall)
                        Text(
                            Formatters.formatCents(totals.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = folioColors.forest
                        )
                    }
                }

                if (error != null) {
                    Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = folioColors.terracotta)
                }

                Button(
                    onClick = {
                        when {
                            title.trim().isEmpty() -> error = "Template title is required."
                            clientName.trim().isEmpty() -> error = "Client name is required."
                            parsedLines.isEmpty() -> error = "Add at least one line item."
                            totals.totalCents > TaxCalculator.MAX_MONETARY_CENTS ->
                                error = "Template total exceeds the maximum supported limit."
                            else -> {
                                val nextIssue = initialTemplate?.nextIssueDateMillis
                                    ?: TaxCalculator.advanceRecurringDate(now, cadence)
                                onSave(
                                    title.trim(),
                                    clientId,
                                    clientName.trim(),
                                    clientEmail.trim(),
                                    cadence,
                                    nextIssue,
                                    dueInDays,
                                    taxPct,
                                    notes.trim(),
                                    parsedLines
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.terracotta,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_recurring_button")
                ) {
                    Text(if (initialTemplate == null) "Save Template" else "Update Template", style = MaterialTheme.typography.labelLarge)
                }

                if (onDelete != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Delete Template", color = folioColors.terracotta)
                    }
                }
            }
        }
    }
}
