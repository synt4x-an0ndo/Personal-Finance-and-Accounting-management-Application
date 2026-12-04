import { NextRequest, NextResponse } from "next/server";

export const runtime = "nodejs";

const GROQ_MODELS_URL = "https://api.groq.com/openai/v1/models";

export async function GET(req: NextRequest) {
  const apiKey = (process.env.GROQ_API_KEY || req.headers.get("x-ai-key") || "").trim();
  if (!apiKey) {
    return NextResponse.json(
      {
        error: {
          message:
            "Shared AI service key is not configured on the server yet. Set GROQ_API_KEY in server environment."
        }
      },
      { status: 503 }
    );
  }

  try {
    const res = await fetch(GROQ_MODELS_URL, {
      headers: {
        Authorization: `Bearer ${apiKey}`,
        "Content-Type": "application/json"
      }
    });
    const text = await res.text();
    let json: Record<string, unknown> = {};
    try {
      json = JSON.parse(text) as Record<string, unknown>;
    } catch {
      json = { error: { message: text || `Upstream HTTP ${res.status}` } };
    }
    return NextResponse.json(json, { status: res.status });
  } catch (err) {
    return NextResponse.json(
      { error: { message: err instanceof Error ? err.message : "Failed to load models." } },
      { status: 500 }
    );
  }
}
