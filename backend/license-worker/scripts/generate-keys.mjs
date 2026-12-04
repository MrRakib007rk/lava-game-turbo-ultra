#!/usr/bin/env node
import { webcrypto } from "node:crypto";
import { writeFileSync } from "node:fs";
import { resolve, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = dirname(fileURLToPath(import.meta.url));
const outPrivatePath = resolve(__dirname, "..", "private-key.jwk");

const keyPair = await webcrypto.subtle.generateKey(
  { name: "ECDSA", namedCurve: "P-256" },
  true,
  ["sign", "verify"]
);

const publicSpki = await webcrypto.subtle.exportKey("spki", keyPair.publicKey);
const privateJwk = await webcrypto.subtle.exportKey("jwk", keyPair.privateKey);
const publicSpkiB64 = Buffer.from(publicSpki).toString("base64");

writeFileSync(outPrivatePath, JSON.stringify(privateJwk, null, 2) + "\n", { mode: 0o600 });

console.log("=== ECDSA P-256 LICENSE KEYPAIR GENERATED ===");
console.log("");
console.log("1. Paste this PUBLIC_KEY_SPKI_B64 into app/build.gradle (LICENSE_PUBLIC_KEY_SPKI_B64):");
console.log(publicSpkiB64);
console.log("");
console.log(`2. Private JWK saved locally (gitignored): ${outPrivatePath}`);
console.log("   Upload to Cloudflare Worker via:");
console.log("   Get-Content private-key.jwk -Raw | npx wrangler secret put ECDSA_PRIVATE_JWK");
