import { getBrowserOfflineEngine } from "./offline-ledger";

export function isOfflineApkMode() {
  return (
    typeof window !== "undefined" &&
    Boolean((window as unknown as { __LEDGER_OFFLINE__?: boolean }).__LEDGER_OFFLINE__)
  );
}

export async function apiRequest<T>(url: string, init?: RequestInit): Promise<T> {
  if (isOfflineApkMode()) {
    const body = typeof init?.body === "string" ? init.body : undefined;
    return getBrowserOfflineEngine().handleRequest<T>(url, {
      method: init?.method,
      body
    });
  }
  const response = await fetch(url, {
    ...init,
    headers: { "Content-Type": "application/json", ...init?.headers }
  });
  const text = await response.text();
  let result: Record<string, unknown> = {};
  if (text) {
    try {
      result = JSON.parse(text) as Record<string, unknown>;
    } catch {
      if (!response.ok) throw new Error(`Server error (${response.status}). Please try again.`);
      throw new Error("Received an invalid response from the server.");
    }
  }
  if (!response.ok) {
    const message = typeof result.error === "string" && result.error ? result.error : `Request failed (${response.status}).`;
    throw new Error(message);
  }
  return result as T;
}

export async function downloadCsvReport(params: URLSearchParams) {
  if (isOfflineApkMode()) {
    const csv = await getBrowserOfflineEngine().buildCsv(params);
    const nativeExporter = (window as unknown as { __LEDGER_EXPORT_CSV__?: (csv: string, filename: string) => Promise<void> }).__LEDGER_EXPORT_CSV__;
    if (nativeExporter) {
      await nativeExporter(csv, "finance-report.csv");
      return;
    }
    const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = objectUrl;
    link.download = "finance-report.csv";
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
    return;
  }
  const query = new URLSearchParams(params);
  query.set("format", "csv");
  window.location.href = `/api/transactions?${query.toString()}`;
}
