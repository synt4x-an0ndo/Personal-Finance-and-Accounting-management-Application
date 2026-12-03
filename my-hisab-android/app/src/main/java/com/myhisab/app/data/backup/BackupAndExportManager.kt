package com.myhisab.app.data.backup

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.myhisab.app.data.local.entity.AccountEntity
import com.myhisab.app.data.local.entity.AuditLogEntity
import com.myhisab.app.data.local.entity.CategoryEntity
import com.myhisab.app.data.local.entity.FundEntity
import com.myhisab.app.data.local.entity.FundMovementEntity
import com.myhisab.app.data.local.entity.LedgerEntryEntity
import com.myhisab.app.data.local.entity.PersonEntity
import com.myhisab.app.data.local.entity.PlannedItemEntity
import com.myhisab.app.data.local.entity.TransactionEntity
import com.myhisab.app.domain.engine.MoneyAndDate
import com.myhisab.app.domain.engine.PeriodReport
import com.myhisab.app.domain.model.AccountType
import com.myhisab.app.domain.model.CategoryType
import com.myhisab.app.domain.model.FundFlow
import com.myhisab.app.domain.model.LedgerCode
import com.myhisab.app.domain.model.PlannedItemType
import com.myhisab.app.domain.model.PlannedStatus
import com.myhisab.app.domain.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

data class BackupPayload(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val people: List<PersonEntity>,
    val funds: List<FundEntity>,
    val transactions: List<TransactionEntity>,
    val ledgerEntries: List<LedgerEntryEntity>,
    val fundMovements: List<FundMovementEntity>,
    val plannedItems: List<PlannedItemEntity>,
    val auditLogs: List<AuditLogEntity>
)

object BackupSerializer {
    fun toJsonString(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("app", "MyHisab")
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("accounts", JSONArray().apply {
            payload.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("type", a.type.name)
                    put("openingBalancePoisha", a.openingBalancePoisha)
                    put("isDefault", a.isDefault)
                    put("createdAt", a.createdAt)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            payload.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("nameBn", c.nameBn)
                    put("type", c.type.name)
                    put("isDefault", c.isDefault)
                })
            }
        })

        root.put("people", JSONArray().apply {
            payload.people.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("notes", p.notes)
                    put("createdAt", p.createdAt)
                })
            }
        })

        root.put("funds", JSONArray().apply {
            payload.funds.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    if (f.sourcePersonId != null) put("sourcePersonId", f.sourcePersonId)
                    put("notes", f.notes)
                    put("createdAt", f.createdAt)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            payload.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("amountPoisha", t.amountPoisha)
                    put("occurredAtMillis", t.occurredAtMillis)
                    put("dateDdMmYyyy", t.dateDdMmYyyy)
                    if (t.accountId != null) put("accountId", t.accountId)
                    if (t.fromAccountId != null) put("fromAccountId", t.fromAccountId)
                    if (t.toAccountId != null) put("toAccountId", t.toAccountId)
                    if (t.categoryId != null) put("categoryId", t.categoryId)
                    if (t.personId != null) put("personId", t.personId)
                    if (t.fundId != null) put("fundId", t.fundId)
                    put("incomeSource", t.incomeSource)
                    put("description", t.description)
                    put("notes", t.notes)
                    put("attachmentUri", t.attachmentUri)
                    put("isOpeningRecord", t.isOpeningRecord)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                })
            }
        })

        root.put("ledgerEntries", JSONArray().apply {
            payload.ledgerEntries.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("transactionId", e.transactionId)
                    if (e.accountId != null) put("accountId", e.accountId)
                    if (e.personId != null) put("personId", e.personId)
                    put("code", e.code.name)
                    put("debitPoisha", e.debitPoisha)
                    put("creditPoisha", e.creditPoisha)
                    put("createdAt", e.createdAt)
                })
            }
        })

        root.put("fundMovements", JSONArray().apply {
            payload.fundMovements.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("transactionId", m.transactionId)
                    put("fundId", m.fundId)
                    put("amountPoisha", m.amountPoisha)
                    put("flow", m.flow.name)
                    put("createdAt", m.createdAt)
                })
            }
        })

        root.put("plannedItems", JSONArray().apply {
            payload.plannedItems.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("itemType", p.itemType.name)
                    put("title", p.title)
                    put("titleBn", p.titleBn)
                    put("personName", p.personName)
                    put("fundName", p.fundName)
                    put("amountPoisha", p.amountPoisha)
                    put("targetDateDdMmYyyy", p.targetDateDdMmYyyy)
                    put("status", p.status.name)
                    put("notes", p.notes)
                    if (p.linkedTransactionId != null) put("linkedTransactionId", p.linkedTransactionId)
                    put("createdAt", p.createdAt)
                })
            }
        })

        root.put("auditLogs", JSONArray().apply {
            payload.auditLogs.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    if (l.transactionId != null) put("transactionId", l.transactionId)
                    put("action", l.action)
                    put("summary", l.summary)
                    put("beforeJson", l.beforeJson)
                    put("afterJson", l.afterJson)
                    put("createdAt", l.createdAt)
                })
            }
        })

        return root.toString(2)
    }

    fun fromJsonString(json: String): BackupPayload {
        val root = JSONObject(json)
        if (root.optString("app") != "MyHisab") {
            throw IllegalArgumentException("Invalid backup file: not a My Hisab backup.")
        }

        val accountsArr = root.getJSONArray("accounts")
        val accounts = (0 until accountsArr.length()).map { i ->
            val o = accountsArr.getJSONObject(i)
            AccountEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                type = AccountType.valueOf(o.getString("type")),
                openingBalancePoisha = o.getLong("openingBalancePoisha"),
                isDefault = o.optBoolean("isDefault", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val catArr = root.getJSONArray("categories")
        val categories = (0 until catArr.length()).map { i ->
            val o = catArr.getJSONObject(i)
            CategoryEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                nameBn = o.optString("nameBn", o.getString("name")),
                type = CategoryType.valueOf(o.getString("type")),
                isDefault = o.optBoolean("isDefault", false)
            )
        }

        val peopleArr = root.getJSONArray("people")
        val people = (0 until peopleArr.length()).map { i ->
            val o = peopleArr.getJSONObject(i)
            PersonEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val fundsArr = root.getJSONArray("funds")
        val funds = (0 until fundsArr.length()).map { i ->
            val o = fundsArr.getJSONObject(i)
            FundEntity(
                id = o.getLong("id"),
                name = o.getString("name"),
                sourcePersonId = if (o.has("sourcePersonId") && !o.isNull("sourcePersonId")) o.getLong("sourcePersonId") else null,
                notes = o.optString("notes", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val txArr = root.getJSONArray("transactions")
        val transactions = (0 until txArr.length()).map { i ->
            val o = txArr.getJSONObject(i)
            TransactionEntity(
                id = o.getLong("id"),
                type = TransactionType.valueOf(o.getString("type")),
                amountPoisha = o.getLong("amountPoisha"),
                occurredAtMillis = o.getLong("occurredAtMillis"),
                dateDdMmYyyy = o.getString("dateDdMmYyyy"),
                accountId = if (o.has("accountId") && !o.isNull("accountId")) o.getLong("accountId") else null,
                fromAccountId = if (o.has("fromAccountId") && !o.isNull("fromAccountId")) o.getLong("fromAccountId") else null,
                toAccountId = if (o.has("toAccountId") && !o.isNull("toAccountId")) o.getLong("toAccountId") else null,
                categoryId = if (o.has("categoryId") && !o.isNull("categoryId")) o.getLong("categoryId") else null,
                personId = if (o.has("personId") && !o.isNull("personId")) o.getLong("personId") else null,
                fundId = if (o.has("fundId") && !o.isNull("fundId")) o.getLong("fundId") else null,
                incomeSource = o.optString("incomeSource", ""),
                description = o.getString("description"),
                notes = o.optString("notes", ""),
                attachmentUri = o.optString("attachmentUri", ""),
                isOpeningRecord = o.optBoolean("isOpeningRecord", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
            )
        }

        val entryArr = root.getJSONArray("ledgerEntries")
        val ledgerEntries = (0 until entryArr.length()).map { i ->
            val o = entryArr.getJSONObject(i)
            LedgerEntryEntity(
                id = o.getLong("id"),
                transactionId = o.getLong("transactionId"),
                accountId = if (o.has("accountId") && !o.isNull("accountId")) o.getLong("accountId") else null,
                personId = if (o.has("personId") && !o.isNull("personId")) o.getLong("personId") else null,
                code = LedgerCode.valueOf(o.getString("code")),
                debitPoisha = o.getLong("debitPoisha"),
                creditPoisha = o.getLong("creditPoisha"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        // Integrity verification before restoring
        val totalDebit = ledgerEntries.sumOf { it.debitPoisha }
        val totalCredit = ledgerEntries.sumOf { it.creditPoisha }
        if (totalDebit != totalCredit) {
            throw IllegalArgumentException("Backup integrity check failed: ledger debits ($totalDebit) != credits ($totalCredit).")
        }

        val moveArr = root.getJSONArray("fundMovements")
        val fundMovements = (0 until moveArr.length()).map { i ->
            val o = moveArr.getJSONObject(i)
            FundMovementEntity(
                id = o.getLong("id"),
                transactionId = o.getLong("transactionId"),
                fundId = o.getLong("fundId"),
                amountPoisha = o.getLong("amountPoisha"),
                flow = FundFlow.valueOf(o.getString("flow")),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val planArr = root.optJSONArray("plannedItems") ?: JSONArray()
        val plannedItems = (0 until planArr.length()).map { i ->
            val o = planArr.getJSONObject(i)
            PlannedItemEntity(
                id = o.getLong("id"),
                itemType = PlannedItemType.valueOf(o.getString("itemType")),
                title = o.getString("title"),
                titleBn = o.optString("titleBn", o.getString("title")),
                personName = o.optString("personName", ""),
                fundName = o.optString("fundName", ""),
                amountPoisha = o.getLong("amountPoisha"),
                targetDateDdMmYyyy = o.optString("targetDateDdMmYyyy", ""),
                status = PlannedStatus.valueOf(o.optString("status", "PENDING")),
                notes = o.optString("notes", ""),
                linkedTransactionId = if (o.has("linkedTransactionId") && !o.isNull("linkedTransactionId")) o.getLong("linkedTransactionId") else null,
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        val logArr = root.optJSONArray("auditLogs") ?: JSONArray()
        val auditLogs = (0 until logArr.length()).map { i ->
            val o = logArr.getJSONObject(i)
            AuditLogEntity(
                id = o.getLong("id"),
                transactionId = if (o.has("transactionId") && !o.isNull("transactionId")) o.getLong("transactionId") else null,
                action = o.getString("action"),
                summary = o.getString("summary"),
                beforeJson = o.optString("beforeJson", ""),
                afterJson = o.optString("afterJson", ""),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }

        return BackupPayload(
            accounts = accounts,
            categories = categories,
            people = people,
            funds = funds,
            transactions = transactions,
            ledgerEntries = ledgerEntries,
            fundMovements = fundMovements,
            plannedItems = plannedItems,
            auditLogs = auditLogs
        )
    }
}

object ReportExporter {
    private fun quoteCsv(value: String): String {
        val safe = if (value.trimStart().firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
        return "\"${safe.replace("\"", "\"\"")}\""
    }

    fun buildCsv(
        report: PeriodReport,
        accounts: Map<Long, AccountEntity>,
        categories: Map<Long, CategoryEntity>,
        people: Map<Long, PersonEntity>,
        funds: Map<Long, FundEntity>
    ): String {
        val header = listOf("Date", "Type", "Description", "Amount (BDT)", "Account", "Category", "Person", "Fund", "Notes")
            .joinToString(",") { quoteCsv(it) }
        val rows = report.transactions.map { tx ->
            val accLabel = if (tx.type == TransactionType.ACCOUNT_TRANSFER) {
                "${accounts[tx.fromAccountId]?.name.orEmpty()} -> ${accounts[tx.toAccountId]?.name.orEmpty()}"
            } else {
                accounts[tx.accountId]?.name.orEmpty()
            }
            listOf(
                tx.dateDdMmYyyy,
                tx.type.name,
                tx.description,
                MoneyAndDate.poishaToInputString(tx.amountPoisha),
                accLabel,
                tx.categoryId?.let { categories[it]?.name }.orEmpty(),
                tx.personId?.let { people[it]?.name }.orEmpty(),
                tx.fundId?.let { funds[it]?.name }.orEmpty(),
                tx.notes
            ).joinToString(",") { quoteCsv(it) }
        }
        return (listOf(header) + rows).joinToString("\r\n")
    }

    fun writeReportPdf(
        @Suppress("UNUSED_PARAMETER") context: Context,
        report: PeriodReport,
        accounts: Map<Long, AccountEntity>,
        categories: Map<Long, CategoryEntity>,
        people: Map<Long, PersonEntity>,
        output: OutputStream
    ) {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint().apply { color = Color.rgb(23, 99, 67); textSize = 18f; isFakeBoldText = true }
        val subtitlePaint = Paint().apply { color = Color.rgb(90, 105, 96); textSize = 10f }
        val headerPaint = Paint().apply { color = Color.rgb(23, 35, 29); textSize = 12f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { color = Color.rgb(40, 50, 44); textSize = 10f }
        val linePaint = Paint().apply { color = Color.rgb(220, 230, 224); strokeWidth = 1f }

        var y = 44f
        canvas.drawText("My Hisab — Financial Report", 36f, y, titlePaint)
        y += 18f
        canvas.drawText(
            "Period: ${MoneyAndDate.formatDateDdMmYyyy(report.fromDate)} to ${MoneyAndDate.formatDateDdMmYyyy(report.toDate)} (Asia/Dhaka)",
            36f,
            y,
            subtitlePaint
        )
        y += 12f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 20f

        val summaryLines = listOf(
            "Opening Balance" to MoneyAndDate.formatPoisha(report.openingBalancePoisha),
            "Closing Balance" to MoneyAndDate.formatPoisha(report.closingBalancePoisha),
            "Total Income" to MoneyAndDate.formatPoisha(report.totalIncomePoisha),
            "Total Expenses" to MoneyAndDate.formatPoisha(report.totalExpensesPoisha),
            "Net Savings" to MoneyAndDate.formatPoisha(report.netSavingsPoisha),
            "New Borrowings" to MoneyAndDate.formatPoisha(report.newBorrowingsPoisha),
            "Debt Repayments" to MoneyAndDate.formatPoisha(report.debtRepaymentsPoisha),
            "Money Lent" to MoneyAndDate.formatPoisha(report.moneyLentPoisha),
            "Money Received Back" to MoneyAndDate.formatPoisha(report.moneyReceivedBackPoisha),
            "Account Transfers" to MoneyAndDate.formatPoisha(report.transfersPoisha),
            "Outstanding Debt (End)" to MoneyAndDate.formatPoisha(report.outstandingDebtAtEndPoisha),
            "Outstanding Receivables (End)" to MoneyAndDate.formatPoisha(report.outstandingReceivableAtEndPoisha)
        )

        canvas.drawText("Summary", 36f, y, headerPaint)
        y += 16f
        summaryLines.forEachIndexed { idx, (label, value) ->
            val colX = if (idx % 2 == 0) 36f else 310f
            canvas.drawText("$label: $value", colX, y, bodyPaint)
            if (idx % 2 == 1) y += 16f
        }
        if (summaryLines.size % 2 == 1) y += 16f

        y += 10f
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        y += 18f
        canvas.drawText("Transactions (${report.transactions.size})", 36f, y, headerPaint)
        y += 16f

        for (tx in report.transactions) {
            if (y > pageHeight - 48f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 44f
            }
            val accText = if (tx.type == TransactionType.ACCOUNT_TRANSFER) {
                "${accounts[tx.fromAccountId]?.name.orEmpty()}->${accounts[tx.toAccountId]?.name.orEmpty()}"
            } else {
                accounts[tx.accountId]?.name ?: tx.personId?.let { people[it]?.name } ?: "-"
            }
            val catText = tx.categoryId?.let { categories[it]?.name } ?: tx.type.name
            val line = "${tx.dateDdMmYyyy} | ${tx.description.take(28)} | $catText | $accText | ${MoneyAndDate.formatPoisha(tx.amountPoisha)}"
            canvas.drawText(line, 36f, y, bodyPaint)
            y += 14f
        }

        pdf.finishPage(page)
        pdf.writeTo(output)
        pdf.close()
    }
}
