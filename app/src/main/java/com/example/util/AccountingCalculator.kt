package com.example.util

import com.example.data.local.AdjustmentDirection
import com.example.data.local.AdjustmentEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentAllocationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PurchaseBillEntity
import kotlin.math.max

enum class BillStatus {
    UNPAID,
    PARTIALLY_PAID,
    FULLY_PAID
}

data class PurchaseBillSummary(
    val bill: PurchaseBillEntity,
    val partyName: String,
    val allocatedPaymentPaise: Long,
    val allocatedDiscountPaise: Long,
    val allocatedCreditAdjustmentPaise: Long,
    val allocatedDebitAdjustmentPaise: Long,
    val totalBalanceReductionPaise: Long,
    val pendingAmountPaise: Long,
    val status: BillStatus
)

data class PartyAccountSummary(
    val party: PartyEntity,
    val totalBillsCount: Int,
    val totalPurchasePaise: Long,
    val totalActualPaymentsPaise: Long,
    val totalDiscountsPaise: Long,
    val totalCreditAdjustmentsPaise: Long,
    val totalDebitAdjustmentsPaise: Long,
    val netAdjustmentsPaise: Long,
    val netBalancePaise: Long,
    val outstandingBalancePaise: Long,
    val advanceBalancePaise: Long
)

enum class LedgerEntryType {
    OPENING_BALANCE,
    PURCHASE_BILL,
    PAYMENT,
    ADJUSTMENT
}

data class PartyLedgerEntry(
    val id: String,
    val date: Long,
    val type: LedgerEntryType,
    val referenceId: Long?,
    val title: String,
    val subtitle: String,
    val debitIncreasePaise: Long,
    val actualPaymentPaise: Long,
    val discountPaise: Long,
    val creditAdjustmentPaise: Long,
    val debitAdjustmentPaise: Long,
    val advancePaise: Long,
    val balanceDeltaPaise: Long,
    val runningBalancePaise: Long
)

data class DashboardSummary(
    val totalPurchasePaise: Long = 0L,
    val totalActualPaymentsPaise: Long = 0L,
    val totalDiscountsPaise: Long = 0L,
    val totalCreditAdjustmentsPaise: Long = 0L,
    val totalDebitAdjustmentsPaise: Long = 0L,
    val netAdjustmentsPaise: Long = 0L,
    val totalOutstandingPaise: Long = 0L,
    val totalAdvancePaise: Long = 0L,
    val totalParties: Int = 0,
    val totalPurchaseBills: Int = 0,
    val unpaidBillsCount: Int = 0,
    val partiallyPaidBillsCount: Int = 0,
    val fullyPaidBillsCount: Int = 0
)

data class BillAllocationDraft(
    val billId: Long,
    val billNumber: String,
    val billDate: Long,
    val billAmountPaise: Long,
    val previousPendingPaise: Long,
    val selected: Boolean = false,
    val allocatedPaymentPaise: Long = 0L,
    val allocatedDiscountPaise: Long = 0L,
    val allocatedCreditAdjustmentPaise: Long = 0L,
    val allocatedDebitAdjustmentPaise: Long = 0L
) {
    val balanceReductionPaise: Long
        get() = allocatedPaymentPaise + allocatedDiscountPaise + allocatedCreditAdjustmentPaise - allocatedDebitAdjustmentPaise

    val remainingAfterAllocationPaise: Long
        get() = previousPendingPaise - balanceReductionPaise
}

data class PaymentCalculationResult(
    val actualPaymentPaise: Long,
    val discountPaise: Long,
    val totalCreditAdjustmentsPaise: Long,
    val totalDebitAdjustmentsPaise: Long,
    val otherChargesPaise: Long,
    val otherChargesDirection: String,
    val totalBalanceReductionPaise: Long,
    val totalAllocatedPaymentPaise: Long,
    val totalAllocatedDiscountPaise: Long,
    val totalAllocatedCreditPaise: Long,
    val totalAllocatedDebitPaise: Long,
    val totalAllocatedReductionPaise: Long,
    val unallocatedAdvancePaise: Long,
    val hasOverAllocation: Boolean,
    val overAllocationReason: String? = null
)

object AccountingCalculator {

    fun calculatePaymentCreditAdjustments(payment: PaymentEntity): Long {
        val otherCredit = if (payment.otherAdjustmentType == AdjustmentDirection.CREDIT) payment.otherAdjustmentPaise else 0L
        return payment.roundOffPaise + payment.purchaseReturnPaise + payment.creditAdjustmentPaise + otherCredit
    }

    fun calculatePaymentDebitAdjustments(payment: PaymentEntity): Long {
        val otherDebit = if (payment.otherAdjustmentType == AdjustmentDirection.DEBIT) payment.otherAdjustmentPaise else 0L
        return payment.debitAdjustmentPaise + otherDebit
    }

    fun calculatePaymentBalanceReduction(payment: PaymentEntity): Long {
        val creditAdj = calculatePaymentCreditAdjustments(payment)
        val debitAdj = calculatePaymentDebitAdjustments(payment)
        return payment.actualPaymentPaise + payment.discountPaise + creditAdj - debitAdj
    }

    fun calculateBillSummaries(
        bills: List<PurchaseBillEntity>,
        allocations: List<PaymentAllocationEntity>,
        partyNamesById: Map<Long, String>,
        excludePaymentId: Long? = null
    ): List<PurchaseBillSummary> {
        val filteredAllocs = if (excludePaymentId != null) {
            allocations.filter { it.paymentId != excludePaymentId }
        } else {
            allocations
        }
        val allocsByBill = filteredAllocs.groupBy { it.billId }

        return bills.map { bill ->
            val billAllocs = allocsByBill[bill.id].orEmpty()
            val paid = billAllocs.sumOf { it.allocatedPaymentPaise }
            val disc = billAllocs.sumOf { it.allocatedDiscountPaise }
            val creditAdj = billAllocs.sumOf { it.allocatedCreditAdjustmentPaise }
            val debitAdj = billAllocs.sumOf { it.allocatedDebitAdjustmentPaise }
            val balanceReduction = paid + disc + creditAdj - debitAdj
            val pending = max(0L, bill.billAmountPaise - balanceReduction)
            val status = when {
                bill.billAmountPaise <= 0L || pending == 0L -> BillStatus.FULLY_PAID
                balanceReduction <= 0L -> BillStatus.UNPAID
                else -> BillStatus.PARTIALLY_PAID
            }
            PurchaseBillSummary(
                bill = bill,
                partyName = partyNamesById[bill.partyId] ?: "",
                allocatedPaymentPaise = paid,
                allocatedDiscountPaise = disc,
                allocatedCreditAdjustmentPaise = creditAdj,
                allocatedDebitAdjustmentPaise = debitAdj,
                totalBalanceReductionPaise = balanceReduction,
                pendingAmountPaise = pending,
                status = status
            )
        }
    }

    fun calculatePaymentDraft(
        actualPaymentPaise: Long,
        discountPaise: Long,
        roundOffPaise: Long,
        purchaseReturnPaise: Long,
        creditAdjustmentPaise: Long,
        debitAdjustmentPaise: Long,
        otherAdjustmentPaise: Long,
        otherAdjustmentType: String,
        allocations: List<BillAllocationDraft>
    ): PaymentCalculationResult {
        val otherCredit = if (otherAdjustmentType == AdjustmentDirection.CREDIT) otherAdjustmentPaise else 0L
        val otherDebit = if (otherAdjustmentType == AdjustmentDirection.DEBIT) otherAdjustmentPaise else 0L

        val totalCreditAdj = roundOffPaise + purchaseReturnPaise + creditAdjustmentPaise + otherCredit
        val totalDebitAdj = debitAdjustmentPaise + otherDebit
        val totalBalanceReduction = actualPaymentPaise + discountPaise + totalCreditAdj - totalDebitAdj

        val selected = allocations.filter { it.selected }
        val allocPay = selected.sumOf { it.allocatedPaymentPaise }
        val allocDisc = selected.sumOf { it.allocatedDiscountPaise }
        val allocCredit = selected.sumOf { it.allocatedCreditAdjustmentPaise }
        val allocDebit = selected.sumOf { it.allocatedDebitAdjustmentPaise }
        val allocReduction = selected.sumOf { it.balanceReductionPaise }

        var overAllocated = false
        var reason: String? = null

        val overBill = selected.firstOrNull { it.balanceReductionPaise > it.previousPendingPaise }
        if (overBill != null) {
            overAllocated = true
            reason = "Bill #${overBill.billNumber} exceeds pending amount."
        } else if (allocPay > actualPaymentPaise) {
            overAllocated = true
            reason = "Allocated payment exceeds actual payment."
        } else if (allocDisc > discountPaise) {
            overAllocated = true
            reason = "Allocated discount exceeds total discount."
        } else if (allocCredit > totalCreditAdj) {
            overAllocated = true
            reason = "Allocated credit adjustments exceed total credit adjustments."
        } else if (allocDebit > totalDebitAdj) {
            overAllocated = true
            reason = "Allocated debit adjustments exceed total debit adjustments."
        }

        val unallocatedAdvance = max(0L, actualPaymentPaise - allocPay)

        return PaymentCalculationResult(
            actualPaymentPaise = actualPaymentPaise,
            discountPaise = discountPaise,
            totalCreditAdjustmentsPaise = totalCreditAdj,
            totalDebitAdjustmentsPaise = totalDebitAdj,
            otherChargesPaise = otherAdjustmentPaise,
            otherChargesDirection = otherAdjustmentType,
            totalBalanceReductionPaise = totalBalanceReduction,
            totalAllocatedPaymentPaise = allocPay,
            totalAllocatedDiscountPaise = allocDisc,
            totalAllocatedCreditPaise = allocCredit,
            totalAllocatedDebitPaise = allocDebit,
            totalAllocatedReductionPaise = allocReduction,
            unallocatedAdvancePaise = unallocatedAdvance,
            hasOverAllocation = overAllocated,
            overAllocationReason = reason
        )
    }

    fun calculatePartySummaries(
        parties: List<PartyEntity>,
        bills: List<PurchaseBillEntity>,
        payments: List<PaymentEntity>,
        standaloneAdjustments: List<AdjustmentEntity>
    ): List<PartyAccountSummary> {
        val billsByParty = bills.groupBy { it.partyId }
        val paymentsByParty = payments.groupBy { it.partyId }
        val standaloneByParty = standaloneAdjustments.filter { it.paymentId == null }.groupBy { it.partyId }

        return parties.map { party ->
            val pBills = billsByParty[party.id].orEmpty()
            val pPayments = paymentsByParty[party.id].orEmpty()
            val pStandalone = standaloneByParty[party.id].orEmpty()

            val billsTotal = pBills.sumOf { it.billAmountPaise }
            val actualPaid = pPayments.sumOf { it.actualPaymentPaise }
            val discounts = pPayments.sumOf { it.discountPaise }

            val paymentCreditAdj = pPayments.sumOf { calculatePaymentCreditAdjustments(it) }
            val paymentDebitAdj = pPayments.sumOf { calculatePaymentDebitAdjustments(it) }

            val standaloneCredit = pStandalone.filter { it.direction == AdjustmentDirection.CREDIT }.sumOf { it.amountPaise }
            val standaloneDebit = pStandalone.filter { it.direction == AdjustmentDirection.DEBIT }.sumOf { it.amountPaise }

            val totalCreditAdj = paymentCreditAdj + standaloneCredit
            val totalDebitAdj = paymentDebitAdj + standaloneDebit
            val netAdj = totalCreditAdj - totalDebitAdj

            // Net payable balance: positive means we owe the party (Outstanding), negative means we paid extra (Advance)
            val netBalance = party.openingBalancePaise + billsTotal - actualPaid - discounts - totalCreditAdj + totalDebitAdj
            val outstanding = if (netBalance > 0L) netBalance else 0L
            val advance = if (netBalance < 0L) -netBalance else 0L

            PartyAccountSummary(
                party = party,
                totalBillsCount = pBills.size,
                totalPurchasePaise = billsTotal,
                totalActualPaymentsPaise = actualPaid,
                totalDiscountsPaise = discounts,
                totalCreditAdjustmentsPaise = totalCreditAdj,
                totalDebitAdjustmentsPaise = totalDebitAdj,
                netAdjustmentsPaise = netAdj,
                netBalancePaise = netBalance,
                outstandingBalancePaise = outstanding,
                advanceBalancePaise = advance
            )
        }
    }

    fun buildPartyLedger(
        party: PartyEntity,
        bills: List<PurchaseBillEntity>,
        payments: List<PaymentEntity>,
        standaloneAdjustments: List<AdjustmentEntity>
    ): List<PartyLedgerEntry> {
        data class RawRow(
            val id: String,
            val date: Long,
            val sortPriority: Int,
            val type: LedgerEntryType,
            val refId: Long?,
            val title: String,
            val subtitle: String,
            val debitIncrease: Long,
            val actualPay: Long,
            val discount: Long,
            val creditAdj: Long,
            val debitAdj: Long,
            val advance: Long,
            val delta: Long
        )

        val rawRows = mutableListOf<RawRow>()

        if (party.openingBalancePaise != 0L) {
            rawRows.add(
                RawRow(
                    id = "opening_${party.id}",
                    date = party.createdAt,
                    sortPriority = 0,
                    type = LedgerEntryType.OPENING_BALANCE,
                    refId = party.id,
                    title = "Opening Balance",
                    subtitle = if (party.openingBalancePaise > 0) "Opening Payable" else "Opening Advance",
                    debitIncrease = max(0L, party.openingBalancePaise),
                    actualPay = 0L,
                    discount = 0L,
                    creditAdj = 0L,
                    debitAdj = 0L,
                    advance = max(0L, -party.openingBalancePaise),
                    delta = party.openingBalancePaise
                )
            )
        }

        bills.forEach { bill ->
            val gstNote = if (bill.gstAmountPaise > 0) " • GST ${MoneyUtils.formatPaise(bill.gstAmountPaise)}" else ""
            rawRows.add(
                RawRow(
                    id = "bill_${bill.id}",
                    date = bill.billDate,
                    sortPriority = 1,
                    type = LedgerEntryType.PURCHASE_BILL,
                    refId = bill.id,
                    title = "Purchase Bill #${bill.billNumber}",
                    subtitle = (if (bill.isScanned) "Scanned Bill" else "Manual Bill") + gstNote,
                    debitIncrease = bill.billAmountPaise,
                    actualPay = 0L,
                    discount = 0L,
                    creditAdj = 0L,
                    debitAdj = 0L,
                    advance = 0L,
                    delta = bill.billAmountPaise
                )
            )
        }

        payments.forEach { payment ->
            val creditAdj = calculatePaymentCreditAdjustments(payment)
            val debitAdj = calculatePaymentDebitAdjustments(payment)
            val reduction = payment.actualPaymentPaise + payment.discountPaise + creditAdj - debitAdj
            val modeParts = mutableListOf(payment.paymentMode.replace("_", " "))
            if (payment.upiTransactionId.isNotBlank()) modeParts.add("UPI: ${payment.upiTransactionId}")
            if (payment.bankReferenceNumber.isNotBlank()) modeParts.add("Ref: ${payment.bankReferenceNumber}")
            if (payment.unallocatedAdvancePaise > 0) {
                modeParts.add("Adv: ${MoneyUtils.formatPaise(payment.unallocatedAdvancePaise)}")
            }
            rawRows.add(
                RawRow(
                    id = "payment_${payment.id}",
                    date = payment.paymentDate,
                    sortPriority = 2,
                    type = LedgerEntryType.PAYMENT,
                    refId = payment.id,
                    title = "Payment (${payment.paymentMode.replace("_", " ")})",
                    subtitle = modeParts.joinToString(" • "),
                    debitIncrease = 0L,
                    actualPay = payment.actualPaymentPaise,
                    discount = payment.discountPaise,
                    creditAdj = creditAdj,
                    debitAdj = debitAdj,
                    advance = payment.unallocatedAdvancePaise,
                    delta = -reduction
                )
            )
        }

        standaloneAdjustments.filter { it.paymentId == null }.forEach { adj ->
            val isCredit = adj.direction == AdjustmentDirection.CREDIT
            rawRows.add(
                RawRow(
                    id = "adj_${adj.id}",
                    date = adj.adjustmentDate,
                    sortPriority = 3,
                    type = LedgerEntryType.ADJUSTMENT,
                    refId = adj.id,
                    title = adj.category.replace("_", " "),
                    subtitle = adj.notes.ifBlank { adj.direction },
                    debitIncrease = 0L,
                    actualPay = 0L,
                    discount = 0L,
                    creditAdj = if (isCredit) adj.amountPaise else 0L,
                    debitAdj = if (!isCredit) adj.amountPaise else 0L,
                    advance = 0L,
                    delta = if (isCredit) -adj.amountPaise else adj.amountPaise
                )
            )
        }

        val sorted = rawRows.sortedWith(compareBy<RawRow> { it.date }.thenBy { it.sortPriority }.thenBy { it.refId ?: 0L })
        var running = 0L
        return sorted.map { row ->
            running += row.delta
            PartyLedgerEntry(
                id = row.id,
                date = row.date,
                type = row.type,
                referenceId = row.refId,
                title = row.title,
                subtitle = row.subtitle,
                debitIncreasePaise = row.debitIncrease,
                actualPaymentPaise = row.actualPay,
                discountPaise = row.discount,
                creditAdjustmentPaise = row.creditAdj,
                debitAdjustmentPaise = row.debitAdj,
                advancePaise = row.advance,
                balanceDeltaPaise = row.delta,
                runningBalancePaise = running
            )
        }
    }

    fun calculateDashboardSummary(
        partySummaries: List<PartyAccountSummary>,
        billSummaries: List<PurchaseBillSummary>
    ): DashboardSummary {
        val totalPurchase = billSummaries.sumOf { it.bill.billAmountPaise }
        val totalActualPay = partySummaries.sumOf { it.totalActualPaymentsPaise }
        val totalDiscounts = partySummaries.sumOf { it.totalDiscountsPaise }
        val totalCreditAdj = partySummaries.sumOf { it.totalCreditAdjustmentsPaise }
        val totalDebitAdj = partySummaries.sumOf { it.totalDebitAdjustmentsPaise }
        val netAdj = totalCreditAdj - totalDebitAdj
        val totalOutstanding = partySummaries.sumOf { it.outstandingBalancePaise }
        val totalAdvance = partySummaries.sumOf { it.advanceBalancePaise }

        return DashboardSummary(
            totalPurchasePaise = totalPurchase,
            totalActualPaymentsPaise = totalActualPay,
            totalDiscountsPaise = totalDiscounts,
            totalCreditAdjustmentsPaise = totalCreditAdj,
            totalDebitAdjustmentsPaise = totalDebitAdj,
            netAdjustmentsPaise = netAdj,
            totalOutstandingPaise = totalOutstanding,
            totalAdvancePaise = totalAdvance,
            totalParties = partySummaries.size,
            totalPurchaseBills = billSummaries.size,
            unpaidBillsCount = billSummaries.count { it.status == BillStatus.UNPAID },
            partiallyPaidBillsCount = billSummaries.count { it.status == BillStatus.PARTIALLY_PAID },
            fullyPaidBillsCount = billSummaries.count { it.status == BillStatus.FULLY_PAID }
        )
    }
}
