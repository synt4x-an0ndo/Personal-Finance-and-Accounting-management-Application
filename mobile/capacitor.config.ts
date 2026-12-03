import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "com.ledger.personalfinance",
  appName: "Ledger",
  webDir: "dist",
  android: {
    allowMixedContent: false
  }
};

export default config;
