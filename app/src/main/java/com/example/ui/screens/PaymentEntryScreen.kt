package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.AdjustmentDirection
import com.example.data.local.AuditLogEntity
import com.example.data.local.PaymentAllocationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentMode
import com.example.data.repository.AccountingSnapshot
import com.example.ui.components.AuditHistoryBottomSheet
import com.example.ui.components.DatePickerField
import com.example.ui.components.MoneyText
import com.example.ui.components.PartyPickerField
import com.example.ui.components.paymentModeDisplayName
import com.example.ui.theme.LocalAccountingColors
import com.example.util.AccountingCalculator
import com.example.util.BillAllocationDraft
import com.example.util.ImageStorageManager
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils
import java.io.File
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentEntryScreen(
    existingPayment: PaymentEntity?,
    initialPartyId: Long?,
    snapshot: AccountingSnapshot,
    paymentAuditLogs: List<AuditLogEntity>,
    currencySymbol: String,
    onLoadExistingAllocations: suspend (Long) -> List<PaymentAllocationEntity>,
    onBack: () -> Unit,
    onSavePayment: (PaymentEntity, List<BillAllocationDraft>) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current
    val context = LocalContext.current

    // Required fields
    var selectedPartyId by remember(existingPayment, initialPartyId) {
        mutableStateOf(existingPayment?.partyId ?: initialPartyId)
    }
    var paymentDateMillis by remember(existingPayment) {
        mutableLongStateOf(existingPayment?.paymentDate ?: System.currentTimeMillis())
    }
    var actualPaymentStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.actualPaymentPaise) } ?: "")
    }
    var paymentMode by remember(existingPayment) {
        mutableStateOf(existingPayment?.paymentMode ?: PaymentMode.CASH)
    }

    // Collapsible OPTIONAL DETAILS — strictly collapsed by default!
    var optionalExpanded by remember { mutableStateOf(false) }

    var discountStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.discountPaise) } ?: "")
    }
    var roundOffStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.roundOffPaise) } ?: "")
    }
    var purchaseReturnStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.purchaseReturnPaise) } ?: "")
    }
    var debitAdjStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.debitAdjustmentPaise) } ?: "")
    }
    var creditAdjStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.creditAdjustmentPaise) } ?: "")
    }
    var otherAdjStr by remember(existingPayment) {
        mutableStateOf(existingPayment?.let { MoneyUtils.paiseToEditableString(it.otherAdjustmentPaise) } ?: "")
    }
    var otherAdjType by remember(existingPayment) {
        mutableStateOf(existingPayment?.otherAdjustmentType ?: AdjustmentDirection.CREDIT)
    }
    var upiTransactionId by remember(existingPayment) { mutableStateOf(existingPayment?.upiTransactionId ?: "") }
    var bankRefNumber by remember(existingPayment) { mutableStateOf(existingPayment?.bankReferenceNumber ?: "") }
    var notes by remember(existingPayment) { mutableStateOf(existingPayment?.notes ?: "") }
    var proofImagePath by remember(existingPayment) { mutableStateOf(existingPayment?.proofImagePath) }

    // Bill-wise allocations state
    var billDrafts by remember { mutableStateOf<List<BillAllocationDraft>>(emptyList()) }
    var showConfirmSummaryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAuditSheet by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Load pending bills for selected party (excluding current payment when editing)
    LaunchedEffect(selectedPartyId, snapshot.bills, snapshot.allocations, existingPayment?.id) {
        val partyId = selectedPartyId
        if (partyId == null) {
            billDrafts = emptyList()
            return@LaunchedEffect
        }
        val existingAllocsForThisPayment = if (existingPayment != null) {
            onLoadExistingAllocations(existingPayment.id).associateBy { it.billId }
        } else {
            emptyMap()
        }

        val partyNameMap = snapshot.parties.associate { it.id to it.name }
        val partyBills = snapshot.bills.filter { it.partyId == partyId }.sortedBy { it.billDate }
        val summariesWithoutCurrent = AccountingCalculator.calculateBillSummaries(
            bills = partyBills,
            allocations = snapshot.allocations,
            partyNamesById = partyNameMap,
            excludePaymentId = existingPayment?.id
        )

        billDrafts = summariesWithoutCurrent
            .filter { it.pendingAmountPaise > 0L || existingAllocsForThisPayment.containsKey(it.bill.id) }
            .map { s ->
                val savedAlloc = existingAllocsForThisPayment[s.bill.id]
                BillAllocationDraft(
                    billId = s.bill.id,
                    billNumber = s.bill.billNumber,
                    billDate = s.bill.billDate,
                    billAmountPaise = s.bill.billAmountPaise,
                    previousPendingPaise = s.pendingAmountPaise,
                    selected = savedAlloc != null,
                    allocatedPaymentPaise = savedAlloc?.allocatedPaymentPaise ?: 0L,
                    allocatedDiscountPaise = savedAlloc?.allocatedDiscountPaise ?: 0L,
                    allocatedCreditAdjustmentPaise = savedAlloc?.allocatedCreditAdjustmentPaise ?: 0L,
                    allocatedDebitAdjustmentPaise = savedAlloc?.allocatedDebitAdjustmentPaise ?: 0L
                )
            }
    }

    // Zero-permission Android Photo Picker for payment proof photo
    val proofPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val savedPath = ImageStorageManager.copyUriToInternalStorage(context, uri, isBill = false)
            if (savedPath != null) proofImagePath = savedPath
        }
    }

    val actualPayPaise = MoneyUtils.parseToPaise(actualPaymentStr)
    val discountPaise = MoneyUtils.parseToPaise(discountStr)
    val roundOffPaise = MoneyUtils.parseToPaise(roundOffStr)
    val purchaseReturnPaise = MoneyUtils.parseToPaise(purchaseReturnStr)
    val creditAdjPaise = MoneyUtils.parseToPaise(creditAdjStr)
    val debitAdjPaise = MoneyUtils.parseToPaise(debitAdjStr)
    val otherAdjPaise = MoneyUtils.parseToPaise(otherAdjStr)

    val calc = remember(
        actualPayPaise, discountPaise, roundOffPaise, purchaseReturnPaise,
        creditAdjPaise, debitAdjPaise, otherAdjPaise, otherAdjType, billDrafts
    ) {
        AccountingCalculator.calculatePaymentDraft(
            actualPaymentPaise = actualPayPaise,
            discountPaise = discountPaise,
            roundOffPaise = roundOffPaise,
            purchaseReturnPaise = purchaseReturnPaise,
            creditAdjustmentPaise = creditAdjPaise,
            debitAdjustmentPaise = debitAdjPaise,
            otherAdjustmentPaise = otherAdjPaise,
            otherAdjustmentType = otherAdjType,
            allocations = billDrafts
        )
    }

    fun autoAllocateFifo() {
        var remPay = actualPayPaise
        var remDisc = discountPaise
        var remCredit = calc.totalCreditAdjustmentsPaise
        var remDebit = calc.totalDebitAdjustmentsPaise

        billDrafts = billDrafts.map { draft ->
            if (remPay <= 0L && remDisc <= 0L && remCredit <= 0L) {
                draft.copy(
                    selected = false,
                    allocatedPaymentPaise = 0L,
                    allocatedDiscountPaise = 0L,
                    allocatedCreditAdjustmentPaise = 0L,
                    allocatedDebitAdjustmentPaise = 0L
                )
            } else {
                var capacity = draft.previousPendingPaise
                val allocDebit = if (remDebit > 0L) {
                    val d = remDebit
                    remDebit = 0L
                    capacity += d
                    d
                } else 0L

                val allocPay = min(remPay, capacity)
                remPay -= allocPay
                capacity -= allocPay

                val allocDisc = min(remDisc, capacity)
                remDisc -= allocDisc
                capacity -= allocDisc

                val allocCredit = min(remCredit, capacity)
                remCredit -= allocCredit

                val anyUsed = allocPay > 0L || allocDisc > 0L || allocCredit > 0L
                draft.copy(
                    selected = anyUsed,
                    allocatedPaymentPaise = allocPay,
                    allocatedDiscountPaise = allocDisc,
                    allocatedCreditAdjustmentPaise = allocCredit,
                    allocatedDebitAdjustmentPaise = if (anyUsed) allocDebit else 0L
                )
            }
        }
    }

    fun buildPaymentEntity(): PaymentEntity {
        val pId = selectedPartyId ?: 0L
        return (existingPayment ?: PaymentEntity(
            partyId = pId,
            paymentDate = paymentDateMillis,
            actualPaymentPaise = actualPayPaise,
            paymentMode = paymentMode
        )).copy(
            partyId = pId,
            paymentDate = paymentDateMillis,
            actualPaymentPaise = actualPayPaise,
            paymentMode = paymentMode,
            discountPaise = discountPaise,
            roundOffPaise = roundOffPaise,
            purchaseReturnPaise = purchaseReturnPaise,
            debitAdjustmentPaise = debitAdjPaise,
            creditAdjustmentPaise = creditAdjPaise,
            otherAdjustmentPaise = otherAdjPaise,
            otherAdjustmentType = otherAdjType,
            upiTransactionId = upiTransactionId.trim(),
            bankReferenceNumber = bankRefNumber.trim(),
            notes = notes.trim(),
            proofImagePath = proofImagePath,
            unallocatedAdvancePaise = calc.unallocatedAdvancePaise
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(if (existingPayment == null) strings.newPayment else strings.editPayment)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (existingPayment != null) {
                        IconButton(onClick = { showAuditSheet = true }) {
                            Icon(Icons.Default.History, contentDescription = strings.auditHistory)
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = strings.delete)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // --- REQUIRED PAYMENT FIELDS ---
            PartyPickerField(
                label = "${strings.partyName} *",
                parties = snapshot.parties,
                selectedPartyId = selectedPartyId,
                onPartySelected = { party ->
                    selectedPartyId = party.id
                    errorMessage = null
                }
            )

            DatePickerField(
                label = "${strings.paymentDate} *",
                dateMillis = paymentDateMillis,
                onDateSelected = { paymentDateMillis = it }
            )

            OutlinedTextField(
                value = actualPaymentStr,
                onValueChange = {
                    actualPaymentStr = it
                    errorMessage = null
                },
                label = { Text("${strings.actualPaymentAmount} *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("payment_actual_amount_input"),
                shape = RoundedCornerShape(12.dp)
            )

            Column {
                Text(
                    text = "${strings.paymentMode} *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMode.all.forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(paymentModeDisplayName(mode, strings)) },
                            modifier = Modifier.testTag("payment_mode_$mode")
                        )
                    }
                }
            }

            // --- EXPANDABLE OPTIONAL DETAILS (Collapsed by default) ---
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { optionalExpanded = !optionalExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("optional_details_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.optionalDetails,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Discount, Round Off, Return, Adjustments, Ref ID & Proof",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (optionalExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = strings.optionalDetails,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    AnimatedVisibility(visible = optionalExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider()
                            OutlinedTextField(
                                value = discountStr,
                                onValueChange = { discountStr = it },
                                label = { Text(strings.discountAmount) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("payment_discount_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = roundOffStr,
                                    onValueChange = { roundOffStr = it },
                                    label = { Text(strings.roundOff) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = purchaseReturnStr,
                                    onValueChange = { purchaseReturnStr = it },
                                    label = { Text(strings.purchaseReturnAdjustment) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = creditAdjStr,
                                    onValueChange = { creditAdjStr = it },
                                    label = { Text(strings.creditAdjustment) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = debitAdjStr,
                                    onValueChange = { debitAdjStr = it },
                                    label = { Text(strings.debitAdjustment) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                            OutlinedTextField(
                                value = otherAdjStr,
                                onValueChange = { otherAdjStr = it },
                                label = { Text(strings.otherAdjustment) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = otherAdjType == AdjustmentDirection.CREDIT,
                                    onClick = { otherAdjType = AdjustmentDirection.CREDIT },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) {
                                    Text(strings.otherAdjustmentCredit, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SegmentedButton(
                                    selected = otherAdjType == AdjustmentDirection.DEBIT,
                                    onClick = { otherAdjType = AdjustmentDirection.DEBIT },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) {
                                    Text(strings.otherAdjustmentDebit, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedTextField(
                                value = upiTransactionId,
                                onValueChange = { upiTransactionId = it },
                                label = { Text(strings.upiTransactionId) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = bankRefNumber,
                                onValueChange = { bankRefNumber = it },
                                label = { Text(strings.bankReferenceNumber) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text(strings.paymentNotes) },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            // Payment Proof Photo
                            OutlinedButton(
                                onClick = {
                                    proofPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (proofImagePath == null) strings.paymentProofPhoto else strings.changePhoto)
                            }
                            if (!proofImagePath.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    AsyncImage(
                                        model = File(proofImagePath!!),
                                        contentDescription = strings.paymentProofPhoto,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    IconButton(
                                        onClick = { proofImagePath = null },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.6f))
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = strings.removePhoto, tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- BILL-WISE PAYMENT ALLOCATION ---
            if (selectedPartyId != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.billWiseAllocation,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (billDrafts.isNotEmpty()) {
                                Row {
                                    TextButton(
                                        onClick = { autoAllocateFifo() },
                                        modifier = Modifier.testTag("auto_allocate_button")
                                    ) {
                                        Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.allocateAuto)
                                    }
                                    TextButton(onClick = {
                                        billDrafts = billDrafts.map {
                                            it.copy(
                                                selected = false,
                                                allocatedPaymentPaise = 0L,
                                                allocatedDiscountPaise = 0L,
                                                allocatedCreditAdjustmentPaise = 0L,
                                                allocatedDebitAdjustmentPaise = 0L
                                            )
                                        }
                                    }) {
                                        Text(strings.clearAllocation)
                                    }
                                }
                            }
                        }

                        if (billDrafts.isEmpty()) {
                            Text(
                                text = strings.noPendingBills,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.advance
                            )
                        } else {
                            billDrafts.forEachIndexed { idx, draft ->
                                BillAllocationRow(
                                    draft = draft,
                                    currencySymbol = currencySymbol,
                                    onUpdate = { updated ->
                                        billDrafts = billDrafts.toMutableList().also { it[idx] = updated }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Over-allocation warning banner
            if (calc.hasOverAllocation) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.unpaidContainer,
                    border = BorderStroke(1.dp, colors.unpaid)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = colors.unpaid)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = calc.overAllocationReason ?: strings.overAllocationError,
                            color = colors.unpaid,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // --- LIVE SEPARATED ACCOUNTING SUMMARY ---
            PaymentSummaryCard(
                calc = calc,
                currencySymbol = currencySymbol
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (selectedPartyId == null) {
                        errorMessage = "Please select a party."
                        return@Button
                    }
                    if (calc.hasOverAllocation) {
                        errorMessage = calc.overAllocationReason ?: strings.overAllocationError
                        return@Button
                    }
                    if (actualPayPaise <= 0L && discountPaise <= 0L &&
                        calc.totalCreditAdjustmentsPaise <= 0L && calc.totalDebitAdjustmentsPaise <= 0L
                    ) {
                        errorMessage = "Please enter an actual payment amount or adjustment."
                        return@Button
                    }
                    showConfirmSummaryDialog = true
                },
                enabled = !calc.hasOverAllocation,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("review_save_payment_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(strings.reviewAndSave, style = MaterialTheme.typography.labelLarge)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Complete Payment Summary Confirmation Dialog before saving (Section 7)
    if (showConfirmSummaryDialog) {
        val partyName = snapshot.parties.firstOrNull { it.id == selectedPartyId }?.name.orEmpty()
        AlertDialog(
            onDismissRequest = { showConfirmSummaryDialog = false },
            title = { Text(strings.confirmPaymentSummary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "$partyName • ${MoneyUtils.formatDate(paymentDateMillis)} (${paymentModeDisplayName(paymentMode, strings)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    SummaryLine(strings.actualPaymentAmount, calc.actualPaymentPaise, colors.paid, currencySymbol)
                    SummaryLine(strings.discountAmount, calc.discountPaise, colors.partial, currencySymbol)
                    SummaryLine(strings.netCreditAdjustments, calc.totalCreditAdjustmentsPaise, colors.adjustment, currencySymbol)
                    SummaryLine(strings.netDebitAdjustments, calc.totalDebitAdjustmentsPaise, colors.unpaid, currencySymbol)
                    if (calc.otherChargesPaise > 0L) {
                        SummaryLine(
                            "${strings.otherAdjustment} (${calc.otherChargesDirection})",
                            calc.otherChargesPaise,
                            MaterialTheme.colorScheme.onSurface,
                            currencySymbol
                        )
                    }
                    HorizontalDivider()
                    SummaryLine(strings.balanceReduction, calc.totalBalanceReductionPaise, MaterialTheme.colorScheme.primary, currencySymbol, bold = true)
                    SummaryLine(strings.unallocatedAdvance, calc.unallocatedAdvancePaise, colors.advance, currencySymbol)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmSummaryDialog = false
                        onSavePayment(buildPaymentEntity(), billDrafts)
                    },
                    modifier = Modifier.testTag("confirm_save_payment_button")
                ) {
                    Text(strings.savePayment)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSummaryDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showDeleteConfirm && existingPayment != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.delete) },
            text = { Text("Delete this payment entry? Bill pending balances will be recalculated.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeletePayment(existingPayment)
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showAuditSheet && existingPayment != null) {
        AuditHistoryBottomSheet(
            title = "Payment #${existingPayment.id} — ${strings.auditHistory}",
            logs = paymentAuditLogs,
            onDismiss = { showAuditSheet = false }
        )
    }
}

@Composable
private fun BillAllocationRow(
    draft: BillAllocationDraft,
    currencySymbol: String,
    onUpdate: (BillAllocationDraft) -> Unit
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current
    val isOver = draft.balanceReductionPaise > draft.previousPendingPaise

    var payText by remember(draft.billId, draft.allocatedPaymentPaise) {
        mutableStateOf(MoneyUtils.paiseToEditableString(draft.allocatedPaymentPaise))
    }
    var discText by remember(draft.billId, draft.allocatedDiscountPaise) {
        mutableStateOf(MoneyUtils.paiseToEditableString(draft.allocatedDiscountPaise))
    }
    var crText by remember(draft.billId, draft.allocatedCreditAdjustmentPaise) {
        mutableStateOf(MoneyUtils.paiseToEditableString(draft.allocatedCreditAdjustmentPaise))
    }
    var drText by remember(draft.billId, draft.allocatedDebitAdjustmentPaise) {
        mutableStateOf(MoneyUtils.paiseToEditableString(draft.allocatedDebitAdjustmentPaise))
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (draft.selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (isOver) colors.unpaid else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = draft.selected,
                    onCheckedChange = { checked ->
                        if (checked) {
                            onUpdate(draft.copy(selected = true))
                        } else {
                            onUpdate(
                                draft.copy(
                                    selected = false,
                                    allocatedPaymentPaise = 0L,
                                    allocatedDiscountPaise = 0L,
                                    allocatedCreditAdjustmentPaise = 0L,
                                    allocatedDebitAdjustmentPaise = 0L
                                )
                            )
                        }
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bill #${draft.billNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${MoneyUtils.formatDate(draft.billDate)} • Total ${MoneyUtils.formatPaise(draft.billAmountPaise, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = strings.pendingAmount,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MoneyText(
                        paise = draft.previousPendingPaise,
                        color = colors.unpaid,
                        fontSize = 14.sp,
                        currencySymbol = currencySymbol
                    )
                }
            }

            AnimatedVisibility(visible = draft.selected) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = payText,
                            onValueChange = {
                                payText = it
                                onUpdate(draft.copy(allocatedPaymentPaise = MoneyUtils.parseToPaise(it)))
                            },
                            label = { Text(strings.allocatedPayment) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = discText,
                            onValueChange = {
                                discText = it
                                onUpdate(draft.copy(allocatedDiscountPaise = MoneyUtils.parseToPaise(it)))
                            },
                            label = { Text(strings.allocatedDiscount) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = crText,
                            onValueChange = {
                                crText = it
                                onUpdate(draft.copy(allocatedCreditAdjustmentPaise = MoneyUtils.parseToPaise(it)))
                            },
                            label = { Text(strings.allocatedCredit) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = drText,
                            onValueChange = {
                                drText = it
                                onUpdate(draft.copy(allocatedDebitAdjustmentPaise = MoneyUtils.parseToPaise(it)))
                            },
                            label = { Text(strings.allocatedDebit) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.remainingAfterAllocation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MoneyText(
                            paise = draft.remainingAfterAllocationPaise,
                            color = if (isOver) colors.unpaid else if (draft.remainingAfterAllocationPaise == 0L) colors.paid else MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            currencySymbol = currencySymbol
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentSummaryCard(
    calc: com.example.util.PaymentCalculationResult,
    currencySymbol: String
) {
    val strings = LocalAppStrings.current
    val colors = LocalAccountingColors.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = strings.paymentSummary,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            SummaryLine(strings.actualPaymentAmount, calc.actualPaymentPaise, colors.paid, currencySymbol)
            SummaryLine(strings.discountAmount, calc.discountPaise, colors.partial, currencySymbol)
            SummaryLine(strings.netCreditAdjustments, calc.totalCreditAdjustmentsPaise, colors.adjustment, currencySymbol)
            SummaryLine(strings.netDebitAdjustments, calc.totalDebitAdjustmentsPaise, colors.unpaid, currencySymbol)
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            SummaryLine(strings.balanceReduction, calc.totalBalanceReductionPaise, MaterialTheme.colorScheme.primary, currencySymbol, bold = true)
            SummaryLine(strings.unallocatedAdvance, calc.unallocatedAdvancePaise, colors.advance, currencySymbol)
        }
    }
}

@Composable
private fun SummaryLine(
    label: String,
    paise: Long,
    valueColor: Color,
    currencySymbol: String,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        MoneyText(
            paise = paise,
            color = valueColor,
            fontSize = if (bold) 16.sp else 14.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            currencySymbol = currencySymbol
        )
    }
}
