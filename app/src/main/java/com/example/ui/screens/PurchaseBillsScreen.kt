package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BillStatusBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAccountingColors
import com.example.util.BillStatus
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils
import com.example.util.PurchaseBillSummary

@Composable
fun PurchaseBillsScreen(
    billSummaries: List<PurchaseBillSummary>,
    currencySymbol: String,
    onScanBill: () -> Unit,
    onManualBill: () -> Unit,
    onBillClick: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<BillStatus?>(null) }

    val filtered = remember(billSummaries, searchQuery, statusFilter) {
        billSummaries.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.partyName.contains(searchQuery, ignoreCase = true) ||
                item.bill.billNumber.contains(searchQuery, ignoreCase = true) ||
                item.bill.gstNumber.contains(searchQuery, ignoreCase = true)
            val matchesStatus = statusFilter == null || item.status == statusFilter
            matchesQuery && matchesStatus
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onManualBill,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_bill_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addPurchaseBill)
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
                    text = strings.purchaseBillsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Scan vs Manual Dual Action Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onScanBill,
                        modifier = Modifier.weight(1f).testTag("bills_scan_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.scanBill, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onManualBill,
                        modifier = Modifier.weight(1f).testTag("bills_manual_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.manualBill, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("${strings.search} ${strings.billNumber} / ${strings.partyName}...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = strings.search) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("${strings.all} (${billSummaries.size})") }
                    )
                    FilterChip(
                        selected = statusFilter == BillStatus.UNPAID,
                        onClick = { statusFilter = BillStatus.UNPAID },
                        label = { Text(strings.unpaidBills) }
                    )
                    FilterChip(
                        selected = statusFilter == BillStatus.PARTIALLY_PAID,
                        onClick = { statusFilter = BillStatus.PARTIALLY_PAID },
                        label = { Text(strings.partiallyPaidBills) }
                    )
                    FilterChip(
                        selected = statusFilter == BillStatus.FULLY_PAID,
                        onClick = { statusFilter = BillStatus.FULLY_PAID },
                        label = { Text(strings.fullyPaidBills) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = strings.noBillsYet,
                    subtitle = strings.noBillsSubtitle,
                    actionLabel = strings.scanPurchaseBill,
                    onAction = onScanBill
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.bill.id }) { summary ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onBillClick(summary.bill.id) }
                                .testTag("bill_card_${summary.bill.id}"),
                            shape = RoundedCornerShape(16.dp),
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
                                            text = summary.partyName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "#${summary.bill.billNumber} • ${MoneyUtils.formatDate(summary.bill.billDate)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BillStatusBadge(status = summary.status)
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = strings.billAmount,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MoneyText(
                                            paise = summary.bill.billAmountPaise,
                                            fontSize = 15.sp,
                                            currencySymbol = currencySymbol
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = strings.settledAmount,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MoneyText(
                                            paise = summary.totalBalanceReductionPaise,
                                            color = colors.paid,
                                            fontSize = 14.sp,
                                            currencySymbol = currencySymbol
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = strings.pendingAmount,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        MoneyText(
                                            paise = summary.pendingAmountPaise,
                                            color = if (summary.pendingAmountPaise > 0) colors.unpaid else colors.paid,
                                            fontSize = 15.sp,
                                            currencySymbol = currencySymbol
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(
                                        text = if (summary.bill.isScanned) strings.scannedBadge else strings.manualBadge,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                    if (summary.bill.gstAmountPaise > 0L) {
                                        StatusPill(
                                            text = "GST ${MoneyUtils.formatPaise(summary.bill.gstAmountPaise, currencySymbol)}",
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!summary.bill.billImagePath.isNullOrBlank()) {
                                        Icon(
                                            imageVector = Icons.Default.Photo,
                                            contentDescription = "Photo attached",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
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
