package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StoreConfigEntity::class,
        ProductEntity::class,
        PriceHistoryEntity::class,
        CustomerEntity::class,
        InvoiceEntity::class,
        InvoiceLineEntity::class,
        CreditTransactionEntity::class,
        AuditLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SuperetteDatabase : RoomDatabase() {
    abstract fun superetteDao(): SuperetteDao

    companion object {
        @Volatile
        private var INSTANCE: SuperetteDatabase? = null

        fun getInstance(context: Context): SuperetteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SuperetteDatabase::class.java,
                    "superette_assistant.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
