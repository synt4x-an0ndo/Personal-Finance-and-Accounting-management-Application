import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import test from "node:test";
import { prisma } from "../src/lib/prisma";
import { writeTransaction } from "../src/lib/finance";
import { POST as createAccount } from "../src/app/api/accounts/route";
import { DELETE as removeTransaction, PATCH as updateTransaction, POST as createTransaction } from "../src/app/api/transactions/route";
import { GET as getReport } from "../src/app/api/reports/route";

test("Jasmine loan, purchase, and partial repayment reconcile without income duplication", async () => {
  const rollbackMarker = "ROLL_BACK_FINANCE_TEST";
  await assert.rejects(
    prisma.$transaction(async (tx) => {
      const bank = await tx.account.create({ data: { name: "Scenario bank", type: "BANK" } });
      const cash = await tx.account.create({ data: { name: "Scenario cash", type: "CASH" } });
      const suffix = randomUUID();
      const jasmine = `Jasmine scenario ${suffix}`;
      const fundName = `Jasmine Loan Fund ${suffix}`;
      const opening = await tx.transaction.create({
        data: {
          type: "OPENING_BALANCE",
          amount: 1_900_000,
          occurredAt: new Date("2026-12-03T00:00:00+06:00"),
          description: "Opening balance",
          accountId: bank.id
        }
      });
      await tx.ledgerEntry.createMany({
        data: [
          { transactionId: opening.id, accountId: bank.id, code: "ACCOUNT", debit: 1_900_000 },
          { transactionId: opening.id, code: "EQUITY", credit: 1_900_000 }
        ]
      });
      const category = await tx.category.findUniqueOrThrow({ where: { name: "Subscription / AI Tools" } });

      const borrow = await writeTransaction(tx, {
        type: "BORROW",
        amount: "6000",
        occurredAt: "2026-12-03",
        description: "Loan from Jasmine",
        accountId: bank.id,
        personName: jasmine,
        fundName
      });
      const expense = await writeTransaction(tx, {
        type: "EXPENSE",
        amount: "3000",
        occurredAt: "2026-12-03",
        description: "Claude Pro",
        accountId: bank.id,
        categoryId: category.id,
        fundName
      });
      await writeTransaction(tx, {
        type: "DEBT_REPAYMENT",
        amount: "2000",
        occurredAt: "2026-12-03",
        description: "Partial repayment",
        accountId: bank.id,
        personName: jasmine
      });

      const transfer = await writeTransaction(tx, {
        type: "TRANSFER",
        amount: "1000",
        occurredAt: "2026-12-03",
        description: "Move cash",
        fromAccountId: bank.id,
        toAccountId: cash.id
      });
      await tx.ledgerEntry.deleteMany({ where: { transactionId: transfer.id } });
      await tx.transaction.delete({ where: { id: transfer.id } });

      const bankEntries = await tx.ledgerEntry.aggregate({ where: { accountId: bank.id }, _sum: { debit: true, credit: true } });
      assert.equal((bankEntries._sum.debit ?? 0) - (bankEntries._sum.credit ?? 0), 2_000_000);

      const debt = await tx.ledgerEntry.aggregate({ where: { code: "LIABILITY", personId: borrow.personId }, _sum: { debit: true, credit: true } });
      assert.equal((debt._sum.credit ?? 0) - (debt._sum.debit ?? 0), 400_000);

      const fund = await tx.fund.findUniqueOrThrow({
        where: { name: fundName },
        include: { movements: true }
      });
      assert.equal(fund.movements
        .filter((movement) => movement.transactionId === borrow.id || movement.transactionId === expense.id)
        .reduce((balance, movement) => balance + (movement.flow === "IN" ? movement.amount : -movement.amount), 0), 300_000);

      const ids = [borrow.id, expense.id];
      const income = await tx.transaction.aggregate({ where: { id: { in: ids }, type: "INCOME" }, _sum: { amount: true } });
      const expenses = await tx.transaction.aggregate({ where: { id: { in: ids }, type: "EXPENSE" }, _sum: { amount: true } });
      assert.equal(income._sum.amount ?? 0, 0);
      assert.equal(expenses._sum.amount, 300_000);

      await assert.rejects(
        writeTransaction(tx, {
          type: "DEBT_REPAYMENT",
          amount: "5000",
          occurredAt: "2026-12-03",
          description: "Too much",
          accountId: bank.id,
          personName: jasmine
        }),
        /outstanding balance/
      );
      throw new Error(rollbackMarker);
    }),
    new RegExp(rollbackMarker)
  );
});

test("API transfers, edits, deletes, and date-range reports reconcile", async () => {
  const suffix = randomUUID();
  const createdAccountIds: string[] = [];
  try {
    const bankResponse = await createAccount(new Request("http://localhost/api/accounts", {
      method: "POST",
      body: JSON.stringify({ name: `Report bank ${suffix}`, type: "BANK", openingBalance: "19000" })
    }));
    assert.equal(bankResponse.status, 201);
    const bank = await bankResponse.json() as { id: string };
    createdAccountIds.push(bank.id);
    await prisma.transaction.updateMany({
      where: { accountId: bank.id, type: "OPENING_BALANCE" },
      data: { occurredAt: new Date("2026-11-30T00:00:00+06:00") }
    });

    const cashResponse = await createAccount(new Request("http://localhost/api/accounts", {
      method: "POST",
      body: JSON.stringify({ name: `Report cash ${suffix}`, type: "CASH", openingBalance: "0" })
    }));
    assert.equal(cashResponse.status, 201);
    const cash = await cashResponse.json() as { id: string };
    createdAccountIds.push(cash.id);
    const food = await prisma.category.findUniqueOrThrow({ where: { name: "Food" } });

    const incomeResponse = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "INCOME", amount: "1200", occurredAt: "2026-12-01", description: "Test income",
        accountId: bank.id, categoryId: (await prisma.category.findUniqueOrThrow({ where: { name: "Salary" } })).id
      })
    }));
    assert.equal(incomeResponse.status, 201);
    const income = await incomeResponse.json() as { id: string };

    const expenseResponse = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "EXPENSE", amount: "300", occurredAt: "2026-12-02", description: "Test food",
        accountId: bank.id, categoryId: food.id
      })
    }));
    assert.equal(expenseResponse.status, 201);
    const expense = await expenseResponse.json() as { id: string };

    const adjustmentResponse = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "BALANCE_ADJUSTMENT", amount: "500", occurredAt: "2026-12-02",
        description: "Cash brought into ledger", accountId: bank.id
      })
    }));
    assert.equal(adjustmentResponse.status, 201);

    const transferResponse = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "TRANSFER", amount: "500", occurredAt: "2026-12-02", description: "Test transfer",
        fromAccountId: bank.id, toAccountId: cash.id
      })
    }));
    assert.equal(transferResponse.status, 201);
    const transfer = await transferResponse.json() as { id: string };

    const reportResponse = await getReport(new Request(`http://localhost/api/reports?from=2026-12-01&to=2026-12-31&accountId=${bank.id}`));
    const report = await reportResponse.json() as { openingBalance: number; closingBalance: number; totals: { income: number; expenses: number; transfers: number; otherDeposits: number } };
    assert.equal(reportResponse.status, 200);
    assert.equal(report.openingBalance, 1_900_000);
    assert.equal(report.closingBalance, 1_990_000);
    assert.equal(report.totals.income, 120_000);
    assert.equal(report.totals.expenses, 30_000);
    assert.equal(report.totals.transfers, 50_000);
    assert.equal(report.totals.otherDeposits, 50_000);

    const editResponse = await updateTransaction(new Request("http://localhost/api/transactions", {
      method: "PATCH",
      body: JSON.stringify({
        id: income.id, type: "INCOME", amount: "1100", occurredAt: "2026-12-01",
        description: "Edited income", accountId: bank.id,
        categoryId: (await prisma.category.findUniqueOrThrow({ where: { name: "Salary" } })).id
      })
    }));
    assert.equal(editResponse.status, 200);

    const deleteResponse = await removeTransaction(new Request("http://localhost/api/transactions", {
      method: "DELETE", body: JSON.stringify({ id: expense.id })
    }));
    assert.equal(deleteResponse.status, 200);

    const finalReportResponse = await getReport(new Request(`http://localhost/api/reports?from=2026-12-01&to=2026-12-31&accountId=${bank.id}`));
    const finalReport = await finalReportResponse.json() as { closingBalance: number; totals: { income: number; expenses: number; otherDeposits: number } };
    assert.equal(finalReport.closingBalance, 2_010_000);
    assert.equal(finalReport.totals.income, 110_000);
    assert.equal(finalReport.totals.expenses, 0);
    assert.equal(finalReport.totals.otherDeposits, 50_000);

    await removeTransaction(new Request("http://localhost/api/transactions", {
      method: "DELETE", body: JSON.stringify({ id: transfer.id })
    }));
  } finally {
    await prisma.transaction.deleteMany({
      where: { OR: [{ accountId: { in: createdAccountIds } }, { fromAccountId: { in: createdAccountIds } }, { toAccountId: { in: createdAccountIds } }] }
    });
    await prisma.account.deleteMany({ where: { id: { in: createdAccountIds } } });
  }
});
