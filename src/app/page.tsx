"use client";

import { FormEvent, useCallback, useEffect, useMemo, useState } from "react";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { apiRequest as request, downloadCsvReport, isOfflineApkMode } from "../lib/client-api";

type Account = { id: string; name: string; type: string; balance: number };
type Category = { id: string; name: string; type: string; isDefault: boolean };
type Fund = { id: string; name: string; balance: number };
type Person = { id: string; name: string };
type PersonPosition = Person & { borrowed: number; debtRepaid: number; lent: number; lentReturned: number };
type Transaction = {
  id: string;
  type: string;
  amount: number;
  occurredAt: string;
  description: string;
  account?: Account | null;
  fromAccount?: Account | null;
  toAccount?: Account | null;
  category?: Category | null;
  person?: Person | null;
  fund?: Fund | null;
};
type Overview = {
  defaultAccountId?: string | null;
  accounts: Account[];
  transactions: Transaction[];
  categories: Category[];
  people: PersonPosition[];
  funds: Fund[];
  dailySpending: { day: string; amount: number }[];
  expenseCategories: { name: string; amount: number }[];
  summary: Record<string, number>;
};
type Report = {
  transactions: Transaction[];
  openingBalance: number;
  closingBalance: number;
  totals: Record<string, number>;
};
type ConfirmModalState = {
  title: string;
  message: string;
  confirmLabel: string;
  onConfirm: () => Promise<void>;
};

const navItems = [
  { id: "Overview", label: "Overview", mobileLabel: "Overview", icon: "◫" },
  { id: "Transactions", label: "Transactions", mobileLabel: "Ledger", icon: "↕" },
  { id: "Accounts", label: "Accounts", mobileLabel: "Accounts", icon: "▣" },
  { id: "Reports", label: "Reports", mobileLabel: "Reports", icon: "▤" },
  { id: "Debts & funds", label: "Debts & funds", mobileLabel: "Debts", icon: "⇄" }
] as const;

const types = [
  ["EXPENSE", "Expense"],
  ["INCOME", "Income"],
  ["BALANCE_ADJUSTMENT", "Other deposit (not income)"],
  ["BORROW", "Borrow"],
  ["LEND", "Lend"],
  ["DEBT_REPAYMENT", "Debt repayment"],
  ["RECEIVABLE_REPAYMENT", "Lent money returned"],
  ["TRANSFER", "Transfer"]
] as const;

const typeLabels: Record<string, string> = {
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

const accountTypes = [
  ["CASH", "Cash"],
  ["BANK", "Bank"],
  ["MOBILE_WALLET", "Mobile wallet"],
  ["SAVINGS", "Savings"],
  ["CUSTOM", "Custom"]
] as const;

function formatTypeLabel(type: string) {
  return typeLabels[type] ?? type.replaceAll("_", " ");
}

function money(minor: number) {
  return `৳${new Intl.NumberFormat("en-BD", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(minor / 100)}`;
}

function today() {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(new Date());
}

export default function Home() {
  const [data, setData] = useState<Overview | null>(null);
  const [page, setPage] = useState("Overview");
  const [error, setError] = useState("");
  const [formError, setFormError] = useState("");
  const [statusMessage, setStatusMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [filter, setFilter] = useState("");
  const [ledger, setLedger] = useState<Transaction[]>([]);
  const [ledgerLoading, setLedgerLoading] = useState(false);
  const [ledgerReload, setLedgerReload] = useState(0);
  const [filters, setFilters] = useState({ from: "", to: "", type: "", accountId: "", categoryId: "", personId: "", fundId: "" });
  const [editing, setEditing] = useState<Transaction | null>(null);
  const [reportPreset, setActiveReportPreset] = useState<"day" | "week" | "month" | "year" | "custom">("month");
  const [report, setReport] = useState({ from: today().slice(0, 8) + "01", to: today() });
  const [reportData, setReportData] = useState<Report | null>(null);
  const [reportLoading, setReportLoading] = useState(false);
  const [reportFilters, setReportFilters] = useState({ accountId: "", categoryId: "", personId: "", fundId: "" });
  const [form, setForm] = useState({
    type: "EXPENSE", amount: "", occurredAt: today(), description: "", accountId: "",
    fromAccountId: "", toAccountId: "", categoryId: "", personName: "", fundName: "", fundId: ""
  });
  const [accountForm, setAccountForm] = useState({ name: "", type: "BANK", openingBalance: "" });
  const [categoryForm, setCategoryForm] = useState({ name: "", type: "EXPENSE" });

  // Modals replacing browser prompt/confirm for reliable desktop & Android WebView UX
  const [confirmModal, setConfirmModal] = useState<ConfirmModalState | null>(null);
  const [editingAccount, setEditingAccount] = useState<{ id: string; name: string; type: string } | null>(null);
  const [editingCategory, setEditingCategory] = useState<{ id: string; name: string; type: string } | null>(null);

  const defaultAccount = useMemo(() => {
    const accounts = data?.accounts ?? [];
    if (!accounts.length) return null;
    if (data?.defaultAccountId) {
      const matched = accounts.find((account) => account.id === data.defaultAccountId);
      if (matched) return matched;
    }
    return accounts.find((account) => account.name === "Cash in Hand")
      ?? accounts.find((account) => account.type === "CASH")
      ?? accounts[0];
  }, [data?.accounts, data?.defaultAccountId]);

  const refresh = useCallback(async () => {
    try {
      setError("");
      setData(await request<Overview>("/api/overview"));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not load your financial data.");
    }
  }, []);

  useEffect(() => { void refresh(); }, [refresh]);

  useEffect(() => {
    if (form.accountId || !defaultAccount) return;
    setForm((current) => current.accountId ? current : { ...current, accountId: defaultAccount.id });
  }, [defaultAccount, form.accountId]);

  useEffect(() => {
    if (page !== "Transactions") return;
    const controller = new AbortController();
    const params = new URLSearchParams();
    if (filter.trim()) params.set("search", filter.trim());
    Object.entries(filters).forEach(([key, value]) => { if (value) params.set(key, value); });
    const query = params.toString();
    setLedgerLoading(true);
    request<Transaction[]>(`/api/transactions${query ? `?${query}` : ""}`, { signal: controller.signal })
      .then((rows) => {
        setLedger(rows);
      })
      .catch((reason: unknown) => {
        if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : "Could not load transactions.");
      })
      .finally(() => {
        if (!controller.signal.aborted) setLedgerLoading(false);
      });
    return () => controller.abort();
  }, [page, filter, filters, ledgerReload]);

  const fetchReport = useCallback(async (range: { from: string; to: string }, activeFilters: typeof reportFilters) => {
    setReportLoading(true);
    setError("");
    try {
      const params = new URLSearchParams({ from: range.from, to: range.to });
      Object.entries(activeFilters).forEach(([key, value]) => { if (value) params.set(key, value); });
      setReportData(await request<Report>(`/api/reports?${params}`));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not load report.");
    } finally {
      setReportLoading(false);
    }
  }, []);

  useEffect(() => {
    if (page === "Reports") {
      void fetchReport(report, reportFilters);
    }
  }, [page, fetchReport, report, reportFilters]);

  const selectedType = form.type;
  const categories = useMemo(() => data?.categories.filter((category) =>
    category.type === (selectedType === "INCOME" ? "INCOME" : "EXPENSE")
  ) ?? [], [data?.categories, selectedType]);

  const hasActiveLedgerFilters = Boolean(filter.trim() || Object.values(filters).some(Boolean));

  function setField<K extends keyof typeof form>(key: K, value: (typeof form)[K]) {
    setFormError("");
    setForm((current) => ({ ...current, [key]: value }));
  }

  function handleTypeChange(nextType: string) {
    setFormError("");
    setForm((current) => ({
      ...current,
      type: nextType,
      categoryId: "",
      personName: ["BORROW", "LEND", "DEBT_REPAYMENT", "RECEIVABLE_REPAYMENT"].includes(nextType) ? current.personName : "",
      fundName: nextType === "BORROW" ? current.fundName : "",
      fundId: nextType === "EXPENSE" || nextType === "DEBT_REPAYMENT" ? current.fundId : "",
      accountId: nextType === "TRANSFER" ? current.accountId : (current.accountId || defaultAccount?.id || "")
    }));
  }

  function resetForm() {
    setEditing(null);
    setFormError("");
    setForm({
      type: "EXPENSE", amount: "", occurredAt: today(), description: "", accountId: defaultAccount?.id ?? "",
      fromAccountId: "", toAccountId: "", categoryId: "", personName: "", fundName: "", fundId: ""
    });
  }

  function clearLedgerFilters() {
    setFilter("");
    setFilters({ from: "", to: "", type: "", accountId: "", categoryId: "", personId: "", fundId: "" });
  }

  async function submitTransaction(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setFormError("");
    setStatusMessage("");
    try {
      const wasEditing = Boolean(editing);
      const payload = {
        ...form,
        id: editing?.id,
        accountId: form.type === "TRANSFER" ? null : (form.accountId || defaultAccount?.id || null)
      };
      await request("/api/transactions", {
        method: wasEditing ? "PATCH" : "POST",
        body: JSON.stringify(payload)
      });
      resetForm();
      await refresh();
      setLedgerReload((value) => value + 1);
      setStatusMessage(wasEditing ? "Transaction updated." : "Transaction saved.");
    } catch (reason) {
      const message = reason instanceof Error ? reason.message : "Could not save transaction.";
      setFormError(message);
      setError(message);
    } finally {
      setBusy(false);
    }
  }

  async function submitAccount(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setStatusMessage("");
    try {
      await request("/api/accounts", { method: "POST", body: JSON.stringify(accountForm) });
      setAccountForm({ name: "", type: "BANK", openingBalance: "" });
      await refresh();
      setStatusMessage("Account created.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not create account.");
    } finally {
      setBusy(false);
    }
  }

  function editTransaction(transaction: Transaction) {
    setFormError("");
    setStatusMessage("");
    setEditing(transaction);
    setForm({
      type: transaction.type,
      amount: (transaction.amount / 100).toFixed(2),
      occurredAt: new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(new Date(transaction.occurredAt)),
      description: transaction.description,
      accountId: transaction.account?.id ?? defaultAccount?.id ?? "",
      fromAccountId: transaction.fromAccount?.id ?? "",
      toAccountId: transaction.toAccount?.id ?? "",
      categoryId: transaction.category?.id ?? "",
      personName: transaction.person?.name ?? "",
      fundName: transaction.type === "BORROW" ? transaction.fund?.name ?? "" : "",
      fundId: transaction.type === "BORROW" ? "" : transaction.fund?.id ?? ""
    });
    setPage("Transactions");
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  function requestDeleteTransaction(id: string) {
    setConfirmModal({
      title: "Delete transaction?",
      message: "Its double-entry ledger records will be reversed and an audit entry will be preserved.",
      confirmLabel: "Delete transaction",
      onConfirm: async () => {
        setBusy(true);
        setError("");
        setStatusMessage("");
        try {
          await request("/api/transactions", { method: "DELETE", body: JSON.stringify({ id }) });
          if (editing?.id === id) resetForm();
          await refresh();
          setLedgerReload((value) => value + 1);
          setStatusMessage("Transaction deleted.");
        } catch (reason) {
          setError(reason instanceof Error ? reason.message : "Could not delete transaction.");
        } finally {
          setBusy(false);
        }
      }
    });
  }

  async function runReport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await fetchReport(report, reportFilters);
  }

  function applyReportPreset(preset: "day" | "week" | "month" | "year") {
    const [year, month, day] = today().split("-").map(Number);
    const current = new Date(Date.UTC(year, month - 1, day));
    const isoDate = (date: Date) => date.toISOString().slice(0, 10);
    let start = new Date(current);
    let end = new Date(current);
    if (preset === "week") {
      start.setUTCDate(current.getUTCDate() - ((current.getUTCDay() + 6) % 7));
      end.setUTCDate(start.getUTCDate() + 6);
    } else if (preset === "month") {
      start = new Date(Date.UTC(year, month - 1, 1));
      end = new Date(Date.UTC(year, month, 0));
    } else if (preset === "year") {
      start = new Date(Date.UTC(year, 0, 1));
      end = new Date(Date.UTC(year, 11, 31));
    }
    setActiveReportPreset(preset);
    setReport({ from: isoDate(start), to: isoDate(end) });
  }

  async function saveEditedAccount(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!editingAccount) return;
    setBusy(true);
    setError("");
    setStatusMessage("");
    try {
      await request(`/api/accounts/${editingAccount.id}`, {
        method: "PATCH",
        body: JSON.stringify({ name: editingAccount.name.trim(), type: editingAccount.type })
      });
      setEditingAccount(null);
      await refresh();
      setStatusMessage("Account updated.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not update account.");
    } finally {
      setBusy(false);
    }
  }

  function requestDeleteAccount(account: Account) {
    setConfirmModal({
      title: `Delete "${account.name}"?`,
      message: "Accounts with existing transactions or transfers cannot be deleted.",
      confirmLabel: "Delete account",
      onConfirm: async () => {
        setBusy(true);
        setError("");
        setStatusMessage("");
        try {
          await request(`/api/accounts/${account.id}`, { method: "DELETE" });
          await refresh();
          setStatusMessage("Account deleted.");
        } catch (reason) {
          setError(reason instanceof Error ? reason.message : "Could not delete account.");
        } finally {
          setBusy(false);
        }
      }
    });
  }

  async function submitCategory(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    setStatusMessage("");
    try {
      await request("/api/categories", { method: "POST", body: JSON.stringify(categoryForm) });
      setCategoryForm({ name: "", type: "EXPENSE" });
      await refresh();
      setStatusMessage("Category added.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not create category.");
    } finally {
      setBusy(false);
    }
  }

  async function saveEditedCategory(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!editingCategory) return;
    setBusy(true);
    setError("");
    setStatusMessage("");
    try {
      await request(`/api/categories/${editingCategory.id}`, {
        method: "PATCH",
        body: JSON.stringify({ name: editingCategory.name.trim(), type: editingCategory.type })
      });
      setEditingCategory(null);
      await refresh();
      setStatusMessage("Category updated.");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not update category.");
    } finally {
      setBusy(false);
    }
  }

  function requestDeleteCategory(category: Category) {
    setConfirmModal({
      title: `Delete "${category.name}"?`,
      message: "Categories already linked to transactions cannot be deleted.",
      confirmLabel: "Delete category",
      onConfirm: async () => {
        setBusy(true);
        setError("");
        setStatusMessage("");
        try {
          await request(`/api/categories/${category.id}`, { method: "DELETE" });
          await refresh();
          setStatusMessage("Category deleted.");
        } catch (reason) {
          setError(reason instanceof Error ? reason.message : "Could not delete category.");
        } finally {
          setBusy(false);
        }
      }
    });
  }

  function navigateTo(nextPage: string) {
    setPage(nextPage);
    setError("");
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  const summary = data?.summary;
  const offlineMode = isOfflineApkMode();

  return (
    <main className="shell">
      <aside className="sidebar">
        <div className="sidebar-header">
          <a className="brand" href="#" onClick={(event) => { event.preventDefault(); navigateTo("Overview"); }}>
            <span className="brand-mark">L</span>
            <span>ledger<span className="brand-dot">.</span><small>PERSONAL FINANCE</small></span>
          </a>
          <div className="mobile-header-meta">
            {!offlineMode && (
              <a
                className="mobile-apk-link"
                href="/api/apk"
                download="my-hisab-v1.5.5-release.apk"
                target="_blank"
                rel="noopener noreferrer"
              >
                ↓ My Hisab APK
              </a>
            )}
            <span className="mobile-status-pill"><span className="status-dot" />{offlineMode ? "Offline" : "Synced"}</span>
            <span className="mobile-date">{new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", timeZone: "Asia/Dhaka" }).format(new Date())}</span>
          </div>
        </div>
        <div className="nav-label">WORKSPACE</div>
        <nav aria-label="Primary navigation">
          {navItems.map((item) => (
            <button key={item.id} type="button" className={`nav-item ${page === item.id ? "active" : ""}`} onClick={() => navigateTo(item.id)}>
              <span className="nav-icon">{item.icon}</span>{item.label}
            </button>
          ))}
        </nav>
        {!offlineMode && (
          <a
            className="apk-download-card"
            href="/api/apk"
            download="my-hisab-v1.5.5-release.apk"
            target="_blank"
            rel="noopener noreferrer"
          >
            <span>↓ My Hisab APK</span>
            <strong>v1.5.5 · Native Kotlin App</strong>
          </a>
        )}
        <div className="sidebar-note"><span className="status-dot" />{offlineMode ? "Offline ledger on device · v1.0.0" : "Your ledger is up to date"}</div>
        <div className="timezone">BDT · Asia/Dhaka</div>
      </aside>

      <section className="main">
        <header className="topbar">
          <div className="breadcrumb">Personal finance <span>/</span> {page}</div>
          <div className="top-actions">
            <span className="today">{new Intl.DateTimeFormat("en-BD", { dateStyle: "long", timeZone: "Asia/Dhaka" }).format(new Date())}</span>
            <div className="avatar">A</div>
          </div>
        </header>

        <div className="content">
          {error && <div className="notice" role="alert"><span>{error}</span><button type="button" onClick={() => setError("")} aria-label="Dismiss error">×</button></div>}
          {statusMessage && !error && <div className="notice notice-success" role="status"><span>{statusMessage}</span><button type="button" onClick={() => setStatusMessage("")} aria-label="Dismiss message">×</button></div>}

          {page === "Overview" && <OverviewPage data={data} onAdd={() => { navigateTo("Transactions"); resetForm(); }} onNavigate={navigateTo} />}

          {page === "Transactions" && <div className="page-grid">
            <section className="panel form-panel">
              <div className="panel-head">
                <div><p className="eyebrow">{editing ? "UPDATE ENTRY" : "QUICK ENTRY"}</p><h2>{editing ? "Edit transaction" : "Add transaction"}</h2></div>
                {editing && <button type="button" className="text-button" onClick={resetForm}>Cancel edit</button>}
              </div>
              {formError && <div className="notice form-error" role="alert"><span>{formError}</span><button type="button" onClick={() => setFormError("")} aria-label="Dismiss form error">×</button></div>}
              <form className="entry-form" onSubmit={submitTransaction}>
                <label>Transaction type
                  <select value={form.type} onChange={(event) => handleTypeChange(event.target.value)}>
                    {types.map(([value, label]) => <option value={value} key={value}>{label}</option>)}
                  </select>
                </label>
                <label>Amount (৳)
                  <input required inputMode="decimal" placeholder="0.00" value={form.amount} onChange={(event) => setField("amount", event.target.value)} />
                </label>
                <label>Date
                  <input required type="date" value={form.occurredAt} onChange={(event) => setField("occurredAt", event.target.value)} />
                </label>
                {form.type === "TRANSFER" ? <>
                  <label>From account
                    <select required value={form.fromAccountId} onChange={(event) => setField("fromAccountId", event.target.value)}>
                      <option value="">Select account</option>
                      {data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name} ({money(account.balance)})</option>)}
                    </select>
                  </label>
                  <label>To account
                    <select required value={form.toAccountId} onChange={(event) => setField("toAccountId", event.target.value)}>
                      <option value="">Select account</option>
                      {data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name} ({money(account.balance)})</option>)}
                    </select>
                  </label>
                  {(data?.accounts.length ?? 0) < 2 && <p className="form-hint full">Transfers require two different accounts. <button type="button" className="inline-link" onClick={() => navigateTo("Accounts")}>Manage accounts</button></p>}
                </> : (data?.accounts.length ?? 0) <= 1
                  ? <div className="account-choice">
                      <span>Account</span>
                      <strong>{defaultAccount?.name ?? "Cash in Hand"} · {money(defaultAccount?.balance ?? 0)}</strong>
                      <small>Default account used automatically · <button type="button" className="inline-link" onClick={() => navigateTo("Accounts")}>Manage accounts</button></small>
                    </div>
                  : <label>Account
                      <select value={form.accountId || defaultAccount?.id || ""} onChange={(event) => setField("accountId", event.target.value)}>
                        <option value="">Default ({defaultAccount?.name ?? "Cash in Hand"})</option>
                        {data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name} ({money(account.balance)})</option>)}
                      </select>
                    </label>}
                {form.type !== "TRANSFER" && (data?.accounts.length ?? 0) > 1 && (
                  <p className="form-hint full">Uses your default account ({defaultAccount?.name ?? "Cash in Hand"}) automatically if left unchanged. <button type="button" className="inline-link" onClick={() => navigateTo("Accounts")}>Manage accounts</button></p>
                )}
                {["INCOME", "EXPENSE"].includes(form.type) && <label>Category
                  <select required value={form.categoryId} onChange={(event) => setField("categoryId", event.target.value)}>
                    <option value="">Select category</option>
                    {categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
                  </select>
                </label>}
                {["BORROW", "LEND", "DEBT_REPAYMENT", "RECEIVABLE_REPAYMENT"].includes(form.type) && <label>Person
                  <input required list="people-suggestions" placeholder="Person's name" value={form.personName} onChange={(event) => setField("personName", event.target.value)} />
                </label>}
                {form.type === "BORROW" && <label>Loan fund name
                  <input required list="fund-suggestions" placeholder="e.g. Jasmine Loan Fund" value={form.fundName} onChange={(event) => setField("fundName", event.target.value)} />
                </label>}
                {form.type === "BALANCE_ADJUSTMENT" && <p className="form-hint full">Increases the account balance as an equity/balance adjustment without counting as income or expense. Do not use for borrowed money (use Borrow) or moving your own money (use Transfer).</p>}
                {["EXPENSE", "DEBT_REPAYMENT"].includes(form.type) && <label>Funding source (optional)
                  <select value={form.fundId} onChange={(event) => setField("fundId", event.target.value)}>
                    <option value="">Not tracked as a fund</option>
                    {data?.funds.map((fund) => <option key={fund.id} value={fund.id}>{fund.name} · {money(fund.balance)}</option>)}
                  </select>
                </label>}
                <label className="full">Description
                  <input required placeholder="What was this for?" value={form.description} onChange={(event) => setField("description", event.target.value)} />
                </label>
                <button className="primary-button full" disabled={busy || !data}>{busy ? "Saving…" : editing ? "Save changes" : "Add transaction"}</button>
              </form>
              <datalist id="people-suggestions">
                {data?.people.map((person) => <option key={person.id} value={person.name} />)}
              </datalist>
              <datalist id="fund-suggestions">
                {data?.funds.map((fund) => <option key={fund.id} value={fund.name} />)}
              </datalist>
            </section>

            <section className="panel ledger-panel">
              <div className="panel-head wrap-head">
                <div><p className="eyebrow">YOUR ACTIVITY</p><h2>Transaction ledger</h2></div>
                <input className="search" placeholder="Search description, person, fund…" value={filter} onChange={(event) => setFilter(event.target.value)} />
              </div>
              <div className="ledger-filters">
                <label className="filter-field"><span>From</span><input aria-label="From date" type="date" value={filters.from} onChange={(event) => setFilters({ ...filters, from: event.target.value })} /></label>
                <label className="filter-field"><span>To</span><input aria-label="To date" type="date" value={filters.to} onChange={(event) => setFilters({ ...filters, to: event.target.value })} /></label>
                <label className="filter-field"><span>Type</span><select aria-label="Transaction type" value={filters.type} onChange={(event) => setFilters({ ...filters, type: event.target.value })}><option value="">All types</option>{types.map(([value, label]) => <option value={value} key={value}>{label}</option>)}</select></label>
                <label className="filter-field"><span>Account</span><select aria-label="Account" value={filters.accountId} onChange={(event) => setFilters({ ...filters, accountId: event.target.value })}><option value="">All accounts</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select></label>
                <label className="filter-field"><span>Category</span><select aria-label="Category" value={filters.categoryId} onChange={(event) => setFilters({ ...filters, categoryId: event.target.value })}><option value="">All categories</option>{data?.categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>
                <label className="filter-field"><span>Person</span><select aria-label="Person" value={filters.personId} onChange={(event) => setFilters({ ...filters, personId: event.target.value })}><option value="">All people</option>{data?.people.map((person) => <option key={person.id} value={person.id}>{person.name}</option>)}</select></label>
                <label className="filter-field"><span>Fund</span><select aria-label="Funding source" value={filters.fundId} onChange={(event) => setFilters({ ...filters, fundId: event.target.value })}><option value="">All funds</option>{data?.funds.map((fund) => <option key={fund.id} value={fund.id}>{fund.name}</option>)}</select></label>
                {hasActiveLedgerFilters && <button type="button" className="clear-filters-btn" onClick={clearLedgerFilters}>Clear filters</button>}
              </div>
              {ledgerLoading ? <div className="loading-inline">Refreshing transactions…</div> : <TransactionTable rows={ledger} onEdit={editTransaction} onDelete={requestDeleteTransaction} />}
            </section>
          </div>}

          {page === "Accounts" && <div className="page-grid accounts-grid">
            <section className="panel form-panel">
              <div className="panel-head"><div><p className="eyebrow">NEW ACCOUNT</p><h2>Add an account</h2></div></div>
              <form className="entry-form" onSubmit={submitAccount}>
                <label>Account name<input required placeholder="e.g. City Bank" value={accountForm.name} onChange={(event) => setAccountForm({ ...accountForm, name: event.target.value })} /></label>
                <label>Account type<select value={accountForm.type} onChange={(event) => setAccountForm({ ...accountForm, type: event.target.value })}>{accountTypes.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label className="full">Opening balance (৳)<input inputMode="decimal" placeholder="0.00" value={accountForm.openingBalance} onChange={(event) => setAccountForm({ ...accountForm, openingBalance: event.target.value })} /></label>
                <p className="form-hint full">The opening balance is recorded to opening equity, not counted as income.</p>
                <button className="primary-button full" disabled={busy}>{busy ? "Saving…" : "Create account"}</button>
              </form>
            </section>
            <div className="accounts-stack">
              <section className="panel">
                <div className="panel-head"><div><p className="eyebrow">BALANCES FROM THE LEDGER</p><h2>Your accounts</h2></div></div>
                <AccountList
                  accounts={data?.accounts ?? []}
                  defaultAccountId={defaultAccount?.id}
                  onEdit={(account) => setEditingAccount({ id: account.id, name: account.name, type: account.type })}
                  onDelete={requestDeleteAccount}
                />
              </section>
              <section className="panel">
                <div className="panel-head"><div><p className="eyebrow">CUSTOMIZE YOUR LEDGER</p><h2>Categories</h2></div></div>
                <form className="category-form" onSubmit={submitCategory}>
                  <input required placeholder="New category name" value={categoryForm.name} onChange={(event) => setCategoryForm({ ...categoryForm, name: event.target.value })} />
                  <select value={categoryForm.type} onChange={(event) => setCategoryForm({ ...categoryForm, type: event.target.value })}><option value="EXPENSE">Expense</option><option value="INCOME">Income</option></select>
                  <button className="primary-button" disabled={busy}>Add</button>
                </form>
                <div className="account-list">
                  {data?.categories.map((category) => (
                    <div className="account-row" key={category.id}>
                      <span className="account-name">{category.name}<small>{category.type.toLowerCase()} category{category.isDefault ? " · default" : " · custom"}</small></span>
                      {!category.isDefault && (
                        <div className="row-actions">
                          <button type="button" onClick={() => setEditingCategory({ id: category.id, name: category.name, type: category.type })}>Edit</button>
                          <button type="button" className="danger-btn" onClick={() => requestDeleteCategory(category)}>Delete</button>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              </section>
            </div>
          </div>}

          {page === "Debts & funds" && <div className="debt-layout">
            <section className="metric-grid two">
              <Metric title="Outstanding debt" value={money(summary?.outstandingDebt ?? 0)} note="What you still owe" icon="↘" />
              <Metric title="Outstanding receivables" value={money(summary?.outstandingReceivables ?? 0)} note="What others owe you" icon="↗" />
            </section>
            <section className="panel"><div className="panel-head"><div><p className="eyebrow">UNSPENT BORROWED FUNDS</p><h2>Fund balances</h2></div></div><FundList funds={data?.funds ?? []} /></section>
            <section className="panel"><div className="panel-head"><div><p className="eyebrow">PERSON-BY-PERSON POSITION</p><h2>Debt overview</h2></div></div><DebtList people={data?.people ?? []} /></section>
          </div>}

          {page === "Reports" && <section className="panel report-panel">
            <div className="panel-head"><div><p className="eyebrow">PERIOD REPORT</p><h2>Account activity</h2></div></div>
            <div className="preset-row">
              {[["day", "Today"], ["week", "This week"], ["month", "This month"], ["year", "This year"]].map(([value, label]) => (
                <button
                  key={value}
                  type="button"
                  className={reportPreset === value ? "active" : ""}
                  onClick={() => applyReportPreset(value as "day" | "week" | "month" | "year")}
                >
                  {label}
                </button>
              ))}
            </div>
            <form className="report-form" onSubmit={runReport}>
              <label>From<input type="date" required value={report.from} onChange={(event) => { setActiveReportPreset("custom"); setReport({ ...report, from: event.target.value }); }} /></label>
              <label>To<input type="date" required value={report.to} onChange={(event) => { setActiveReportPreset("custom"); setReport({ ...report, to: event.target.value }); }} /></label>
              <label>Account<select value={reportFilters.accountId} onChange={(event) => setReportFilters({ ...reportFilters, accountId: event.target.value })}><option value="">All accounts</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select></label>
              <label>Category<select value={reportFilters.categoryId} onChange={(event) => setReportFilters({ ...reportFilters, categoryId: event.target.value })}><option value="">All categories</option>{data?.categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>
              <label>Person<select value={reportFilters.personId} onChange={(event) => setReportFilters({ ...reportFilters, personId: event.target.value })}><option value="">All people</option>{data?.people.map((person) => <option key={person.id} value={person.id}>{person.name}</option>)}</select></label>
              <label>Funding source<select value={reportFilters.fundId} onChange={(event) => setReportFilters({ ...reportFilters, fundId: event.target.value })}><option value="">All funds</option>{data?.funds.map((fund) => <option key={fund.id} value={fund.id}>{fund.name}</option>)}</select></label>
              <div className="report-actions">
                <button className="primary-button" disabled={reportLoading}>{reportLoading ? "Loading…" : "Run report"}</button>
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => {
                    const params = new URLSearchParams({ from: report.from, to: report.to });
                    Object.entries(reportFilters).forEach(([key, value]) => { if (value) params.set(key, value); });
                    void downloadCsvReport(params).catch((reason) => {
                      setError(reason instanceof Error ? reason.message : "Could not export CSV.");
                    });
                  }}
                >Export CSV</button>
              </div>
            </form>
            {reportLoading && !reportData ? <div className="loading-inline">Calculating period report…</div> : reportData && <ReportSummary report={reportData} />}
          </section>}
        </div>
      </section>

      <nav className="mobile-nav" aria-label="Mobile navigation">
        {navItems.map((item) => (
          <button key={item.id} type="button" className={`mobile-nav-item ${page === item.id ? "active" : ""}`} onClick={() => navigateTo(item.id)}>
            <span className="mobile-nav-icon">{item.icon}</span>
            <span>{item.mobileLabel}</span>
          </button>
        ))}
      </nav>

      {confirmModal && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="confirm-modal-title">
          <div className="modal-card">
            <h3 id="confirm-modal-title">{confirmModal.title}</h3>
            <p>{confirmModal.message}</p>
            <div className="modal-actions">
              <button type="button" className="secondary-button" onClick={() => setConfirmModal(null)} disabled={busy}>Cancel</button>
              <button
                type="button"
                className="primary-button danger-solid"
                disabled={busy}
                onClick={async () => {
                  const action = confirmModal.onConfirm;
                  setConfirmModal(null);
                  await action();
                }}
              >
                {confirmModal.confirmLabel}
              </button>
            </div>
          </div>
        </div>
      )}

      {editingAccount && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="edit-account-title">
          <form className="modal-card" onSubmit={saveEditedAccount}>
            <h3 id="edit-account-title">Edit account</h3>
            <div className="modal-fields">
              <label>Account name
                <input required value={editingAccount.name} onChange={(event) => setEditingAccount({ ...editingAccount, name: event.target.value })} />
              </label>
              <label>Account type
                <select value={editingAccount.type} onChange={(event) => setEditingAccount({ ...editingAccount, type: event.target.value })}>
                  {accountTypes.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </label>
            </div>
            <div className="modal-actions">
              <button type="button" className="secondary-button" onClick={() => setEditingAccount(null)} disabled={busy}>Cancel</button>
              <button type="submit" className="primary-button" disabled={busy}>{busy ? "Saving…" : "Save changes"}</button>
            </div>
          </form>
        </div>
      )}

      {editingCategory && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="edit-category-title">
          <form className="modal-card" onSubmit={saveEditedCategory}>
            <h3 id="edit-category-title">Edit category</h3>
            <div className="modal-fields">
              <label>Category name
                <input required value={editingCategory.name} onChange={(event) => setEditingCategory({ ...editingCategory, name: event.target.value })} />
              </label>
            </div>
            <div className="modal-actions">
              <button type="button" className="secondary-button" onClick={() => setEditingCategory(null)} disabled={busy}>Cancel</button>
              <button type="submit" className="primary-button" disabled={busy}>{busy ? "Saving…" : "Save changes"}</button>
            </div>
          </form>
        </div>
      )}
    </main>
  );
}

function Metric({ title, value, note, icon }: { title: string; value: string; note: string; icon: string }) {
  return <article className="metric-card"><div className="metric-top"><span>{title}</span><span className="metric-icon">{icon}</span></div><strong>{value}</strong><small>{note}</small></article>;
}

function OverviewPage({ data, onAdd, onNavigate }: { data: Overview | null; onAdd: () => void; onNavigate: (page: string) => void }) {
  if (!data) return <div className="loading">Loading your ledger…</div>;
  const s = data.summary;
  return <>
    <div className="welcome-row">
      <div>
        <p className="eyebrow">YOUR FINANCIAL SNAPSHOT</p>
        <h1>Good to see you<span className="brand-dot">.</span></h1>
        <p className="subheading">A clear view of your money, all in one place.</p>
      </div>
      <button type="button" className="primary-button add-button" onClick={onAdd}><span>＋</span> Add transaction</button>
    </div>
    <section className="metric-grid">
      <Metric title="Total balance" value={money(s.totalBalance)} note="Across all accounts" icon="৳" />
      <Metric title="Income" value={money(s.totalIncome)} note="Recorded income" icon="↗" />
      <Metric title="Expenses" value={money(s.totalExpenses)} note="Recorded spending" icon="↘" />
      <Metric title="Net worth" value={money(s.netWorth)} note="Assets less liabilities" icon="◈" />
    </section>
    <section className="mini-metrics">
      <div><span>Cash</span><strong>{money(s.cashBalance)}</strong></div>
      <div><span>Bank</span><strong>{money(s.bankBalance)}</strong></div>
      <div><span>Debt owed</span><strong>{money(s.outstandingDebt)}</strong></div>
      <div><span>Money lent</span><strong>{money(s.outstandingReceivables)}</strong></div>
      <div><span>This month saved</span><strong className={s.monthlySavings >= 0 ? "positive" : "negative"}>{money(s.monthlySavings)}</strong></div>
    </section>
    <section className="dashboard-grid">
      <div className="panel chart-panel">
        <div className="panel-head"><div><p className="eyebrow">LAST 7 DAYS</p><h2>Daily spending</h2></div></div>
        {data.dailySpending.every((item) => item.amount === 0) ? <EmptyState text="Spending activity will appear here." /> :
          <div className="chart"><ResponsiveContainer width="100%" height="100%"><BarChart data={data.dailySpending} margin={{ top: 8, right: 8, left: -18, bottom: 0 }}><CartesianGrid vertical={false} stroke="#edf0ee" /><XAxis dataKey="day" axisLine={false} tickLine={false} tick={{ fill: "#8a918d", fontSize: 12 }} /><YAxis axisLine={false} tickLine={false} tick={{ fill: "#8a918d", fontSize: 11 }} tickFormatter={(value) => `${Math.round(value / 1000)}k`} /><Tooltip formatter={(value) => money(Number(value))} contentStyle={{ borderRadius: 12, borderColor: "#e9eeeb" }} /><Bar dataKey="amount" fill="#287c5b" radius={[5, 5, 0, 0]} maxBarSize={38} /></BarChart></ResponsiveContainer></div>}
      </div>
      <div className="panel">
        <div className="panel-head">
          <div><p className="eyebrow">LIVE BALANCES</p><h2>Accounts</h2></div>
          <button type="button" className="text-button" onClick={() => onNavigate("Accounts")}>Manage</button>
        </div>
        <AccountList accounts={data.accounts} defaultAccountId={data.defaultAccountId ?? undefined} compact />
      </div>
    </section>
    <section className="dashboard-grid">
      <div className="panel">
        <div className="panel-head"><div><p className="eyebrow">MONTH TO DATE</p><h2>Income vs expenses</h2></div></div>
        <div className="comparison">
          {[["Income", s.monthlyIncome, "income-bar"], ["Expenses", s.monthlyExpenses, "expense-bar"]].map(([label, amount, className]) => {
            const value = Number(amount);
            const max = Math.max(s.monthlyIncome, s.monthlyExpenses, 1);
            return <div className="comparison-item" key={String(label)}><div><span>{label}</span><strong>{money(value)}</strong></div><div className="bar-track"><span className={String(className)} style={{ width: `${Math.max(3, value / max * 100)}%` }} /></div></div>;
          })}
        </div>
      </div>
      <div className="panel">
        <div className="panel-head"><div><p className="eyebrow">ALL-TIME SPENDING</p><h2>By category</h2></div></div>
        {data.expenseCategories.length ? <div className="category-list">{data.expenseCategories.slice().sort((a, b) => b.amount - a.amount).slice(0, 5).map((category) => <div key={category.name}><span>{category.name}</span><strong>{money(category.amount)}</strong></div>)}</div> : <EmptyState text="Expense categories will appear here." />}
      </div>
    </section>
    <section className="panel recent-panel">
      <div className="panel-head">
        <div><p className="eyebrow">LATEST ACTIVITY</p><h2>Recent transactions</h2></div>
        <button type="button" className="text-button" onClick={() => onNavigate("Transactions")}>View all</button>
      </div>
      <TransactionTable rows={data.transactions.slice(0, 6)} compact />
    </section>
  </>;
}

function AccountList({ accounts, defaultAccountId, onEdit, onDelete }: { accounts: Account[]; defaultAccountId?: string; compact?: boolean; onEdit?: (account: Account) => void; onDelete?: (account: Account) => void }) {
  if (!accounts.length) return <EmptyState text="No accounts yet. Add one with its opening balance to get started." />;
  return (
    <div className="account-list">
      {accounts.map((account) => (
        <div className="account-row" key={account.id}>
          <span className="account-icon">{account.type === "CASH" ? "◉" : account.type === "BANK" ? "▤" : "▣"}</span>
          <span className="account-name">
            {account.name}{defaultAccountId === account.id ? " · Default" : ""}
            <small>{account.type.replace("_", " ")}</small>
          </span>
          <strong>{money(account.balance)}</strong>
          {onEdit && (
            <div className="row-actions">
              <button type="button" onClick={() => onEdit(account)}>Edit</button>
              <button type="button" className="danger-btn" onClick={() => onDelete?.(account)}>Delete</button>
            </div>
          )}
        </div>
      ))}
    </div>
  );
}

function FundList({ funds }: { funds: Fund[] }) {
  if (!funds.length) return <EmptyState text="Borrowed funds will be tracked here when you record a loan." />;
  return <div className="account-list">{funds.map((fund) => <div className="account-row" key={fund.id}><span className="account-icon fund-icon">◈</span><span className="account-name">{fund.name}<small>Unspent borrowed fund</small></span><strong>{money(fund.balance)}</strong></div>)}</div>;
}

function DebtList({ people }: { people: PersonPosition[] }) {
  if (!people.length) return <EmptyState text="Borrowing or lending entries will appear here." />;
  return <div className="account-list">{people.map((person) => <div className="account-row" key={person.id}><span className="person-avatar">{person.name.slice(0, 1).toUpperCase()}</span><span className="account-name">{person.name}<small>Owes you {money(person.lent - person.lentReturned)} · you owe {money(person.borrowed - person.debtRepaid)}</small></span><strong>{money(person.borrowed - person.debtRepaid)} owed</strong></div>)}</div>;
}

function TransactionTable({ rows, onEdit, onDelete, compact = false }: { rows: Transaction[]; onEdit?: (row: Transaction) => void; onDelete?: (id: string) => void; compact?: boolean }) {
  if (!rows.length) return <EmptyState text="No transactions found. Your ledger will grow as you record activity." />;
  return <>
    <div className="table-scroll desktop-table">
      <table>
        <thead>
          <tr><th>Transaction</th><th>Date</th><th>Account / source</th><th>Type</th><th className="amount-cell">Amount</th>{!compact && <th />}</tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const positive = ["OPENING_BALANCE", "BALANCE_ADJUSTMENT", "INCOME", "BORROW", "RECEIVABLE_REPAYMENT"].includes(row.type);
            const accountName = row.type === "TRANSFER" ? `${row.fromAccount?.name ?? ""} → ${row.toAccount?.name ?? ""}` : row.fund?.name ?? row.account?.name ?? "—";
            const typeLabel = formatTypeLabel(row.type);
            const formattedDate = new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", year: "numeric", timeZone: "Asia/Dhaka" }).format(new Date(row.occurredAt));
            return (
              <tr key={row.id}>
                <td><strong className="tx-title">{row.description}</strong><small>{row.category?.name ?? row.person?.name ?? typeLabel}</small></td>
                <td>{formattedDate}</td>
                <td>{accountName}</td>
                <td><span className={`type-pill type-${row.type.toLowerCase()}`}>{typeLabel}</span></td>
                <td className={`amount-cell ${positive ? "positive" : row.type === "EXPENSE" ? "negative" : ""}`}>{positive ? "+" : row.type === "EXPENSE" || row.type === "DEBT_REPAYMENT" || row.type === "LEND" ? "−" : ""}{money(row.amount)}</td>
                {!compact && <td className="row-actions">{row.type === "OPENING_BALANCE" ? <span className="muted-action">Account opening</span> : <><button type="button" title="Edit transaction" onClick={() => onEdit?.(row)}>Edit</button><button type="button" className="danger-btn" title="Delete transaction" onClick={() => onDelete?.(row.id)}>Delete</button></>}</td>}
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>

    <div className="mobile-tx-list">
      {rows.map((row) => {
        const positive = ["OPENING_BALANCE", "BALANCE_ADJUSTMENT", "INCOME", "BORROW", "RECEIVABLE_REPAYMENT"].includes(row.type);
        const accountName = row.type === "TRANSFER" ? `${row.fromAccount?.name ?? ""} → ${row.toAccount?.name ?? ""}` : row.fund?.name ?? row.account?.name ?? "—";
        const typeLabel = formatTypeLabel(row.type);
        const formattedDate = new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", year: "numeric", timeZone: "Asia/Dhaka" }).format(new Date(row.occurredAt));
        return (
          <article className="mobile-tx-card" key={row.id}>
            <div className="mobile-tx-top">
              <div className="mobile-tx-main">
                <strong className="mobile-tx-title">{row.description}</strong>
                <small>{row.category?.name ?? row.person?.name ?? typeLabel}</small>
              </div>
              <strong className={`mobile-tx-amount ${positive ? "positive" : row.type === "EXPENSE" ? "negative" : ""}`}>
                {positive ? "+" : row.type === "EXPENSE" || row.type === "DEBT_REPAYMENT" || row.type === "LEND" ? "−" : ""}{money(row.amount)}
              </strong>
            </div>
            <div className="mobile-tx-meta">
              <span className={`type-pill type-${row.type.toLowerCase()}`}>{typeLabel}</span>
              <span>{accountName}</span>
              <span>{formattedDate}</span>
            </div>
            {!compact && (
              <div className="mobile-tx-actions">
                {row.type === "OPENING_BALANCE"
                  ? <span className="muted-action">Account opening balance</span>
                  : <>
                      <button type="button" onClick={() => onEdit?.(row)}>Edit</button>
                      <button type="button" className="danger-btn" onClick={() => onDelete?.(row.id)}>Delete</button>
                    </>}
              </div>
            )}
          </article>
        );
      })}
    </div>
  </>;
}

function ReportSummary({ report }: { report: Report }) {
  const totals = [
    ["Opening balance", report.openingBalance], ["Closing balance", report.closingBalance],
    ["Income", report.totals.income], ["Expenses", report.totals.expenses],
    ["Other deposits (not income)", report.totals.otherDeposits],
    ["Borrowing", report.totals.borrowing], ["Lending", report.totals.lending],
    ["Debt repayments", report.totals.debtRepayments], ["Money returned", report.totals.receivableRepayments],
    ["Transfers", report.totals.transfers], ["Net cash flow", report.totals.netCashFlow],
    ["Outstanding debt", report.totals.outstandingDebt], ["Outstanding receivables", report.totals.outstandingReceivables],
    ["Savings", report.totals.savings]
  ];
  return <><div className="report-totals">{totals.map(([title, amount]) => <div key={title}><span>{title}</span><strong>{money(Number(amount))}</strong></div>)}</div><TransactionTable rows={report.transactions} compact /></>;
}

function EmptyState({ text }: { text: string }) {
  return <div className="empty-state"><span>◌</span><p>{text}</p></div>;
}
