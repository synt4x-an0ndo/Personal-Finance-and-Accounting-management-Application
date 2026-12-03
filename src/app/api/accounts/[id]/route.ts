import { AccountType } from "@prisma/client";
import { NextResponse } from "next/server";
import { z } from "zod";
import { prisma } from "@/lib/prisma";

const updateSchema = z.object({
  name: z.string().trim().min(1).max(80),
  type: z.nativeEnum(AccountType)
});

type Context = { params: Promise<{ id: string }> };

export async function PATCH(request: Request, context: Context) {
  try {
    const { id } = await context.params;
    const input = updateSchema.parse(await request.json());
    const account = await prisma.account.update({ where: { id }, data: input });
    return NextResponse.json(account);
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not update account.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}

export async function DELETE(_request: Request, context: Context) {
  try {
    const { id } = await context.params;
    const account = await prisma.account.findUnique({ where: { id }, include: { entries: true } });
    if (!account) return NextResponse.json({ error: "Account not found." }, { status: 404 });
    const usedInTransfer = await prisma.transaction.count({
      where: { OR: [{ fromAccountId: id }, { toAccountId: id }] }
    });
    if (account.entries.length || usedInTransfer) {
      return NextResponse.json({ error: "This account has ledger history and cannot be deleted. Rename it or create an adjustment instead." }, { status: 409 });
    }
    await prisma.account.delete({ where: { id } });
    return NextResponse.json({ ok: true });
  } catch (error) {
    return NextResponse.json({ error: error instanceof Error ? error.message : "Could not delete account." }, { status: 400 });
  }
}
