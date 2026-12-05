const { env } = require('../config/env');
const AppError = require('../utils/AppError');

const GEMINI_API_BASE = 'https://generativelanguage.googleapis.com/v1beta/models';

function isPlaceholderKey(apiKey) {
  const normalized = String(apiKey || '').trim().toLowerCase();
  return !normalized || normalized === 'your_gemini_api_key' || normalized.startsWith('replace_with_');
}

function stripMarkdownJsonFences(text) {
  const trimmed = String(text || '').trim();
  if (trimmed.startsWith('```')) {
    return trimmed
      .replace(/^```(?:json)?\s*/i, '')
      .replace(/\s*```$/i, '')
      .trim();
  }
  return trimmed;
}

/**
 * Dedicated Gemini API client service wrapping REST calls with timeouts,
 * key checks, JSON parsing, and sanitized error handling.
 */
function createGeminiService({
  getConfig = () => env.gemini,
  fetchFn = typeof fetch === 'function' ? fetch.bind(globalThis) : null,
} = {}) {
  function assertConfigured() {
    const config = getConfig() || {};
    if (isPlaceholderKey(config.apiKey)) {
      throw new AppError(
        'AI service is not configured. Missing GEMINI_API_KEY on the server.',
        503
      );
    }
    const model = String(config.model || '').trim() || 'gemini-2.5-flash';
    if (model.toLowerCase() === 'your_model_name') {
      throw new AppError(
        'AI service is not configured properly. Set GEMINI_MODEL on the server.',
        503
      );
    }
    return {
      apiKey: String(config.apiKey).trim(),
      model,
      timeoutMs: Number(config.timeoutMs) > 0 ? Number(config.timeoutMs) : 20000,
    };
  }

  async function generateContent({
    systemInstruction,
    contents,
    responseMimeType = 'application/json',
    responseSchema = undefined,
    temperature = 0.3,
  }) {
    const { apiKey, model, timeoutMs } = assertConfigured();
    if (!fetchFn) {
      throw new AppError('HTTP client unavailable for AI service.', 500);
    }

    const endpoint = `${GEMINI_API_BASE}/${encodeURIComponent(model)}:generateContent`;
    const body = {
      contents,
      generationConfig: {
        temperature,
        responseMimeType,
        ...(responseSchema ? { responseSchema } : {}),
      },
      ...(systemInstruction
        ? {
            systemInstruction: {
              parts: [{ text: systemInstruction }],
            },
          }
        : {}),
    };

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);

    let response;
    try {
      response = await fetchFn(endpoint, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'x-goog-api-key': apiKey,
        },
        body: JSON.stringify(body),
        signal: controller.signal,
      });
    } catch (err) {
      if (err && err.name === 'AbortError') {
        throw new AppError('AI request timed out. Please try again.', 504);
      }
      throw new AppError('Unable to reach the AI service right now. Please try again.', 502);
    } finally {
      clearTimeout(timer);
    }

    let payload = null;
    try {
      payload = await response.json();
    } catch (_err) {
      payload = null;
    }

    if (!response.ok) {
      if (response.status === 429) {
        throw new AppError('AI service is temporarily busy. Please try again shortly.', 429);
      }
      if (response.status === 401 || response.status === 403) {
        throw new AppError(
          'AI provider rejected the server configuration. Please verify GEMINI_API_KEY.',
          502
        );
      }
      throw new AppError('AI generation failed. Please try again shortly.', 502);
    }

    const parts = payload?.candidates?.[0]?.content?.parts || [];
    const text = parts
      .map((part) => (typeof part.text === 'string' ? part.text : ''))
      .join('')
      .trim();

    if (!text) {
      throw new AppError('AI service returned an empty response. Please try again.', 502);
    }

    if (responseMimeType === 'application/json') {
      try {
        return JSON.parse(stripMarkdownJsonFences(text));
      } catch (_err) {
        throw new AppError('AI service returned an invalid structured response. Please retry.', 502);
      }
    }

    return text;
  }

  return {
    assertConfigured,
    generateContent,
  };
}

module.exports = {
  createGeminiService,
  isPlaceholderKey,
};
