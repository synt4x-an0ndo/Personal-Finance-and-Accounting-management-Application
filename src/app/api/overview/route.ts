import { NextResponse } from "next/server";
import { prisma } from "@/lib/prisma";

export async function GET() {
  const firstAccount = await prisma.account.findFirst({ select: { id: true } });
  if (!firstAccount) {
    await prisma.account.create({ data: { name: "Cash in Hand", type: "CASH" } });
  }
  const todayDhaka = new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(new Date());
  const [year, month] = todayDhaka.split("-").map(Number);
  const monthStart = new Date(`${year}-${String(month).padStart(2, "0")}-01T00:00:00+06:00`);
  const [accounts, accountBalances, grouped, monthly, recent, funds, people, categories] = await Promise.all([
    prisma.account.findMany({ orderBy: { createdAt: "asc" } }),
    prisma.ledgerEntry.groupBy({ by: ["accountId"], where: { accountId: { not: null } }, _sum: { debit: true, credit: true } }),
    prisma.transaction.groupBy({ by: ["type"], _sum: { amount: true } }),
    prisma.transaction.findMany({
      where: { occurredAt: { gte: monthStart } },
      select: { type: true, amount: true, occurredAt: true }
    }),
    prisma.transaction.findMany({
      where: { type: { not: "OPENING_BALANCE" } },
      include: { account: true, fromAccount: true, toAccount: true, category: true, person: true, fund: true },
      orderBy: [{ occurredAt: "desc" }, { createdAt: "desc" }],
      take: 10
    }),
    prisma.fund.findMany({ include: { movements: { select: { amount: true, flow: true } } }, orderBy: { createdAt: "asc" } }),
    prisma.person.findMany({ orderBy: { name: "asc" } }),
    prisma.category.findMany({ orderBy: [{ type: "asc" }, { name: "asc" }] })
  ]);
  const sums = Object.fromEntries(grouped.map((item) => [item.type, item._sum.amount ?? 0]));
  const liabilities = await prisma.ledgerEntry.groupBy({
    by: ["personId"],
    _sum: { debit: true, credit: true },
    where: { code: "LIABILITY", personId: { not: null } }
  });
  const receivables = await prisma.ledgerEntry.groupBy({
    by: ["personId"],
    _sum: { debit: true, credit: true },
    where: { code: "RECEIVABLE", personId: { not: null } }
  });
  const currentMonth = monthly.reduce((result, transaction) => {
    if (transaction.type === "INCOME") result.income += transaction.amount;
    if (transaction.type === "EXPENSE") result.expenses += transaction.amount;
    return result;
  }, { income: 0, expenses: 0 });
  const expensesByCategory = await prisma.transaction.groupBy({
    by: ["categoryId"],
    where: { type: "EXPENSE", categoryId: { not: null } },
    _sum: { amount: true }
  });
  const categoryTotals = await prisma.category.findMany({
    where: { id: { in: expensesByCategory.map((row) => row.categoryId!).filter(Boolean) } }
  });
  const dailySpending = Array.from({ length: 7 }, (_, index) => {
    const date = new Date(new Date(`${todayDhaka}T00:00:00+06:00`).getTime() - (6 - index) * 86_400_000);
    const key = date.toLocaleDateString("en-CA", { timeZone: "Asia/Dhaka" });
    const amount = monthly
      .filter((row) => row.type === "EXPENSE" && row.occurredAt.toLocaleDateString("en-CA", { timeZone: "Asia/Dhaka" }) === key)
      .reduce((sum, row) => sum + row.amount, 0);
    return { day: date.toLocaleDateString("en", { weekday: "short" }), amount };
  });
  const accountRows = accounts.map((account) => {
    const balance = accountBalances.find((entry) => entry.accountId === account.id);
    return {
    ...account,
      balance: (balance?._sum.debit ?? 0) - (balance?._sum.credit ?? 0)
    };
  });
  const totalBalance = accountRows.reduce((total, account) => total + account.balance, 0);
  const outstandingDebt = liabilities.reduce((total, entry) => total + (entry._sum.credit ?? 0) - (entry._sum.debit ?? 0), 0);
  const outstandingReceivables = receivables.reduce((total, entry) => total + (entry._sum.debit ?? 0) - (entry._sum.credit ?? 0), 0);
  const personPositions = people.map((person) => {
    const debt = liabilities.find((entry) => entry.personId === person.id);
    const receivable = receivables.find((entry) => entry.personId === person.id);
    return {
      ...person,
      borrowed: debt?._sum.credit ?? 0,
      debtRepaid: debt?._sum.debit ?? 0,
      lent: receivable?._sum.debit ?? 0,
      lentReturned: receivable?._sum.credit ?? 0
    };
  });
  const cashBalance = accountRows.filter((account) => account.type === "CASH").reduce((total, account) => total + account.balance, 0);
  const bankBalance = accountRows.filter((account) => account.type === "BANK").reduce((total, account) => total + account.balance, 0);
  return NextResponse.json({
    accounts: accountRows,
    transactions: recent,
    categories,
    people: personPositions,
    dailySpending,
    expenseCategories: expensesByCategory.map((row) => ({
      name: categoryTotals.find((category) => category.id === row.categoryId)?.name ?? "Other",
      amount: row._sum.amount ?? 0
    })),
    funds: funds.map(({ movements, ...fund }) => ({
      ...fund,
      balance: movements.reduce((total, movement) => total + (movement.flow === "IN" ? movement.amount : -movement.amount), 0)
    })),
    summary: {
      totalBalance,
      cashBalance,
      bankBalance,
      totalIncome: sums.INCOME ?? 0,
      totalExpenses: sums.EXPENSE ?? 0,
      totalBorrowed: sums.BORROW ?? 0,
      totalLent: sums.LEND ?? 0,
      outstandingDebt,
      outstandingReceivables,
      monthlySavings: currentMonth.income - currentMonth.expenses,
      netWorth: totalBalance + outstandingReceivables - outstandingDebt,
      monthlyIncome: currentMonth.income,
      monthlyExpenses: currentMonth.expenses
    }
  });
}
