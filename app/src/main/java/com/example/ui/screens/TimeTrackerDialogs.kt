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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.TimeEntry
import com.example.domain.Formatters
import com.example.ui.ActiveTimerState
import com.example.ui.components.AtelierCard
import com.example.ui.components.AtelierStatusBadge
import com.example.ui.theme.LocalFolioColors
import com.example.ui.theme.TabularMonoStyle

@Composable
fun TimeStudioDialog(
    timerState: ActiveTimerState,
    clients: List<Client>,
    timeEntries: List<TimeEntry>,
    defaultHourlyRateCents: Long,
    currencyCode: String,
    initialClient: Client? = null,
    isSaving: Boolean,
    onStartTimer: (clientId: String, clientName: String, projectName: String, description: String, hourlyRateCents: Long) -> Unit,
    onPauseTimer: () -> Unit,
    onResumeTimer: () -> Unit,
    onStopAndSaveTimer: () -> Unit,
    onDiscardTimer: () -> Unit,
    onLogManualTime: (clientId: String, clientName: String, projectName: String, description: String, durationMinutes: Long, hourlyRateCents: Long) -> Unit,
    onConvertToInvoice: (List<TimeEntry>) -> Unit,
    onDeleteTimeEntry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val folioColors = LocalFolioColors.current

    var selectedClientId by remember(initialClient) { mutableStateOf(initialClient?.id.orEmpty()) }
    var selectedClientName by remember(initialClient) { mutableStateOf(initialClient?.name.orEmpty()) }
    var projectName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var rateInput by remember(initialClient, defaultHourlyRateCents) {
        val base = initialClient?.defaultHourlyRateCents?.takeIf { it > 0L } ?: defaultHourlyRateCents
        mutableStateOf(Formatters.centsToEditableDollars(base))
    }
    var manualMinutesInput by remember { mutableStateOf("60") }
    var manualMode by remember { mutableStateOf(false) }

    val unbilledEntries = remember(timeEntries) { timeEntries.filter { !it.billed } }
    val billedEntries = remember(timeEntries) { timeEntries.filter { it.billed }.take(10) }
    val selectedEntryIds = remember { mutableStateListOf<String>() }

    val selectedEntries = unbilledEntries.filter { it.id in selectedEntryIds }
    val selectedCents = selectedEntries.sumOf { it.billableCents }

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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TIME & PROJECTS STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = folioColors.ochre
                        )
                        Text(
                            text = "Billable Sessions",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }

                // Active stopwatch OR start/manual logger
                if (timerState.isActive) {
                    AtelierCard(
                        containerColor = if (timerState.isPaused) folioColors.ochreSoft else folioColors.terracottaSoft,
                        borderColor = if (timerState.isPaused) folioColors.ochre else folioColors.terracotta
                    ) {
                        Text(
                            text = if (timerState.isPaused) "PAUSED SESSION" else "LIVE SESSION",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (timerState.isPaused) folioColors.ochre else folioColors.terracotta
                        )
                        Text(
                            text = timerState.projectName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (timerState.clientName.isNotBlank()) {
                            Text(
                                text = timerState.clientName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = Formatters.formatDurationClock(timerState.elapsedSeconds),
                                style = MaterialTheme.typography.displayMedium.merge(TabularMonoStyle),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = Formatters.formatCents(timerState.liveBillableCents, currencyCode),
                                style = MaterialTheme.typography.titleMedium.merge(TabularMonoStyle),
                                color = folioColors.forest
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = if (timerState.isPaused) onResumeTimer else onPauseTimer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (timerState.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (timerState.isPaused) "Resume" else "Pause")
                            }
                            Button(
                                onClick = onStopAndSaveTimer,
                                enabled = !isSaving,
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = folioColors.forest,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ),
                                modifier = Modifier.weight(1.2f)
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Session")
                            }
                            IconButton(onClick = onDiscardTimer) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Discard")
                            }
                        }
                    }
                } else {
                    AtelierCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !manualMode,
                                onClick = { manualMode = false },
                                label = { Text("Live Stopwatch") }
                            )
                            FilterChip(
                                selected = manualMode,
                                onClick = { manualMode = true },
                                label = { Text("Log Hours Manually") }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (clients.isNotEmpty()) {
                            Text(
                                text = "CLIENT (OPTIONAL)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedClientId.isEmpty(),
                                    onClick = {
                                        selectedClientId = ""
                                        selectedClientName = ""
                                    },
                                    label = { Text("No Client") }
                                )
                                clients.filter { !it.archived }.forEach { client ->
                                    FilterChip(
                                        selected = selectedClientId == client.id,
                                        onClick = {
                                            selectedClientId = client.id
                                            selectedClientName = client.name
                                            if (client.defaultHourlyRateCents > 0L) {
                                                rateInput = Formatters.centsToEditableDollars(client.defaultHourlyRateCents)
                                            }
                                        },
                                        label = { Text(client.name) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        OutlinedTextField(
                            value = projectName,
                            onValueChange = { projectName = it.take(120) },
                            label = { Text("Project or Deliverable") },
                            placeholder = { Text("e.g. Brand Direction Sprint") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("timer_project_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(240) },
                            label = { Text("Task Notes (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = rateInput,
                                onValueChange = { rateInput = it.take(8) },
                                label = { Text("Hourly Rate ($currencyCode)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            if (manualMode) {
                                OutlinedTextField(
                                    value = manualMinutesInput,
                                    onValueChange = { manualMinutesInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                    label = { Text("Minutes") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                val rateCents = Formatters.parseDollarsToCents(rateInput) ?: defaultHourlyRateCents
                                val cleanProject = projectName.trim().ifEmpty { "Studio Work" }
                                if (manualMode) {
                                    val mins = (manualMinutesInput.toLongOrNull() ?: 60L).coerceIn(1L, 14_400L)
                                    onLogManualTime(
                                        selectedClientId,
                                        selectedClientName,
                                        cleanProject,
                                        description.trim(),
                                        mins,
                                        rateCents
                                    )
                                    projectName = ""
                                    description = ""
                                } else {
                                    onStartTimer(
                                        selectedClientId,
                                        selectedClientName,
                                        cleanProject,
                                        description.trim(),
                                        rateCents
                                    )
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
                                .height(48.dp)
                                .testTag("timer_primary_action_button")
                        ) {
                            Icon(
                                imageVector = if (manualMode) Icons.Outlined.Check else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (manualMode) "Log Time Session" else "Start Live Timer",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Unbilled Sessions & Convert to Invoice
                Text(
                    text = "UNBILLED SESSIONS (${unbilledEntries.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (unbilledEntries.isEmpty()) {
                    AtelierCard(contentPadding = 16.dp) {
                        Text(
                            text = "No unbilled time sessions yet. Start the live timer or log hours above to bill them cleanly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    if (selectedEntries.isNotEmpty()) {
                        Button(
                            onClick = { onConvertToInvoice(selectedEntries) },
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = folioColors.forest,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("convert_time_to_invoice_button")
                        ) {
                            Icon(Icons.Outlined.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Convert ${selectedEntries.size} to Invoice (${Formatters.formatCents(selectedCents, currencyCode)})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    AtelierCard(contentPadding = 8.dp) {
                        unbilledEntries.forEachIndexed { idx, entry ->
                            val checked = entry.id in selectedEntryIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedEntryIds.remove(entry.id)
                                        else selectedEntryIds.add(entry.id)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        if (isChecked) {
                                            if (entry.id !in selectedEntryIds) selectedEntryIds.add(entry.id)
                                        } else {
                                            selectedEntryIds.remove(entry.id)
                                        }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = folioColors.forest)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = entry.projectName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val clientPrefix = if (entry.clientName.isNotBlank()) "${entry.clientName} • " else ""
                                    Text(
                                        text = "$clientPrefix${Formatters.formatCompactDuration(entry.durationSeconds)} • ${Formatters.formatCompactDate(entry.startedAtMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = Formatters.formatCents(entry.billableCents, currencyCode),
                                    style = MaterialTheme.typography.titleSmall.merge(TabularMonoStyle),
                                    color = folioColors.forest
                                )
                                IconButton(onClick = {
                                    selectedEntryIds.remove(entry.id)
                                    onDeleteTimeEntry(entry.id)
                                }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete entry",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < unbilledEntries.lastIndex) {
                                HorizontalDivider(color = folioColors.hairlineRule)
                            }
                        }
                    }
                }

                if (billedEntries.isNotEmpty()) {
                    Text(
                        text = "RECENTLY BILLED (${billedEntries.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AtelierCard(contentPadding = 12.dp) {
                        billedEntries.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.projectName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatCompactDuration(entry.durationSeconds)} • ${entry.clientName.ifBlank { "Studio" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AtelierStatusBadge(
                                    label = "BILLED",
                                    containerColor = folioColors.forestSoft,
                                    contentColor = folioColors.forest
                                )
                            }
                            if (idx < billedEntries.lastIndex) {
                                HorizontalDivider(color = folioColors.hairlineRule)
                            }
                        }
                    }
                }
            }
        }
    }
}
