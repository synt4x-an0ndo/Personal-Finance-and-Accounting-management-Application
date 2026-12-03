import { NextResponse } from "next/server";
import { z } from "zod";
import { prisma } from "@/lib/prisma";

const categorySchema = z.object({
  name: z.string().trim().min(1).max(80),
  type: z.enum(["INCOME", "EXPENSE"])
});

type Context = { params: Promise<{ id: string }> };

export async function PATCH(request: Request, context: Context) {
  try {
    const { id } = await context.params;
    const input = categorySchema.parse(await request.json());
    const category = await prisma.category.findUnique({ where: { id } });
    if (!category) return NextResponse.json({ error: "Category not found." }, { status: 404 });
    if (category.isDefault) return NextResponse.json({ error: "Default categories cannot be edited." }, { status: 409 });
    const typeConflict = await prisma.transaction.count({ where: { categoryId: id, type: { not: input.type } } });
    if (typeConflict) return NextResponse.json({ error: "A category used by transactions cannot change between income and expense." }, { status: 409 });
    const updated = await prisma.category.update({ where: { id }, data: input });
    return NextResponse.json(updated);
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not update category.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}

export async function DELETE(_request: Request, context: Context) {
  try {
    const { id } = await context.params;
    const category = await prisma.category.findUnique({ where: { id } });
    if (!category) return NextResponse.json({ error: "Category not found." }, { status: 404 });
    if (category.isDefault) return NextResponse.json({ error: "Default categories cannot be deleted." }, { status: 409 });
    const used = await prisma.transaction.count({ where: { categoryId: id } });
    if (used) return NextResponse.json({ error: "This category is used by transactions and cannot be deleted." }, { status: 409 });
    await prisma.category.delete({ where: { id } });
    return NextResponse.json({ ok: true });
  } catch (error) {
    return NextResponse.json({ error: error instanceof Error ? error.message : "Could not delete category." }, { status: 400 });
  }
}
