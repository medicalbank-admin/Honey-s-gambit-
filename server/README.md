# Honey's Gambit match authority (Cloudflare Worker)

This service validates online UCI moves with chess.js, writes the authoritative FEN/move log
using Firebase Admin REST access, and computes Elo only when a server-validated game ends.
Client apps must never write `ratings`, `moveLog`, `result`, or completed match state.

## One-time Cloudflare setup

1. Create a Cloudflare account and a Firebase service account in Firebase project
   settings → Service accounts. Keep the JSON private.
2. Add these GitHub repository Actions secrets:
   - `CLOUDFLARE_API_TOKEN` (Worker deploy permission)
   - `CLOUDFLARE_ACCOUNT_ID`
   - `FIREBASE_SERVICE_ACCOUNT_JSON` (the full service-account JSON)
3. Run the GitHub Actions workflow **Deploy Honey's Gambit match authority**.
   It deploys the Worker and uploads the Firebase service-account JSON as a Worker secret.
4. Copy the deployed Worker URL from the successful workflow log and add a GitHub
   Actions secret named `RATING_API_BASE_URL` with that exact URL.
5. Publish the repository's updated `database.rules.json` in Firebase Realtime
   Database → Rules. This denies client writes to match positions and ratings;
   Admin SDK writes from this Worker bypass those client rules.
6. Re-run the Android build workflow. Until the Worker, secrets and new Firebase
   rules are configured, online move submission intentionally fails closed rather
   than accepting client-forged FENs or Elo results.

## Important operational note

The service uses Stockfish-independent legal move validation. A match is rated only
after checkmate, stalemate/draw, or resignation. The current online screen's resignation/draw controls still need to call the Worker endpoints; the Worker already validates resignation. A draw must be mutually accepted before a draw-result endpoint is added. Service-account keys are production secrets and must remain in Cloudflare.
