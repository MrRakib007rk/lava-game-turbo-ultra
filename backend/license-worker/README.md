# Lava Game Turbo Ultra — Cloudflare License Worker

Zero-dependency Cloudflare Worker backing the 30-day anti-reinstall trial sync and offline-verifiable ECDSA P-256 lifetime license issuance (`LGTU1.<payload>.<sig>`).

## Endpoints
- `POST /v1/trial/sync` — Stores and returns canonical `firstSeenUtcMs` per anonymous `deviceHash` in `TRIAL_KV`.
- `POST /v1/webhook/razorpay` — Verifies `X-Razorpay-Signature` (HMAC-SHA256), validates captured payments `>= 10000` paise (Rs. 100), signs an `LGTU1` license key with `ECDSA_PRIVATE_JWK`, saves to `LICENSE_KV`, and optionally sends receipt email via Resend.
- `POST /v1/license/claim` — Verifies `(paymentId, email)` against `LICENSE_KV` and returns `{ licenseKey }` for in-app claiming.
- `POST /v1/diagnostics/report` — Accepts <= 2 KB strictly non-PII hardware/feature compatibility counters and aggregates them by `diag:model:<manufacturer>_<model>_api<androidSdk>` in `TRIAL_KV`.
- `GET /v1/diagnostics/summary` — Admin-only (`Authorization: Bearer <DIAG_ADMIN_TOKEN>`) summary of aggregated device compatibility stats.

## Deployment Guide

### 1. Generate ECDSA P-256 Keys
```powershell
cd backend/license-worker
node scripts/generate-keys.mjs
```
- Copy `PUBLIC_KEY_SPKI_B64` into `app/build.gradle` -> `LICENSE_PUBLIC_KEY_SPKI_B64` (`githubFull` flavor).
- Keep `private-key.jwk` strictly off Git (already excluded in `.gitignore`).

### 2. Provision Cloudflare KV & Secrets
```powershell
npx wrangler login
npx wrangler kv namespace create TRIAL_KV
npx wrangler kv namespace create LICENSE_KV
```
Update the two namespace `id` values in `wrangler.toml`, then upload your secrets:
```powershell
Get-Content private-key.jwk -Raw | npx wrangler secret put ECDSA_PRIVATE_JWK
npx wrangler secret put RAZORPAY_WEBHOOK_SECRET
# Optional email delivery via Resend:
npx wrangler secret put RESEND_API_KEY
# Admin token for GET /v1/diagnostics/summary:
npx wrangler secret put DIAG_ADMIN_TOKEN
```

### 3. Deploy Worker & Connect Android App
```powershell
npx wrangler deploy
```
Copy your deployed Worker URL (e.g., `https://lava-game-turbo-license.<your-subdomain>.workers.dev`) into `app/build.gradle` (`githubFull`):
- `LICENSE_API_URL`
- `RAZORPAY_PAYMENT_URL` (your Razorpay Payment Page URL)

### 4. Configure Razorpay Webhook
In Razorpay Dashboard -> **Account & Settings -> Webhooks -> Add New Webhook**:
- **URL**: `https://lava-game-turbo-license.<your-subdomain>.workers.dev/v1/webhook/razorpay`
- **Secret**: Same secret passed to `RAZORPAY_WEBHOOK_SECRET`
- **Active Events**: `payment.captured` (and optionally `order.paid`)

## Local Testing / Gift Keys
Generate a valid offline key using your local `private-key.jwk`:
```powershell
node scripts/issue-key.mjs --id TEST-001 --email buyer@example.com
```
