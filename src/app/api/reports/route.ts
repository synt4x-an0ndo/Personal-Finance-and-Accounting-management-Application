import { NextResponse } from "next/server";
import { z } from "zod";
import { localDateStart } from "@/lib/finance";
import { prisma } from "@/lib/prisma";

const reportQuery = z.object({
  from: z.string().min(1),
  to: z.string().min(1),
  accountId: z.string().optional(),
  categoryId: z.string().optional(),
  personId: z.string().optional(),
  fundId: z.string().optional()
});

export async function GET(request: Request) {
  try {
    const params = reportQuery.parse(Object.fromEntries(new URL(request.url).searchParams.entries()));
    const start = localDateStart(params.from);
    const end = new Date(localDateStart(params.to).getTime() + 86_400_000 - 1);
    if (end < start) throw new Error("The end date must be on or after the start date.");
    const where: Record<string, unknown> = {
      occurredAt: { gte: start, lte: end },
      ...(params.categoryId ? { categoryId: params.categoryId } : {}),
      ...(params.personId ? { personId: params.personId } : {}),
      ...(params.fundId ? { fundId: params.fundId } : {})
    };
    if (params.accountId) {
      where.OR = [{ accountId: params.accountId }, { fromAccountId: params.accountId }, { toAccountId: params.accountId }];
    }
    const [transactions, openingEntries, periodEntries, debtEntries, receivableEntries] = await Promise.all([
      prisma.transaction.findMany({
        where,
        include: { account: true, fromAccount: true, toAccount: true, category: true, person: true, fund: true },
        orderBy: [{ occurredAt: "asc" }, { createdAt: "asc" }]
      }),
      prisma.ledgerEntry.aggregate({
        where: {
          ...(params.accountId ? { accountId: params.accountId } : { accountId: { not: null } }),
          transaction: { occurredAt: { lt: start } }
        },
        _sum: { debit: true, credit: true }
      }),
      prisma.ledgerEntry.aggregate({
        where: {
          ...(params.accountId ? { accountId: params.accountId } : { accountId: { not: null } }),
          transaction: { occurredAt: { gte: start, lte: end } }
        },
        _sum: { debit: true, credit: true }
      }),
      prisma.ledgerEntry.aggregate({
        where: {
          code: "LIABILITY",
          ...(params.personId ? { personId: params.personId } : {}),
          transaction: { occurredAt: { lte: end } }
        },
        _sum: { debit: true, credit: true }
      }),
      prisma.ledgerEntry.aggregate({
        where: {
          code: "RECEIVABLE",
          ...(params.personId ? { personId: params.personId } : {}),
          transaction: { occurredAt: { lte: end } }
        },
        _sum: { debit: true, credit: true }
      })
    ]);
    const openingBalance = (openingEntries._sum.debit ?? 0) - (openingEntries._sum.credit ?? 0);
    const closingBalance = openingBalance + (periodEntries._sum.debit ?? 0) - (periodEntries._sum.credit ?? 0);
    const total = (type: string) => transactions.filter((row) => row.type === type).reduce((sum, row) => sum + row.amount, 0);
    return NextResponse.json({
      transactions,
      openingBalance,
      closingBalance,
      totals: {
        income: total("INCOME"),
        expenses: total("EXPENSE"),
        otherDeposits: total("BALANCE_ADJUSTMENT"),
        borrowing: total("BORROW"),
        lending: total("LEND"),
        debtRepayments: total("DEBT_REPAYMENT"),
        receivableRepayments: total("RECEIVABLE_REPAYMENT"),
        transfers: total("TRANSFER"),
        netCashFlow: closingBalance - openingBalance,
        outstandingDebt: (debtEntries._sum.credit ?? 0) - (debtEntries._sum.debit ?? 0),
        outstandingReceivables: (receivableEntries._sum.debit ?? 0) - (receivableEntries._sum.credit ?? 0),
        savings: total("INCOME") - total("EXPENSE")
      }
    });
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not create report.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}
