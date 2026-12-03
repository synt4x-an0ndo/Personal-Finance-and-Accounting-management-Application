import { PrismaClient } from "@prisma/client";

const prisma = new PrismaClient();

async function main() {
  const categories = [
    ["Salary", "INCOME"],
    ["Freelance / Client Projects", "INCOME"],
    ["Business Income", "INCOME"],
    ["Tuition", "INCOME"],
    ["Personal Income", "INCOME"],
    ["Other Income", "INCOME"],
    ["Food", "EXPENSE"],
    ["Accommodation / Rent", "EXPENSE"],
    ["Internet", "EXPENSE"],
    ["Transportation", "EXPENSE"],
    ["Subscription / AI Tools", "EXPENSE"],
    ["Shopping", "EXPENSE"],
    ["Education", "EXPENSE"],
    ["Family", "EXPENSE"],
    ["Bills", "EXPENSE"],
    ["Healthcare", "EXPENSE"],
    ["Business Expenses", "EXPENSE"],
    ["Other", "EXPENSE"]
  ] as const;

  for (const [name, type] of categories) {
    await prisma.category.upsert({
      where: { name },
      update: {},
      create: { name, type, isDefault: true }
    });
  }
}

main()
  .catch((error) => {
    console.error(error);
    process.exitCode = 1;
  })
  .finally(async () => prisma.$disconnect());
