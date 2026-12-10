# Honey's Gambit match authority (Cloudflare Worker)

This service validates online UCI moves with chess.js, writes the authoritative FEN/move log
using Firebase Admin REST access, and computes Elo only when a server-validated game ends.
Client apps must never write `ratings`, `moveLog`, `result`, or completed match state.

## One-time Cloudflare setup

1. Install Node.js 20+ and Wrangler: `npm install` in this directory.
2. Create a Cloudflare account and authenticate with `npx wrangler login`.
3. Create a Firebase service account in the Firebase project (Project settings → Service accounts).
   Keep the JSON private; do not commit it or paste it into source files.
4. Deploy secrets:
   `npx wrangler secret put FIREBASE_SERVICE_ACCOUNT_JSON` and paste the full service-account JSON.
5. Confirm `FIREBASE_PROJECT_ID` in wrangler.toml matches the Firebase project ID.
6. Deploy with `npm run deploy`, then set Android build environment variable
   `RATING_API_BASE_URL` to the deployed Worker URL (for example, your actual
   `https://honeys-gambit-match-authority.<account>.workers.dev` URL).
7. Rebuild the Android app. Until this URL and secret are configured, rated online
   matches intentionally fail closed rather than accepting client-forged results.

## Important operational note

The service uses Stockfish-independent legal move validation. A match is rated only
after checkmate, stalemate/draw, or resignation. The current release's draw-agreement
UI must be wired to a server-side mutual-acceptance endpoint before agreed draws can
be rated. Service-account keys are production secrets and must remain in Cloudflare.
