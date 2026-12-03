package com.myhisab.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.myhisab.app.data.local.dao.HisabDao
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.FundEntity
import com.myhisab.app.data.local.entity.FundMovementEntity
import com.myhisab.app.data.local.entity.LedgerEntryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        PersonEntity::class,
        FundEntity::class,
        TransactionEntity::class,
        LedgerEntryEntity::class,
        FundMovementEntity::class,
        PlannedItemEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class HisabDatabase : RoomDatabase() {
    abstract fun hisabDao(): HisabDao

    companion object {
        @Volatile
        private var INSTANCE: HisabDatabase? = null

        fun getInstance(context: Context): HisabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HisabDatabase::class.java,
                    "my_hisab_ledger.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
