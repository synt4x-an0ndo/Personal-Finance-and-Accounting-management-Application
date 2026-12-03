import { NextResponse } from "next/server";
import { z } from "zod";
import { assertFundBalances, assertPersonBalances, formatTransactionType, localDateStart, transactionSchema, writeTransaction } from "@/lib/finance";
import { prisma } from "@/lib/prisma";

const querySchema = z.object({
  from: z.string().optional(),
  to: z.string().optional(),
  type: z.string().optional(),
  accountId: z.string().optional(),
  categoryId: z.string().optional(),
  personId: z.string().optional(),
  fundId: z.string().optional(),
  search: z.string().optional(),
  format: z.string().optional()
});

function formatLocalDate(date: Date) {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(date);
}

export async function GET(request: Request) {
  try {
    const params = querySchema.parse(Object.fromEntries(new URL(request.url).searchParams.entries()));
    const where: Record<string, unknown> = {};
    if (params.from || params.to) {
      const from = params.from ? localDateStart(params.from) : undefined;
      const to = params.to ? new Date(localDateStart(params.to).getTime() + 86_400_000 - 1) : undefined;
      where.occurredAt = {
        ...(from ? { gte: from } : {}),
        ...(to ? { lte: to } : {})
      };
    }
    if (params.type) where.type = params.type;
    if (params.categoryId) where.categoryId = params.categoryId;
    if (params.personId) where.personId = params.personId;
    if (params.fundId) where.fundId = params.fundId;
    const and: Record<string, unknown>[] = [];
    if (params.accountId) {
      and.push({ OR: [{ accountId: params.accountId }, { fromAccountId: params.accountId }, { toAccountId: params.accountId }] });
    }
    if (params.search) {
      and.push({
        OR: [
          { description: { contains: params.search } },
          { person: { name: { contains: params.search } } },
          { fund: { name: { contains: params.search } } }
        ]
      });
    }
    if (and.length) where.AND = and;
    const transactions = await prisma.transaction.findMany({
      where,
      include: { account: true, fromAccount: true, toAccount: true, category: true, person: true, fund: true },
      orderBy: [{ occurredAt: "desc" }, { createdAt: "desc" }]
    });
    if (params.format === "csv") {
      const quote = (value: string) => {
        const safe = /^[=+\-@]/.test(value.trimStart()) ? `'${value}` : value;
        return `"${safe.replaceAll('"', '""')}"`;
      };
      const lines = [
        ["Date", "Type", "Description", "Amount (BDT)", "Account", "Category", "Person", "Fund"].map(quote).join(","),
        ...transactions.map((row) => [
          formatLocalDate(row.occurredAt),
          formatTransactionType(row.type),
          row.description,
          (row.amount / 100).toFixed(2),
          row.account?.name ?? `${row.fromAccount?.name ?? ""} -> ${row.toAccount?.name ?? ""}`,
          row.category?.name ?? "",
          row.person?.name ?? "",
          row.fund?.name ?? ""
        ].map(quote).join(","))
      ];
      return new Response(lines.join("\r\n"), {
        headers: {
          "Content-Type": "text/csv; charset=utf-8",
          "Content-Disposition": 'attachment; filename="finance-report.csv"'
        }
      });
    }
    return NextResponse.json(transactions);
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not load transactions.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}

export async function POST(request: Request) {
  try {
    const input = transactionSchema.parse(await request.json());
    const transaction = await prisma.$transaction((tx) => writeTransaction(tx, input));
    return NextResponse.json(transaction, { status: 201 });
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not save transaction.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}

const idSchema = z.object({ id: z.string().min(1) });

export async function PATCH(request: Request) {
  try {
    const body = await request.json();
    const { id } = idSchema.parse(body);
    if (body && typeof body === "object" && "type" in body && body.type === "OPENING_BALANCE") {
      return NextResponse.json({ error: "Opening balances cannot be edited directly. Use Other deposit (not income) for adjustments." }, { status: 400 });
    }
    const input = transactionSchema.parse(body);
    const updated = await prisma.$transaction(async (tx) => {
      const previous = await tx.transaction.findUnique({ where: { id }, include: { entries: true, fundMovements: true } });
      if (!previous) throw new Error("Transaction not found.");
      if (previous.type === "OPENING_BALANCE") {
        throw new Error("Opening balances cannot be edited directly. Use Other deposit (not income) for adjustments.");
      }
      await tx.auditLog.create({
        data: { transactionId: id, action: "EDIT", before: JSON.stringify(previous), after: JSON.stringify(input) }
      });
      await tx.ledgerEntry.deleteMany({ where: { transactionId: id } });
      await tx.fundMovement.deleteMany({ where: { transactionId: id } });
      const saved = await writeTransaction(tx, input, id);
      await assertPersonBalances(tx, [previous.personId, saved.personId]);
      await assertFundBalances(tx, [previous.fundId, saved.fundId]);
      return saved;
    });
    return NextResponse.json(updated);
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not update transaction.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}

export async function DELETE(request: Request) {
  try {
    const { id } = idSchema.parse(await request.json());
    await prisma.$transaction(async (tx) => {
      const previous = await tx.transaction.findUnique({ where: { id }, include: { entries: true, fundMovements: true } });
      if (!previous) throw new Error("Transaction not found.");
      await tx.auditLog.create({
        data: { transactionId: id, action: "DELETE", before: JSON.stringify(previous) }
      });
      await tx.transaction.delete({ where: { id } });
      await assertPersonBalances(tx, [previous.personId]);
      await assertFundBalances(tx, [previous.fundId]);
    });
    return NextResponse.json({ ok: true });
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not delete transaction.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}
