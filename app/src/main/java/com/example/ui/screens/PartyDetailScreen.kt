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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AuditLogEntity
import com.example.data.local.PartyEntity
import com.example.data.repository.AccountingSnapshot
import com.example.ui.components.AuditHistoryBottomSheet
import com.example.ui.components.BillStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.paymentModeDisplayName
import com.example.ui.theme.LocalAccountingColors
import com.example.util.AccountingCalculator
import com.example.util.LedgerEntryType
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyDetailScreen(
    partyId: Long,
    snapshot: AccountingSnapshot,
    allAuditLogs: List<AuditLogEntity>,
    currencySymbol: String,
    onBack: () -> Unit,
    onSaveParty: (PartyEntity) -> Unit,
    onDeleteParty: (PartyEntity) -> Unit,
    onAddBillForParty: (Long) -> Unit,
    onRecordPaymentForParty: (Long) -> Unit,
    onEditBill: (Long) -> Unit,
    onEditPayment: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current

    val partySummary = snapshot.partySummaries.firstOrNull { it.party.id == partyId }
    if (partySummary == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Party not found")
        }
        return
    }
    val party = partySummary.party
    val partyBills = remember(snapshot.billSummaries, partyId) {
        snapshot.billSummaries.filter { it.bill.partyId == partyId }
    }
    val partyPayments = remember(snapshot.payments, partyId) {
        snapshot.payments.filter { it.partyId == partyId }
    }
    val partyAdjustments = remember(snapshot.adjustments, partyId) {
        snapshot.adjustments.filter { it.partyId == partyId }
    }
    val ledgerEntries = remember(party, partyBills, partyPayments, partyAdjustments) {
        AccountingCalculator.buildPartyLedger(
            party = party,
            bills = partyBills.map { it.bill },
            payments = partyPayments,
            standaloneAdjustments = partyAdjustments
        )
    }

    val partyRelatedLogs = remember(allAuditLogs, partyId, partyBills, partyPayments) {
        val billIds = partyBills.map { it.bill.id }.toSet()
        val payIds = partyPayments.map { it.id }.toSet()
        allAuditLogs.filter {
            (it.entityType == "PARTY" && it.entityId == partyId) ||
                (it.entityType == "PURCHASE_BILL" && it.entityId in billIds) ||
                (it.entityType == "PAYMENT" && it.entityId in payIds)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAuditSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = party.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val info = listOfNotNull(
                            party.mobileNumber.takeIf { it.isNotBlank() },
                            party.gstNumber.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (info.isNotBlank()) {
                            Text(
                                text = info,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAuditSheet = true },
                        modifier = Modifier.testTag("party_audit_button")
                    ) {
                        Icon(Icons.Default.History, contentDescription = strings.auditHistory)
                    }
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = strings.editParty)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.deleteParty)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Party Account Summary Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = strings.outstandingBalance,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoneyText(
                                paise = partySummary.outstandingBalancePaise,
                                color = if (partySummary.outstandingBalancePaise > 0) colors.unpaid else colors.paid,
                                fontSize = 20.sp,
                                currencySymbol = currencySymbol
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = strings.advanceBalance,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            MoneyText(
                                paise = partySummary.advanceBalancePaise,
                                color = colors.advance,
                                fontSize = 20.sp,
                                currencySymbol = currencySymbol
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniStat(strings.openingBalance, party.openingBalancePaise, currencySymbol)
                        MiniStat(strings.totalPurchase, partySummary.totalPurchasePaise, currencySymbol)
                        MiniStat(strings.totalActualPayments, partySummary.totalActualPaymentsPaise, currencySymbol)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniStat(strings.totalDiscounts, partySummary.totalDiscountsPaise, currencySymbol)
                        MiniStat(strings.totalAdjustments, partySummary.netAdjustmentsPaise, currencySymbol, showSign = true)
                        MiniStat(strings.totalPurchaseBills, partySummary.totalBillsCount.toLong(), currencySymbol, isCount = true)
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onAddBillForParty(partyId) },
                            modifier = Modifier.weight(1f).testTag("party_add_bill_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.manualBill, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onRecordPaymentForParty(partyId) },
                            modifier = Modifier.weight(1f).testTag("party_record_payment_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.recordPayment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Tabs: Ledger | Bills | Payments
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.ledgerTab} (${ledgerEntries.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.billsTab} (${partyBills.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("${strings.paymentsTab} (${partyPayments.size})") }
                )
            }

            when (selectedTab) {
                0 -> {
                    if (ledgerEntries.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = strings.partyLedger,
                            subtitle = strings.noBillsSubtitle
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(ledgerEntries, key = { it.id }) { entry ->
                                val isEditable = entry.type == LedgerEntryType.PURCHASE_BILL || entry.type == LedgerEntryType.PAYMENT
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (isEditable && entry.referenceId != null) {
                                                Modifier.clickable {
                                                    if (entry.type == LedgerEntryType.PURCHASE_BILL) {
                                                        onEditBill(entry.referenceId)
                                                    } else if (entry.type == LedgerEntryType.PAYMENT) {
                                                        onEditPayment(entry.referenceId)
                                                    }
                                                }
                                            } else Modifier
                                        ),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${MoneyUtils.formatDate(entry.date)} • ${entry.subtitle}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = strings.runningBalance,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                MoneyText(
                                                    paise = entry.runningBalancePaise,
                                                    color = when {
                                                        entry.runningBalancePaise > 0L -> colors.unpaid
                                                        entry.runningBalancePaise < 0L -> colors.advance
                                                        else -> colors.paid
                                                    },
                                                    fontSize = 14.sp,
                                                    currencySymbol = currencySymbol
                                                )
                                            }
                                        }

                                        // Separate breakdown chips for Bill, Actual Paid, Discount, Adjustments, Advance
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (entry.debitIncreasePaise > 0L) {
                                                StatusPill(
                                                    text = "+${MoneyUtils.formatPaise(entry.debitIncreasePaise, currencySymbol)}",
                                                    containerColor = colors.unpaidContainer,
                                                    contentColor = colors.unpaid
                                                )
                                            }
                                            if (entry.actualPaymentPaise > 0L) {
                                                StatusPill(
                                                    text = "Paid ${MoneyUtils.formatPaise(entry.actualPaymentPaise, currencySymbol)}",
                                                    containerColor = colors.paidContainer,
                                                    contentColor = colors.paid
                                                )
                                            }
                                            if (entry.discountPaise > 0L) {
                                                StatusPill(
                                                    text = "Disc ${MoneyUtils.formatPaise(entry.discountPaise, currencySymbol)}",
                                                    containerColor = colors.partialContainer,
                                                    contentColor = colors.partial
                                                )
                                            }
                                            if (entry.creditAdjustmentPaise > 0L) {
                                                StatusPill(
                                                    text = "Cr Adj ${MoneyUtils.formatPaise(entry.creditAdjustmentPaise, currencySymbol)}",
                                                    containerColor = colors.adjustmentContainer,
                                                    contentColor = colors.adjustment
                                                )
                                            }
                                            if (entry.debitAdjustmentPaise > 0L) {
                                                StatusPill(
                                                    text = "Dr Adj ${MoneyUtils.formatPaise(entry.debitAdjustmentPaise, currencySymbol)}",
                                                    containerColor = colors.unpaidContainer,
                                                    contentColor = colors.unpaid
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (partyBills.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = strings.noBillsYet,
                            subtitle = strings.noBillsSubtitle,
                            actionLabel = strings.addPurchaseBill,
                            onAction = { onAddBillForParty(partyId) }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(partyBills, key = { it.bill.id }) { billSummary ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEditBill(billSummary.bill.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "#${billSummary.bill.billNumber}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                BillStatusBadge(status = billSummary.status)
                                                if (!billSummary.bill.billImagePath.isNullOrBlank()) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = Icons.Default.Photo,
                                                        contentDescription = "Bill photo",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = MoneyUtils.formatDate(billSummary.bill.billDate),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            MoneyText(
                                                paise = billSummary.bill.billAmountPaise,
                                                fontSize = 15.sp,
                                                currencySymbol = currencySymbol
                                            )
                                            Text(
                                                text = "${strings.pendingAmount}: ${MoneyUtils.formatPaise(billSummary.pendingAmountPaise, currencySymbol)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (billSummary.pendingAmountPaise > 0) colors.unpaid else colors.paid
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (partyPayments.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Default.Payments,
                            title = strings.noPaymentsYet,
                            subtitle = strings.noPaymentsSubtitle,
                            actionLabel = strings.newPayment,
                            onAction = { onRecordPaymentForParty(partyId) }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(partyPayments, key = { it.id }) { payment ->
                                val reduction = AccountingCalculator.calculatePaymentBalanceReduction(payment)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEditPayment(payment.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = paymentModeDisplayName(payment.paymentMode, strings),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = MoneyUtils.formatDate(payment.paymentDate),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                MoneyText(
                                                    paise = payment.actualPaymentPaise,
                                                    color = colors.paid,
                                                    fontSize = 15.sp,
                                                    currencySymbol = currencySymbol
                                                )
                                                Text(
                                                    text = "${strings.balanceReduction}: ${MoneyUtils.formatPaise(reduction, currencySymbol)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }
    }

    if (showEditDialog) {
        PartyFormDialog(
            initialParty = party,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                onSaveParty(updated)
                showEditDialog = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteParty) },
            text = { Text("Delete ${party.name}? Parties with existing bills or payments cannot be deleted.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeleteParty(party)
                }) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showAuditSheet) {
        AuditHistoryBottomSheet(
            title = "${party.name} — ${strings.auditHistory}",
            logs = partyRelatedLogs,
            onDismiss = { showAuditSheet = false }
        )
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: Long,
    currencySymbol: String,
    showSign: Boolean = false,
    isCount: Boolean = false
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isCount) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        } else {
            MoneyText(
                paise = value,
                fontSize = 13.sp,
                showSign = showSign,
                currencySymbol = currencySymbol
            )
        }
    }
}
