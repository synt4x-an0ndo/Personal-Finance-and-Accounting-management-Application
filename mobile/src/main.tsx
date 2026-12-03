import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { Capacitor } from "@capacitor/core";
import { Directory, Encoding, Filesystem } from "@capacitor/filesystem";
import { Share } from "@capacitor/share";
import "../../src/app/globals.css";
import Home from "../../src/app/page";

const globalWin = window as unknown as {
  __LEDGER_OFFLINE__?: boolean;
  __LEDGER_EXPORT_CSV__?: (csv: string, filename: string) => Promise<void>;
};

globalWin.__LEDGER_OFFLINE__ = true;
globalWin.__LEDGER_EXPORT_CSV__ = async (csv: string, filename: string) => {
  if (Capacitor.isNativePlatform()) {
    const result = await Filesystem.writeFile({
      path: filename,
      data: csv,
      directory: Directory.Cache,
      encoding: Encoding.UTF8
    });
    await Share.share({
      title: "Ledger CSV Export",
      text: "Personal Finance Ledger Report",
      url: result.uri,
      dialogTitle: "Save or share CSV report"
    });
    return;
  }
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = objectUrl;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
};

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <Home />
  </StrictMode>
);
