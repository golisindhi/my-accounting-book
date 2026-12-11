package com.example

import com.example.data.local.AdjustmentDirection
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentAllocationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentMode
import com.example.data.local.PurchaseBillEntity
import com.example.util.AccountingCalculator
import com.example.util.BillAllocationDraft
import com.example.util.BillStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountingCalculatorTest {

    @Test
    fun paymentSettlementFormula_matchesExactAccountingSpecification() {
        // Bill pending: ₹10,000.00 (1,000,000 paise)
        // Actual Payment: ₹8,000.00, Discount: ₹500.00, Credit Adj (Round Off + Return): ₹700.00, Debit Adj: ₹200.00
        // Balance Reduction = 8000 + 500 + 700 - 200 = ₹9,000.00
        // Remaining Bill = 10000 - 9000 = ₹1,000.00
        val draft = BillAllocationDraft(
            billId = 1L,
            billNumber = "INV-101",
            billDate = 1_000L,
            billAmountPaise = 1_000_000L,
            previousPendingPaise = 1_000_000L,
            selected = true,
            allocatedPaymentPaise = 800_000L,
            allocatedDiscountPaise = 50_000L,
            allocatedCreditAdjustmentPaise = 70_000L,
            allocatedDebitAdjustmentPaise = 20_000L
        )

        val result = AccountingCalculator.calculatePaymentDraft(
            actualPaymentPaise = 800_000L,
            discountPaise = 50_000L,
            roundOffPaise = 20_000L,
            purchaseReturnPaise = 50_000L,
            creditAdjustmentPaise = 0L,
            debitAdjustmentPaise = 20_000L,
            otherAdjustmentPaise = 0L,
            otherAdjustmentType = AdjustmentDirection.CREDIT,
            allocations = listOf(draft)
        )

        assertFalse(result.hasOverAllocation)
        assertEquals(900_000L, result.totalBalanceReductionPaise)
        assertEquals(100_000L, draft.remainingAfterAllocationPaise)
        assertEquals(0L, result.unallocatedAdvancePaise)
    }

    @Test
    fun overAllocation_isDetectedAndBlocked() {
        val draft = BillAllocationDraft(
            billId = 1L,
            billNumber = "INV-102",
            billDate = 1_000L,
            billAmountPaise = 500_000L,
            previousPendingPaise = 500_000L,
            selected = true,
            allocatedPaymentPaise = 450_000L,
            allocatedDiscountPaise = 100_000L // Total 5500 > 5000 pending!
        )

        val result = AccountingCalculator.calculatePaymentDraft(
            actualPaymentPaise = 450_000L,
            discountPaise = 100_000L,
            roundOffPaise = 0L,
            purchaseReturnPaise = 0L,
            creditAdjustmentPaise = 0L,
            debitAdjustmentPaise = 0L,
            otherAdjustmentPaise = 0L,
            otherAdjustmentType = AdjustmentDirection.CREDIT,
            allocations = listOf(draft)
        )

        assertTrue(result.hasOverAllocation)
    }

    @Test
    fun partySummaryAndBillStatuses_handleMultiplePaymentsAndAdvance() {
        val party = PartyEntity(id = 1L, name = "Shree Textiles", openingBalancePaise = 100_000L) // ₹1,000 opening
        val bills = listOf(
            PurchaseBillEntity(id = 10L, partyId = 1L, billNumber = "B1", billDate = 100L, billAmountPaise = 500_000L),
            PurchaseBillEntity(id = 11L, partyId = 1L, billNumber = "B2", billDate = 200L, billAmountPaise = 300_000L)
        )
        val payments = listOf(
            PaymentEntity(
                id = 20L,
                partyId = 1L,
                paymentDate = 300L,
                actualPaymentPaise = 450_000L,
                paymentMode = PaymentMode.UPI,
                discountPaise = 50_000L
            ),
            PaymentEntity(
                id = 21L,
                partyId = 1L,
                paymentDate = 400L,
                actualPaymentPaise = 100_000L,
                paymentMode = PaymentMode.CASH
            )
        )
        val allocations = listOf(
            PaymentAllocationEntity(id = 1L, paymentId = 20L, billId = 10L, allocatedPaymentPaise = 450_000L, allocatedDiscountPaise = 50_000L),
            PaymentAllocationEntity(id = 2L, paymentId = 21L, billId = 11L, allocatedPaymentPaise = 100_000L)
        )

        val billSummaries = AccountingCalculator.calculateBillSummaries(bills, allocations, mapOf(1L to party.name))
        assertEquals(BillStatus.FULLY_PAID, billSummaries[0].status)
        assertEquals(0L, billSummaries[0].pendingAmountPaise)
        assertEquals(BillStatus.PARTIALLY_PAID, billSummaries[1].status)
        assertEquals(200_000L, billSummaries[1].pendingAmountPaise)

        val partySummaries = AccountingCalculator.calculatePartySummaries(listOf(party), bills, payments, emptyList())
        // Net = 1000 opening + 8000 bills - 5500 paid - 500 discount = 3000 outstanding
        assertEquals(300_000L, partySummaries[0].outstandingBalancePaise)
        assertEquals(0L, partySummaries[0].advanceBalancePaise)

        val ledger = AccountingCalculator.buildPartyLedger(party, bills, payments, emptyList())
        assertEquals(300_000L, ledger.last().runningBalancePaise)
    }
}
