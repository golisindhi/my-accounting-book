package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AdminDao {
    @Query("SELECT * FROM admin_account WHERE id = 1 LIMIT 1")
    fun observeAdmin(): Flow<AdminEntity?>

    @Query("SELECT * FROM admin_account WHERE id = 1 LIMIT 1")
    suspend fun getAdmin(): AdminEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdmin(admin: AdminEntity)
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE ASC")
    fun observeAllParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :partyId LIMIT 1")
    fun observeParty(partyId: Long): Flow<PartyEntity?>

    @Query("SELECT * FROM parties WHERE id = :partyId LIMIT 1")
    suspend fun getPartyById(partyId: Long): PartyEntity?

    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllPartiesOnce(): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertParty(party: PartyEntity): Long

    @Update
    suspend fun updateParty(party: PartyEntity)

    @Delete
    suspend fun deleteParty(party: PartyEntity)
}

@Dao
interface PurchaseBillDao {
    @Query("SELECT * FROM purchase_bills ORDER BY billDate DESC, id DESC")
    fun observeAllBills(): Flow<List<PurchaseBillEntity>>

    @Query("SELECT * FROM purchase_bills WHERE partyId = :partyId ORDER BY billDate ASC, id ASC")
    fun observeBillsByParty(partyId: Long): Flow<List<PurchaseBillEntity>>

    @Query("SELECT * FROM purchase_bills WHERE id = :billId LIMIT 1")
    suspend fun getBillById(billId: Long): PurchaseBillEntity?

    @Query("SELECT * FROM purchase_bills ORDER BY billDate DESC, id DESC")
    suspend fun getAllBillsOnce(): List<PurchaseBillEntity>

    @Query("SELECT COUNT(*) FROM purchase_bills WHERE partyId = :partyId")
    suspend fun countBillsForParty(partyId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBill(bill: PurchaseBillEntity): Long

    @Update
    suspend fun updateBill(bill: PurchaseBillEntity)

    @Delete
    suspend fun deleteBill(bill: PurchaseBillEntity)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY paymentDate DESC, id DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE partyId = :partyId ORDER BY paymentDate DESC, id DESC")
    fun observePaymentsByParty(partyId: Long): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: Long): PaymentEntity?

    @Query("SELECT * FROM payments ORDER BY paymentDate DESC, id DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Query("SELECT COUNT(*) FROM payments WHERE partyId = :partyId")
    suspend fun countPaymentsForParty(partyId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Update
    suspend fun updatePayment(payment: PaymentEntity)

    @Delete
    suspend fun deletePayment(payment: PaymentEntity)
}

@Dao
interface PaymentAllocationDao {
    @Query("SELECT * FROM payment_allocations ORDER BY createdAt ASC, id ASC")
    fun observeAllAllocations(): Flow<List<PaymentAllocationEntity>>

    @Query("SELECT * FROM payment_allocations WHERE paymentId = :paymentId ORDER BY id ASC")
    suspend fun getAllocationsForPayment(paymentId: Long): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations WHERE billId = :billId ORDER BY createdAt ASC")
    suspend fun getAllocationsForBill(billId: Long): List<PaymentAllocationEntity>

    @Query("SELECT * FROM payment_allocations")
    suspend fun getAllAllocationsOnce(): List<PaymentAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocations(allocations: List<PaymentAllocationEntity>)

    @Query("DELETE FROM payment_allocations WHERE paymentId = :paymentId")
    suspend fun deleteAllocationsForPayment(paymentId: Long)
}

@Dao
interface AdjustmentDao {
    @Query("SELECT * FROM adjustments ORDER BY adjustmentDate DESC, id DESC")
    fun observeAllAdjustments(): Flow<List<AdjustmentEntity>>

    @Query("SELECT * FROM adjustments WHERE partyId = :partyId ORDER BY adjustmentDate DESC, id DESC")
    fun observeAdjustmentsByParty(partyId: Long): Flow<List<AdjustmentEntity>>

    @Query("SELECT * FROM adjustments ORDER BY adjustmentDate DESC, id DESC")
    suspend fun getAllAdjustmentsOnce(): List<AdjustmentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAdjustments(adjustments: List<AdjustmentEntity>)

    @Query("DELETE FROM adjustments WHERE paymentId = :paymentId")
    suspend fun deleteAdjustmentsForPayment(paymentId: Long)
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments ORDER BY createdAt DESC")
    fun observeAllAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY createdAt DESC")
    suspend fun getAttachmentsForOwner(ownerType: String, ownerId: Long): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Query("DELETE FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId")
    suspend fun deleteAttachmentsForOwner(ownerType: String, ownerId: Long)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC, id DESC LIMIT 300")
    fun observeRecentLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE entityType = :entityType AND entityId = :entityId ORDER BY timestamp DESC")
    fun observeLogsForEntity(entityType: String, entityId: Long): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLog(log: AuditLogEntity): Long
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)
}
