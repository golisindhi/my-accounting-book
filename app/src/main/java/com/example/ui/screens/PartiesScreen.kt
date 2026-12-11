package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PartyEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAccountingColors
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils
import com.example.util.PartyAccountSummary
import kotlin.math.abs

@Composable
fun PartiesScreen(
    partySummaries: List<PartyAccountSummary>,
    currencySymbol: String,
    onPartyClick: (Long) -> Unit,
    onQuickPayParty: (Long) -> Unit,
    onSaveParty: (PartyEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, OUTSTANDING, ADVANCE
    var editingParty by remember { mutableStateOf<PartyEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(partySummaries, searchQuery, filterMode) {
        partySummaries.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.party.name.contains(searchQuery, ignoreCase = true) ||
                item.party.mobileNumber.contains(searchQuery, ignoreCase = true) ||
                item.party.gstNumber.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filterMode) {
                "OUTSTANDING" -> item.outstandingBalancePaise > 0L
                "ADVANCE" -> item.advanceBalancePaise > 0L
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingParty = null
                    showAddDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_party_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addParty)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = strings.partiesTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchPartyHint) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.search) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("${strings.all} (${partySummaries.size})") }
                    )
                    FilterChip(
                        selected = filterMode == "OUTSTANDING",
                        onClick = { filterMode = "OUTSTANDING" },
                        label = { Text(strings.outstandingBalance) }
                    )
                    FilterChip(
                        selected = filterMode == "ADVANCE",
                        onClick = { filterMode = "ADVANCE" },
                        label = { Text(strings.advanceBalance) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Business,
                    title = strings.noPartiesYet,
                    subtitle = strings.noPartiesSubtitle,
                    actionLabel = strings.addParty,
                    onAction = {
                        editingParty = null
                        showAddDialog = true
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.party.id }) { summary ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPartyClick(summary.party.id) }
                                .testTag("party_card_${summary.party.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = summary.party.name.take(2).uppercase(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = summary.party.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val contact = listOfNotNull(
                                            summary.party.mobileNumber.takeIf { it.isNotBlank() },
                                            summary.party.gstNumber.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
                                        if (contact.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Call,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(12.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = contact,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = {
                                        editingParty = summary.party
                                        showAddDialog = true
                                    }) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = strings.editParty,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${strings.totalPurchase} (${summary.totalBillsCount})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MoneyText(
                                            paise = summary.totalPurchasePaise,
                                            fontSize = 14.sp,
                                            currencySymbol = currencySymbol
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (summary.advanceBalancePaise > 0L) {
                                            StatusPill(
                                                text = strings.advanceBalance,
                                                containerColor = colors.advanceContainer,
                                                contentColor = colors.advance
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            MoneyText(
                                                paise = summary.advanceBalancePaise,
                                                color = colors.advance,
                                                fontSize = 15.sp,
                                                currencySymbol = currencySymbol
                                            )
                                        } else {
                                            Text(
                                                text = strings.outstandingBalance,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            MoneyText(
                                                paise = summary.outstandingBalancePaise,
                                                color = if (summary.outstandingBalancePaise > 0) colors.unpaid else colors.paid,
                                                fontSize = 15.sp,
                                                currencySymbol = currencySymbol
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { onPartyClick(summary.party.id) }) {
                                        Text(strings.partyLedger)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TextButton(onClick = { onQuickPayParty(summary.party.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.Payments,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.recordPayment)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        PartyFormDialog(
            initialParty = editingParty,
            onDismiss = { showAddDialog = false },
            onSave = { party ->
                onSaveParty(party)
                showAddDialog = false
            }
        )
    }
}

@Composable
fun PartyFormDialog(
    initialParty: PartyEntity?,
    onDismiss: () -> Unit,
    onSave: (PartyEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember(initialParty) { mutableStateOf(initialParty?.name ?: "") }
    var mobile by remember(initialParty) { mutableStateOf(initialParty?.mobileNumber ?: "") }
    var address by remember(initialParty) { mutableStateOf(initialParty?.address ?: "") }
    var gst by remember(initialParty) { mutableStateOf(initialParty?.gstNumber ?: "") }
    var openingStr by remember(initialParty) {
        mutableStateOf(
            initialParty?.let { MoneyUtils.paiseToEditableString(abs(it.openingBalancePaise)) } ?: ""
        )
    }
    var isOpeningAdvance by remember(initialParty) {
        mutableStateOf((initialParty?.openingBalancePaise ?: 0L) < 0L)
    }
    var notes by remember(initialParty) { mutableStateOf(initialParty?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (initialParty == null) strings.addParty else strings.editParty)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("${strings.partyName} *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("party_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text(strings.mobileNumber) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("party_mobile_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(strings.address) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = gst,
                    onValueChange = { gst = it.uppercase() },
                    label = { Text(strings.gstNumber) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = openingStr,
                    onValueChange = { openingStr = it },
                    label = { Text(strings.openingBalance) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("party_opening_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isOpeningAdvance,
                        onClick = { isOpeningAdvance = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text(strings.outstandingBalance, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = isOpeningAdvance,
                        onClick = { isOpeningAdvance = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text(strings.advanceBalance, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = strings.requiredField
                        return@Button
                    }
                    val rawPaise = MoneyUtils.parseToPaise(openingStr)
                    val signedOpening = if (isOpeningAdvance) -rawPaise else rawPaise
                    onSave(
                        (initialParty ?: PartyEntity(name = name.trim())).copy(
                            name = name.trim(),
                            mobileNumber = mobile.trim(),
                            address = address.trim(),
                            gstNumber = gst.trim(),
                            openingBalancePaise = signedOpening,
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_party_button")
            ) {
                Text(strings.saveParty)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
