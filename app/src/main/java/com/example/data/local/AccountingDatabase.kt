package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AdminEntity::class,
        PartyEntity::class,
        PurchaseBillEntity::class,
        PaymentEntity::class,
        PaymentAllocationEntity::class,
        AdjustmentEntity::class,
        AttachmentEntity::class,
        AuditLogEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AccountingDatabase : RoomDatabase() {
    abstract fun adminDao(): AdminDao
    abstract fun partyDao(): PartyDao
    abstract fun purchaseBillDao(): PurchaseBillDao
    abstract fun paymentDao(): PaymentDao
    abstract fun paymentAllocationDao(): PaymentAllocationDao
    abstract fun adjustmentDao(): AdjustmentDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        const val DATABASE_NAME = "my_accounting_book.db"

        @Volatile
        private var INSTANCE: AccountingDatabase? = null

        fun getInstance(context: Context): AccountingDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun closeAndReset() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        private fun buildDatabase(context: Context): AccountingDatabase {
            return Room.databaseBuilder(
                context,
                AccountingDatabase::class.java,
                DATABASE_NAME
            )
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
        }
    }
}
