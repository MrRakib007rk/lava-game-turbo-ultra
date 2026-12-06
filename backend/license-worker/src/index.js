/**
 * Cloudflare Worker: Lava Game Turbo Ultra License & 30-Day Trial Authority
 * Uses built-in WebCrypto (HMAC-SHA256 for Razorpay webhooks, ECDSA P-256 SHA-256 for LGTU1 keys).
 * Zero external npm crypto dependencies.
 */

const TRIAL_PREFIX = "trial:";
const PAYMENT_PREFIX = "payment:";
const DIAG_PREFIX = "diag:model:";
const MAX_DIAG_BYTES = 2048;
const DAY_MS = 24 * 60 * 60 * 1000;

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }

    const url = new URL(request.url);
    try {
      if (request.method === "GET" && url.pathname === "/health") {
        return jsonResponse({ ok: true, service: "lava-game-turbo-license" }, 200);
      }
      if (request.method === "POST" && url.pathname === "/v1/trial/sync") {
        return await handleTrialSync(request, env);
      }
      if (request.method === "POST" && url.pathname === "/v1/webhook/razorpay") {
        return await handleRazorpayWebhook(request, env);
      }
      if (request.method === "POST" && url.pathname === "/v1/license/claim") {
        return await handleLicenseClaim(request, env);
      }
      if (request.method === "POST" && url.pathname === "/v1/diagnostics/report") {
        return await handleDiagnosticsReport(request, env);
      }
      if (request.method === "GET" && url.pathname === "/v1/diagnostics/summary") {
        return await handleDiagnosticsSummary(request, env);
      }
      return jsonResponse({ error: "Not found" }, 404);
    } catch (err) {
      return jsonResponse({ error: err?.message || "Internal server error" }, 500);
    }
  },
};

async function handleTrialSync(request, env) {
  let body;
  try {
    body = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400);
  }

  const deviceHash = typeof body?.deviceHash === "string" ? body.deviceHash.trim() : "";
  if (!/^[a-fA-F0-9]{32,128}$/.test(deviceHash)) {
    return jsonResponse({ error: "Invalid deviceHash" }, 400);
  }

  const kvKey = `${TRIAL_PREFIX}${deviceHash.toLowerCase()}`;
  const nowMs = Date.now();
  const trialDays = Math.max(1, parseInt(env.TRIAL_DAYS || "30", 10) || 30);

  let record = await env.TRIAL_KV.get(kvKey, { type: "json" });
  let firstSeenUtcMs;
  if (record && typeof record.firstSeenUtcMs === "number" && record.firstSeenUtcMs > 0) {
    firstSeenUtcMs = record.firstSeenUtcMs;
  } else {
    firstSeenUtcMs = nowMs;
    await env.TRIAL_KV.put(kvKey, JSON.stringify({ firstSeenUtcMs, updatedAt: nowMs }));
  }

  const totalTrialMs = trialDays * DAY_MS;
  const elapsedMs = Math.max(0, nowMs - firstSeenUtcMs);
  const remainingMs = Math.max(0, totalTrialMs - elapsedMs);
  const daysRemaining = remainingMs > 0 ? Math.ceil(remainingMs / DAY_MS) : 0;
  const isExpired = remainingMs <= 0;

  return jsonResponse({
    serverUtcMs: nowMs,
    firstSeenUtcMs,
    trialDays,
    daysRemaining,
    isExpired,
  }, 200);
}

async function handleRazorpayWebhook(request, env) {
  if (!env.RAZORPAY_WEBHOOK_SECRET || !env.ECDSA_PRIVATE_JWK) {
    return jsonResponse({ error: "Server secrets not configured" }, 500);
  }

  const sigHeader = (request.headers.get("X-Razorpay-Signature") || "").trim();
  if (!sigHeader) {
    return jsonResponse({ error: "Missing webhook signature" }, 401);
  }

  const rawBody = await request.text();
  const validSig = await verifyHmacSha256Hex(rawBody, env.RAZORPAY_WEBHOOK_SECRET, sigHeader);
  if (!validSig) {
    return jsonResponse({ error: "Invalid webhook signature" }, 401);
  }

  let eventPayload;
  try {
    eventPayload = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "Malformed webhook JSON" }, 400);
  }

  const eventName = String(eventPayload?.event || "");
  if (eventName !== "payment.captured" && eventName !== "order.paid") {
    return jsonResponse({ ok: true, ignored: true, event: eventName }, 200);
  }

  const entity = eventPayload?.payload?.payment?.entity;
  if (!entity || !entity.id) {
    return jsonResponse({ error: "Missing payment entity" }, 400);
  }

  const minPaise = Math.max(100, parseInt(env.MIN_AMOUNT_PAISE || "10000", 10) || 10000);
  const amount = Number(entity.amount || 0);
  const captured = entity.captured === true || entity.status === "captured";
  if (!captured || amount < minPaise) {
    return jsonResponse({ ok: true, ignored: true, reason: "Uncaptured or below minimum amount" }, 200);
  }

  const paymentId = String(entity.id).trim();
  const rawEmail = String(entity.email || entity.notes?.email || "").trim().toLowerCase();
  const kvKey = `${PAYMENT_PREFIX}${paymentId}`;

  const existing = await env.LICENSE_KV.get(kvKey, { type: "json" });
  if (existing && existing.licenseKey) {
    return jsonResponse({ ok: true, duplicate: true, paymentId }, 200);
  }

  const licenseKey = await signLicenseKey(env.ECDSA_PRIVATE_JWK, {
    v: 1,
    id: paymentId,
    email: rawEmail,
    iat: Math.floor(Date.now() / 1000),
  });

  await env.LICENSE_KV.put(kvKey, JSON.stringify({
    licenseKey,
    paymentId,
    email: rawEmail,
    amount,
    createdAt: Date.now(),
  }));

  if (env.RESEND_API_KEY && rawEmail) {
    await sendReceiptEmail(env.RESEND_API_KEY, env.FROM_EMAIL, rawEmail, paymentId, licenseKey);
  }

  return jsonResponse({ ok: true, paymentId }, 200);
}

async function handleLicenseClaim(request, env) {
  let body;
  try {
    body = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400);
  }

  const paymentId = typeof body?.paymentId === "string" ? body.paymentId.trim() : "";
  const email = typeof body?.email === "string" ? body.email.trim().toLowerCase() : "";
  if (!paymentId || !email) {
    return jsonResponse({ error: "paymentId and email are required" }, 400);
  }

  const record = await env.LICENSE_KV.get(`${PAYMENT_PREFIX}${paymentId}`, { type: "json" });
  if (!record || !record.licenseKey) {
    return jsonResponse({ error: "Payment record not found" }, 404);
  }

  const storedEmail = String(record.email || "").trim().toLowerCase();
  if (!storedEmail || storedEmail !== email) {
    return jsonResponse({ error: "Email does not match payment record" }, 403);
  }

  return jsonResponse({
    paymentId: record.paymentId,
    licenseKey: record.licenseKey,
  }, 200);
}

function sanitizeDiagString(val, maxLen = 64) {
  if (typeof val !== "string") return "";
  return val.replace(/[\u0000-\u001F\u007F]/g, " ").trim().slice(0, maxLen);
}

function slugDiagKeyPart(val, fallback) {
  const cleaned = sanitizeDiagString(val, 48)
    .toLowerCase()
    .replace(/[^a-z0-9._-]+/g, "_")
    .replace(/^_+|_+$/g, "");
  return cleaned || fallback;
}

function clampInt(val, min, max, fallback) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, Math.trunc(n)));
}

async function handleDiagnosticsReport(request, env) {
  const rawBody = await request.text();
  if (new TextEncoder().encode(rawBody).length > MAX_DIAG_BYTES) {
    return jsonResponse({ error: "Diagnostics payload exceeds 2 KB limit" }, 413);
  }

  let body;
  try {
    body = JSON.parse(rawBody);
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400);
  }
  if (!body || typeof body !== "object" || Array.isArray(body)) {
    return jsonResponse({ error: "Diagnostics payload must be a JSON object" }, 400);
  }

  const manufacturer = sanitizeDiagString(body.manufacturer, 64) || "Unknown";
  const model = sanitizeDiagString(body.model, 64) || "Unknown";
  const socModel = sanitizeDiagString(body.socModel, 64) || "Unknown";
  const appVersion = sanitizeDiagString(body.appVersion, 32) || "unknown";
  const flavor = sanitizeDiagString(body.flavor, 32) || "unknown";
  const androidSdk = clampInt(body.androidSdk, 1, 99, 0);
  const versionCode = clampInt(body.versionCode, 0, 1_000_000, 0);
  const cpuPolicyCount = clampInt(body.cpuPolicyCount, 0, 32, 0);

  if (androidSdk <= 0) {
    return jsonResponse({ error: "Invalid androidSdk" }, 400);
  }

  const kvKey = `${DIAG_PREFIX}${slugDiagKeyPart(manufacturer, "unknown")}_${slugDiagKeyPart(model, "device")}_api${androidSdk}`;
  const existing = await env.TRIAL_KV.get(kvKey, { type: "json" });

  const updated = {
    manufacturer,
    model,
    socModel,
    androidSdk,
    cpuPolicyCount: Math.max(clampInt(existing?.cpuPolicyCount, 0, 32, 0), cpuPolicyCount),
    reports: (Number(existing?.reports) || 0) + 1,
    shizukuActiveCount: (Number(existing?.shizukuActiveCount) || 0) + (body.shizukuActive === true ? 1 : 0),
    fpsOkCount: (Number(existing?.fpsOkCount) || 0) + (body.fpsMonitorOk === true ? 1 : 0),
    bigClusterOkCount: (Number(existing?.bigClusterOkCount) || 0) + (body.cpuBigClusterReadable === true ? 1 : 0),
    adpfCount: (Number(existing?.adpfCount) || 0) + (body.adpfSupported === true ? 1 : 0),
    blurSupportedCount: (Number(existing?.blurSupportedCount) || 0) + (body.blurSupported === true ? 1 : 0),
    batteryWattsOkCount: (Number(existing?.batteryWattsOkCount) || 0) + (body.batteryWattsReadable === true ? 1 : 0),
    lastAppVersion: appVersion,
    lastVersionCode: versionCode,
    lastFlavor: flavor,
    updatedAtUtc: new Date().toISOString(),
  };

  await env.TRIAL_KV.put(kvKey, JSON.stringify(updated));
  return jsonResponse({ ok: true, key: kvKey }, 200);
}

async function handleDiagnosticsSummary(request, env) {
  const expectedToken = typeof env.DIAG_ADMIN_TOKEN === "string" ? env.DIAG_ADMIN_TOKEN.trim() : "";
  if (!expectedToken) {
    return jsonResponse({ error: "Forbidden" }, 403);
  }

  const authHeader = (request.headers.get("Authorization") || "").trim();
  if (!authHeader.toLowerCase().startsWith("bearer ")) {
    return jsonResponse({ error: "Forbidden" }, 403);
  }
  const providedToken = authHeader.slice(7).trim();
  if (!providedToken || !timingSafeEqual(providedToken, expectedToken)) {
    return jsonResponse({ error: "Forbidden" }, 403);
  }

  const keyNames = [];
  let cursor;
  do {
    const page = await env.TRIAL_KV.list({ prefix: DIAG_PREFIX, cursor });
    for (const k of page.keys || []) {
      keyNames.push(k.name);
    }
    cursor = page.list_complete ? undefined : page.cursor;
  } while (cursor);

  const models = [];
  for (const name of keyNames) {
    const item = await env.TRIAL_KV.get(name, { type: "json" });
    if (item && typeof item === "object") {
      models.push({ key: name, ...item });
    }
  }
  models.sort((a, b) => (Number(b.reports) || 0) - (Number(a.reports) || 0));

  return jsonResponse({ count: models.length, models }, 200);
}

async function signLicenseKey(privateJwkJson, payloadObj) {
  const jwk = JSON.parse(privateJwkJson);
  const privateKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "ECDSA", namedCurve: "P-256" },
    false,
    ["sign"]
  );
  const payloadBytes = new TextEncoder().encode(JSON.stringify(payloadObj));
  const payloadB64 = toBase64Url(payloadBytes);
  const signingInput = new TextEncoder().encode(`LGTU1.${payloadB64}`);
  const sigBuf = await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    privateKey,
    signingInput
  );
  const sigB64 = toBase64Url(new Uint8Array(sigBuf));
  return `LGTU1.${payloadB64}.${sigB64}`;
}

async function verifyHmacSha256Hex(rawBody, secret, expectedHex) {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const mac = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(rawBody));
  const actualHex = Array.from(new Uint8Array(mac))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
  return timingSafeEqual(actualHex, expectedHex.toLowerCase());
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function toBase64Url(bytes) {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

async function sendReceiptEmail(apiKey, fromEmail, toEmail, paymentId, licenseKey) {
  const from = fromEmail || "Lava Game Turbo <onboarding@resend.dev>";
  const textBody = [
    "Thank you for unlocking Lava // Game Turbo Ultra Pro (Lifetime).",
    "",
    `Payment ID: ${paymentId}`,
    `License Key: ${licenseKey}`,
    "",
    "Activation steps:",
    "1. Open Game Turbo Ultra -> Settings -> License & Trial -> Unlock / Manage License.",
    "2. Paste your License Key above and tap ACTIVATE (works completely offline).",
    "   Alternatively, tap CLAIM BY PAYMENT ID using your Payment ID and checkout email.",
  ].join("\n");

  await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      from,
      to: [toEmail],
      subject: "Your Lava Game Turbo Ultra Pro License Key",
      text: textBody,
    }),
  });
}

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, X-Razorpay-Signature, Authorization",
  };
}

function jsonResponse(data, status) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json",
      ...corsHeaders(),
    },
  });
}
