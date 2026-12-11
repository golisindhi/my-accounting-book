package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.repository.AccountingSnapshot
import com.example.ui.components.BillStatusBadge
import com.example.ui.components.MetricCard
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.paymentModeDisplayName
import com.example.ui.theme.LocalAccountingColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@Composable
fun DashboardScreen(
    snapshot: AccountingSnapshot,
    adminUsername: String,
    currencySymbol: String,
    onScanBill: () -> Unit,
    onManualBill: () -> Unit,
    onNewPayment: () -> Unit,
    onOpenParties: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenPayments: () -> Unit,
    onOpenReports: () -> Unit,
    onLockApp: () -> Unit,
    onEditBill: (Long) -> Unit,
    onEditPayment: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current
    val d = snapshot.dashboard
    val partyMap = snapshot.parties.associate { it.id to it.name }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.appSubtitle} • $adminUsername",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    IconButton(
                        onClick = onLockApp,
                        modifier = Modifier.testTag("dashboard_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = strings.lockNow,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Premium Hero Outstanding & Advance Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 4.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_accounting_hero_1796987497670),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        colors.heroStart.copy(alpha = 0.90f),
                                        colors.heroEnd.copy(alpha = 0.86f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.totalOutstanding,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .clickable(onClick = onOpenReports)
                                    .testTag("hero_reports_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Assessment,
                                        contentDescription = strings.viewReports,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = strings.viewReports,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        MoneyText(
                            paise = d.totalOutstandingPaise,
                            color = Color.White,
                            fontSize = 30.sp,
                            currencySymbol = currencySymbol
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = strings.totalAdvance,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                MoneyText(
                                    paise = d.totalAdvancePaise,
                                    color = Color(0xFF5EEAD4),
                                    fontSize = 15.sp,
                                    currencySymbol = currencySymbol
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${strings.totalParties} / ${strings.totalPurchaseBills}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = "${d.totalParties}  •  ${d.totalPurchaseBills}",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.DocumentScanner,
                    label = strings.scanBill,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onScanBill,
                    modifier = Modifier.weight(1f).testTag("quick_scan_bill")
                )
                QuickActionTile(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    label = strings.manualBill,
                    tint = colors.adjustment,
                    onClick = onManualBill,
                    modifier = Modifier.weight(1f).testTag("quick_manual_bill")
                )
                QuickActionTile(
                    icon = Icons.Default.Payments,
                    label = strings.recordPayment,
                    tint = colors.paid,
                    onClick = onNewPayment,
                    modifier = Modifier.weight(1f).testTag("quick_record_payment")
                )
                QuickActionTile(
                    icon = Icons.Default.AddBusiness,
                    label = strings.addParty,
                    tint = colors.advance,
                    onClick = onOpenParties,
                    modifier = Modifier.weight(1f).testTag("quick_add_party")
                )
            }
        }

        // Primary 4 Accounting Metrics (2x2 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = strings.totalPurchase,
                        valueText = MoneyUtils.formatPaise(d.totalPurchasePaise, currencySymbol),
                        icon = Icons.Default.ShoppingBag,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenBills,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = strings.totalActualPayments,
                        valueText = MoneyUtils.formatPaise(d.totalActualPaymentsPaise, currencySymbol),
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = colors.paid,
                        onClick = onOpenPayments,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = strings.totalDiscounts,
                        valueText = MoneyUtils.formatPaise(d.totalDiscountsPaise, currencySymbol),
                        icon = Icons.Default.Discount,
                        accentColor = colors.partial,
                        onClick = onOpenReports,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = strings.totalAdjustments,
                        valueText = MoneyUtils.formatPaise(d.netAdjustmentsPaise, currencySymbol, showSign = true),
                        icon = Icons.Default.Tune,
                        accentColor = colors.adjustment,
                        onClick = onOpenReports,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = strings.totalParties,
                        valueText = d.totalParties.toString(),
                        icon = Icons.Default.Groups,
                        accentColor = colors.advance,
                        isMonospaceValue = true,
                        onClick = onOpenParties,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = strings.totalPurchaseBills,
                        valueText = d.totalPurchaseBills.toString(),
                        icon = Icons.Default.Receipt,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        isMonospaceValue = true,
                        onClick = onOpenBills,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Bill Status Breakdown Card (Unpaid / Partially Paid / Fully Paid)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.billStatusBreakdown,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val total = maxOf(1, d.totalPurchaseBills)
                    // Segmented visual bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (d.fullyPaidBillsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(d.fullyPaidBillsCount.toFloat() / total)
                                    .fillMaxSize()
                                    .background(colors.paid)
                            )
                        }
                        if (d.partiallyPaidBillsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(d.partiallyPaidBillsCount.toFloat() / total)
                                    .fillMaxSize()
                                    .background(colors.partial)
                            )
                        }
                        if (d.unpaidBillsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(d.unpaidBillsCount.toFloat() / total)
                                    .fillMaxSize()
                                    .background(colors.unpaid)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BillStatusCounter(
                            icon = Icons.Default.PendingActions,
                            label = strings.unpaidBills,
                            count = d.unpaidBillsCount,
                            color = colors.unpaid,
                            container = colors.unpaidContainer,
                            modifier = Modifier.weight(1f)
                        )
                        BillStatusCounter(
                            icon = Icons.Default.Schedule,
                            label = strings.partiallyPaidBills,
                            count = d.partiallyPaidBillsCount,
                            color = colors.partial,
                            container = colors.partialContainer,
                            modifier = Modifier.weight(1f)
                        )
                        BillStatusCounter(
                            icon = Icons.Default.CheckCircle,
                            label = strings.fullyPaidBills,
                            count = d.fullyPaidBillsCount,
                            color = colors.paid,
                            container = colors.paidContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Recent Activity (Recent Bills & Payments)
        if (snapshot.billSummaries.isNotEmpty() || snapshot.payments.isNotEmpty()) {
            item {
                Text(
                    text = strings.recentActivity,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(snapshot.billSummaries.take(3), key = { "dash_bill_${it.bill.id}" }) { summary ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditBill(summary.bill.id) },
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
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${summary.partyName} • #${summary.bill.billNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = MoneyUtils.formatDate(summary.bill.billDate),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            MoneyText(
                                paise = summary.bill.billAmountPaise,
                                fontSize = 14.sp,
                                currencySymbol = currencySymbol
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            BillStatusBadge(status = summary.status)
                        }
                    }
                }
            }

            items(snapshot.payments.take(3), key = { "dash_pay_${it.id}" }) { payment ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditPayment(payment.id) },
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
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.paidContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = null,
                                tint = colors.paid,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = partyMap[payment.partyId] ?: "",
                                style = MaterialTheme.typography.titleSmall,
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
                                fontSize = 14.sp,
                                currencySymbol = currencySymbol
                            )
                            if (payment.discountPaise > 0) {
                                StatusPill(
                                    text = "Disc ${MoneyUtils.formatPaise(payment.discountPaise, currencySymbol)}",
                                    containerColor = colors.partialContainer,
                                    contentColor = colors.partial
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BillStatusCounter(
    icon: ImageVector,
    label: String,
    count: Int,
    color: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = container.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = count.toString(),
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
