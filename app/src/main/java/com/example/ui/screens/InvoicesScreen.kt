package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.Send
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Client
import com.example.data.model.Invoice
import com.example.data.model.InvoiceLineItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.RecurringTemplate
import com.example.domain.ClientBillingSummary
import com.example.domain.Formatters
import com.example.domain.TaxCalculator
import com.example.ui.FolioDashboardData
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierDoubleRule
import com.example.ui.components.AtelierEmptyState
import com.example.ui.components.AtelierLedgerRow
import com.example.ui.components.AtelierSplitCurrency
import com.example.ui.components.AtelierStatusBadge
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

enum class InvoicesHubSegment(val label: String) {
    INVOICES("Invoices"),
    RECURRING("Recurring"),
    CLIENTS("Clients")
}

@Composable
fun InvoicesScreen(
    data: FolioDashboardData,
    selectedSegment: InvoicesHubSegment,
    onSelectSegment: (InvoicesHubSegment) -> Unit,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (Invoice) -> Unit,
    onQuickMarkPaid: (Invoice) -> Unit,
    onSendReminder: (Invoice) -> Unit,
    onNewRecurring: () -> Unit,
    onEditRecurring: (RecurringTemplate) -> Unit,
    onToggleRecurringActive: (RecurringTemplate) -> Unit,
    onIssueRecurringNow: (RecurringTemplate) -> Unit,
    onNewClient: () -> Unit,
    onOpenClientDossier: (ClientBillingSummary) -> Unit
) {
    val folioColors = LocalFolioColors.current
    val currency = data.settings.currencyCode.ifBlank { "USD" }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Editorial Ruled 3-Segment Index Bar (NO gray pill switcher)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    InvoicesHubSegment.entries.forEachIndexed { idx, seg ->
                        val selected = seg == selectedSegment
                        val count = when (seg) {
                            InvoicesHubSegment.INVOICES -> data.invoices.size
                            InvoicesHubSegment.RECURRING -> data.recurringTemplates.size
                            InvoicesHubSegment.CLIENTS -> data.clientSummaries.size
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectSegment(seg) }
                                .padding(top = 6.dp)
                                .testTag("invoices_segment_${seg.name.lowercase()}"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "0${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) folioColors.terracotta else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                                Text(
                                    text = "${seg.label.uppercase()} ($count)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onBackground
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (selected) 2.5.dp else 0.75.dp)
                                    .background(if (selected) folioColors.terracotta else folioColors.hairlineRule)
                            )
                        }
                    }
                }
            }

            Crossfade(
                targetState = selectedSegment,
                animationSpec = tween(160),
                label = "invoices_hub_crossfade"
            ) { segment ->
                when (segment) {
                    InvoicesHubSegment.INVOICES -> InvoicesListSegment(
                        invoices = data.invoices,
                        currencyCode = currency,
                        onNewInvoice = onNewInvoice,
                        onOpenInvoice = onOpenInvoice,
                        onQuickMarkPaid = onQuickMarkPaid,
                        onSendReminder = onSendReminder
                    )

                    InvoicesHubSegment.RECURRING -> RecurringTemplatesSegment(
                        templates = data.recurringTemplates,
                        monthlyRunRateCents = data.monthlyRecurringRunRateCents,
                        currencyCode = currency,
                        onNewRecurring = onNewRecurring,
                        onEditRecurring = onEditRecurring,
                        onToggleActive = onToggleRecurringActive,
                        onIssueNow = onIssueRecurringNow
                    )

                    InvoicesHubSegment.CLIENTS -> ClientsHubSegment(
                        summaries = data.clientSummaries,
                        currencyCode = currency,
                        onNewClient = onNewClient,
                        onOpenDossier = onOpenClientDossier
                    )
                }
            }
        }
    }
}

@Composable
private fun InvoicesListSegment(
    invoices: List<Invoice>,
    currencyCode: String,
    onNewInvoice: () -> Unit,
    onOpenInvoice: (Invoice) -> Unit,
    onQuickMarkPaid: (Invoice) -> Unit,
    onSendReminder: (Invoice) -> Unit
) {
    val folioColors = LocalFolioColors.current
    var searchQuery by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf<InvoiceStatus?>(null) }

    val filtered = remember(invoices, searchQuery, filterStatus) {
        val q = searchQuery.trim().lowercase()
        invoices.filter { inv ->
            val effectiveOverdue = TaxCalculator.isInvoiceEffectivelyOverdue(inv)
            val statusMatch = when (filterStatus) {
                null -> true
                InvoiceStatus.OVERDUE -> effectiveOverdue
                else -> inv.invoiceStatus == filterStatus
            }
            val queryMatch = q.isEmpty() ||
                inv.clientName.lowercase().contains(q) ||
                inv.invoiceNumber.lowercase().contains(q) ||
                inv.clientEmail.lowercase().contains(q)
            statusMatch && queryMatch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search client, email, or FOL-101...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("invoices_search_input")
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val allSelected = filterStatus == null
                    Column(
                        modifier = Modifier
                            .clickable { filterStatus = null }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ALL (${invoices.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (allSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (allSelected) folioColors.terracotta else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(2.dp)
                                .background(if (allSelected) folioColors.terracotta else Color.Transparent)
                        )
                    }

                    InvoiceStatus.entries.forEach { st ->
                        val selected = filterStatus == st
                        Column(
                            modifier = Modifier
                                .clickable { filterStatus = if (selected) null else st }
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = st.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) folioColors.terracotta else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(2.dp)
                                    .background(if (selected) folioColors.terracotta else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(color = folioColors.hairlineRule, thickness = 0.75.dp)
            }
        }

        if (filtered.isEmpty()) {
            item {
                AtelierEmptyState(
                    icon = Icons.Outlined.Description,
                    title = stringResource(R.string.empty_invoices_title),
                    body = stringResource(R.string.empty_invoices_body),
                    ctaLabel = stringResource(R.string.action_new_invoice),
                    onCtaClick = onNewInvoice
                )
            }
        } else {
            itemsIndexed(filtered, key = { _, inv -> inv.id }) { idx, invoice ->
                val effectiveOverdue = TaxCalculator.isInvoiceEffectivelyOverdue(invoice)
                val (accentColor, statusLabel) = when {
                    invoice.invoiceStatus == InvoiceStatus.PAID -> folioColors.forest to "PAID"
                    effectiveOverdue -> folioColors.terracotta to "OVERDUE"
                    invoice.invoiceStatus == InvoiceStatus.SENT -> folioColors.ochre to "SENT"
                    else -> MaterialTheme.colorScheme.outline to "DRAFT"
                }

                AtelierLedgerRow(
                    accentColor = accentColor,
                    indexNumber = (idx + 1).toString().padStart(2, '0'),
                    onClick = { onOpenInvoice(invoice) },
                    modifier = Modifier.testTag("invoice_card_${invoice.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = invoice.invoiceNumber,
                                    style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accentColor
                                )
                                if (invoice.reminderCount > 0L) {
                                    Text(
                                        text = "• REMINDED ${invoice.reminderCount}×",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = folioColors.ochre
                                    )
                                }
                            }
                            Text(
                                text = invoice.clientName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Issued ${Formatters.formatCompactDate(invoice.issueDateMillis)} • ${Formatters.formatRelativeDue(invoice.dueDateMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (effectiveOverdue) folioColors.terracotta else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatCents(invoice.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = if (invoice.invoiceStatus == InvoiceStatus.PAID) folioColors.forest else MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (invoice.invoiceStatus == InvoiceStatus.SENT || effectiveOverdue) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSendReminder(invoice) },
                                shape = RoundedCornerShape(2.dp),
                                border = BorderStroke(1.dp, folioColors.hairlineRule),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("REMIND", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { onQuickMarkPaid(invoice) },
                                shape = RoundedCornerShape(2.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = folioColors.forest,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("MARK PAID", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringTemplatesSegment(
    templates: List<RecurringTemplate>,
    monthlyRunRateCents: Long,
    currencyCode: String,
    onNewRecurring: () -> Unit,
    onEditRecurring: (RecurringTemplate) -> Unit,
    onToggleActive: (RecurringTemplate) -> Unit,
    onIssueNow: (RecurringTemplate) -> Unit
) {
    val folioColors = LocalFolioColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "MONTHLY RETAINER RUN RATE",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.forest
                        )
                        AtelierSplitCurrency(
                            formattedAmount = Formatters.formatCents(monthlyRunRateCents, currencyCode),
                            color = MaterialTheme.colorScheme.onBackground,
                            large = false
                        )
                    }
                    Button(
                        onClick = onNewRecurring,
                        shape = RoundedCornerShape(2.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = folioColors.terracotta,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("add_recurring_template_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TEMPLATE", style = MaterialTheme.typography.labelSmall)
                    }
                }
                AtelierDoubleRule()
            }
        }

        if (templates.isEmpty()) {
            item {
                AtelierEmptyState(
                    icon = Icons.Outlined.Autorenew,
                    title = stringResource(R.string.empty_recurring_title),
                    body = stringResource(R.string.empty_recurring_body),
                    ctaLabel = stringResource(R.string.action_new_recurring),
                    onCtaClick = onNewRecurring
                )
            }
        } else {
            itemsIndexed(templates, key = { _, tpl -> tpl.id }) { idx, template ->
                AtelierLedgerRow(
                    accentColor = if (template.active) folioColors.forest else MaterialTheme.colorScheme.outline,
                    indexNumber = (idx + 1).toString().padStart(2, '0'),
                    onClick = { onEditRecurring(template) },
                    modifier = Modifier.testTag("recurring_card_${template.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${template.recurringCadence.shortLabel} • ${if (template.active) "ACTIVE" else "PAUSED"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (template.active) folioColors.forest else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = template.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${template.clientName} • Next issue ${Formatters.formatDate(template.nextIssueDateMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatCents(template.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onToggleActive(template) },
                            shape = RoundedCornerShape(2.dp),
                            border = BorderStroke(1.dp, folioColors.hairlineRule),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (template.active) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(if (template.active) "PAUSE" else "RESUME", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = { onIssueNow(template) },
                            shape = RoundedCornerShape(2.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = folioColors.heroSurface,
                                contentColor = folioColors.heroOnSurface
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("issue_recurring_${template.id}")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("ISSUE NOW", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientsHubSegment(
    summaries: List<ClientBillingSummary>,
    currencyCode: String,
    onNewClient: () -> Unit,
    onOpenDossier: (ClientBillingSummary) -> Unit
) {
    val folioColors = LocalFolioColors.current
    var search by remember { mutableStateOf("") }
    val filtered = remember(summaries, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) summaries else summaries.filter {
            it.clientName.lowercase().contains(q) ||
                it.company.lowercase().contains(q) ||
                it.clientEmail.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search studio directory...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(2.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onNewClient,
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.terracotta,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("add_client_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New Client")
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                AtelierEmptyState(
                    icon = Icons.Outlined.PeopleOutline,
                    title = stringResource(R.string.empty_clients_title),
                    body = stringResource(R.string.empty_clients_body),
                    ctaLabel = stringResource(R.string.action_new_client),
                    onCtaClick = onNewClient
                )
            }
        } else {
            itemsIndexed(filtered, key = { _, c -> c.clientId.ifBlank { c.clientName } }) { idx, client ->
                val initials = client.clientName
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "C" }

                AtelierLedgerRow(
                    accentColor = when {
                        client.outstandingCents > 0L -> folioColors.terracotta
                        client.unbilledSeconds > 0L -> folioColors.ochre
                        else -> folioColors.forest
                    },
                    indexNumber = (idx + 1).toString().padStart(2, '0'),
                    onClick = { onOpenDossier(client) },
                    modifier = Modifier.testTag("client_card_${client.clientId.ifBlank { client.clientName }}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Crisp square archival monogram seal (not a generic circular avatar)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, folioColors.hairlineRule),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = folioColors.forest
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = client.clientName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(
                                client.company.takeIf { it.isNotBlank() },
                                if (client.defaultHourlyRateCents > 0L) "${Formatters.formatCents(client.defaultHourlyRateCents, currencyCode)}/hr" else null
                            ).joinToString(" • ").ifBlank { client.clientEmail.ifBlank { "${client.invoiceCount} invoice(s)" } }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = Formatters.formatCents(client.paidCents, currencyCode),
                                style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
                                color = folioColors.forest
                            )
                            if (client.outstandingCents > 0L) {
                                Text(
                                    text = "${Formatters.formatCents(client.outstandingCents, currencyCode)} OPEN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = folioColors.terracotta
                                )
                            } else if (client.unbilledSeconds > 0L) {
                                Text(
                                    text = "${Formatters.formatCompactDuration(client.unbilledSeconds)} UNBILLED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = folioColors.ochre
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InvoiceDetailDialog(
    invoice: Invoice,
    currencyCode: String,
    onUpdateStatus: (InvoiceStatus) -> Unit,
    onSendReminder: () -> Unit,
    onExportPdf: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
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
                    Column {
                        Text(
                            text = invoice.invoiceNumber,
                            style = MaterialTheme.typography.labelMedium.merge(TabularMonoStyle),
                            color = folioColors.terracotta
                        )
                        Text(
                            text = invoice.clientName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                // Status Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InvoiceStatus.entries.forEach { st ->
                        FilterChip(
                            selected = invoice.invoiceStatus == st,
                            onClick = { onUpdateStatus(st) },
                            label = { Text(st.label) }
                        )
                    }
                }

                AtelierCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("ISSUED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatDate(invoice.issueDateMillis), style = MaterialTheme.typography.bodyMedium)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("DUE DATE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatDate(invoice.dueDateMillis), style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    if (invoice.reminderCount > 0L) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Payment reminders sent: ${invoice.reminderCount} (last ${Formatters.formatRelativePast(invoice.lastReminderSentMillis)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = folioColors.ochre
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = folioColors.hairlineRule)
                    Spacer(modifier = Modifier.height(10.dp))

                    invoice.lineItems.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.description, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${item.quantity} × ${Formatters.formatCents(item.unitPriceCents, currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                Formatters.formatCents(item.lineTotalCents, currencyCode),
                                style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = folioColors.hairlineRule)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatCents(invoice.subtotalCents, currencyCode), style = MaterialTheme.typography.bodyMedium.merge(TabularMonoStyle))
                    }
                    if (invoice.taxCents > 0L) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tax (${invoice.taxRatePct}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatCents(invoice.taxCents, currencyCode), style = MaterialTheme.typography.bodyMedium.merge(TabularMonoStyle))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Due", style = MaterialTheme.typography.titleMedium)
                        Text(
                            Formatters.formatCents(invoice.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleLarge.merge(TabularMonoStyle),
                            color = folioColors.forest
                        )
                    }

                    if (invoice.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = invoice.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onExportPdf,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = folioColors.heroSurface,
                        contentColor = folioColors.heroOnSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("export_invoice_pdf_button")
                ) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_export_pdf), style = MaterialTheme.typography.labelLarge)
                }

                if (invoice.invoiceStatus != InvoiceStatus.PAID) {
                    OutlinedButton(
                        onClick = onSendReminder,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, folioColors.terracotta),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = folioColors.terracotta),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("invoice_detail_send_reminder")
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_send_reminder), style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onEdit, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit")
                    }
                    OutlinedButton(onClick = onDuplicate, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Duplicate")
                    }
                }

                if (confirmDelete) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { confirmDelete = false }, modifier = Modifier.weight(1f)) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = onDelete,
                            colors = ButtonDefaults.buttonColors(containerColor = folioColors.terracotta),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Confirm Delete")
                        }
                    }
                } else {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = folioColors.terracotta, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete Invoice", color = folioColors.terracotta)
                    }
                }
            }
        }
    }
}

private data class EditableLineRow(
    val description: String = "",
    val quantityText: String = "1",
    val rateDollarsText: String = ""
)

@Composable
fun InvoiceComposerDialog(
    initialInvoice: Invoice?,
    duplicateFromInvoice: Invoice? = null,
    prefillClient: Client? = null,
    prefillLineItems: List<InvoiceLineItem> = emptyList(),
    clients: List<Client>,
    defaultInvoiceNumber: String,
    currencyCode: String,
    isSaving: Boolean,
    onSave: (
        clientId: String,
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
    val folioColors = LocalFolioColors.current
    val source = initialInvoice ?: duplicateFromInvoice
    val now = remember { System.currentTimeMillis() }

    var clientId by remember(source, prefillClient) {
        mutableStateOf(source?.clientId?.ifBlank { prefillClient?.id.orEmpty() } ?: prefillClient?.id.orEmpty())
    }
    var invoiceNumber by remember(initialInvoice, defaultInvoiceNumber) {
        mutableStateOf(initialInvoice?.invoiceNumber ?: defaultInvoiceNumber)
    }
    var clientName by remember(source, prefillClient) {
        mutableStateOf(source?.clientName ?: prefillClient?.name.orEmpty())
    }
    var clientEmail by remember(source, prefillClient) {
        mutableStateOf(source?.clientEmail ?: prefillClient?.email.orEmpty())
    }
    var status by remember(initialInvoice) {
        mutableStateOf(initialInvoice?.invoiceStatus ?: InvoiceStatus.SENT)
    }
    var dueDays by remember { mutableLongStateOf(14L) }
    var dueTermsEdited by remember(initialInvoice) { mutableStateOf(false) }
    var taxRateInput by remember(source) { mutableStateOf((source?.taxRatePct ?: 0L).toString()) }
    var notes by remember(source) { mutableStateOf(source?.notes ?: "Payment due within 14 days via ACH or wire.") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val lineRows = remember(source, prefillLineItems) {
        val initial = when {
            prefillLineItems.isNotEmpty() -> prefillLineItems
            source != null && source.lineItems.isNotEmpty() -> source.lineItems
            else -> listOf(InvoiceLineItem("", 1L, 0L))
        }
        mutableStateListOf<EditableLineRow>().apply {
            initial.forEach {
                add(
                    EditableLineRow(
                        description = it.description,
                        quantityText = it.quantity.coerceAtLeast(1L).toString(),
                        rateDollarsText = Formatters.centsToEditableDollars(it.unitPriceCents)
                    )
                )
            }
        }
    }

    val parsedLines = lineRows.mapNotNull { row ->
        val desc = row.description.trim()
        val qty = row.quantityText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
        val rate = Formatters.parseDollarsToCents(row.rateDollarsText) ?: 0L
        if (desc.isEmpty()) null else InvoiceLineItem(desc, qty, rate)
    }
    val taxPct = (taxRateInput.toLongOrNull() ?: 0L).coerceIn(0L, 50L)
    val previewTotals = TaxCalculator.computeInvoiceTotals(parsedLines, taxPct)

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
                            text = if (initialInvoice == null) "NEW INVOICE" else "EDIT INVOICE",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.terracotta
                        )
                        Text(
                            text = invoiceNumber,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                if (clients.isNotEmpty()) {
                    Text(
                        text = "QUICK PICK FROM CLIENTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { invoiceNumber = it.take(32) },
                        label = { Text("Invoice #") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = taxRateInput,
                        onValueChange = { taxRateInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Tax %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.6f)
                    )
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_client_name_input")
                )
                OutlinedTextField(
                    value = clientEmail,
                    onValueChange = { clientEmail = it.take(120) },
                    label = { Text("Client Billing Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7L to "Net 7", 14L to "Net 14", 30L to "Net 30").forEach { (days, label) ->
                        FilterChip(
                            selected = dueDays == days && (initialInvoice == null || dueTermsEdited),
                            onClick = {
                                dueDays = days
                                dueTermsEdited = true
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val statuses = if (initialInvoice != null) {
                        listOf(InvoiceStatus.DRAFT, InvoiceStatus.SENT, InvoiceStatus.PAID, InvoiceStatus.OVERDUE)
                    } else {
                        listOf(InvoiceStatus.DRAFT, InvoiceStatus.SENT, InvoiceStatus.PAID)
                    }
                    statuses.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                HorizontalDivider(color = folioColors.hairlineRule)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LINE ITEMS (${lineRows.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = {
                            if (lineRows.size < 25) lineRows.add(EditableLineRow())
                        }
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Line")
                    }
                }

                lineRows.forEachIndexed { idx, row ->
                    AtelierCard(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = row.description,
                                onValueChange = { lineRows[idx] = row.copy(description = it.take(160)) },
                                label = { Text("Deliverable / Service") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("invoice_line_desc_$idx")
                            )
                            if (lineRows.size > 1) {
                                IconButton(onClick = { lineRows.removeAt(idx) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove line")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = row.quantityText,
                                onValueChange = { lineRows[idx] = row.copy(quantityText = it.filter { c -> c.isDigit() }.take(5)) },
                                label = { Text("Qty") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.6f)
                            )
                            OutlinedTextField(
                                value = row.rateDollarsText,
                                onValueChange = { lineRows[idx] = row.copy(rateDollarsText = it.take(10)) },
                                label = { Text("Unit Rate ($currencyCode)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("invoice_line_rate_$idx")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Payment Instructions / Notes") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                AtelierCard(
                    containerColor = folioColors.forestSoft,
                    borderColor = folioColors.forest.copy(alpha = 0.25f),
                    contentPadding = 14.dp
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Estimated Invoice Total", style = MaterialTheme.typography.titleSmall)
                        Text(
                            Formatters.formatCents(previewTotals.totalCents, currencyCode),
                            style = MaterialTheme.typography.titleLarge.merge(TabularMonoStyle),
                            color = folioColors.forest
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = folioColors.terracotta
                    )
                }

                Button(
                    onClick = {
                        when {
                            invoiceNumber.trim().isEmpty() -> validationError = "Invoice number is required."
                            clientName.trim().isEmpty() -> validationError = "Client name is required."
                            parsedLines.isEmpty() -> validationError = "Add at least one line item with a description."
                            previewTotals.totalCents > TaxCalculator.MAX_MONETARY_CENTS ->
                                validationError = "Invoice total exceeds the maximum supported limit."
                            else -> {
                                validationError = null
                                val issueMillis = initialInvoice?.issueDateMillis ?: now
                                val dueMillis = if (initialInvoice != null && !dueTermsEdited) {
                                    initialInvoice.dueDateMillis
                                } else {
                                    issueMillis + dueDays * 86_400_000L
                                }
                                onSave(
                                    clientId,
                                    invoiceNumber.trim(),
                                    clientName.trim(),
                                    clientEmail.trim(),
                                    status,
                                    issueMillis,
                                    dueMillis,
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
                        .height(52.dp)
                        .testTag("save_invoice_button")
                ) {
                    Text(
                        text = if (initialInvoice == null) "Save Invoice" else "Update Invoice",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
