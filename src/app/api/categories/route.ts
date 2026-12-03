import { NextResponse } from "next/server";
import { z } from "zod";
import { prisma } from "@/lib/prisma";

const categorySchema = z.object({
  name: z.string().trim().min(1).max(80),
  type: z.enum(["INCOME", "EXPENSE"])
});

export async function GET() {
  const categories = await prisma.category.findMany({ orderBy: [{ type: "asc" }, { name: "asc" }] });
  return NextResponse.json(categories);
}

export async function POST(request: Request) {
  try {
    const input = categorySchema.parse(await request.json());
    const category = await prisma.category.create({ data: { ...input, isDefault: false } });
    return NextResponse.json(category, { status: 201 });
  } catch (error) {
    const message = error instanceof z.ZodError ? error.issues[0]?.message : error instanceof Error ? error.message : "Could not create category.";
    return NextResponse.json({ error: message }, { status: 400 });
  }
}
