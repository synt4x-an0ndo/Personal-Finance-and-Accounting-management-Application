import { NextRequest, NextResponse } from "next/server";

export const runtime = "nodejs";

const GROQ_TRANSCRIBE_URL = "https://api.groq.com/openai/v1/audio/transcriptions";

function resolveApiKey(req: NextRequest): string {
  return (process.env.GROQ_API_KEY || req.headers.get("x-ai-key") || "").trim();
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

  try {
    const incoming = await req.formData();
    const file = incoming.get("file");
    if (!file || !(file instanceof Blob)) {
      return NextResponse.json({ error: { message: "Audio file is required." } }, { status: 400 });
    }

    const upstream = new FormData();
    upstream.append("model", "whisper-large-v3-turbo");
    upstream.append("response_format", "json");
    const prompt = incoming.get("prompt");
    if (typeof prompt === "string" && prompt.trim()) {
      upstream.append("prompt", prompt);
    }
    const fileName = (file as File).name || "voice.m4a";
    upstream.append("file", file, fileName);

    const res = await fetch(GROQ_TRANSCRIBE_URL, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${apiKey}`
      },
      body: upstream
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
      { error: { message: err instanceof Error ? err.message : "Voice transcription failed." } },
      { status: 500 }
    );
  }
}
