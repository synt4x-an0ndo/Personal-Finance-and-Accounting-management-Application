package com.myhisab.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.FundEntity
import com.myhisab.app.data.local.entity.FundMovementEntity
import com.myhisab.app.data.local.entity.LedgerEntryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HisabDao {
    @Query("SELECT * FROM accounts ORDER BY createdAt ASC, id ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM categories ORDER BY type ASC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM people ORDER BY name ASC")
    fun observePeople(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM funds ORDER BY createdAt ASC, id ASC")
    fun observeFunds(): Flow<List<FundEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAtMillis DESC, createdAt DESC, id DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY id ASC")
    fun observeLedgerEntries(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM fund_movements ORDER BY id ASC")
    fun observeFundMovements(): Flow<List<FundMovementEntity>>

    @Query("SELECT * FROM planned_items ORDER BY id ASC")
    fun observePlannedItems(): Flow<List<PlannedItemEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM accounts ORDER BY createdAt ASC, id ASC")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Query("SELECT * FROM categories ORDER BY type ASC, name ASC")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query("SELECT * FROM people ORDER BY name ASC")
    suspend fun getAllPeople(): List<PersonEntity>

    @Query("SELECT * FROM funds ORDER BY createdAt ASC, id ASC")
    suspend fun getAllFunds(): List<FundEntity>

    @Query("SELECT * FROM transactions ORDER BY occurredAtMillis ASC, id ASC")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM ledger_entries ORDER BY id ASC")
    suspend fun getAllLedgerEntries(): List<LedgerEntryEntity>

    @Query("SELECT * FROM fund_movements ORDER BY id ASC")
    suspend fun getAllFundMovements(): List<FundMovementEntity>

    @Query("SELECT * FROM planned_items ORDER BY id ASC")
    suspend fun getAllPlannedItems(): List<PlannedItemEntity>

    @Query("SELECT * FROM audit_logs ORDER BY id ASC")
    suspend fun getAllAuditLogs(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccountById(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPerson(person: PersonEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFund(fund: FundEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLedgerEntries(entries: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries WHERE transactionId = :transactionId")
    suspend fun deleteLedgerEntriesForTransaction(transactionId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFundMovement(movement: FundMovementEntity): Long

    @Query("DELETE FROM fund_movements WHERE transactionId = :transactionId")
    suspend fun deleteFundMovementsForTransaction(transactionId: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlannedItem(item: PlannedItemEntity): Long

    @Update
    suspend fun updatePlannedItem(item: PlannedItemEntity)

    @Query("DELETE FROM planned_items WHERE id = :id")
    suspend fun deletePlannedItemById(id: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(log: AuditLogEntity): Long

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()

    @Query("DELETE FROM planned_items")
    suspend fun clearPlannedItems()

    @Query("DELETE FROM fund_movements")
    suspend fun clearFundMovements()

    @Query("DELETE FROM ledger_entries")
    suspend fun clearLedgerEntries()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM funds")
    suspend fun clearFunds()

    @Query("DELETE FROM people")
    suspend fun clearPeople()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()
}
