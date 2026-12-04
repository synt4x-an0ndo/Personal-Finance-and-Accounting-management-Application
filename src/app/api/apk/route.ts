import { promises as fs } from "node:fs";
import path from "node:path";

export const runtime = "nodejs";

export async function GET() {
  const fileName = "my-hisab-v1.5.4-release.apk";
  const apkPath = path.join(process.cwd(), "public", "downloads", fileName);

  try {
    const buffer = await fs.readFile(apkPath);
    return new Response(buffer, {
      status: 200,
      headers: {
        "Content-Type": "application/vnd.android.package-archive",
        "Content-Disposition": `attachment; filename="${fileName}"`,
        "Content-Length": String(buffer.byteLength),
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff"
      }
    });
  } catch {
    return new Response("APK not found", { status: 404 });
  }
}
