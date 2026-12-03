import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import test from "node:test";
import { prisma } from "../src/lib/prisma";
import { ensureDefaultAccount, writeTransaction } from "../src/lib/finance";
import { createMemoryLedgerStorage, OfflineLedgerEngine } from "../src/lib/offline-ledger";
import { POST as createAccount } from "../src/app/api/accounts/route";
import { GET as getOverview } from "../src/app/api/overview/route";
import { DELETE as removeTransaction, GET as getTransactions, PATCH as updateTransaction, POST as createTransaction } from "../src/app/api/transactions/route";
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

test("First-time automatic Cash in Hand creation is idempotent and handles entries without manual account selection", async () => {
  const rollbackMarker = "ROLL_BACK_DEFAULT_ACCOUNT_TEST";
  await assert.rejects(
    prisma.$transaction(async (tx) => {
      await tx.fundMovement.deleteMany();
      await tx.ledgerEntry.deleteMany();
      await tx.auditLog.deleteMany();
      await tx.transaction.deleteMany();
      await tx.account.deleteMany();

      const first = await ensureDefaultAccount(tx);
      const second = await ensureDefaultAccount(tx);
      assert.equal(first.name, "Cash in Hand");
      assert.equal(first.type, "CASH");
      assert.equal(second.id, first.id);
      assert.equal(await tx.account.count(), 1);

      const food = await tx.category.findUniqueOrThrow({ where: { name: "Food" } });
      const salary = await tx.category.findUniqueOrThrow({ where: { name: "Salary" } });

      const deposit = await writeTransaction(tx, {
        type: "BALANCE_ADJUSTMENT",
        amount: "1000",
        occurredAt: "2026-12-03",
        description: "Initial wallet cash"
      });
      const income = await writeTransaction(tx, {
        type: "INCOME",
        amount: "500",
        occurredAt: "2026-12-03",
        description: "Tutoring",
        categoryId: salary.id
      });
      const expense = await writeTransaction(tx, {
        type: "EXPENSE",
        amount: "200.50",
        occurredAt: "2026-12-03",
        description: "Lunch",
        categoryId: food.id
      });

      assert.equal(deposit.accountId, first.id);
      assert.equal(income.accountId, first.id);
      assert.equal(expense.accountId, first.id);

      const depositEntries = await tx.ledgerEntry.findMany({ where: { transactionId: deposit.id } });
      assert.equal(depositEntries.length, 2);
      assert.ok(depositEntries.some((entry) => entry.code === "ACCOUNT" && entry.accountId === first.id && entry.debit === 100_000));
      assert.ok(depositEntries.some((entry) => entry.code === "EQUITY" && entry.credit === 100_000));

      const accountEntries = await tx.ledgerEntry.aggregate({ where: { accountId: first.id }, _sum: { debit: true, credit: true } });
      assert.equal((accountEntries._sum.debit ?? 0) - (accountEntries._sum.credit ?? 0), 129_950);

      throw new Error(rollbackMarker);
    }),
    new RegExp(rollbackMarker)
  );
});

test("Non-income deposit, default account fallback via API, CSV labeling, audit logs, and validation errors", async () => {
  const suffix = randomUUID();
  const existingCash = await prisma.account.findFirst({ where: { name: "Cash in Hand" } });
  const createdTransactionIds: string[] = [];
  const createdAccountIds: string[] = [];

  try {
    // Concurrent overview calls must not duplicate Cash in Hand
    const [ov1, ov2] = await Promise.all([getOverview(), getOverview()]);
    assert.equal(ov1.status, 200);
    assert.equal(ov2.status, 200);
    const cashAccounts = await prisma.account.findMany({ where: { name: "Cash in Hand" } });
    assert.equal(cashAccounts.length, 1);
    const cashInHand = cashAccounts[0];
    if (!existingCash) createdAccountIds.push(cashInHand.id);

    // Blank openingBalance should succeed as 0
    const blankOpeningAccount = await createAccount(new Request("http://localhost/api/accounts", {
      method: "POST",
      body: JSON.stringify({ name: `Extra bank ${suffix}`, type: "BANK", openingBalance: "" })
    }));
    assert.equal(blankOpeningAccount.status, 201);
    const extraBank = await blankOpeningAccount.json() as { id: string };
    createdAccountIds.push(extraBank.id);

    const food = await prisma.category.findUniqueOrThrow({ where: { name: "Food" } });

    // Omitting accountId even when multiple accounts exist uses default Cash in Hand
    const nonIncomeRes = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "BALANCE_ADJUSTMENT",
        amount: "750.25",
        occurredAt: "2026-12-03",
        description: `Cash top up ${suffix}`,
        accountId: ""
      })
    }));
    assert.equal(nonIncomeRes.status, 201);
    const nonIncomeTx = await nonIncomeRes.json() as { id: string; accountId: string };
    createdTransactionIds.push(nonIncomeTx.id);
    assert.equal(nonIncomeTx.accountId, cashInHand.id);

    const expenseRes = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "EXPENSE",
        amount: "150",
        occurredAt: "2026-12-03",
        description: `Snack ${suffix}`,
        categoryId: food.id
      })
    }));
    assert.equal(expenseRes.status, 201);
    const expenseTx = await expenseRes.json() as { id: string; accountId: string };
    createdTransactionIds.push(expenseTx.id);
    assert.equal(expenseTx.accountId, cashInHand.id);

    // Report includes non-income deposit separately from income and expenses
    const reportRes = await getReport(new Request(`http://localhost/api/reports?from=2026-12-03&to=2026-12-03&accountId=${cashInHand.id}`));
    assert.equal(reportRes.status, 200);
    const report = await reportRes.json() as { totals: { income: number; expenses: number; otherDeposits: number } };
    assert.ok(report.totals.otherDeposits >= 75_025);

    // CSV export clearly labels non-income deposit and uses local Asia/Dhaka date
    const csvRes = await getTransactions(new Request(`http://localhost/api/transactions?from=2026-12-03&to=2026-12-03&search=${encodeURIComponent(suffix)}&format=csv`));
    assert.equal(csvRes.status, 200);
    const csv = await csvRes.text();
    assert.match(csv, /2026-12-03/);
    assert.match(csv, /Other deposit \(not income\)/);

    // Edit preserves audit log
    const editRes = await updateTransaction(new Request("http://localhost/api/transactions", {
      method: "PATCH",
      body: JSON.stringify({
        id: nonIncomeTx.id,
        type: "BALANCE_ADJUSTMENT",
        amount: "800",
        occurredAt: "2026-12-03",
        description: `Cash top up edited ${suffix}`
      })
    }));
    assert.equal(editRes.status, 200);
    const auditCount = await prisma.auditLog.count({ where: { transactionId: nonIncomeTx.id, action: "EDIT" } });
    assert.equal(auditCount, 1);

    // Validation & API failure cases return clear 400 errors
    const invalidAmountRes = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "EXPENSE",
        amount: "0",
        occurredAt: "2026-12-03",
        description: "Zero",
        categoryId: food.id
      })
    }));
    assert.equal(invalidAmountRes.status, 400);
    const invalidAmountBody = await invalidAmountRes.json() as { error: string };
    assert.match(invalidAmountBody.error, /greater than zero/i);

    const missingCategoryRes = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "INCOME",
        amount: "100",
        occurredAt: "2026-12-03",
        description: "Missing category"
      })
    }));
    assert.equal(missingCategoryRes.status, 400);
    const missingCategoryBody = await missingCategoryRes.json() as { error: string };
    assert.match(missingCategoryBody.error, /category/i);

    const badTransferRes = await createTransaction(new Request("http://localhost/api/transactions", {
      method: "POST",
      body: JSON.stringify({
        type: "TRANSFER",
        amount: "100",
        occurredAt: "2026-12-03",
        description: "Same account transfer",
        fromAccountId: cashInHand.id,
        toAccountId: cashInHand.id
      })
    }));
    assert.equal(badTransferRes.status, 400);
    const badTransferBody = await badTransferRes.json() as { error: string };
    assert.match(badTransferBody.error, /two different accounts/i);

    const openingEditRes = await updateTransaction(new Request("http://localhost/api/transactions", {
      method: "PATCH",
      body: JSON.stringify({
        id: nonIncomeTx.id,
        type: "OPENING_BALANCE",
        amount: "100",
        occurredAt: "2026-12-03",
        description: "Cannot edit as opening"
      })
    }));
    assert.equal(openingEditRes.status, 400);
    const openingEditBody = await openingEditRes.json() as { error: string };
    assert.match(openingEditBody.error, /Opening balances/i);
  } finally {
    if (createdTransactionIds.length) {
      await prisma.auditLog.deleteMany({ where: { transactionId: { in: createdTransactionIds } } });
      await prisma.transaction.deleteMany({ where: { id: { in: createdTransactionIds } } });
    }
    if (createdAccountIds.length) {
      await prisma.account.deleteMany({ where: { id: { in: createdAccountIds } } });
    }
  }
});

test("Offline APK ledger engine reconciles double-entry bookkeeping without a server", async () => {
  const engine = new OfflineLedgerEngine(createMemoryLedgerStorage());

  const overview = await engine.handleRequest<{
    defaultAccountId: string;
    accounts: Array<{ id: string; name: string; balance: number }>;
    categories: Array<{ id: string; name: string; type: string }>;
    summary: { totalBalance: number; totalIncome: number; totalExpenses: number };
  }>("/api/overview");

  assert.equal(overview.accounts.length, 1);
  assert.equal(overview.accounts[0].name, "Cash in Hand");
  assert.equal(overview.defaultAccountId, overview.accounts[0].id);

  const salaryCat = overview.categories.find((c) => c.name === "Salary" && c.type === "INCOME");
  const foodCat = overview.categories.find((c) => c.name === "Food" && c.type === "EXPENSE");
  assert.ok(salaryCat && foodCat);

  // Add non-income deposit without selecting account
  await engine.handleRequest("/api/transactions", {
    method: "POST",
    body: JSON.stringify({
      type: "BALANCE_ADJUSTMENT",
      amount: "1000",
      occurredAt: "2026-12-03",
      description: "Cash on hand"
    })
  });

  // Add income & expense without selecting account
  await engine.handleRequest("/api/transactions", {
    method: "POST",
    body: JSON.stringify({
      type: "INCOME",
      amount: "500",
      occurredAt: "2026-12-03",
      description: "Salary",
      categoryId: salaryCat.id
    })
  });
  const lunch = await engine.handleRequest<{ id: string }>("/api/transactions", {
    method: "POST",
    body: JSON.stringify({
      type: "EXPENSE",
      amount: "200.50",
      occurredAt: "2026-12-03",
      description: "Lunch",
      categoryId: foodCat.id
    })
  });

  // Borrow + repay
  await engine.handleRequest("/api/transactions", {
    method: "POST",
    body: JSON.stringify({
      type: "BORROW",
      amount: "600",
      occurredAt: "2026-12-03",
      description: "Short loan",
      personName: "Karim",
      fundName: "Karim Fund"
    })
  });
  await engine.handleRequest("/api/transactions", {
    method: "POST",
    body: JSON.stringify({
      type: "DEBT_REPAYMENT",
      amount: "250",
      occurredAt: "2026-12-03",
      description: "Partial payback",
      personName: "Karim"
    })
  });

  // Edit lunch
  await engine.handleRequest("/api/transactions", {
    method: "PATCH",
    body: JSON.stringify({
      id: lunch.id,
      type: "EXPENSE",
      amount: "300",
      occurredAt: "2026-12-03",
      description: "Lunch updated",
      categoryId: foodCat.id
    })
  });

  const report = await engine.handleRequest<{
    closingBalance: number;
    totals: { income: number; expenses: number; otherDeposits: number; outstandingDebt: number };
  }>("/api/reports?from=2026-12-03&to=2026-12-03");

  assert.equal(report.closingBalance, 155_000); // 1000 + 500 - 300 + 600 - 250 = 1550.00 BDT
  assert.equal(report.totals.income, 50_000);
  assert.equal(report.totals.expenses, 30_000);
  assert.equal(report.totals.otherDeposits, 100_000);
  assert.equal(report.totals.outstandingDebt, 35_000);

  const csv = await engine.buildCsv(new URLSearchParams({ from: "2026-12-03", to: "2026-12-03" }));
  assert.match(csv, /Other deposit \(not income\)/);
  assert.match(csv, /2026-12-03/);
});
