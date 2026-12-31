export interface ServerAiInfo {
  ready: boolean;
  provider: "openrouter" | "gemini" | "none";
  model: string;
}

export interface AiTokenUsage {
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
}

export interface AiJsonResult<T> {
  data: T;
  usage: AiTokenUsage;
  provider: "openrouter" | "gemini";
  model: string;
}

const DEFAULT_OPENROUTER_MODEL = "google/gemini-2.5-flash-lite";
const DEFAULT_GEMINI_MODEL = "gemini-2.5-flash-lite";

export function getActiveServerAiInfo(): ServerAiInfo {
  const openRouterKey = process.env.OPENROUTER_API_KEY?.trim();
  if (openRouterKey) {
    return {
      ready: true,
      provider: "openrouter",
      model: process.env.OPENROUTER_MODEL?.trim() || DEFAULT_OPENROUTER_MODEL,
    };
  }
  const geminiKey = process.env.GEMINI_API_KEY?.trim();
  if (geminiKey) {
    return {
      ready: true,
      provider: "gemini",
      model: process.env.GEMINI_MODEL?.trim() || DEFAULT_GEMINI_MODEL,
    };
  }
  return { ready: false, provider: "none", model: "" };
}

export function stripJsonCodeFence(raw: string): string {
  let text = raw.trim();
  const fenceMatch = text.match(/```(?:json)?\s*([\s\S]*?)\s*```/i);
  if (fenceMatch && fenceMatch[1]) {
    text = fenceMatch[1].trim();
  }
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start >= 0 && end > start) {
    return text.slice(start, end + 1).trim();
  }
  return text;
}

export interface AiCompletionRequest {
  prompt: string;
  temperature?: number;
  imageBase64?: string;
  imageMimeType?: string;
  audioBase64?: string;
  audioFormat?: string;
}

export async function callServerAiJson<T = Record<string, unknown>>(
  req: AiCompletionRequest
): Promise<AiJsonResult<T>> {
  const info = getActiveServerAiInfo();
  if (!info.ready || info.provider === "none") {
    throw new Error("AI server belum dikonfigurasi (set OPENROUTER_API_KEY atau GEMINI_API_KEY di Vercel).");
  }

  const rawResult =
    info.provider === "openrouter"
      ? await callOpenRouter(req, process.env.OPENROUTER_API_KEY!.trim(), info.model)
      : await callGemini(req, process.env.GEMINI_API_KEY!.trim(), info.model);

  const cleaned = stripJsonCodeFence(rawResult.text);
  const parsed = JSON.parse(cleaned) as T;

  return {
    data: parsed,
    usage: rawResult.usage,
    provider: info.provider,
    model: info.model,
  };
}

async function callOpenRouter(
  req: AiCompletionRequest,
  apiKey: string,
  model: string
): Promise<{ text: string; usage: AiTokenUsage }> {
  const contentParts: Array<Record<string, unknown>> = [
    { type: "text", text: req.prompt },
  ];

  if (req.imageBase64) {
    const mime = req.imageMimeType || "image/jpeg";
    contentParts.push({
      type: "image_url",
      image_url: { url: `data:${mime};base64,${req.imageBase64}` },
    });
  }

  if (req.audioBase64) {
    contentParts.push({
      type: "input_audio",
      input_audio: {
        data: req.audioBase64,
        format: (req.audioFormat || "m4a").toLowerCase(),
      },
    });
  }

  const messageContent = contentParts.length === 1 ? req.prompt : contentParts;

  const doPost = async (withJsonFormat: boolean) => {
    const body: Record<string, unknown> = {
      model,
      temperature: req.temperature ?? 0,
      usage: { include: true },
      messages: [{ role: "user", content: messageContent }],
    };
    if (withJsonFormat) {
      body.response_format = { type: "json_object" };
    }

    const res = await fetch("https://openrouter.ai/api/v1/chat/completions", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
        "HTTP-Referer": "https://bagirata.app",
        "X-Title": "BagiRata",
      },
      body: JSON.stringify(body),
    });

    const text = await res.text();
    return { ok: res.ok, status: res.status, text };
  };

  let attempt = await doPost(true);
  if (!attempt.ok && attempt.status === 400 && /response_format/i.test(attempt.text)) {
    attempt = await doPost(false);
  }

  if (!attempt.ok) {
    let errMsg = `HTTP ${attempt.status}`;
    try {
      const parsed = JSON.parse(attempt.text) as { error?: { message?: string } };
      if (parsed.error?.message) errMsg = parsed.error.message;
    } catch {
      // keep HTTP status
    }
    throw new Error(`OpenRouter API error: ${errMsg}`);
  }

  const data = JSON.parse(attempt.text) as {
    choices?: Array<{ message?: { content?: string | Array<{ text?: string }> } }>;
    usage?: {
      prompt_tokens?: number;
      completion_tokens?: number;
      total_tokens?: number;
    };
  };

  const content = data.choices?.[0]?.message?.content;
  const text =
    typeof content === "string"
      ? content
      : Array.isArray(content)
        ? content.map((part) => part.text ?? "").join("")
        : "";
  if (!text) throw new Error("Respons OpenRouter kosong.");

  let promptTokens = Math.max(0, Number(data.usage?.prompt_tokens ?? 0));
  let completionTokens = Math.max(0, Number(data.usage?.completion_tokens ?? 0));
  let totalTokens = Math.max(
    promptTokens + completionTokens,
    Number(data.usage?.total_tokens ?? 0)
  );
  if (totalTokens === 0) {
    // Fallback estimate only when an upstream provider omits the usage block
    promptTokens = Math.max(1, Math.ceil(req.prompt.length / 4));
    completionTokens = Math.max(1, Math.ceil(text.length / 4));
    totalTokens = promptTokens + completionTokens;
  }

  return {
    text,
    usage: { promptTokens, completionTokens, totalTokens },
  };
}

async function callGemini(
  req: AiCompletionRequest,
  apiKey: string,
  model: string
): Promise<{ text: string; usage: AiTokenUsage }> {
  const parts: Array<Record<string, unknown>> = [{ text: req.prompt }];

  if (req.imageBase64) {
    parts.push({
      inline_data: {
        mime_type: req.imageMimeType || "image/jpeg",
        data: req.imageBase64,
      },
    });
  }

  if (req.audioBase64) {
    const format = (req.audioFormat || "m4a").toLowerCase();
    const mimeType =
      format === "wav"
        ? "audio/wav"
        : format === "mp3"
          ? "audio/mpeg"
          : format === "ogg"
            ? "audio/ogg"
            : "audio/mp4";
    parts.push({
      inline_data: {
        mime_type: mimeType,
        data: req.audioBase64,
      },
    });
  }

  const res = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(apiKey)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [{ parts }],
        generationConfig: {
          temperature: req.temperature ?? 0,
          responseMimeType: "application/json",
        },
      }),
    }
  );

  const text = await res.text();
  if (!res.ok) {
    let errMsg = `HTTP ${res.status}`;
    try {
      const parsed = JSON.parse(text) as { error?: { message?: string } };
      if (parsed.error?.message) errMsg = parsed.error.message;
    } catch {
      // keep HTTP status
    }
    throw new Error(`Gemini API error: ${errMsg}`);
  }

  const data = JSON.parse(text) as {
    candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
    usageMetadata?: {
      promptTokenCount?: number;
      candidatesTokenCount?: number;
      totalTokenCount?: number;
    };
  };
  const out = data.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!out) throw new Error("Respons Gemini kosong.");

  const promptTokens = Math.max(0, Number(data.usageMetadata?.promptTokenCount ?? 0));
  const completionTokens = Math.max(0, Number(data.usageMetadata?.candidatesTokenCount ?? 0));
  const totalTokens = Math.max(
    promptTokens + completionTokens,
    Number(data.usageMetadata?.totalTokenCount ?? 0)
  );

  return {
    text: out,
    usage: { promptTokens, completionTokens, totalTokens },
  };
}
