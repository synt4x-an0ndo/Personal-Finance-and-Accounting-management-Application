"use client";

import { FormEvent, useCallback, useEffect, useMemo, useState } from "react";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";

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

const types = [
  ["BALANCE_ADJUSTMENT", "Other deposit (not income)"],
  ["EXPENSE", "Expense"],
  ["INCOME", "Income"],
  ["BORROW", "Borrow"],
  ["LEND", "Lend"],
  ["DEBT_REPAYMENT", "Debt repayment"],
  ["RECEIVABLE_REPAYMENT", "Lent money returned"],
  ["TRANSFER", "Transfer"]
] as const;
const accountTypes = [
  ["CASH", "Cash"],
  ["BANK", "Bank"],
  ["MOBILE_WALLET", "Mobile wallet"],
  ["SAVINGS", "Savings"],
  ["CUSTOM", "Custom"]
] as const;

function money(minor: number) {
  return `৳${new Intl.NumberFormat("en-BD", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(minor / 100)}`;
}

function today() {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(new Date());
}

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    ...init,
    headers: { "Content-Type": "application/json", ...init?.headers }
  });
  const result = await response.json();
  if (!response.ok) throw new Error(result.error ?? "The request could not be completed.");
  return result as T;
}

export default function Home() {
  const [data, setData] = useState<Overview | null>(null);
  const [page, setPage] = useState("Overview");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [filter, setFilter] = useState("");
  const [ledger, setLedger] = useState<Transaction[]>([]);
  const [ledgerReload, setLedgerReload] = useState(0);
  const [filters, setFilters] = useState({ from: "", to: "", type: "", accountId: "", categoryId: "", personId: "", fundId: "" });
  const [editing, setEditing] = useState<Transaction | null>(null);
  const [report, setReport] = useState({ from: today().slice(0, 8) + "01", to: today() });
  const [reportData, setReportData] = useState<Report | null>(null);
  const [reportFilters, setReportFilters] = useState({ accountId: "", categoryId: "", personId: "", fundId: "" });
  const [form, setForm] = useState({
    type: "EXPENSE", amount: "", occurredAt: today(), description: "", accountId: "",
    fromAccountId: "", toAccountId: "", categoryId: "", personName: "", fundName: "", fundId: ""
  });
  const [accountForm, setAccountForm] = useState({ name: "", type: "BANK", openingBalance: "" });
  const [categoryForm, setCategoryForm] = useState({ name: "", type: "EXPENSE" });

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
    if (form.accountId || !data?.accounts.length) return;
    setForm((current) => current.accountId ? current : { ...current, accountId: data.accounts[0].id });
  }, [data?.accounts, form.accountId]);

  useEffect(() => {
    if (page !== "Transactions") return;
    const controller = new AbortController();
    const params = new URLSearchParams();
    if (filter.trim()) params.set("search", filter.trim());
    Object.entries(filters).forEach(([key, value]) => { if (value) params.set(key, value); });
    const query = params.toString();
    request<Transaction[]>(`/api/transactions${query ? `?${query}` : ""}`, { signal: controller.signal })
      .then(setLedger)
      .catch((reason: unknown) => {
        if (!controller.signal.aborted) setError(reason instanceof Error ? reason.message : "Could not load transactions.");
      });
    return () => controller.abort();
  }, [page, filter, filters, ledgerReload]);

  const selectedType = form.type;
  const categories = useMemo(() => data?.categories.filter((category) =>
    category.type === (selectedType === "INCOME" ? "INCOME" : "EXPENSE")
  ) ?? [], [data?.categories, selectedType]);

  function setField<K extends keyof typeof form>(key: K, value: (typeof form)[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function resetForm() {
    setEditing(null);
    setForm({
      type: "EXPENSE", amount: "", occurredAt: today(), description: "", accountId: "",
      fromAccountId: "", toAccountId: "", categoryId: "", personName: "", fundName: "", fundId: ""
    });
  }

  async function submitTransaction(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    try {
      await request("/api/transactions", {
        method: editing ? "PATCH" : "POST",
        body: JSON.stringify({ ...form, id: editing?.id })
      });
      resetForm();
      await refresh();
      setLedgerReload((value) => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not save transaction.");
    } finally {
      setBusy(false);
    }
  }

  async function submitAccount(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    try {
      await request("/api/accounts", { method: "POST", body: JSON.stringify(accountForm) });
      setAccountForm({ name: "", type: "BANK", openingBalance: "" });
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not create account.");
    } finally {
      setBusy(false);
    }
  }

  function editTransaction(transaction: Transaction) {
    setEditing(transaction);
    setForm({
      type: transaction.type,
      amount: (transaction.amount / 100).toFixed(2),
      occurredAt: new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Dhaka" }).format(new Date(transaction.occurredAt)),
      description: transaction.description,
      accountId: transaction.account?.id ?? "",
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

  async function deleteTransaction(id: string) {
    if (!window.confirm("Delete this transaction? Its ledger effects will be reversed.")) return;
    try {
      await request("/api/transactions", { method: "DELETE", body: JSON.stringify({ id }) });
      await refresh();
      setLedgerReload((value) => value + 1);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not delete transaction.");
    }
  }

  async function runReport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    try {
      const params = new URLSearchParams({ from: report.from, to: report.to });
      Object.entries(reportFilters).forEach(([key, value]) => { if (value) params.set(key, value); });
      setReportData(await request<Report>(`/api/reports?${params}`));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not load report.");
    }
  }

  function setReportPreset(preset: "day" | "week" | "month" | "year") {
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
    setReport({ from: isoDate(start), to: isoDate(end) });
  }

  async function editAccount(account: Account) {
    const name = window.prompt("Account name", account.name);
    if (!name?.trim()) return;
    try {
      await request(`/api/accounts/${account.id}`, {
        method: "PATCH",
        body: JSON.stringify({ name: name.trim(), type: account.type })
      });
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not update account.");
    }
  }

  async function deleteAccount(account: Account) {
    if (!window.confirm(`Delete "${account.name}"? Accounts with ledger activity cannot be deleted.`)) return;
    try {
      await request(`/api/accounts/${account.id}`, { method: "DELETE" });
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not delete account.");
    }
  }

  async function submitCategory(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    try {
      await request("/api/categories", { method: "POST", body: JSON.stringify(categoryForm) });
      setCategoryForm({ name: "", type: "EXPENSE" });
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not create category.");
    }
  }

  async function deleteCategory(category: Category) {
    if (!window.confirm(`Delete category "${category.name}"?`)) return;
    try {
      await request(`/api/categories/${category.id}`, { method: "DELETE" });
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not delete category.");
    }
  }

  async function editCategory(category: Category) {
    const name = window.prompt("Category name", category.name);
    if (!name?.trim()) return;
    try {
      await request(`/api/categories/${category.id}`, {
        method: "PATCH",
        body: JSON.stringify({ name: name.trim(), type: category.type })
      });
      await refresh();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Could not update category.");
    }
  }

  const summary = data?.summary;
  return (
    <main className="shell">
      <aside className="sidebar">
        <a className="brand" href="#"><span className="brand-mark">L</span><span>ledger<span className="brand-dot">.</span><small>PERSONAL FINANCE</small></span></a>
        <div className="nav-label">WORKSPACE</div>
        <nav>
          {["Overview", "Transactions", "Accounts", "Reports", "Debts & funds"].map((item) => (
            <button key={item} className={`nav-item ${page === item ? "active" : ""}`} onClick={() => setPage(item)}>
              <span className="nav-icon">{({ Overview: "◫", Transactions: "↕", Accounts: "▣", Reports: "▤", "Debts & funds": "⇄" } as Record<string, string>)[item]}</span>{item}
            </button>
          ))}
        </nav>
        <div className="sidebar-note"><span className="status-dot" />Your ledger is up to date</div>
        <div className="timezone">BDT · Asia/Dhaka</div>
      </aside>

      <section className="main">
        <header className="topbar"><div className="breadcrumb">Personal finance <span>/</span> {page}</div><div className="top-actions"><span className="today">{new Intl.DateTimeFormat("en-BD", { dateStyle: "long", timeZone: "Asia/Dhaka" }).format(new Date())}</span><div className="avatar">A</div></div></header>
        <div className="content">
          {error && <div className="notice" role="alert">{error}<button onClick={() => setError("")} aria-label="Dismiss error">×</button></div>}

          {page === "Overview" && <OverviewPage data={data} onAdd={() => { setPage("Transactions"); resetForm(); }} />}

          {page === "Transactions" && <div className="page-grid">
            <section className="panel form-panel">
              <div className="panel-head"><div><p className="eyebrow">{editing ? "UPDATE ENTRY" : "QUICK ENTRY"}</p><h2>{editing ? "Edit transaction" : "Add transaction"}</h2></div>{editing && <button className="text-button" onClick={resetForm}>Cancel edit</button>}</div>
              <form className="entry-form" onSubmit={submitTransaction}>
                <label>Transaction type<select value={form.type} onChange={(event) => setField("type", event.target.value)}>{types.map(([value, label]) => <option value={value} key={value}>{label}</option>)}</select></label>
                <label>Amount (৳)<input required inputMode="decimal" placeholder="0.00" value={form.amount} onChange={(event) => setField("amount", event.target.value)} /></label>
                <label>Date<input required type="date" value={form.occurredAt} onChange={(event) => setField("occurredAt", event.target.value)} /></label>
                {form.type === "TRANSFER" ? <>
                  <label>From account<select required value={form.fromAccountId} onChange={(event) => setField("fromAccountId", event.target.value)}><option value="">Select account</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select></label>
                  <label>To account<select required value={form.toAccountId} onChange={(event) => setField("toAccountId", event.target.value)}><option value="">Select account</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select></label>
                </> : data?.accounts.length === 1
                  ? <div className="account-choice"><span>Account</span><strong>{data.accounts[0].name}</strong><small>Selected automatically</small></div>
                  : <label>{form.type === "INCOME" || form.type === "BALANCE_ADJUSTMENT" ? "Deposit account" : "Payment account"}<select required value={form.accountId} onChange={(event) => setField("accountId", event.target.value)}><option value="">Select account</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select></label>}
                {["INCOME", "EXPENSE"].includes(form.type) && <label>Category<select required value={form.categoryId} onChange={(event) => setField("categoryId", event.target.value)}><option value="">Select category</option>{categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>}
                {["BORROW", "LEND", "DEBT_REPAYMENT", "RECEIVABLE_REPAYMENT"].includes(form.type) && <label>Person<input required placeholder="Person's name" value={form.personName} onChange={(event) => setField("personName", event.target.value)} /></label>}
                {form.type === "BORROW" && <label>Loan fund name<input required placeholder="e.g. Jasmine Loan Fund" value={form.fundName} onChange={(event) => setField("fundName", event.target.value)} /></label>}
                {form.type === "BALANCE_ADJUSTMENT" && <p className="form-hint full">Adds money to the account balance without counting it as income.</p>}
                {["EXPENSE", "DEBT_REPAYMENT"].includes(form.type) && <label>Funding source (optional)<select value={form.fundId} onChange={(event) => setField("fundId", event.target.value)}><option value="">Not tracked as a fund</option>{data?.funds.map((fund) => <option key={fund.id} value={fund.id}>{fund.name} · {money(fund.balance)}</option>)}</select></label>}
                <label className="full">Description<input required placeholder="What was this for?" value={form.description} onChange={(event) => setField("description", event.target.value)} /></label>
                <button className="primary-button full" disabled={busy || !data?.accounts.length}>{busy ? "Saving…" : editing ? "Save changes" : "Add transaction"}</button>
                {!data?.accounts.length && <p className="form-hint full">Create an account first to start recording transactions.</p>}
              </form>
            </section>
            <section className="panel ledger-panel">
              <div className="panel-head"><div><p className="eyebrow">YOUR ACTIVITY</p><h2>Transaction ledger</h2></div><input className="search" placeholder="Search description, person, fund…" value={filter} onChange={(event) => setFilter(event.target.value)} /></div>
              <div className="ledger-filters">
                <input aria-label="From date" type="date" value={filters.from} onChange={(event) => setFilters({ ...filters, from: event.target.value })} />
                <input aria-label="To date" type="date" value={filters.to} onChange={(event) => setFilters({ ...filters, to: event.target.value })} />
                <select aria-label="Transaction type" value={filters.type} onChange={(event) => setFilters({ ...filters, type: event.target.value })}><option value="">All types</option>{types.map(([value, label]) => <option value={value} key={value}>{label}</option>)}</select>
                <select aria-label="Account" value={filters.accountId} onChange={(event) => setFilters({ ...filters, accountId: event.target.value })}><option value="">All accounts</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select>
                <select aria-label="Category" value={filters.categoryId} onChange={(event) => setFilters({ ...filters, categoryId: event.target.value })}><option value="">All categories</option>{data?.categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select>
                <select aria-label="Person" value={filters.personId} onChange={(event) => setFilters({ ...filters, personId: event.target.value })}><option value="">All people</option>{data?.people.map((person) => <option key={person.id} value={person.id}>{person.name}</option>)}</select>
                <select aria-label="Funding source" value={filters.fundId} onChange={(event) => setFilters({ ...filters, fundId: event.target.value })}><option value="">All funds</option>{data?.funds.map((fund) => <option key={fund.id} value={fund.id}>{fund.name}</option>)}</select>
              </div>
              <TransactionTable rows={ledger} onEdit={editTransaction} onDelete={deleteTransaction} />
            </section>
          </div>}

          {page === "Accounts" && <div className="page-grid">
            <section className="panel form-panel"><div className="panel-head"><div><p className="eyebrow">NEW ACCOUNT</p><h2>Add an account</h2></div></div><form className="entry-form" onSubmit={submitAccount}>
              <label>Account name<input required placeholder="e.g. City Bank" value={accountForm.name} onChange={(event) => setAccountForm({ ...accountForm, name: event.target.value })} /></label>
              <label>Account type<select value={accountForm.type} onChange={(event) => setAccountForm({ ...accountForm, type: event.target.value })}>{accountTypes.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              <label className="full">Opening balance (৳)<input inputMode="decimal" placeholder="0.00" value={accountForm.openingBalance} onChange={(event) => setAccountForm({ ...accountForm, openingBalance: event.target.value })} /></label>
              <p className="form-hint full">The opening balance is recorded to opening equity, not counted as income.</p><button className="primary-button full" disabled={busy}>{busy ? "Saving…" : "Create account"}</button>
            </form></section>
            <section className="panel"><div className="panel-head"><div><p className="eyebrow">BALANCES FROM THE LEDGER</p><h2>Your accounts</h2></div></div><AccountList accounts={data?.accounts ?? []} onEdit={editAccount} onDelete={deleteAccount} /></section>
            <section className="panel"><div className="panel-head"><div><p className="eyebrow">CUSTOMIZE YOUR LEDGER</p><h2>Categories</h2></div></div>
              <form className="category-form" onSubmit={submitCategory}><input required placeholder="New category name" value={categoryForm.name} onChange={(event) => setCategoryForm({ ...categoryForm, name: event.target.value })} /><select value={categoryForm.type} onChange={(event) => setCategoryForm({ ...categoryForm, type: event.target.value })}><option value="EXPENSE">Expense</option><option value="INCOME">Income</option></select><button className="primary-button">Add</button></form>
              <div className="account-list">{data?.categories.map((category) => <div className="account-row" key={category.id}><span className="account-name">{category.name}<small>{category.type.toLowerCase()} category{category.isDefault ? " · default" : " · custom"}</small></span>{!category.isDefault && <div className="row-actions"><button onClick={() => editCategory(category)}>Edit</button><button onClick={() => deleteCategory(category)}>Delete</button></div>}</div>)}</div>
            </section>
          </div>}

          {page === "Debts & funds" && <div className="debt-layout">
            <section className="metric-grid two">
              <Metric title="Outstanding debt" value={money(summary?.outstandingDebt ?? 0)} note="What you still owe" icon="↘" />
              <Metric title="Outstanding receivables" value={money(summary?.outstandingReceivables ?? 0)} note="What others owe you" icon="↗" />
            </section>
            <section className="panel"><div className="panel-head"><div><p className="eyebrow">UNSPENT BORROWED FUNDS</p><h2>Fund balances</h2></div></div><FundList funds={data?.funds ?? []} /></section>
            <section className="panel"><div className="panel-head"><div><p className="eyebrow">PERSON-BY-PERSON POSITION</p><h2>Debt overview</h2></div></div><DebtList people={data?.people ?? []} /></section>
          </div>}

          {page === "Reports" && <section className="panel report-panel"><div className="panel-head"><div><p className="eyebrow">PERIOD REPORT</p><h2>Account activity</h2></div></div>
            <div className="preset-row">{[["day", "Today"], ["week", "This week"], ["month", "This month"], ["year", "This year"]].map(([value, label]) => <button key={value} onClick={() => setReportPreset(value as "day" | "week" | "month" | "year")}>{label}</button>)}</div>
            <form className="report-form" onSubmit={runReport}>
              <label>From<input type="date" required value={report.from} onChange={(event) => setReport({ ...report, from: event.target.value })} /></label>
              <label>To<input type="date" required value={report.to} onChange={(event) => setReport({ ...report, to: event.target.value })} /></label>
              <label>Account<select value={reportFilters.accountId} onChange={(event) => setReportFilters({ ...reportFilters, accountId: event.target.value })}><option value="">All accounts</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}</select></label>
              <label>Category<select value={reportFilters.categoryId} onChange={(event) => setReportFilters({ ...reportFilters, categoryId: event.target.value })}><option value="">All categories</option>{data?.categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}</select></label>
              <label>Person<select value={reportFilters.personId} onChange={(event) => setReportFilters({ ...reportFilters, personId: event.target.value })}><option value="">All people</option>{data?.people.map((person) => <option key={person.id} value={person.id}>{person.name}</option>)}</select></label>
              <label>Funding source<select value={reportFilters.fundId} onChange={(event) => setReportFilters({ ...reportFilters, fundId: event.target.value })}><option value="">All funds</option>{data?.funds.map((fund) => <option key={fund.id} value={fund.id}>{fund.name}</option>)}</select></label>
              <button className="primary-button">Run report</button>
              <a className="secondary-button" href={`/api/transactions?from=${report.from}&to=${report.to}&format=csv&${new URLSearchParams(Object.fromEntries(Object.entries(reportFilters).filter(([, value]) => value)))}`}>Export CSV</a>
            </form>
            {reportData && <ReportSummary report={reportData} />}
          </section>}
        </div>
      </section>
    </main>
  );
}

function Metric({ title, value, note, icon }: { title: string; value: string; note: string; icon: string }) {
  return <article className="metric-card"><div className="metric-top"><span>{title}</span><span className="metric-icon">{icon}</span></div><strong>{value}</strong><small>{note}</small></article>;
}

function OverviewPage({ data, onAdd }: { data: Overview | null; onAdd: () => void }) {
  if (!data) return <div className="loading">Loading your ledger…</div>;
  const s = data.summary;
  return <>
    <div className="welcome-row"><div><p className="eyebrow">YOUR FINANCIAL SNAPSHOT</p><h1>Good to see you<span className="brand-dot">.</span></h1><p className="subheading">A clear view of your money, all in one place.</p></div><button className="primary-button add-button" onClick={onAdd}><span>＋</span> Add transaction</button></div>
    <section className="metric-grid">
      <Metric title="Total balance" value={money(s.totalBalance)} note="Across all accounts" icon="৳" />
      <Metric title="Income" value={money(s.totalIncome)} note="Recorded income" icon="↗" />
      <Metric title="Expenses" value={money(s.totalExpenses)} note="Recorded spending" icon="↘" />
      <Metric title="Net worth" value={money(s.netWorth)} note="Assets less liabilities" icon="◈" />
    </section>
    <section className="mini-metrics">
      <div><span>Cash</span><strong>{money(s.cashBalance)}</strong></div><div><span>Bank</span><strong>{money(s.bankBalance)}</strong></div><div><span>Debt owed</span><strong>{money(s.outstandingDebt)}</strong></div><div><span>Money lent</span><strong>{money(s.outstandingReceivables)}</strong></div><div><span>This month saved</span><strong className={s.monthlySavings >= 0 ? "positive" : "negative"}>{money(s.monthlySavings)}</strong></div>
    </section>
    <section className="dashboard-grid">
      <div className="panel chart-panel"><div className="panel-head"><div><p className="eyebrow">LAST 7 DAYS</p><h2>Daily spending</h2></div></div>
        {data.dailySpending.every((item) => item.amount === 0) ? <EmptyState text="Spending activity will appear here." /> :
          <div className="chart"><ResponsiveContainer width="100%" height="100%"><BarChart data={data.dailySpending} margin={{ top: 8, right: 8, left: -18, bottom: 0 }}><CartesianGrid vertical={false} stroke="#edf0ee" /><XAxis dataKey="day" axisLine={false} tickLine={false} tick={{ fill: "#8a918d", fontSize: 12 }} /><YAxis axisLine={false} tickLine={false} tick={{ fill: "#8a918d", fontSize: 11 }} tickFormatter={(value) => `${Math.round(value / 1000)}k`} /><Tooltip formatter={(value) => money(Number(value))} contentStyle={{ borderRadius: 12, borderColor: "#e9eeeb" }} /><Bar dataKey="amount" fill="#287c5b" radius={[5, 5, 0, 0]} maxBarSize={38} /></BarChart></ResponsiveContainer></div>}
      </div>
      <div className="panel"><div className="panel-head"><div><p className="eyebrow">LIVE BALANCES</p><h2>Accounts</h2></div></div><AccountList accounts={data.accounts} compact /></div>
    </section>
    <section className="dashboard-grid">
      <div className="panel"><div className="panel-head"><div><p className="eyebrow">MONTH TO DATE</p><h2>Income vs expenses</h2></div></div>
        <div className="comparison">
          {[["Income", s.monthlyIncome, "income-bar"], ["Expenses", s.monthlyExpenses, "expense-bar"]].map(([label, amount, className]) => {
            const value = Number(amount);
            const max = Math.max(s.monthlyIncome, s.monthlyExpenses, 1);
            return <div className="comparison-item" key={String(label)}><div><span>{label}</span><strong>{money(value)}</strong></div><div className="bar-track"><span className={String(className)} style={{ width: `${Math.max(3, value / max * 100)}%` }} /></div></div>;
          })}
        </div>
      </div>
      <div className="panel"><div className="panel-head"><div><p className="eyebrow">ALL-TIME SPENDING</p><h2>By category</h2></div></div>
        {data.expenseCategories.length ? <div className="category-list">{data.expenseCategories.slice().sort((a, b) => b.amount - a.amount).slice(0, 5).map((category) => <div key={category.name}><span>{category.name}</span><strong>{money(category.amount)}</strong></div>)}</div> : <EmptyState text="Expense categories will appear here." />}
      </div>
    </section>
    <section className="panel recent-panel"><div className="panel-head"><div><p className="eyebrow">LATEST ACTIVITY</p><h2>Recent transactions</h2></div></div><TransactionTable rows={data.transactions.slice(0, 6)} compact /></section>
  </>;
}

function AccountList({ accounts, onEdit, onDelete }: { accounts: Account[]; compact?: boolean; onEdit?: (account: Account) => void; onDelete?: (account: Account) => void }) {
  if (!accounts.length) return <EmptyState text="No accounts yet. Add one with its opening balance to get started." />;
  return <div className="account-list">{accounts.map((account) => <div className="account-row" key={account.id}><span className="account-icon">{account.type === "CASH" ? "◉" : account.type === "BANK" ? "▤" : "▣"}</span><span className="account-name">{account.name}<small>{account.type.replace("_", " ")}</small></span><strong>{money(account.balance)}</strong>{onEdit && <div className="row-actions"><button onClick={() => onEdit(account)}>Edit</button><button onClick={() => onDelete?.(account)}>Delete</button></div>}</div>)}</div>;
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
  return <div className="table-scroll"><table><thead><tr><th>Transaction</th><th>Date</th><th>Account / source</th><th>Type</th><th className="amount-cell">Amount</th>{!compact && <th />}</tr></thead><tbody>{rows.map((row) => {
    const positive = ["BALANCE_ADJUSTMENT", "INCOME", "BORROW", "RECEIVABLE_REPAYMENT"].includes(row.type);
    const accountName = row.type === "TRANSFER" ? `${row.fromAccount?.name ?? ""} → ${row.toAccount?.name ?? ""}` : row.fund?.name ?? row.account?.name ?? "—";
    return <tr key={row.id}><td><strong className="tx-title">{row.description}</strong><small>{row.category?.name ?? row.person?.name ?? row.type.replaceAll("_", " ")}</small></td><td>{new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", year: "numeric", timeZone: "Asia/Dhaka" }).format(new Date(row.occurredAt))}</td><td>{accountName}</td><td><span className={`type-pill type-${row.type.toLowerCase()}`}>{row.type.replaceAll("_", " ")}</span></td><td className={`amount-cell ${positive ? "positive" : row.type === "EXPENSE" ? "negative" : ""}`}>{positive ? "+" : row.type === "EXPENSE" || row.type === "DEBT_REPAYMENT" || row.type === "LEND" ? "−" : ""}{money(row.amount)}</td>{!compact && <td className="row-actions"><button title="Edit transaction" onClick={() => onEdit?.(row)}>Edit</button><button title="Delete transaction" onClick={() => onDelete?.(row.id)}>Delete</button></td>}</tr>;
  })}</tbody></table></div>;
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
