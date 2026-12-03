package com.myhisab.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.FundFlow
import com.myhisab.app.domain.model.LedgerCode
import com.myhisab.app.domain.model.PlannedItemType
import com.myhisab.app.domain.model.PlannedStatus
import com.myhisab.app.domain.model.TransactionType

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: AccountType,
    val openingBalancePoisha: Long = 0L,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name", "type"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val nameBn: String,
    val type: CategoryType,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "people",
    indices = [Index(value = ["name"], unique = true)]
)
data class PersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "funds",
    indices = [Index(value = ["name"], unique = true)]
)
data class FundEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sourcePersonId: Long? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["occurredAtMillis"]),
        Index(value = ["type"]),
        Index(value = ["accountId"]),
        Index(value = ["personId"]),
        Index(value = ["fundId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val amountPoisha: Long,
    val occurredAtMillis: Long,
    val dateDdMmYyyy: String,
    val accountId: Long? = null,
    val fromAccountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val personId: Long? = null,
    val fundId: Long? = null,
    val incomeSource: String = "",
    val description: String,
    val notes: String = "",
    val attachmentUri: String = "",
    val isOpeningRecord: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_entries",
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["accountId"]),
        Index(value = ["personId", "code"])
    ]
)
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transactionId: Long,
    val accountId: Long? = null,
    val personId: Long? = null,
    val code: LedgerCode,
    val debitPoisha: Long = 0L,
    val creditPoisha: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "fund_movements",
    indices = [
        Index(value = ["transactionId"]),
        Index(value = ["fundId"])
    ]
)
data class FundMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transactionId: Long,
    val fundId: Long,
    val amountPoisha: Long,
    val flow: FundFlow,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "planned_items")
data class PlannedItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val itemType: PlannedItemType,
    val title: String,
    val titleBn: String,
    val personName: String = "",
    val fundName: String = "",
    val amountPoisha: Long,
    val targetDateDdMmYyyy: String = "",
    val status: PlannedStatus = PlannedStatus.PENDING,
    val notes: String = "",
    val linkedTransactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val transactionId: Long? = null,
    val action: String,
    val summary: String,
    val beforeJson: String = "",
    val afterJson: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
