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
6. Deploy with `npm run deploy`, then add a GitHub repository Actions secret named
   `RATING_API_BASE_URL` containing the exact deployed Worker URL.
7. Publish the repository's updated `database.rules.json` in Firebase Realtime
   Database → Rules. This denies client writes to match positions and ratings;
   Admin SDK writes from this Worker bypass those client rules.
8. Rebuild the Android app. Until the Worker URL, service-account secret and new
   Firebase rules are configured, online move submission intentionally fails closed
   rather than accepting client-forged FENs or Elo results.

## Important operational note

The service uses Stockfish-independent legal move validation. A match is rated only
after checkmate, stalemate/draw, or resignation. The current online screen's resignation/draw controls still need to call the Worker endpoints; the Worker already validates resignation. A draw must be mutually accepted before a draw-result endpoint is added. Service-account keys are production secrets and must remain in Cloudflare.
