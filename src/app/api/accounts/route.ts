import { AccountType } from "@prisma/client";
import { NextResponse } from "next/server";
import { z } from "zod";
import { ensureDefaultAccount, toMinorUnits } from "@/lib/finance";
import { prisma } from "@/lib/prisma";

const accountSchema = z.object({
  name: z.string().trim().min(1, "Enter an account name.").max(80),
  type: z.nativeEnum(AccountType),
  openingBalance: z.preprocess(
    (value) => (value === undefined || value === null || String(value).trim() === "" ? "0" : String(value).trim()),
    z.string().regex(/^\d{1,9}(\.\d{1,2})?$/, "Enter an opening balance with up to two decimal places.")
  )
});

export async function GET() {
  await ensureDefaultAccount();
  const [accounts, balances] = await Promise.all([
    prisma.account.findMany({ orderBy: { createdAt: "asc" } }),
    prisma.ledgerEntry.groupBy({ by: ["accountId"], where: { accountId: { not: null } }, _sum: { debit: true, credit: true } })
  ]);
  return NextResponse.json(accounts.map((account) => ({
    ...account,
    balance: (balances.find((row) => row.accountId === account.id)?._sum.debit ?? 0) -
      (balances.find((row) => row.accountId === account.id)?._sum.credit ?? 0)
  })));
}

export async function POST(request: Request) {
  try {
    const input = accountSchema.parse(await request.json());
    const openingBalance = toMinorUnits(input.openingBalance, true);
    const account = await prisma.$transaction(async (tx) => {
      const created = await tx.account.create({ data: { name: input.name, type: input.type } });
      if (openingBalance > 0) {
        const opening = await tx.transaction.create({
          data: {
            type: "OPENING_BALANCE",
            amount: openingBalance,
            occurredAt: new Date(),
            description: "Opening balance",
            accountId: created.id
          }
        });
        await tx.ledgerEntry.createMany({
          data: [
            { transactionId: opening.id, accountId: created.id, code: "ACCOUNT", debit: openingBalance },
            { transactionId: opening.id, code: "EQUITY", credit: openingBalance }
          ]
        });
      }
      return created;
    });
    return NextResponse.json(account, { status: 201 });
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not create account.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}
