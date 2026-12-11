package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.AccountingDatabase
import com.example.data.local.AdjustmentCategory
import com.example.data.local.AdjustmentDirection
import com.example.data.local.AdjustmentEntity
import com.example.data.local.AdminEntity
import com.example.data.local.AppSettingsEntity
import com.example.data.local.AttachmentEntity
import com.example.data.local.AttachmentOwnerType
import com.example.data.local.AuditLogEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentAllocationEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.PaymentMode
import com.example.data.local.PurchaseBillEntity
import com.example.util.AccountingCalculator
import com.example.util.BillAllocationDraft
import com.example.util.DashboardSummary
import com.example.util.MoneyUtils
import com.example.util.PartyAccountSummary
import com.example.util.PasswordHasher
import com.example.util.PurchaseBillSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.File

data class AccountingSnapshot(
    val parties: List<PartyEntity> = emptyList(),
    val bills: List<PurchaseBillEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val allocations: List<PaymentAllocationEntity> = emptyList(),
    val adjustments: List<AdjustmentEntity> = emptyList(),
    val billSummaries: List<PurchaseBillSummary> = emptyList(),
    val partySummaries: List<PartyAccountSummary> = emptyList(),
    val dashboard: DashboardSummary = DashboardSummary()
)

class AccountingRepository(private val appContext: Context) {

    private val db: AccountingDatabase
        get() = AccountingDatabase.getInstance(appContext)

    fun observeAdmin(): Flow<AdminEntity?> = db.adminDao().observeAdmin()

    fun observeSettings(): Flow<AppSettingsEntity> = db.appSettingsDao().observeSettings().map {
        it ?: AppSettingsEntity()
    }

    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = db.auditLogDao().observeRecentLogs()

    fun observeAuditLogsForEntity(entityType: String, entityId: Long): Flow<List<AuditLogEntity>> =
        db.auditLogDao().observeLogsForEntity(entityType, entityId)

    fun observeSnapshot(): Flow<AccountingSnapshot> {
        return combine(
            db.partyDao().observeAllParties(),
            db.purchaseBillDao().observeAllBills(),
            db.paymentDao().observeAllPayments(),
            db.paymentAllocationDao().observeAllAllocations(),
            db.adjustmentDao().observeAllAdjustments()
        ) { parties, bills, payments, allocations, adjustments ->
            val partyNameMap = parties.associate { it.id to it.name }
            val billSummaries = AccountingCalculator.calculateBillSummaries(
                bills = bills,
                allocations = allocations,
                partyNamesById = partyNameMap
            )
            val partySummaries = AccountingCalculator.calculatePartySummaries(
                parties = parties,
                bills = bills,
                payments = payments,
                standaloneAdjustments = adjustments
            )
            val dashboard = AccountingCalculator.calculateDashboardSummary(
                partySummaries = partySummaries,
                billSummaries = billSummaries
            )
            AccountingSnapshot(
                parties = parties,
                bills = bills,
                payments = payments,
                allocations = allocations,
                adjustments = adjustments,
                billSummaries = billSummaries,
                partySummaries = partySummaries,
                dashboard = dashboard
            )
        }
    }

    // --- Admin Auth ---

    suspend fun getAdmin(): AdminEntity? = db.adminDao().getAdmin()

    suspend fun createInitialAdmin(
        username: String,
        password: String,
        optionalPin: String?
    ): Result<Unit> {
        val existing = db.adminDao().getAdmin()
        if (existing != null) {
            return Result.failure(IllegalStateException("Admin account already exists."))
        }
        val cleanUser = username.trim()
        if (cleanUser.isEmpty()) return Result.failure(IllegalArgumentException("Username required"))
        if (password.length < 4) return Result.failure(IllegalArgumentException("Password too short"))

        val passSalt = PasswordHasher.generateSalt()
        val passHash = PasswordHasher.hashSecret(password, passSalt)

        val hasPin = !optionalPin.isNullOrBlank() && optionalPin.length == 4
        val pinSalt = if (hasPin) PasswordHasher.generateSalt() else null
        val pinHash = if (hasPin && pinSalt != null) PasswordHasher.hashSecret(optionalPin!!, pinSalt) else null

        val now = System.currentTimeMillis()
        db.withTransaction {
            db.adminDao().upsertAdmin(
                AdminEntity(
                    id = 1,
                    username = cleanUser,
                    passwordHash = passHash,
                    passwordSalt = passSalt,
                    pinHash = pinHash,
                    pinSalt = pinSalt,
                    isPinEnabled = hasPin,
                    isBiometricEnabled = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (db.appSettingsDao().getSettings() == null) {
                db.appSettingsDao().upsertSettings(AppSettingsEntity())
            }
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "ADMIN",
                    entityId = 1L,
                    action = "CREATE",
                    summary = "Single admin account initialized ($cleanUser)",
                    timestamp = now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun verifyAdminLogin(username: String, password: String): Boolean {
        val admin = db.adminDao().getAdmin() ?: return false
        val ok = admin.username.equals(username.trim(), ignoreCase = true) &&
            PasswordHasher.verifySecret(password, admin.passwordSalt, admin.passwordHash)
        if (ok) {
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "ADMIN",
                    entityId = 1L,
                    action = "LOGIN",
                    summary = "Admin logged in with password"
                )
            )
        }
        return ok
    }

    suspend fun verifyAdminPin(pin: String): Boolean {
        val admin = db.adminDao().getAdmin() ?: return false
        if (!admin.isPinEnabled || admin.pinHash.isNullOrEmpty() || admin.pinSalt.isNullOrEmpty()) {
            return false
        }
        val ok = PasswordHasher.verifySecret(pin, admin.pinSalt, admin.pinHash)
        if (ok) {
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "ADMIN",
                    entityId = 1L,
                    action = "LOGIN",
                    summary = "Admin unlocked with PIN"
                )
            )
        }
        return ok
    }

    suspend fun recordBiometricUnlock() {
        db.auditLogDao().insertLog(
            AuditLogEntity(
                entityType = "ADMIN",
                entityId = 1L,
                action = "LOGIN",
                summary = "Admin unlocked with Biometrics"
            )
        )
    }

    suspend fun changeAdminPassword(currentPassword: String, newPassword: String): Result<Unit> {
        val admin = db.adminDao().getAdmin() ?: return Result.failure(IllegalStateException("Admin missing"))
        if (!PasswordHasher.verifySecret(currentPassword, admin.passwordSalt, admin.passwordHash)) {
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        if (newPassword.length < 4) {
            return Result.failure(IllegalArgumentException("New password must be at least 4 characters."))
        }
        val newSalt = PasswordHasher.generateSalt()
        val newHash = PasswordHasher.hashSecret(newPassword, newSalt)
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.adminDao().upsertAdmin(
                admin.copy(passwordHash = newHash, passwordSalt = newSalt, updatedAt = now)
            )
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "ADMIN",
                    entityId = 1L,
                    action = "PASSWORD_CHANGE",
                    summary = "Admin password updated",
                    timestamp = now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun updatePin(newPin: String?, enabled: Boolean): Result<Unit> {
        val admin = db.adminDao().getAdmin() ?: return Result.failure(IllegalStateException("Admin missing"))
        val now = System.currentTimeMillis()
        val updated = if (enabled && !newPin.isNullOrBlank()) {
            if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
                return Result.failure(IllegalArgumentException("PIN must be 4 digits."))
            }
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashSecret(newPin, salt)
            admin.copy(pinHash = hash, pinSalt = salt, isPinEnabled = true, updatedAt = now)
        } else if (enabled) {
            if (admin.pinHash.isNullOrEmpty()) {
                return Result.failure(IllegalArgumentException("Please set a 4-digit PIN first."))
            }
            admin.copy(isPinEnabled = true, updatedAt = now)
        } else {
            admin.copy(isPinEnabled = false, updatedAt = now)
        }
        db.withTransaction {
            db.adminDao().upsertAdmin(updated)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "ADMIN",
                    entityId = 1L,
                    action = "UPDATE",
                    summary = if (updated.isPinEnabled) "App PIN lock enabled/updated" else "App PIN lock disabled",
                    timestamp = now
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        val admin = db.adminDao().getAdmin() ?: return
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.adminDao().upsertAdmin(admin.copy(isBiometricEnabled = enabled, updatedAt = now))
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "ADMIN",
                    entityId = 1L,
                    action = "UPDATE",
                    summary = if (enabled) "Biometric lock enabled" else "Biometric lock disabled",
                    timestamp = now
                )
            )
        }
    }

    // --- Settings ---

    suspend fun updateLanguage(languageCode: String) {
        val current = db.appSettingsDao().getSettings() ?: AppSettingsEntity()
        db.appSettingsDao().upsertSettings(current.copy(languageCode = languageCode))
    }

    suspend fun updateThemeMode(themeMode: String) {
        val current = db.appSettingsDao().getSettings() ?: AppSettingsEntity()
        db.appSettingsDao().upsertSettings(current.copy(themeMode = themeMode))
    }

    suspend fun updateLastBackupTimestamp(timestamp: Long, action: String) {
        val current = db.appSettingsDao().getSettings() ?: AppSettingsEntity()
        db.withTransaction {
            db.appSettingsDao().upsertSettings(current.copy(lastBackupTimestamp = timestamp))
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "BACKUP",
                    entityId = 1L,
                    action = action,
                    summary = if (action == "BACKUP") "Full database & images backup exported" else "Full database & images restored",
                    timestamp = timestamp
                )
            )
        }
    }

    // --- Parties ---

    suspend fun saveParty(party: PartyEntity): Result<Long> {
        if (party.name.isBlank()) return Result.failure(IllegalArgumentException("Party name is required."))
        val now = System.currentTimeMillis()
        return try {
            val savedId = db.withTransaction {
                if (party.id == 0L) {
                    val newId = db.partyDao().insertParty(party.copy(name = party.name.trim(), createdAt = now, updatedAt = now))
                    db.auditLogDao().insertLog(
                        AuditLogEntity(
                            entityType = "PARTY",
                            entityId = newId,
                            action = "CREATE",
                            summary = "Added party ${party.name.trim()}",
                            newValue = "Opening: ${MoneyUtils.formatPaise(party.openingBalancePaise)}",
                            timestamp = now
                        )
                    )
                    newId
                } else {
                    val existing = db.partyDao().getPartyById(party.id)
                    db.partyDao().updateParty(party.copy(name = party.name.trim(), updatedAt = now))
                    db.auditLogDao().insertLog(
                        AuditLogEntity(
                            entityType = "PARTY",
                            entityId = party.id,
                            action = "UPDATE",
                            summary = "Updated party ${party.name.trim()}",
                            previousValue = existing?.let { "${it.name} | Opening ${MoneyUtils.formatPaise(it.openingBalancePaise)}" } ?: "",
                            newValue = "${party.name.trim()} | Opening ${MoneyUtils.formatPaise(party.openingBalancePaise)}",
                            timestamp = now
                        )
                    )
                    party.id
                }
            }
            Result.success(savedId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteParty(party: PartyEntity): Result<Unit> {
        return try {
            val billCount = db.purchaseBillDao().countBillsForParty(party.id)
            val payCount = db.paymentDao().countPaymentsForParty(party.id)
            if (billCount > 0 || payCount > 0) {
                return Result.failure(IllegalStateException("Cannot delete party with existing bills or payments."))
            }
            db.withTransaction {
                db.partyDao().deleteParty(party)
                db.auditLogDao().insertLog(
                    AuditLogEntity(
                        entityType = "PARTY",
                        entityId = party.id,
                        action = "DELETE",
                        summary = "Deleted party ${party.name}"
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Purchase Bills ---

    suspend fun savePurchaseBill(
        bill: PurchaseBillEntity,
        initialPaidPaise: Long = 0L,
        initialPaymentMode: String = PaymentMode.CASH
    ): Result<Long> {
        if (bill.partyId <= 0L) return Result.failure(IllegalArgumentException("Please select a party."))
        if (bill.billNumber.isBlank()) return Result.failure(IllegalArgumentException("Bill number is required."))
        if (bill.billAmountPaise <= 0L) return Result.failure(IllegalArgumentException("Bill amount must be greater than zero."))
        if (initialPaidPaise > bill.billAmountPaise) {
            return Result.failure(IllegalArgumentException("Initial paid amount cannot exceed bill amount."))
        }

        val now = System.currentTimeMillis()
        return try {
            val savedBillId = db.withTransaction {
                val id = if (bill.id == 0L) {
                    val newId = db.purchaseBillDao().insertBill(
                        bill.copy(billNumber = bill.billNumber.trim(), createdAt = now, updatedAt = now)
                    )
                    db.auditLogDao().insertLog(
                        AuditLogEntity(
                            entityType = "PURCHASE_BILL",
                            entityId = newId,
                            action = "CREATE",
                            summary = "Created bill #${bill.billNumber.trim()} (${MoneyUtils.formatPaise(bill.billAmountPaise)})",
                            newValue = "Amount: ${MoneyUtils.formatPaise(bill.billAmountPaise)}, GST: ${MoneyUtils.formatPaise(bill.gstAmountPaise)}",
                            timestamp = now
                        )
                    )
                    // If an optional initial payment was entered on a new manual bill, create a linked payment & allocation
                    if (initialPaidPaise > 0L) {
                        val paymentId = db.paymentDao().insertPayment(
                            PaymentEntity(
                                partyId = bill.partyId,
                                paymentDate = bill.billDate,
                                actualPaymentPaise = initialPaidPaise,
                                paymentMode = initialPaymentMode,
                                notes = "Initial payment with Bill #${bill.billNumber.trim()}",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                        db.paymentAllocationDao().insertAllocations(
                            listOf(
                                PaymentAllocationEntity(
                                    paymentId = paymentId,
                                    billId = newId,
                                    allocatedPaymentPaise = initialPaidPaise,
                                    createdAt = now
                                )
                            )
                        )
                        db.auditLogDao().insertLog(
                            AuditLogEntity(
                                entityType = "PAYMENT",
                                entityId = paymentId,
                                action = "CREATE",
                                summary = "Initial payment ${MoneyUtils.formatPaise(initialPaidPaise)} for Bill #${bill.billNumber.trim()}",
                                timestamp = now
                            )
                        )
                    }
                    newId
                } else {
                    val existing = db.purchaseBillDao().getBillById(bill.id)
                    val existingAllocs = db.paymentAllocationDao().getAllocationsForBill(bill.id)
                    val alreadySettled = existingAllocs.sumOf {
                        it.allocatedPaymentPaise + it.allocatedDiscountPaise + it.allocatedCreditAdjustmentPaise - it.allocatedDebitAdjustmentPaise
                    }
                    if (bill.billAmountPaise < alreadySettled) {
                        throw IllegalArgumentException(
                            "Bill amount cannot be less than already allocated amount (${MoneyUtils.formatPaise(alreadySettled)})."
                        )
                    }
                    db.purchaseBillDao().updateBill(bill.copy(billNumber = bill.billNumber.trim(), updatedAt = now))
                    db.auditLogDao().insertLog(
                        AuditLogEntity(
                            entityType = "PURCHASE_BILL",
                            entityId = bill.id,
                            action = "UPDATE",
                            summary = "Updated bill #${bill.billNumber.trim()}",
                            previousValue = existing?.let { "#${it.billNumber} | ${MoneyUtils.formatPaise(it.billAmountPaise)}" } ?: "",
                            newValue = "#${bill.billNumber.trim()} | ${MoneyUtils.formatPaise(bill.billAmountPaise)}",
                            timestamp = now
                        )
                    )
                    bill.id
                }

                // Sync AttachmentEntity
                db.attachmentDao().deleteAttachmentsForOwner(AttachmentOwnerType.PURCHASE_BILL, id)
                if (!bill.billImagePath.isNullOrBlank()) {
                    db.attachmentDao().insertAttachment(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.PURCHASE_BILL,
                            ownerId = id,
                            filePath = bill.billImagePath,
                            fileName = File(bill.billImagePath).name,
                            createdAt = now
                        )
                    )
                }
                id
            }
            Result.success(savedBillId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePurchaseBill(bill: PurchaseBillEntity): Result<Unit> {
        return try {
            db.withTransaction {
                db.attachmentDao().deleteAttachmentsForOwner(AttachmentOwnerType.PURCHASE_BILL, bill.id)
                db.purchaseBillDao().deleteBill(bill)
                db.auditLogDao().insertLog(
                    AuditLogEntity(
                        entityType = "PURCHASE_BILL",
                        entityId = bill.id,
                        action = "DELETE",
                        summary = "Deleted bill #${bill.billNumber} (${MoneyUtils.formatPaise(bill.billAmountPaise)})"
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Payments, Allocations & Adjustments ---

    suspend fun getAllocationsForPayment(paymentId: Long): List<PaymentAllocationEntity> =
        db.paymentAllocationDao().getAllocationsForPayment(paymentId)

    suspend fun savePaymentWithAllocations(
        payment: PaymentEntity,
        draftAllocations: List<BillAllocationDraft>
    ): Result<Long> {
        if (payment.partyId <= 0L) return Result.failure(IllegalArgumentException("Please select a party."))

        val calc = AccountingCalculator.calculatePaymentDraft(
            actualPaymentPaise = payment.actualPaymentPaise,
            discountPaise = payment.discountPaise,
            roundOffPaise = payment.roundOffPaise,
            purchaseReturnPaise = payment.purchaseReturnPaise,
            creditAdjustmentPaise = payment.creditAdjustmentPaise,
            debitAdjustmentPaise = payment.debitAdjustmentPaise,
            otherAdjustmentPaise = payment.otherAdjustmentPaise,
            otherAdjustmentType = payment.otherAdjustmentType,
            allocations = draftAllocations
        )

        if (calc.hasOverAllocation) {
            return Result.failure(IllegalArgumentException(calc.overAllocationReason ?: "Over-allocation is not allowed."))
        }

        if (payment.actualPaymentPaise <= 0L && payment.discountPaise <= 0L &&
            calc.totalCreditAdjustmentsPaise <= 0L && calc.totalDebitAdjustmentsPaise <= 0L
        ) {
            return Result.failure(IllegalArgumentException("Enter a payment amount or adjustment."))
        }

        val now = System.currentTimeMillis()
        val finalPayment = payment.copy(
            unallocatedAdvancePaise = calc.unallocatedAdvancePaise,
            updatedAt = now,
            createdAt = if (payment.id == 0L) now else payment.createdAt
        )

        return try {
            val savedPaymentId = db.withTransaction {
                val paymentId = if (finalPayment.id == 0L) {
                    val newId = db.paymentDao().insertPayment(finalPayment)
                    db.auditLogDao().insertLog(
                        AuditLogEntity(
                            entityType = "PAYMENT",
                            entityId = newId,
                            action = "CREATE",
                            summary = "Recorded ${finalPayment.paymentMode} payment ${MoneyUtils.formatPaise(finalPayment.actualPaymentPaise)}",
                            newValue = "Paid: ${MoneyUtils.formatPaise(finalPayment.actualPaymentPaise)}, Discount: ${MoneyUtils.formatPaise(finalPayment.discountPaise)}, Reduction: ${MoneyUtils.formatPaise(calc.totalBalanceReductionPaise)}",
                            timestamp = now
                        )
                    )
                    newId
                } else {
                    val existing = db.paymentDao().getPaymentById(finalPayment.id)
                    db.paymentDao().updatePayment(finalPayment)
                    db.paymentAllocationDao().deleteAllocationsForPayment(finalPayment.id)
                    db.adjustmentDao().deleteAdjustmentsForPayment(finalPayment.id)
                    db.auditLogDao().insertLog(
                        AuditLogEntity(
                            entityType = "PAYMENT",
                            entityId = finalPayment.id,
                            action = "UPDATE",
                            summary = "Updated ${finalPayment.paymentMode} payment #${finalPayment.id}",
                            previousValue = existing?.let { "Paid: ${MoneyUtils.formatPaise(it.actualPaymentPaise)}, Disc: ${MoneyUtils.formatPaise(it.discountPaise)}" } ?: "",
                            newValue = "Paid: ${MoneyUtils.formatPaise(finalPayment.actualPaymentPaise)}, Disc: ${MoneyUtils.formatPaise(finalPayment.discountPaise)}",
                            timestamp = now
                        )
                    )
                    finalPayment.id
                }

                // Insert bill allocations
                val allocEntities = draftAllocations
                    .filter {
                        it.selected && (
                            it.allocatedPaymentPaise > 0L ||
                                it.allocatedDiscountPaise > 0L ||
                                it.allocatedCreditAdjustmentPaise > 0L ||
                                it.allocatedDebitAdjustmentPaise > 0L
                            )
                    }
                    .map { draft ->
                        PaymentAllocationEntity(
                            paymentId = paymentId,
                            billId = draft.billId,
                            allocatedPaymentPaise = draft.allocatedPaymentPaise,
                            allocatedDiscountPaise = draft.allocatedDiscountPaise,
                            allocatedCreditAdjustmentPaise = draft.allocatedCreditAdjustmentPaise,
                            allocatedDebitAdjustmentPaise = draft.allocatedDebitAdjustmentPaise,
                            createdAt = now
                        )
                    }
                if (allocEntities.isNotEmpty()) {
                    db.paymentAllocationDao().insertAllocations(allocEntities)
                }

                // Record detailed AdjustmentEntity rows for accurate Adjustment Reports
                val adjEntities = mutableListOf<AdjustmentEntity>()
                if (finalPayment.roundOffPaise > 0L) {
                    adjEntities.add(
                        AdjustmentEntity(
                            partyId = finalPayment.partyId,
                            paymentId = paymentId,
                            adjustmentDate = finalPayment.paymentDate,
                            category = AdjustmentCategory.ROUND_OFF,
                            direction = AdjustmentDirection.CREDIT,
                            amountPaise = finalPayment.roundOffPaise,
                            notes = finalPayment.notes,
                            createdAt = now
                        )
                    )
                }
                if (finalPayment.purchaseReturnPaise > 0L) {
                    adjEntities.add(
                        AdjustmentEntity(
                            partyId = finalPayment.partyId,
                            paymentId = paymentId,
                            adjustmentDate = finalPayment.paymentDate,
                            category = AdjustmentCategory.PURCHASE_RETURN,
                            direction = AdjustmentDirection.CREDIT,
                            amountPaise = finalPayment.purchaseReturnPaise,
                            notes = finalPayment.notes,
                            createdAt = now
                        )
                    )
                }
                if (finalPayment.creditAdjustmentPaise > 0L) {
                    adjEntities.add(
                        AdjustmentEntity(
                            partyId = finalPayment.partyId,
                            paymentId = paymentId,
                            adjustmentDate = finalPayment.paymentDate,
                            category = AdjustmentCategory.CREDIT_ADJUSTMENT,
                            direction = AdjustmentDirection.CREDIT,
                            amountPaise = finalPayment.creditAdjustmentPaise,
                            notes = finalPayment.notes,
                            createdAt = now
                        )
                    )
                }
                if (finalPayment.debitAdjustmentPaise > 0L) {
                    adjEntities.add(
                        AdjustmentEntity(
                            partyId = finalPayment.partyId,
                            paymentId = paymentId,
                            adjustmentDate = finalPayment.paymentDate,
                            category = AdjustmentCategory.DEBIT_ADJUSTMENT,
                            direction = AdjustmentDirection.DEBIT,
                            amountPaise = finalPayment.debitAdjustmentPaise,
                            notes = finalPayment.notes,
                            createdAt = now
                        )
                    )
                }
                if (finalPayment.otherAdjustmentPaise > 0L) {
                    adjEntities.add(
                        AdjustmentEntity(
                            partyId = finalPayment.partyId,
                            paymentId = paymentId,
                            adjustmentDate = finalPayment.paymentDate,
                            category = AdjustmentCategory.OTHER_CHARGES,
                            direction = finalPayment.otherAdjustmentType,
                            amountPaise = finalPayment.otherAdjustmentPaise,
                            notes = finalPayment.notes,
                            createdAt = now
                        )
                    )
                }
                if (adjEntities.isNotEmpty()) {
                    db.adjustmentDao().insertAdjustments(adjEntities)
                }

                // Sync proof attachment
                db.attachmentDao().deleteAttachmentsForOwner(AttachmentOwnerType.PAYMENT, paymentId)
                if (!finalPayment.proofImagePath.isNullOrBlank()) {
                    db.attachmentDao().insertAttachment(
                        AttachmentEntity(
                            ownerType = AttachmentOwnerType.PAYMENT,
                            ownerId = paymentId,
                            filePath = finalPayment.proofImagePath,
                            fileName = File(finalPayment.proofImagePath).name,
                            createdAt = now
                        )
                    )
                }

                paymentId
            }
            Result.success(savedPaymentId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePayment(payment: PaymentEntity): Result<Unit> {
        return try {
            db.withTransaction {
                db.attachmentDao().deleteAttachmentsForOwner(AttachmentOwnerType.PAYMENT, payment.id)
                db.paymentDao().deletePayment(payment)
                db.auditLogDao().insertLog(
                    AuditLogEntity(
                        entityType = "PAYMENT",
                        entityId = payment.id,
                        action = "DELETE",
                        summary = "Deleted ${payment.paymentMode} payment (${MoneyUtils.formatPaise(payment.actualPaymentPaise)})"
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
