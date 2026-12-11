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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentMode
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.paymentModeDisplayName
import com.example.ui.theme.LocalAccountingColors
import com.example.util.AccountingCalculator
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@Composable
fun PaymentsScreen(
    payments: List<PaymentEntity>,
    parties: List<PartyEntity>,
    currencySymbol: String,
    onNewPayment: () -> Unit,
    onPaymentClick: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current
    val partyMap = remember(parties) { parties.associate { it.id to it.name } }

    var searchQuery by remember { mutableStateOf("") }
    var modeFilter by remember { mutableStateOf<String?>(null) }

    val filtered = remember(payments, partyMap, searchQuery, modeFilter) {
        payments.filter { p ->
            val pName = partyMap[p.partyId].orEmpty()
            val matchesQuery = searchQuery.isBlank() ||
                pName.contains(searchQuery, ignoreCase = true) ||
                p.upiTransactionId.contains(searchQuery, ignoreCase = true) ||
                p.bankReferenceNumber.contains(searchQuery, ignoreCase = true) ||
                p.notes.contains(searchQuery, ignoreCase = true)
            val matchesMode = modeFilter == null || p.paymentMode == modeFilter
            matchesQuery && matchesMode
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewPayment,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_payment_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.newPayment)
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
                    text = strings.paymentsTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("${strings.search} ${strings.partyName}, UPI ID, Ref...") },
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
                        selected = modeFilter == null,
                        onClick = { modeFilter = null },
                        label = { Text("${strings.all} (${payments.size})") }
                    )
                    PaymentMode.all.forEach { mode ->
                        FilterChip(
                            selected = modeFilter == mode,
                            onClick = { modeFilter = mode },
                            label = { Text(paymentModeDisplayName(mode, strings)) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Payments,
                    title = strings.noPaymentsYet,
                    subtitle = strings.noPaymentsSubtitle,
                    actionLabel = strings.newPayment,
                    onAction = onNewPayment
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { payment ->
                        val creditAdj = AccountingCalculator.calculatePaymentCreditAdjustments(payment)
                        val debitAdj = AccountingCalculator.calculatePaymentDebitAdjustments(payment)
                        val reduction = AccountingCalculator.calculatePaymentBalanceReduction(payment)

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPaymentClick(payment.id) }
                                .testTag("payment_card_${payment.id}"),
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
                                            text = partyMap[payment.partyId] ?: "",
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${MoneyUtils.formatDate(payment.paymentDate)} • ${paymentModeDisplayName(payment.paymentMode, strings)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        MoneyText(
                                            paise = payment.actualPaymentPaise,
                                            color = colors.paid,
                                            fontSize = 16.sp,
                                            currencySymbol = currencySymbol
                                        )
                                        Text(
                                            text = "${strings.balanceReduction}: ${MoneyUtils.formatPaise(reduction, currencySymbol)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (payment.discountPaise > 0L) {
                                        StatusPill(
                                            text = "${strings.allocatedDiscount} ${MoneyUtils.formatPaise(payment.discountPaise, currencySymbol)}",
                                            containerColor = colors.partialContainer,
                                            contentColor = colors.partial
                                        )
                                    }
                                    if (creditAdj > 0L) {
                                        StatusPill(
                                            text = "Cr Adj ${MoneyUtils.formatPaise(creditAdj, currencySymbol)}",
                                            containerColor = colors.adjustmentContainer,
                                            contentColor = colors.adjustment
                                        )
                                    }
                                    if (debitAdj > 0L) {
                                        StatusPill(
                                            text = "Dr Adj ${MoneyUtils.formatPaise(debitAdj, currencySymbol)}",
                                            containerColor = colors.unpaidContainer,
                                            contentColor = colors.unpaid
                                        )
                                    }
                                    if (payment.unallocatedAdvancePaise > 0L) {
                                        StatusPill(
                                            text = "${strings.unallocatedAdvance} ${MoneyUtils.formatPaise(payment.unallocatedAdvancePaise, currencySymbol)}",
                                            containerColor = colors.advanceContainer,
                                            contentColor = colors.advance
                                        )
                                    }
                                    if (!payment.proofImagePath.isNullOrBlank()) {
                                        Icon(
                                            imageVector = Icons.Default.Photo,
                                            contentDescription = "Proof photo",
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
