package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object PaymentMode {
    const val CASH = "CASH"
    const val UPI = "UPI"
    const val BANK_TRANSFER = "BANK_TRANSFER"
    const val CHEQUE = "CHEQUE"
    const val OTHER = "OTHER"

    val all = listOf(CASH, UPI, BANK_TRANSFER, CHEQUE, OTHER)
}

object AdjustmentCategory {
    const val ROUND_OFF = "ROUND_OFF"
    const val PURCHASE_RETURN = "PURCHASE_RETURN"
    const val DEBIT_ADJUSTMENT = "DEBIT_ADJUSTMENT"
    const val CREDIT_ADJUSTMENT = "CREDIT_ADJUSTMENT"
    const val OTHER_CHARGES = "OTHER_CHARGES"
}

object AdjustmentDirection {
    const val CREDIT = "CREDIT" // Reduces party payable balance
    const val DEBIT = "DEBIT"   // Increases party payable balance
}

object AttachmentOwnerType {
    const val PURCHASE_BILL = "PURCHASE_BILL"
    const val PAYMENT = "PAYMENT"
}

@Entity(tableName = "admin_account")
data class AdminEntity(
    @PrimaryKey val id: Int = 1,
    val username: String,
    val passwordHash: String,
    val passwordSalt: String,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val isPinEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "parties",
    indices = [Index(value = ["name"])]
)
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val mobileNumber: String = "",
    val address: String = "",
    val gstNumber: String = "",
    val openingBalancePaise: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "purchase_bills",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["partyId"]), Index(value = ["billDate"])]
)
data class PurchaseBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val partyId: Long,
    val billNumber: String,
    val billDate: Long,
    val billAmountPaise: Long,
    val gstAmountPaise: Long = 0L,
    val gstNumber: String = "",
    val notes: String = "",
    val billImagePath: String? = null,
    val isScanned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index(value = ["partyId"]), Index(value = ["paymentDate"]), Index(value = ["paymentMode"])]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val partyId: Long,
    val paymentDate: Long,
    val actualPaymentPaise: Long,
    val paymentMode: String,
    val discountPaise: Long = 0L,
    val roundOffPaise: Long = 0L,
    val purchaseReturnPaise: Long = 0L,
    val debitAdjustmentPaise: Long = 0L,
    val creditAdjustmentPaise: Long = 0L,
    val otherAdjustmentPaise: Long = 0L,
    val otherAdjustmentType: String = AdjustmentDirection.CREDIT,
    val upiTransactionId: String = "",
    val bankReferenceNumber: String = "",
    val notes: String = "",
    val proofImagePath: String? = null,
    val unallocatedAdvancePaise: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payment_allocations",
    foreignKeys = [
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PurchaseBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["paymentId"]), Index(value = ["billId"])]
)
data class PaymentAllocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val paymentId: Long,
    val billId: Long,
    val allocatedPaymentPaise: Long,
    val allocatedDiscountPaise: Long = 0L,
    val allocatedCreditAdjustmentPaise: Long = 0L,
    val allocatedDebitAdjustmentPaise: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "adjustments",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PaymentEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PurchaseBillEntity::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["partyId"]), Index(value = ["paymentId"]), Index(value = ["billId"])]
)
data class AdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val partyId: Long,
    val paymentId: Long? = null,
    val billId: Long? = null,
    val adjustmentDate: Long,
    val category: String,
    val direction: String,
    val amountPaise: Long,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attachments",
    indices = [Index(value = ["ownerType", "ownerId"])]
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerType: String,
    val ownerId: Long,
    val filePath: String,
    val fileName: String,
    val mimeType: String = "image/jpeg",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["entityType", "entityId"]), Index(value = ["timestamp"])]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entityType: String,
    val entityId: Long,
    val action: String,
    val summary: String,
    val previousValue: String = "",
    val newValue: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val languageCode: String = "en",
    val themeMode: String = "SYSTEM",
    val autoLockOnBackground: Boolean = false,
    val lastBackupTimestamp: Long = 0L,
    val currencySymbol: String = "₹"
)
