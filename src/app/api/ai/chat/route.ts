import { NextRequest, NextResponse } from "next/server";

export const runtime = "nodejs";

const GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions";
const GROQ_MODELS_URL = "https://api.groq.com/openai/v1/models";

const PREFERRED_MODELS = [
  "openai/gpt-oss-120b",
  "openai/gpt-oss-20b",
  "qwen/qwen3.8-27b",
  "qwen/qwen3-32b"
];

function resolveApiKey(req: NextRequest): string {
  return (process.env.GROQ_API_KEY || req.headers.get("x-ai-key") || "").trim();
}

async function fetchAvailableChatModels(apiKey: string): Promise<string[]> {
  try {
    const res = await fetch(GROQ_MODELS_URL, {
      headers: {
        Authorization: `Bearer ${apiKey}`,
        "Content-Type": "application/json"
      }
    });
    if (!res.ok) return [];
    const data = (await res.json()) as { data?: Array<{ id?: string; active?: boolean }> };
    const raw = (data.data ?? [])
      .filter((m) => m.id && m.active !== false)
      .map((m) => m.id!.trim())
      .filter((id) => {
        const lower = id.toLowerCase();
        return (
          !lower.includes("whisper") &&
          !lower.includes("orpheus") &&
          !lower.includes("guard") &&
          !lower.includes("safeguard") &&
          !lower.includes("tts") &&
          !lower.includes("embed")
        );
      });
    const preferred = PREFERRED_MODELS.filter((m) => raw.includes(m));
    const others = raw.filter((m) => !preferred.includes(m)).sort();
    return [...preferred, ...others];
  } catch {
    return [];
  }
}

async function callUpstreamChat(apiKey: string, payload: Record<string, unknown>) {
  const res = await fetch(GROQ_CHAT_URL, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify(payload)
  });
  const text = await res.text();
  let json: Record<string, unknown> = {};
  try {
    json = JSON.parse(text) as Record<string, unknown>;
  } catch {
    json = { error: { message: text || `Upstream HTTP ${res.status}` } };
  }
  return { ok: res.ok, status: res.status, json };
}

export async function POST(req: NextRequest) {
  const apiKey = resolveApiKey(req);
  if (!apiKey) {
    return NextResponse.json(
      {
        error: {
          message:
            "Shared AI service key is not configured on the server yet. Set GROQ_API_KEY in server environment or add an optional AI key in Settings."
        }
      },
      { status: 503 }
    );
  }

  let body: Record<string, unknown>;
  try {
    body = (await req.json()) as Record<string, unknown>;
  } catch {
    return NextResponse.json({ error: { message: "Invalid JSON body." } }, { status: 400 });
  }

  const initialModel =
    typeof body.model === "string" && body.model.trim() ? body.model.trim() : PREFERRED_MODELS[0];

  const basePayload: Record<string, unknown> = {
    model: initialModel,
    messages: body.messages ?? [],
    temperature: typeof body.temperature === "number" ? body.temperature : 0.15,
    max_tokens: typeof body.max_tokens === "number" ? body.max_tokens : 2500
  };
  if (body.response_format) {
    basePayload.response_format = body.response_format;
  }

  let result = await callUpstreamChat(apiKey, basePayload);
  if (result.ok) {
    return NextResponse.json({ ...result.json, usedModel: initialModel });
  }

  const errMsg = String((result.json.error as { message?: string } | undefined)?.message ?? "");
  const errLower = errMsg.toLowerCase();

  if (errLower.includes("response_format") || errLower.includes("json_object")) {
    const noFmt = { ...basePayload };
    delete noFmt.response_format;
    result = await callUpstreamChat(apiKey, noFmt);
    if (result.ok) {
      return NextResponse.json({ ...result.json, usedModel: initialModel });
    }
  }

  const isModelErr =
    errLower.includes("does not exist") ||
    errLower.includes("do not have access") ||
    errLower.includes("model_not_found") ||
    errLower.includes("decommissioned");

  if (isModelErr) {
    const available = await fetchAvailableChatModels(apiKey);
    const candidates = Array.from(
      new Set([...available, ...PREFERRED_MODELS].filter((m) => m !== initialModel))
    ).slice(0, 4);

    for (const candidate of candidates) {
      const attempt = await callUpstreamChat(apiKey, { ...basePayload, model: candidate });
      if (attempt.ok) {
        return NextResponse.json({ ...attempt.json, usedModel: candidate });
      }
      const attemptErr = String(
        (attempt.json.error as { message?: string } | undefined)?.message ?? ""
      ).toLowerCase();
      if (attemptErr.includes("response_format") || attemptErr.includes("json_object")) {
        const noFmt: Record<string, unknown> = { ...basePayload, model: candidate };
        delete noFmt.response_format;
        const retry = await callUpstreamChat(apiKey, noFmt);
        if (retry.ok) {
          return NextResponse.json({ ...retry.json, usedModel: candidate });
        }
      }
    }
  }

  return NextResponse.json(result.json, { status: result.status });
}
