#!/usr/bin/env node
import { webcrypto } from "node:crypto";
import { readFileSync } from "node:fs";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);

function readArg(flag, fallback = "") {
  const idx = args.indexOf(flag);
  return idx >= 0 && idx + 1 < args.length ? args[idx + 1] : fallback;
}

const keyPath = resolve(readArg("--key", resolve(__dirname, "..", "private-key.jwk")));
const id = readArg("--id", `GIFT-${Date.now()}`);
const email = readArg("--email", "").trim().toLowerCase();

const jwk = JSON.parse(readFileSync(keyPath, "utf8"));
const privateKey = await webcrypto.subtle.importKey(
  "jwk",
  jwk,
  { name: "ECDSA", namedCurve: "P-256" },
  false,
  ["sign"]
);

const payloadObj = {
  v: 1,
  id,
  email,
  iat: Math.floor(Date.now() / 1000),
};

function toBase64Url(buf) {
  return Buffer.from(buf).toString("base64url");
}

const payloadB64 = toBase64Url(Buffer.from(JSON.stringify(payloadObj), "utf8"));
const signingInput = Buffer.from(`LGTU1.${payloadB64}`, "utf8");
const rawSig = await webcrypto.subtle.sign(
  { name: "ECDSA", hash: "SHA-256" },
  privateKey,
  signingInput
);
const sigB64 = toBase64Url(rawSig);
console.log(`LGTU1.${payloadB64}.${sigB64}`);
