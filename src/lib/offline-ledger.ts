export type AccountType = "CASH" | "BANK" | "MOBILE_WALLET" | "SAVINGS" | "CUSTOM";
export type TransactionType =
  | "OPENING_BALANCE"
  | "BALANCE_ADJUSTMENT"
  | "INCOME"
  | "EXPENSE"
  | "BORROW"
  | "LEND"
  | "DEBT_REPAYMENT"
  | "RECEIVABLE_REPAYMENT"
  | "TRANSFER";

export interface StoredAccount {
  id: string;
  name: string;
  type: AccountType;
  currency: string;
  createdAt: string;
}

export interface StoredCategory {
  id: string;
  name: string;
  type: "INCOME" | "EXPENSE";
  isDefault: boolean;
}

export interface StoredPerson {
  id: string;
  name: string;
}

export interface StoredFund {
  id: string;
  name: string;
  createdAt: string;
}

export interface StoredTransaction {
  id: string;
  type: TransactionType;
  amount: number;
  occurredAt: string;
  description: string;
  accountId: string | null;
  fromAccountId: string | null;
  toAccountId: string | null;
  categoryId: string | null;
  personId: string | null;
  fundId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface StoredLedgerEntry {
  id: string;
  transactionId: string;
  accountId: string | null;
  personId: string | null;
  code: string;
  debit: number;
  credit: number;
  createdAt: string;
}

export interface StoredFundMovement {
  id: string;
  transactionId: string;
  fundId: string;
  amount: number;
  flow: "IN" | "OUT";
  createdAt: string;
}

export interface StoredAuditLog {
  id: string;
  transactionId: string | null;
  action: string;
  before: string | null;
  after: string | null;
  createdAt: string;
}

export interface LedgerDatabase {
  version: 1;
  accounts: StoredAccount[];
  categories: StoredCategory[];
  people: StoredPerson[];
  funds: StoredFund[];
  transactions: StoredTransaction[];
  ledgerEntries: StoredLedgerEntry[];
  fundMovements: StoredFundMovement[];
  auditLogs: StoredAuditLog[];
}

export interface LedgerStorage {
  load(): Promise<LedgerDatabase | null>;
  save(db: LedgerDatabase): Promise<void>;
}

const STORAGE_KEY = "ledger_offline_db_v1";
const IDB_NAME = "ledger_offline_store";
const IDB_STORE = "state";
const IDB_KEY = "db_v1";

const DEFAULT_CATEGORIES: Array<{ name: string; type: "INCOME" | "EXPENSE" }> = [
  { name: "Salary", type: "INCOME" },
  { name: "Freelance / Client Projects", type: "INCOME" },
  { name: "Business Income", type: "INCOME" },
  { name: "Tuition", type: "INCOME" },
  { name: "Personal Income", type: "INCOME" },
  { name: "Other Income", type: "INCOME" },
  { name: "Food", type: "EXPENSE" },
  { name: "Accommodation / Rent", type: "EXPENSE" },
  { name: "Internet", type: "EXPENSE" },
  { name: "Transportation", type: "EXPENSE" },
  { name: "Subscription / AI Tools", type: "EXPENSE" },
  { name: "Shopping", type: "EXPENSE" },
  { name: "Education", type: "EXPENSE" },
  { name: "Family", type: "EXPENSE" },
  { name: "Bills", type: "EXPENSE" },
  { name: "Healthcare", type: "EXPENSE" },
  { name: "Business Expenses", type: "EXPENSE" },
  { name: "Other", type: "EXPENSE" }
];

const TYPE_LABELS: Record<TransactionType, string> = {
  OPENING_BALANCE: "Opening balance",
  BALANCE_ADJUSTMENT: "Other deposit (not income)",
  INCOME: "Income",
  EXPENSE: "Expense",
  BORROW: "Borrow",
  LEND: "Lend",
  DEBT_REPAYMENT: "Debt repayment",
  RECEIVABLE_REPAYMENT: "Lent money returned",
  TRANSFER: "Transfer"
};

function makeId() {
  if (typeof crypto !== "undefined" && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID();
  }
  return `id_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 10)}`;
}

function createInitialDb(): LedgerDatabase {
  return {
    version: 1,
    accounts: [],
    categories: DEFAULT_CATEGORIES.map((category, index) => ({
      id: `cat_default_${index + 1}`,
      name: category.name,
      type: category.type,
      isDefault: true
    })),
    people: [],
    funds: [],
    transactions: [],
    ledgerEntries: [],
    fundMovements: [],
    auditLogs: []
  };
}

function cloneDb(db: LedgerDatabase): LedgerDatabase {
  return JSON.parse(JSON.stringify(db)) as LedgerDatabase;
}

function openIdb(): Promise<IDBDatabase | null> {
  if (typeof indexedDB === "undefined") return Promise.resolve(null);
  return new Promise((resolve) => {
    try {
      const req = indexedDB.open(IDB_NAME, 1);
      req.onupgradeneeded = () => {
        if (!req.result.objectStoreNames.contains(IDB_STORE)) {
          req.result.createObjectStore(IDB_STORE);
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => resolve(null);
    } catch {
      resolve(null);
    }
  });
}

async function readFromIdb(): Promise<LedgerDatabase | null> {
  const idb = await openIdb();
  if (!idb) return null;
  return new Promise((resolve) => {
    try {
      const tx = idb.transaction(IDB_STORE, "readonly");
      const req = tx.objectStore(IDB_STORE).get(IDB_KEY);
      req.onsuccess = () => resolve((req.result as LedgerDatabase | undefined) ?? null);
      req.onerror = () => resolve(null);
    } catch {
      resolve(null);
    } finally {
      idb.close();
    }
  });
}

async function writeToIdb(db: LedgerDatabase): Promise<void> {
  const idb = await openIdb();
  if (!idb) return;
  await new Promise<void>((resolve) => {
    try {
      const tx = idb.transaction(IDB_STORE, "readwrite");
      tx.objectStore(IDB_STORE).put(db, IDB_KEY);
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    } catch {
      resolve();
    } finally {
      idb.close();
    }
  });
}

export function createBrowserLedgerStorage(): LedgerStorage {
  if (typeof navigator !== "undefined" && navigator.storage?.persist) {
    void navigator.storage.persist().catch(() => {});
  }
  return {
    async load() {
      const fromIdb = await readFromIdb();
      if (fromIdb) return fromIdb;
      if (typeof localStorage !== "undefined") {
        const raw = localStorage.getItem(STORAGE_KEY);
        if (raw) {
          try {
            return JSON.parse(raw) as LedgerDatabase;
          } catch {
            return null;
          }
        }
      }
      return null;
    },
    async save(db) {
      if (typeof localStorage !== "undefined") {
        try {
          localStorage.setItem(STORAGE_KEY, JSON.stringify(db));
        } catch {
          // Ignore quota error if IDB succeeds
        }
      }
      await writeToIdb(db);
    }
  };
}

export function createMemoryLedgerStorage(initial?: LedgerDatabase): LedgerStorage {
  let state: LedgerDatabase | null = initial ? cloneDb(initial) : null;
  return {
    async load() {
      return state ? cloneDb(state) : null;
    },
    async save(db) {
      state = cloneDb(db);
    }
  };
}

function toMinorUnits(rawValue: unknown, allowZero = false): number {
  const value = typeof rawValue === "number" ? String(rawValue) : typeof rawValue === "string" ? rawValue.trim() : "";
  if (!/^\d{1,9}(\.\d{1,2})?$/.test(value)) {
    throw new Error("Enter a valid positive amount (digits and up to 2 decimal places, e.g. 250 or 250.50).");
  }
  const [whole, fraction = ""] = value.split(".");
  const minor = Number(whole) * 100 + Number(fraction.padEnd(2, "0"));
  if (!Number.isSafeInteger(minor) || minor < 0 || (!allowZero && minor === 0)) {
    throw new Error(allowZero ? "Amount cannot be negative." : "Amount must be greater than zero.");
  }
  return minor;
}

function localDateStart(value: string): Date {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) throw new Error("Date must use YYYY-MM-DD.");
  const [, year, month, day] = match;
  const calendarDate = new Date(Date.UTC(Number(year), Number(month) - 1, Number(day)));
  if (calendarDate.getUTCFullYear() !== Number(year) || calendarDate.getUTCMonth() !== Number(month) - 1 || calendarDate.getUTCDate() !== Number(day)) {
    throw new Error("Invalid date.");
  }
  const date = new Date(`${value.trim()}T00:00:00+06:00`);
  if (Number.isNaN(date.getTime())) throw new Error("Invalid date.");
  return date;
}

function formatDhakaDate(isoOrDate: string | Date): string {
  const date = typeof isoOrDate === "string" ? new Date(isoOrDate) : isoOrDate;
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(date);
}

function pickDefaultAccount(accounts: StoredAccount[]): StoredAccount | null {
  return (
    accounts.find((account) => account.name === "Cash in Hand") ??
    accounts.find((account) => account.type === "CASH") ??
    accounts[0] ??
    null
  );
}

const VALID_ACCOUNT_TYPES = new Set<AccountType>(["CASH", "BANK", "MOBILE_WALLET", "SAVINGS", "CUSTOM"]);
const VALID_TX_TYPES = new Set<TransactionType>([
  "BALANCE_ADJUSTMENT",
  "INCOME",
  "EXPENSE",
  "BORROW",
  "LEND",
  "DEBT_REPAYMENT",
  "RECEIVABLE_REPAYMENT",
  "TRANSFER"
]);

export class OfflineLedgerEngine {
  private storage: LedgerStorage;
  private queue: Promise<unknown> = Promise.resolve();

  constructor(storage: LedgerStorage) {
    this.storage = storage;
  }

  private async runExclusive<T>(fn: (db: LedgerDatabase) => Promise<T> | T, persist = false): Promise<T> {
    const task = this.queue.then(async () => {
      const loaded = await this.storage.load();
      const db = loaded ? cloneDb(loaded) : createInitialDb();
      if (!loaded) {
        this.ensureDefaultAccountInDb(db);
        await this.storage.save(db);
      }
      const result = await fn(db);
      if (persist) {
        await this.storage.save(db);
      }
      return result;
    });
    this.queue = task.catch(() => {});
    return task;
  }

  private ensureDefaultAccountInDb(db: LedgerDatabase): { account: StoredAccount; created: boolean } {
    const sorted = [...db.accounts].sort((a, b) => a.createdAt.localeCompare(b.createdAt));
    const existing = pickDefaultAccount(sorted);
    if (existing) return { account: existing, created: false };
    const created: StoredAccount = {
      id: makeId(),
      name: "Cash in Hand",
      type: "CASH",
      currency: "BDT",
      createdAt: new Date().toISOString()
    };
    db.accounts.push(created);
    return { account: created, created: true };
  }

  private hydrateTransaction(db: LedgerDatabase, tx: StoredTransaction) {
    return {
      ...tx,
      account: tx.accountId ? db.accounts.find((a) => a.id === tx.accountId) ?? null : null,
      fromAccount: tx.fromAccountId ? db.accounts.find((a) => a.id === tx.fromAccountId) ?? null : null,
      toAccount: tx.toAccountId ? db.accounts.find((a) => a.id === tx.toAccountId) ?? null : null,
      category: tx.categoryId ? db.categories.find((c) => c.id === tx.categoryId) ?? null : null,
      person: tx.personId ? db.people.find((p) => p.id === tx.personId) ?? null : null,
      fund: tx.fundId ? db.funds.find((f) => f.id === tx.fundId) ?? null : null
    };
  }

  private accountBalance(db: LedgerDatabase, accountId: string): number {
    return db.ledgerEntries
      .filter((entry) => entry.accountId === accountId)
      .reduce((sum, entry) => sum + entry.debit - entry.credit, 0);
  }

  private writeTransactionInDb(db: LedgerDatabase, rawInput: Record<string, unknown>, id?: string): StoredTransaction {
    const type = String(rawInput.type ?? "") as TransactionType;
    if (type === "OPENING_BALANCE") {
      throw new Error("Opening balances cannot be edited directly. Use Other deposit (not income) for adjustments.");
    }
    if (!VALID_TX_TYPES.has(type)) {
      throw new Error("Select a valid transaction type.");
    }
    const amount = toMinorUnits(rawInput.amount);
    const occurredAtStr = typeof rawInput.occurredAt === "string" ? rawInput.occurredAt.trim() : "";
    if (!occurredAtStr) throw new Error("Select a date.");
    const occurredAt = localDateStart(occurredAtStr).toISOString();
    const description = typeof rawInput.description === "string" ? rawInput.description.trim() : "";
    if (!description) throw new Error("Enter a description.");
    if (description.length > 240) throw new Error("Description must be 240 characters or fewer.");

    let personId: string | null = null;
    if (["BORROW", "LEND", "DEBT_REPAYMENT", "RECEIVABLE_REPAYMENT"].includes(type)) {
      const personName = typeof rawInput.personName === "string" ? rawInput.personName.trim() : "";
      if (!personName) throw new Error("Enter the person's name.");
      let person = db.people.find((p) => p.name === personName);
      if (!person) {
        person = { id: makeId(), name: personName };
        db.people.push(person);
      }
      personId = person.id;
    }

    let fundId: string | null = null;
    if (["BORROW", "EXPENSE", "DEBT_REPAYMENT"].includes(type)) {
      const fundName = typeof rawInput.fundName === "string" ? rawInput.fundName.trim() : "";
      const inputFundId = typeof rawInput.fundId === "string" ? rawInput.fundId.trim() : "";
      if (fundName) {
        let fund = db.funds.find((f) => f.name === fundName);
        if (!fund) {
          fund = { id: makeId(), name: fundName, createdAt: new Date().toISOString() };
          db.funds.push(fund);
        }
        fundId = fund.id;
      } else if (inputFundId) {
        const fund = db.funds.find((f) => f.id === inputFundId);
        if (!fund) throw new Error("Selected fund was not found.");
        fundId = fund.id;
      }
    }

    let accountId: string | null = typeof rawInput.accountId === "string" ? rawInput.accountId.trim() || null : null;
    let fromAccountId: string | null = typeof rawInput.fromAccountId === "string" ? rawInput.fromAccountId.trim() || null : null;
    let toAccountId: string | null = typeof rawInput.toAccountId === "string" ? rawInput.toAccountId.trim() || null : null;

    if (type === "TRANSFER") {
      if (!fromAccountId || !toAccountId || fromAccountId === toAccountId) {
        throw new Error("Choose two different accounts for a transfer.");
      }
      const fromAcc = db.accounts.find((a) => a.id === fromAccountId);
      const toAcc = db.accounts.find((a) => a.id === toAccountId);
      if (!fromAcc || !toAcc) {
        throw new Error("Choose valid source and destination accounts for a transfer.");
      }
      accountId = null;
    } else {
      fromAccountId = null;
      toAccountId = null;
      if (accountId) {
        const found = db.accounts.find((a) => a.id === accountId);
        if (!found) throw new Error("Selected account was not found.");
      } else {
        accountId = this.ensureDefaultAccountInDb(db).account.id;
      }
    }

    const usesCategory = type === "INCOME" || type === "EXPENSE";
    const categoryId = usesCategory && typeof rawInput.categoryId === "string" ? rawInput.categoryId.trim() || null : null;
    if (usesCategory && !categoryId) throw new Error("Select a category.");
    if (categoryId) {
      const category = db.categories.find((c) => c.id === categoryId);
      if (!category || category.type !== (type === "INCOME" ? "INCOME" : "EXPENSE")) {
        throw new Error("The selected category does not match this transaction.");
      }
    }

    if (type === "BORROW" && !fundId) {
      throw new Error("Name the borrowed fund so its unspent balance can be tracked.");
    }

    if (type === "DEBT_REPAYMENT" || type === "RECEIVABLE_REPAYMENT") {
      const code = type === "DEBT_REPAYMENT" ? "LIABILITY" : "RECEIVABLE";
      const entries = db.ledgerEntries.filter((e) => e.personId === personId && e.code === code);
      const debit = entries.reduce((sum, e) => sum + e.debit, 0);
      const credit = entries.reduce((sum, e) => sum + e.credit, 0);
      const outstanding = type === "DEBT_REPAYMENT" ? credit - debit : debit - credit;
      if (outstanding < amount) {
        throw new Error("Repayment cannot exceed the outstanding balance.");
      }
    }

    const now = new Date().toISOString();
    let transaction: StoredTransaction;
    if (id) {
      const idx = db.transactions.findIndex((t) => t.id === id);
      if (idx === -1) throw new Error("Transaction not found.");
      transaction = {
        ...db.transactions[idx],
        type,
        amount,
        occurredAt,
        description,
        accountId,
        fromAccountId,
        toAccountId,
        categoryId,
        personId,
        fundId,
        updatedAt: now
      };
      db.transactions[idx] = transaction;
    } else {
      transaction = {
        id: makeId(),
        type,
        amount,
        occurredAt,
        description,
        accountId,
        fromAccountId,
        toAccountId,
        categoryId,
        personId,
        fundId,
        createdAt: now,
        updatedAt: now
      };
      db.transactions.push(transaction);
    }

    const addPair = (
      debitCode: string,
      creditCode: string,
      debitAccountId: string | null = null,
      creditAccountId: string | null = null,
      debitPersonId: string | null = null,
      creditPersonId: string | null = null
    ) => {
      db.ledgerEntries.push(
        { id: makeId(), transactionId: transaction.id, code: debitCode, debit: amount, credit: 0, accountId: debitAccountId, personId: debitPersonId, createdAt: now },
        { id: makeId(), transactionId: transaction.id, code: creditCode, debit: 0, credit: amount, accountId: creditAccountId, personId: creditPersonId, createdAt: now }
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
        addPair("ACCOUNT", "ACCOUNT", toAccountId, fromAccountId);
        break;
    }

    if (type === "BORROW" && fundId) {
      db.fundMovements.push({ id: makeId(), transactionId: transaction.id, fundId, amount, flow: "IN", createdAt: now });
    }
    if ((type === "EXPENSE" || type === "DEBT_REPAYMENT") && fundId) {
      const movements = db.fundMovements.filter((m) => m.fundId === fundId);
      const available = movements.reduce((sum, m) => sum + (m.flow === "IN" ? m.amount : -m.amount), 0);
      if (available < amount) throw new Error("This fund does not have enough unspent balance.");
      db.fundMovements.push({ id: makeId(), transactionId: transaction.id, fundId, amount, flow: "OUT", createdAt: now });
    }

    return transaction;
  }

  private assertPersonBalancesInDb(db: LedgerDatabase, personIds: Array<string | null>) {
    for (const personId of new Set(personIds.filter((v): v is string => Boolean(v)))) {
      const liabilities = db.ledgerEntries.filter((e) => e.personId === personId && e.code === "LIABILITY");
      const receivables = db.ledgerEntries.filter((e) => e.personId === personId && e.code === "RECEIVABLE");
      const liabDebit = liabilities.reduce((s, e) => s + e.debit, 0);
      const liabCredit = liabilities.reduce((s, e) => s + e.credit, 0);
      if (liabDebit > liabCredit) {
        throw new Error("This change would make the person's debt balance negative.");
      }
      const recDebit = receivables.reduce((s, e) => s + e.debit, 0);
      const recCredit = receivables.reduce((s, e) => s + e.credit, 0);
      if (recCredit > recDebit) {
        throw new Error("This change would make the person's receivable balance negative.");
      }
    }
  }

  private assertFundBalancesInDb(db: LedgerDatabase, fundIds: Array<string | null>) {
    for (const fundId of new Set(fundIds.filter((v): v is string => Boolean(v)))) {
      const movements = db.fundMovements.filter((m) => m.fundId === fundId);
      const inbound = movements.filter((m) => m.flow === "IN").reduce((s, m) => s + m.amount, 0);
      const outbound = movements.filter((m) => m.flow === "OUT").reduce((s, m) => s + m.amount, 0);
      if (outbound > inbound) {
        throw new Error("This change would make the fund balance negative.");
      }
    }
  }

  private filterTransactions(db: LedgerDatabase, params: URLSearchParams) {
    const fromStr = params.get("from") || "";
    const toStr = params.get("to") || "";
    const fromTime = fromStr ? localDateStart(fromStr).getTime() : null;
    const toTime = toStr ? localDateStart(toStr).getTime() + 86_400_000 - 1 : null;
    const type = params.get("type") || "";
    const accountId = params.get("accountId") || "";
    const categoryId = params.get("categoryId") || "";
    const personId = params.get("personId") || "";
    const fundId = params.get("fundId") || "";
    const search = (params.get("search") || "").trim().toLowerCase();

    return db.transactions
      .filter((tx) => {
        const t = new Date(tx.occurredAt).getTime();
        if (fromTime !== null && t < fromTime) return false;
        if (toTime !== null && t > toTime) return false;
        if (type && tx.type !== type) return false;
        if (categoryId && tx.categoryId !== categoryId) return false;
        if (personId && tx.personId !== personId) return false;
        if (fundId && tx.fundId !== fundId) return false;
        if (accountId && tx.accountId !== accountId && tx.fromAccountId !== accountId && tx.toAccountId !== accountId) return false;
        if (search) {
          const personName = tx.personId ? db.people.find((p) => p.id === tx.personId)?.name ?? "" : "";
          const fundName = tx.fundId ? db.funds.find((f) => f.id === tx.fundId)?.name ?? "" : "";
          const hay = `${tx.description} ${personName} ${fundName}`.toLowerCase();
          if (!hay.includes(search)) return false;
        }
        return true;
      })
      .sort((a, b) => {
        const diff = new Date(b.occurredAt).getTime() - new Date(a.occurredAt).getTime();
        return diff !== 0 ? diff : b.createdAt.localeCompare(a.createdAt);
      });
  }

  async buildCsv(params: URLSearchParams): Promise<string> {
    return this.runExclusive((db) => {
      const rows = this.filterTransactions(db, params).map((tx) => this.hydrateTransaction(db, tx));
      const quote = (value: string) => {
        const safe = /^[=+\-@]/.test(value.trimStart()) ? `'${value}` : value;
        return `"${safe.replaceAll('"', '""')}"`;
      };
      const lines = [
        ["Date", "Type", "Description", "Amount (BDT)", "Account", "Category", "Person", "Fund"].map(quote).join(","),
        ...rows.map((row) => [
          formatDhakaDate(row.occurredAt),
          TYPE_LABELS[row.type] ?? row.type.replaceAll("_", " "),
          row.description,
          (row.amount / 100).toFixed(2),
          row.account?.name ?? `${row.fromAccount?.name ?? ""} -> ${row.toAccount?.name ?? ""}`,
          row.category?.name ?? "",
          row.person?.name ?? "",
          row.fund?.name ?? ""
        ].map(quote).join(","))
      ];
      return lines.join("\r\n");
    });
  }

  async handleRequest<T>(url: string, init?: { method?: string; body?: string }): Promise<T> {
    const parsedUrl = new URL(url, "http://offline.local");
    const path = parsedUrl.pathname;
    const method = (init?.method ?? "GET").toUpperCase();
    const body = init?.body ? (JSON.parse(init.body) as Record<string, unknown>) : {};

    if (path === "/api/overview" && method === "GET") {
      return this.runExclusive((db) => {
        const { account: defaultAcc, created } = this.ensureDefaultAccountInDb(db);
        const todayDhaka = formatDhakaDate(new Date());
        const [year, month] = todayDhaka.split("-").map(Number);
        const monthStart = new Date(`${year}-${String(month).padStart(2, "0")}-01T00:00:00+06:00`).getTime();

        const accounts = [...db.accounts]
          .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
          .map((account) => ({ ...account, balance: this.accountBalance(db, account.id) }));

        const recent = db.transactions
          .filter((tx) => tx.type !== "OPENING_BALANCE")
          .sort((a, b) => {
            const diff = new Date(b.occurredAt).getTime() - new Date(a.occurredAt).getTime();
            return diff !== 0 ? diff : b.createdAt.localeCompare(a.createdAt);
          })
          .slice(0, 10)
          .map((tx) => this.hydrateTransaction(db, tx));

        const categories = [...db.categories].sort((a, b) => a.type.localeCompare(b.type) || a.name.localeCompare(b.name));

        const sums: Record<string, number> = {};
        let monthlyIncome = 0;
        let monthlyExpenses = 0;
        const expenseCatMap = new Map<string, number>();

        for (const tx of db.transactions) {
          sums[tx.type] = (sums[tx.type] ?? 0) + tx.amount;
          const time = new Date(tx.occurredAt).getTime();
          if (time >= monthStart) {
            if (tx.type === "INCOME") monthlyIncome += tx.amount;
            if (tx.type === "EXPENSE") monthlyExpenses += tx.amount;
          }
          if (tx.type === "EXPENSE" && tx.categoryId) {
            expenseCatMap.set(tx.categoryId, (expenseCatMap.get(tx.categoryId) ?? 0) + tx.amount);
          }
        }

        const dailySpending = Array.from({ length: 7 }, (_, index) => {
          const date = new Date(new Date(`${todayDhaka}T00:00:00+06:00`).getTime() - (6 - index) * 86_400_000);
          const key = formatDhakaDate(date);
          const amount = db.transactions
            .filter((row) => row.type === "EXPENSE" && formatDhakaDate(row.occurredAt) === key)
            .reduce((sum, row) => sum + row.amount, 0);
          return { day: date.toLocaleDateString("en", { weekday: "short", timeZone: "Asia/Dhaka" }), amount };
        });

        const totalBalance = accounts.reduce((sum, acc) => sum + acc.balance, 0);
        const cashBalance = accounts.filter((a) => a.type === "CASH").reduce((sum, a) => sum + a.balance, 0);
        const bankBalance = accounts.filter((a) => a.type === "BANK").reduce((sum, a) => sum + a.balance, 0);

        const outstandingDebt = db.ledgerEntries
          .filter((e) => e.code === "LIABILITY" && e.personId)
          .reduce((sum, e) => sum + e.credit - e.debit, 0);
        const outstandingReceivables = db.ledgerEntries
          .filter((e) => e.code === "RECEIVABLE" && e.personId)
          .reduce((sum, e) => sum + e.debit - e.credit, 0);

        const people = [...db.people]
          .sort((a, b) => a.name.localeCompare(b.name))
          .map((person) => {
            const debtEntries = db.ledgerEntries.filter((e) => e.personId === person.id && e.code === "LIABILITY");
            const recEntries = db.ledgerEntries.filter((e) => e.personId === person.id && e.code === "RECEIVABLE");
            return {
              ...person,
              borrowed: debtEntries.reduce((s, e) => s + e.credit, 0),
              debtRepaid: debtEntries.reduce((s, e) => s + e.debit, 0),
              lent: recEntries.reduce((s, e) => s + e.debit, 0),
              lentReturned: recEntries.reduce((s, e) => s + e.credit, 0)
            };
          });

        const funds = [...db.funds]
          .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
          .map((fund) => ({
            ...fund,
            balance: db.fundMovements
              .filter((m) => m.fundId === fund.id)
              .reduce((sum, m) => sum + (m.flow === "IN" ? m.amount : -m.amount), 0)
          }));

        if (created) {
          void this.storage.save(db);
        }

        return {
          defaultAccountId: defaultAcc.id,
          accounts,
          transactions: recent,
          categories,
          people,
          dailySpending,
          expenseCategories: Array.from(expenseCatMap.entries()).map(([catId, amount]) => ({
            name: db.categories.find((c) => c.id === catId)?.name ?? "Other",
            amount
          })),
          funds,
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
            monthlySavings: monthlyIncome - monthlyExpenses,
            netWorth: totalBalance + outstandingReceivables - outstandingDebt,
            monthlyIncome,
            monthlyExpenses
          }
        } as T;
      });
    }

    if (path === "/api/accounts" && method === "GET") {
      return this.runExclusive((db) => {
        const { created } = this.ensureDefaultAccountInDb(db);
        if (created) void this.storage.save(db);
        return [...db.accounts]
          .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
          .map((account) => ({ ...account, balance: this.accountBalance(db, account.id) })) as T;
      });
    }

    if (path === "/api/accounts" && method === "POST") {
      return this.runExclusive((db) => {
        const name = typeof body.name === "string" ? body.name.trim() : "";
        if (!name || name.length > 80) throw new Error("Enter an account name.");
        const type = String(body.type ?? "") as AccountType;
        if (!VALID_ACCOUNT_TYPES.has(type)) throw new Error("Select a valid account type.");
        const rawOpening = body.openingBalance === undefined || body.openingBalance === null || String(body.openingBalance).trim() === ""
          ? "0"
          : String(body.openingBalance).trim();
        const openingBalance = toMinorUnits(rawOpening, true);
        const now = new Date().toISOString();
        const account: StoredAccount = { id: makeId(), name, type, currency: "BDT", createdAt: now };
        db.accounts.push(account);
        if (openingBalance > 0) {
          const openingTx: StoredTransaction = {
            id: makeId(),
            type: "OPENING_BALANCE",
            amount: openingBalance,
            occurredAt: now,
            description: "Opening balance",
            accountId: account.id,
            fromAccountId: null,
            toAccountId: null,
            categoryId: null,
            personId: null,
            fundId: null,
            createdAt: now,
            updatedAt: now
          };
          db.transactions.push(openingTx);
          db.ledgerEntries.push(
            { id: makeId(), transactionId: openingTx.id, accountId: account.id, personId: null, code: "ACCOUNT", debit: openingBalance, credit: 0, createdAt: now },
            { id: makeId(), transactionId: openingTx.id, accountId: null, personId: null, code: "EQUITY", debit: 0, credit: openingBalance, createdAt: now }
          );
        }
        return account as T;
      }, true);
    }

    if (path.startsWith("/api/accounts/") && method === "PATCH") {
      const id = path.slice("/api/accounts/".length);
      return this.runExclusive((db) => {
        const name = typeof body.name === "string" ? body.name.trim() : "";
        if (!name || name.length > 80) throw new Error("Enter an account name.");
        const type = String(body.type ?? "") as AccountType;
        if (!VALID_ACCOUNT_TYPES.has(type)) throw new Error("Select a valid account type.");
        const account = db.accounts.find((a) => a.id === id);
        if (!account) throw new Error("Account not found.");
        account.name = name;
        account.type = type;
        return account as T;
      }, true);
    }

    if (path.startsWith("/api/accounts/") && method === "DELETE") {
      const id = path.slice("/api/accounts/".length);
      return this.runExclusive((db) => {
        const idx = db.accounts.findIndex((a) => a.id === id);
        if (idx === -1) throw new Error("Account not found.");
        const hasEntries = db.ledgerEntries.some((e) => e.accountId === id);
        const usedInTransfer = db.transactions.some((t) => t.fromAccountId === id || t.toAccountId === id);
        if (hasEntries || usedInTransfer) {
          throw new Error("This account has ledger history and cannot be deleted. Rename it or create an adjustment instead.");
        }
        db.accounts.splice(idx, 1);
        return { ok: true } as T;
      }, true);
    }

    if (path === "/api/categories" && method === "GET") {
      return this.runExclusive((db) => (
        [...db.categories].sort((a, b) => a.type.localeCompare(b.type) || a.name.localeCompare(b.name)) as T
      ));
    }

    if (path === "/api/categories" && method === "POST") {
      return this.runExclusive((db) => {
        const name = typeof body.name === "string" ? body.name.trim() : "";
        if (!name || name.length > 80) throw new Error("Enter a category name.");
        const type = body.type === "INCOME" ? "INCOME" : body.type === "EXPENSE" ? "EXPENSE" : null;
        if (!type) throw new Error("Select Income or Expense.");
        if (db.categories.some((c) => c.name.toLowerCase() === name.toLowerCase())) {
          throw new Error("A category with that name already exists.");
        }
        const category: StoredCategory = { id: makeId(), name, type, isDefault: false };
        db.categories.push(category);
        return category as T;
      }, true);
    }

    if (path.startsWith("/api/categories/") && method === "PATCH") {
      const id = path.slice("/api/categories/".length);
      return this.runExclusive((db) => {
        const category = db.categories.find((c) => c.id === id);
        if (!category) throw new Error("Category not found.");
        if (category.isDefault) throw new Error("Default categories cannot be edited.");
        const name = typeof body.name === "string" ? body.name.trim() : "";
        if (!name || name.length > 80) throw new Error("Enter a category name.");
        const type = body.type === "INCOME" ? "INCOME" : body.type === "EXPENSE" ? "EXPENSE" : null;
        if (!type) throw new Error("Select Income or Expense.");
        if (db.transactions.some((t) => t.categoryId === id && t.type !== type)) {
          throw new Error("A category used by transactions cannot change between income and expense.");
        }
        if (db.categories.some((c) => c.id !== id && c.name.toLowerCase() === name.toLowerCase())) {
          throw new Error("A category with that name already exists.");
        }
        category.name = name;
        category.type = type;
        return category as T;
      }, true);
    }

    if (path.startsWith("/api/categories/") && method === "DELETE") {
      const id = path.slice("/api/categories/".length);
      return this.runExclusive((db) => {
        const idx = db.categories.findIndex((c) => c.id === id);
        if (idx === -1) throw new Error("Category not found.");
        if (db.categories[idx].isDefault) throw new Error("Default categories cannot be deleted.");
        if (db.transactions.some((t) => t.categoryId === id)) {
          throw new Error("This category is used by transactions and cannot be deleted.");
        }
        db.categories.splice(idx, 1);
        return { ok: true } as T;
      }, true);
    }

    if (path === "/api/transactions" && method === "GET") {
      return this.runExclusive((db) => (
        this.filterTransactions(db, parsedUrl.searchParams).map((tx) => this.hydrateTransaction(db, tx)) as T
      ));
    }

    if (path === "/api/transactions" && method === "POST") {
      return this.runExclusive((db) => this.writeTransactionInDb(db, body) as T, true);
    }

    if (path === "/api/transactions" && method === "PATCH") {
      return this.runExclusive((db) => {
        const id = typeof body.id === "string" ? body.id.trim() : "";
        if (!id) throw new Error("Transaction ID is required.");
        const previous = db.transactions.find((t) => t.id === id);
        if (!previous) throw new Error("Transaction not found.");
        if (previous.type === "OPENING_BALANCE") {
          throw new Error("Opening balances cannot be edited directly. Use Other deposit (not income) for adjustments.");
        }
        const prevSnapshot = {
          ...previous,
          entries: db.ledgerEntries.filter((e) => e.transactionId === id),
          fundMovements: db.fundMovements.filter((m) => m.transactionId === id)
        };
        db.auditLogs.push({
          id: makeId(),
          transactionId: id,
          action: "EDIT",
          before: JSON.stringify(prevSnapshot),
          after: JSON.stringify(body),
          createdAt: new Date().toISOString()
        });
        db.ledgerEntries = db.ledgerEntries.filter((e) => e.transactionId !== id);
        db.fundMovements = db.fundMovements.filter((m) => m.transactionId !== id);
        const saved = this.writeTransactionInDb(db, body, id);
        this.assertPersonBalancesInDb(db, [previous.personId, saved.personId]);
        this.assertFundBalancesInDb(db, [previous.fundId, saved.fundId]);
        return saved as T;
      }, true);
    }

    if (path === "/api/transactions" && method === "DELETE") {
      return this.runExclusive((db) => {
        const id = typeof body.id === "string" ? body.id.trim() : "";
        if (!id) throw new Error("Transaction ID is required.");
        const idx = db.transactions.findIndex((t) => t.id === id);
        if (idx === -1) throw new Error("Transaction not found.");
        const previous = db.transactions[idx];
        const prevSnapshot = {
          ...previous,
          entries: db.ledgerEntries.filter((e) => e.transactionId === id),
          fundMovements: db.fundMovements.filter((m) => m.transactionId === id)
        };
        db.auditLogs.push({
          id: makeId(),
          transactionId: null,
          action: "DELETE",
          before: JSON.stringify(prevSnapshot),
          after: null,
          createdAt: new Date().toISOString()
        });
        db.transactions.splice(idx, 1);
        db.ledgerEntries = db.ledgerEntries.filter((e) => e.transactionId !== id);
        db.fundMovements = db.fundMovements.filter((m) => m.transactionId !== id);
        this.assertPersonBalancesInDb(db, [previous.personId]);
        this.assertFundBalancesInDb(db, [previous.fundId]);
        return { ok: true } as T;
      }, true);
    }

    if (path === "/api/reports" && method === "GET") {
      return this.runExclusive((db) => {
        const fromStr = parsedUrl.searchParams.get("from") || "";
        const toStr = parsedUrl.searchParams.get("to") || "";
        if (!fromStr || !toStr) throw new Error("Select both start and end dates.");
        const start = localDateStart(fromStr).getTime();
        const end = localDateStart(toStr).getTime() + 86_400_000 - 1;
        if (end < start) throw new Error("The end date must be on or after the start date.");

        const accountId = parsedUrl.searchParams.get("accountId") || "";
        const categoryId = parsedUrl.searchParams.get("categoryId") || "";
        const personId = parsedUrl.searchParams.get("personId") || "";
        const fundId = parsedUrl.searchParams.get("fundId") || "";

        const transactions = db.transactions
          .filter((tx) => {
            const t = new Date(tx.occurredAt).getTime();
            if (t < start || t > end) return false;
            if (categoryId && tx.categoryId !== categoryId) return false;
            if (personId && tx.personId !== personId) return false;
            if (fundId && tx.fundId !== fundId) return false;
            if (accountId && tx.accountId !== accountId && tx.fromAccountId !== accountId && tx.toAccountId !== accountId) return false;
            return true;
          })
          .sort((a, b) => {
            const diff = new Date(a.occurredAt).getTime() - new Date(b.occurredAt).getTime();
            return diff !== 0 ? diff : a.createdAt.localeCompare(b.createdAt);
          })
          .map((tx) => this.hydrateTransaction(db, tx));

        const txTimeMap = new Map(db.transactions.map((t) => [t.id, new Date(t.occurredAt).getTime()]));
        let openingBalance = 0;
        let periodDelta = 0;
        let debtCredit = 0;
        let debtDebit = 0;
        let recDebit = 0;
        let recCredit = 0;

        for (const entry of db.ledgerEntries) {
          const txTime = txTimeMap.get(entry.transactionId);
          if (txTime === undefined) continue;
          const matchesAccount = accountId ? entry.accountId === accountId : entry.accountId !== null;
          if (matchesAccount) {
            if (txTime < start) openingBalance += entry.debit - entry.credit;
            else if (txTime <= end) periodDelta += entry.debit - entry.credit;
          }
          if (txTime <= end) {
            if (entry.code === "LIABILITY" && (!personId || entry.personId === personId)) {
              debtCredit += entry.credit;
              debtDebit += entry.debit;
            }
            if (entry.code === "RECEIVABLE" && (!personId || entry.personId === personId)) {
              recDebit += entry.debit;
              recCredit += entry.credit;
            }
          }
        }

        const closingBalance = openingBalance + periodDelta;
        const total = (txType: TransactionType) =>
          transactions.filter((row) => row.type === txType).reduce((sum, row) => sum + row.amount, 0);

        return {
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
            outstandingDebt: debtCredit - debtDebit,
            outstandingReceivables: recDebit - recCredit,
            savings: total("INCOME") - total("EXPENSE")
          }
        } as T;
      });
    }

    throw new Error(`Unsupported offline route: ${method} ${path}`);
  }
}

let browserEngine: OfflineLedgerEngine | null = null;

export function getBrowserOfflineEngine() {
  if (!browserEngine) {
    browserEngine = new OfflineLedgerEngine(createBrowserLedgerStorage());
  }
  return browserEngine;
}
