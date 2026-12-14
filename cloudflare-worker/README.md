# Azalia Cloudflare AI backend

This Worker provides the OpenAI-compatible endpoint used by the Android app:
- GET /health
- POST /v1/chat/completions

It uses the Cloudflare Workers AI binding. No provider API key is embedded in the Android APK.

## Deploy (account owner action required)

1. Create/sign in to a Cloudflare account.
2. Install Node.js, then run: `npm install -g wrangler`
3. In this directory run: `wrangler login`
4. Deploy: `wrangler deploy`
5. Optional but strongly recommended: set a private access token:
   `wrangler secret put AZALIA_ACCESS_TOKEN`
6. Test `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/health`.
7. Enter the Worker URL in Azalia Settings as the server URL.

If you set AZALIA_ACCESS_TOKEN, the Android client must send it as a Bearer token. The current APK settings screen does not yet include a token field; do not enable the secret until that client update is installed.

## Limits

Workers AI has a daily free allocation and requests stop or require a paid plan after limits are reached. This is not unlimited hosting. Check current Cloudflare pricing before production use.
