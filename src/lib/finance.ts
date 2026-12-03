import { AccountType, Prisma, TransactionType } from "@prisma/client";
import { z } from "zod";

export const transactionSchema = z.object({
  type: z.enum([
    "BALANCE_ADJUSTMENT",
    "INCOME",
    "EXPENSE",
    "BORROW",
    "LEND",
    "DEBT_REPAYMENT",
    "RECEIVABLE_REPAYMENT",
    "TRANSFER"
  ]),
  amount: z.string().regex(/^\d{1,9}(\.\d{1,2})?$/, "Enter an amount with up to two decimal places."),
  occurredAt: z.string().min(1),
  description: z.string().trim().min(1).max(240),
  accountId: z.string().optional().nullable(),
  fromAccountId: z.string().optional().nullable(),
  toAccountId: z.string().optional().nullable(),
  categoryId: z.string().optional().nullable(),
  personName: z.string().trim().max(100).optional().nullable(),
  fundName: z.string().trim().max(100).optional().nullable(),
  fundId: z.string().optional().nullable()
});

export type TransactionInput = z.infer<typeof transactionSchema>;

export function toMinorUnits(value: string, allowZero = false) {
  const [whole, fraction = ""] = value.split(".");
  const minor = Number(whole) * 100 + Number(fraction.padEnd(2, "0"));
  if (!Number.isSafeInteger(minor) || minor < 0 || (!allowZero && minor === 0)) {
    throw new Error(allowZero ? "Amount cannot be negative." : "Amount must be greater than zero.");
  }
  return minor;
}

export function fromMinorUnits(value: number) {
  return value / 100;
}

export function localDateStart(value: string) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) throw new Error("Date must use YYYY-MM-DD.");
  const [, year, month, day] = match;
  const calendarDate = new Date(Date.UTC(Number(year), Number(month) - 1, Number(day)));
  if (calendarDate.getUTCFullYear() !== Number(year) || calendarDate.getUTCMonth() !== Number(month) - 1 || calendarDate.getUTCDate() !== Number(day)) {
    throw new Error("Invalid date.");
  }
  const date = new Date(`${value}T00:00:00+06:00`);
  if (Number.isNaN(date.getTime())) throw new Error("Invalid date.");
  return date;
}

type Tx = Prisma.TransactionClient;

function assertAccountType(type: TransactionType, accountType?: AccountType | null) {
  if (type !== "TRANSFER" && !accountType) throw new Error("Select an account.");
}

async function getPerson(tx: Tx, name: string | null | undefined) {
  if (!name?.trim()) throw new Error("Enter the person's name.");
  return tx.person.upsert({
    where: { name: name.trim() },
    update: {},
    create: { name: name.trim() }
  });
}

async function getFund(tx: Tx, input: TransactionInput) {
  const name = input.fundName?.trim();
  if (name) {
    return tx.fund.upsert({ where: { name }, update: {}, create: { name } });
  }
  if (input.fundId) {
    const fund = await tx.fund.findUnique({ where: { id: input.fundId } });
    if (!fund) throw new Error("Selected fund was not found.");
    return fund;
  }
  return null;
}

export async function writeTransaction(tx: Tx, input: TransactionInput, id?: string) {
  const amount = toMinorUnits(input.amount);
  const occurredAt = localDateStart(input.occurredAt);
  const type = input.type as TransactionType;
  const accountId = input.accountId || null;
  let personId: string | null = null;
  const fund = ["BORROW", "EXPENSE", "DEBT_REPAYMENT"].includes(type) ? await getFund(tx, input) : null;

  if (["BORROW", "LEND", "DEBT_REPAYMENT", "RECEIVABLE_REPAYMENT"].includes(type)) {
    personId = (await getPerson(tx, input.personName)).id;
  }

  if (type === "TRANSFER") {
    if (!input.fromAccountId || !input.toAccountId || input.fromAccountId === input.toAccountId) {
      throw new Error("Choose two different accounts for a transfer.");
    }
  } else {
    const account = accountId ? await tx.account.findUnique({ where: { id: accountId } }) : null;
    assertAccountType(type, account?.type);
  }

  if (["INCOME", "EXPENSE"].includes(type) && !input.categoryId) {
    throw new Error("Select a category.");
  }
  if (input.categoryId) {
    const category = await tx.category.findUnique({ where: { id: input.categoryId } });
    if (!category || category.type !== (type === "INCOME" ? "INCOME" : "EXPENSE")) {
      throw new Error("The selected category does not match this transaction.");
    }
  }
  if (type === "BORROW" && !fund) {
    throw new Error("Name the borrowed fund so its unspent balance can be tracked.");
  }
  if (type === "DEBT_REPAYMENT" || type === "RECEIVABLE_REPAYMENT") {
    const code = type === "DEBT_REPAYMENT" ? "LIABILITY" : "RECEIVABLE";
    const totals = await tx.ledgerEntry.aggregate({
      where: { personId, code },
      _sum: { debit: true, credit: true }
    });
    const outstanding = type === "DEBT_REPAYMENT"
      ? (totals._sum.credit ?? 0) - (totals._sum.debit ?? 0)
      : (totals._sum.debit ?? 0) - (totals._sum.credit ?? 0);
    if (outstanding < amount) throw new Error("Repayment cannot exceed the outstanding balance.");
  }

  const transactionData = {
    type,
    amount,
    occurredAt,
    description: input.description.trim(),
    accountId: type === "TRANSFER" ? null : accountId,
    fromAccountId: type === "TRANSFER" ? input.fromAccountId! : null,
    toAccountId: type === "TRANSFER" ? input.toAccountId! : null,
    categoryId: input.categoryId || null,
    personId,
    fundId: fund?.id ?? null
  };

  const transaction = id
    ? await tx.transaction.update({ where: { id }, data: transactionData })
    : await tx.transaction.create({ data: transactionData });

  const entries: Prisma.LedgerEntryCreateManyInput[] = [];
  const addPair = (
    debitCode: string,
    creditCode: string,
    debitAccountId: string | null = null,
    creditAccountId: string | null = null,
    debitPersonId: string | null = null,
    creditPersonId: string | null = null
  ) => {
    entries.push(
      { transactionId: transaction.id, code: debitCode, debit: amount, accountId: debitAccountId, personId: debitPersonId },
      { transactionId: transaction.id, code: creditCode, credit: amount, accountId: creditAccountId, personId: creditPersonId }
    );
  };

  switch (type) {
    case "BALANCE_ADJUSTMENT":
      addPair("ACCOUNT", "EQUITY", accountId);
      break;
    case "INCOME":
      addPair("ACCOUNT", "INCOME", accountId);
      break;
    case "EXPENSE":
      addPair("EXPENSE", "ACCOUNT", null, accountId);
      break;
    case "BORROW":
      addPair("ACCOUNT", "LIABILITY", accountId, null, null, personId);
      break;
    case "LEND":
      addPair("RECEIVABLE", "ACCOUNT", null, accountId, personId);
      break;
    case "DEBT_REPAYMENT":
      addPair("LIABILITY", "ACCOUNT", null, accountId, personId);
      break;
    case "RECEIVABLE_REPAYMENT":
      addPair("ACCOUNT", "RECEIVABLE", accountId, null, null, personId);
      break;
    case "TRANSFER":
      addPair("ACCOUNT", "ACCOUNT", input.toAccountId!, input.fromAccountId!);
      break;
  }

  await tx.ledgerEntry.createMany({ data: entries });

  if (type === "OPENING_BALANCE") {
    throw new Error("Opening balances are managed when creating an account.");
  }
  if (type === "BORROW" && fund) {
    await tx.fundMovement.create({ data: { transactionId: transaction.id, fundId: fund.id, amount, flow: "IN" } });
  }
  if ((type === "EXPENSE" || type === "DEBT_REPAYMENT") && fund) {
    const inbound = await tx.fundMovement.aggregate({
      where: { fundId: fund.id, flow: "IN" },
      _sum: { amount: true }
    });
    const outbound = await tx.fundMovement.aggregate({
      where: { fundId: fund.id, flow: "OUT" },
      _sum: { amount: true }
    });
    const available = (inbound._sum.amount ?? 0) - (outbound._sum.amount ?? 0);
    if (available < amount) throw new Error("This fund does not have enough unspent balance.");
    await tx.fundMovement.create({ data: { transactionId: transaction.id, fundId: fund.id, amount, flow: "OUT" } });
  }
  return transaction;
}

export async function assertPersonBalances(tx: Tx, personIds: (string | null)[]) {
  for (const personId of new Set(personIds.filter((value): value is string => Boolean(value)))) {
    const [liability, receivable] = await Promise.all([
      tx.ledgerEntry.aggregate({ where: { personId, code: "LIABILITY" }, _sum: { debit: true, credit: true } }),
      tx.ledgerEntry.aggregate({ where: { personId, code: "RECEIVABLE" }, _sum: { debit: true, credit: true } })
    ]);
    if ((liability._sum.debit ?? 0) > (liability._sum.credit ?? 0)) {
      throw new Error("This change would make the person's debt balance negative.");
    }
    if ((receivable._sum.credit ?? 0) > (receivable._sum.debit ?? 0)) {
      throw new Error("This change would make the person's receivable balance negative.");
    }
  }
}

export async function assertFundBalances(tx: Tx, fundIds: (string | null)[]) {
  for (const fundId of new Set(fundIds.filter((value): value is string => Boolean(value)))) {
    const [inbound, outbound] = await Promise.all([
      tx.fundMovement.aggregate({ where: { fundId, flow: "IN" }, _sum: { amount: true } }),
      tx.fundMovement.aggregate({ where: { fundId, flow: "OUT" }, _sum: { amount: true } })
    ]);
    if ((outbound._sum.amount ?? 0) > (inbound._sum.amount ?? 0)) {
      throw new Error("This change would make the fund balance negative.");
    }
  }
}
