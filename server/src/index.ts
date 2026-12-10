import { Chess } from "chess.js";
import { createRemoteJWKSet, jwtVerify } from "jose";

interface Env {
  FIREBASE_PROJECT_ID: string;
  FIREBASE_DATABASE_URL: string;
  FIREBASE_SERVICE_ACCOUNT_JSON: string;
}
interface Room {
  hostUid: string;
  guestUid: string;
  status: string;
  settings: { hostColor: "WHITE" | "BLACK"; timeMinutes: number };
  position: {
    fen: string; turn: "WHITE" | "BLACK"; moveNumber: number; lastMove: string;
    whiteMillis: number; blackMillis: number; turnStartedAt: number;
  };
  moveLog?: Array<{ uci: string; san: string; fen: string; uid: string; at: number }>;
  ratingApplied?: boolean;
}
const firebaseKeys = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
  "Access-Control-Allow-Headers": "Authorization,Content-Type",
  "Content-Type": "application/json"
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: cors });
const b64url = (value: Uint8Array | string) => {
  const bytes = typeof value === "string" ? new TextEncoder().encode(value) : value;
  let binary = "";
  bytes.forEach(byte => binary += String.fromCharCode(byte));
  return btoa(binary).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
};
function pemBytes(pem: string): ArrayBuffer {
  const body = pem.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const raw = atob(body);
  const out = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i);
  return out.buffer;
}
async function googleAccessToken(env: Env): Promise<string> {
  const account = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT_JSON) as { client_email: string; private_key: string };
  const now = Math.floor(Date.now() / 1000);
  const head = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = b64url(JSON.stringify({
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/firebase.database https://www.googleapis.com/auth/userinfo.email",
    aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3500
  }));
  const unsigned = head + "." + claims;
  const key = await crypto.subtle.importKey("pkcs8", pemBytes(account.private_key), { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const signature = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  const assertion = unsigned + "." + b64url(signature);
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion })
  });
  if (!response.ok) throw new Error("Firebase service authorization failed.");
  const payload = await response.json() as { access_token: string };
  return payload.access_token;
}
async function verifyUser(request: Request, env: Env): Promise<string> {
  const token = request.headers.get("Authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) throw new Error("Sign-in is required.");
  const { payload } = await jwtVerify(token, firebaseKeys, {
    issuer: `https://securetoken.google.com/${env.FIREBASE_PROJECT_ID}`,
    audience: env.FIREBASE_PROJECT_ID
  });
  if (typeof payload.sub !== "string" || !payload.sub) throw new Error("Invalid player identity.");
  return payload.sub;
}
async function dbRequest<T>(env: Env, token: string, path: string, init: RequestInit = {}): Promise<{ value: T; etag: string | null }> {
  const base = env.FIREBASE_DATABASE_URL.replace(/\/$/, "");
  const headers = new Headers(init.headers || {});
  headers.set("Content-Type", "application/json");
  if (!init.method || init.method === "GET") headers.set("X-Firebase-ETag", "true");
  const response = await fetch(`${base}/${path.replace(/^\//, "")}.json?access_token=${encodeURIComponent(token)}`, {
    ...init,
    headers
  });
  if (!response.ok) throw new Error(`Database request failed (${response.status}).`);
  const value = await response.json() as T;
  return { value, etag: response.headers.get("ETag") };
}
function playerColor(room: Room, uid: string): "WHITE" | "BLACK" | null {
  if (uid !== room.hostUid && uid !== room.guestUid) return null;
  const host = room.settings.hostColor;
  return uid === room.hostUid ? host : host === "WHITE" ? "BLACK" : "WHITE";
}
function elo(rating: number, opponent: number, score: number, games: number): number {
  const k = rating >= 2400 ? 10 : games < 30 ? 40 : 20;
  const expected = 1 / (1 + Math.pow(10, (opponent - rating) / 400));
  return Math.max(100, Math.trunc(rating + k * (score - expected)));
}
async function applyRatings(env: Env, token: string, room: Room, code: string, result: "WHITE_WIN" | "BLACK_WIN" | "DRAW") {
  const whiteUid = room.settings.hostColor === "WHITE" ? room.hostUid : room.guestUid;
  const blackUid = room.settings.hostColor === "BLACK" ? room.hostUid : room.guestUid;
  for (let attempt = 0; attempt < 5; attempt++) {
    // A single conditional PATCH updates both players and the match idempotency
    // ledger atomically, preventing duplicate ratings and lost concurrent updates.
    const snapshot = await dbRequest<{
      players?: Record<string, { rating: number; games: number }>;
      matches?: Record<string, boolean>;
    } | null>(env, token, "ratings");
    const root = snapshot.value || {};
    if (root.matches?.[code]) return;
    const players = root.players || {};
    const white = players[whiteUid] || { rating: 1200, games: 0 };
    const black = players[blackUid] || { rating: 1200, games: 0 };
    const whiteScore = result === "WHITE_WIN" ? 1 : result === "DRAW" ? 0.5 : 0;
    const blackScore = 1 - whiteScore;
    const whiteNew = { rating: elo(white.rating || 1200, black.rating || 1200, whiteScore, white.games || 0), games: (white.games || 0) + 1 };
    const blackNew = { rating: elo(black.rating || 1200, white.rating || 1200, blackScore, black.games || 0), games: (black.games || 0) + 1 };
    const response = await fetch(`${env.FIREBASE_DATABASE_URL.replace(/\/$/, "")}/ratings.json?access_token=${encodeURIComponent(token)}`, {
      method: "PATCH",
      headers: { "Content-Type": "application/json", "If-Match": snapshot.etag || "null" },
      body: JSON.stringify({
        players: { [whiteUid]: whiteNew, [blackUid]: blackNew },
        matches: { [code]: true }
      })
    });
    if (response.status === 412) continue;
    if (!response.ok) throw new Error("Could not commit authoritative Elo ratings.");
    return;
  }
  throw new Error("Ratings changed concurrently; the match result is saved and ratings need a retry.");
}
async function move(request: Request, env: Env, code: string, uid: string) {
  const body = await request.json() as { uci?: string; whiteMillis?: number; blackMillis?: number };
  if (!body.uci || !/^[a-h][1-8][a-h][1-8][qrbn]?$/.test(body.uci)) return json({ error: "Invalid UCI move." }, 400);
  const token = await googleAccessToken(env);
  for (let attempt = 0; attempt < 3; attempt++) {
    const snapshot = await dbRequest<Room>(env, token, `rooms/${code}`);
    const room = snapshot.value;
    if (!room || room.status !== "ACTIVE" || !room.guestUid) return json({ error: "Match is not active." }, 409);
    const color = playerColor(room, uid);
    if (!color) return json({ error: "You are not a player in this match." }, 403);
    if (room.position.turn !== color) return json({ error: "It is not your turn." }, 409);
    // Replay the server-owned UCI log from the standard start position so
    // repetition draws and the complete game state cannot be reset by a client.
    const chess = new Chess();
    try {
      for (const saved of room.moveLog || []) {
        const uci = saved.uci;
        const replayed = chess.move({
          from: uci.slice(0, 2), to: uci.slice(2, 4),
          ...(uci.length === 5 ? { promotion: uci[4] } : {})
        });
        if (!replayed) return json({ error: "Stored match history is invalid." }, 409);
      }
    } catch {
      return json({ error: "Stored match history is invalid." }, 409);
    }
    const replayFen = chess.fen().split(" ").slice(0, 3).join(" ");
    const storedFen = room.position.fen.split(" ").slice(0, 3).join(" ");
    if (replayFen !== storedFen || (room.position.moveNumber || 0) !== (room.moveLog || []).length) {
      return json({ error: "Match history does not match the authoritative board." }, 409);
    }
    const side = chess.turn() === "w" ? "WHITE" : "BLACK";
    if (side !== color) return json({ error: "Match turn does not match the player." }, 409);
    const now = Date.now();
    const elapsed = Math.max(0, now - (room.position.turnStartedAt || now));
    const whiteLeft = Math.max(0, room.position.whiteMillis - (color === "WHITE" ? elapsed : 0));
    const blackLeft = Math.max(0, room.position.blackMillis - (color === "BLACK" ? elapsed : 0));
    if ((color === "WHITE" && whiteLeft === 0) || (color === "BLACK" && blackLeft === 0)) {
      const timeoutResult = color === "WHITE" ? "BLACK_WIN" : "WHITE_WIN";
      const timedOutRoom = { ...room, status: "FINISHED", result: timeoutResult, finishReason: "TIME",
        position: { ...room.position, whiteMillis: whiteLeft, blackMillis: blackLeft } };
      const timeoutResponse = await fetch(`${env.FIREBASE_DATABASE_URL.replace(/\/$/, "")}/rooms/${code}.json?access_token=${encodeURIComponent(token)}`, {
        method: "PUT", headers: { "Content-Type": "application/json", "If-Match": snapshot.etag || "null" },
        body: JSON.stringify(timedOutRoom)
      });
      if (timeoutResponse.status === 412) continue;
      if (!timeoutResponse.ok) throw new Error("Could not commit the timeout result.");
      await applyRatings(env, token, timedOutRoom, code, timeoutResult);
      return json({ ok: true, result: timeoutResult, finishReason: "TIME" });
    }
    let played;
    try {
      played = chess.move({
        from: body.uci.slice(0, 2),
        to: body.uci.slice(2, 4),
        ...(body.uci.length === 5 ? { promotion: body.uci[4] } : {})
      });
    } catch { played = null; }
    if (!played) return json({ error: "Illegal chess move." }, 400);
    const log = [...(room.moveLog || []), { uci: body.uci, san: played.san, fen: chess.fen(), uid, at: now }];
    const nextPosition: Room["position"] = {
      fen: chess.fen(), turn: (chess.turn() === "w" ? "WHITE" : "BLACK") as "WHITE" | "BLACK",
      moveNumber: (room.position.moveNumber || 0) + 1, lastMove: `${played.from}-${played.to}`,
      whiteMillis: whiteLeft,
      blackMillis: blackLeft,
      turnStartedAt: now
    };
    const finished = chess.isGameOver();
    const result = chess.isCheckmate()
      ? (chess.turn() === "w" ? "BLACK_WIN" : "WHITE_WIN")
      : finished ? "DRAW" : null;
    const updated = { ...room, position: nextPosition, moveLog: log, status: finished ? "FINISHED" : "ACTIVE", ...(result ? { result } : {}) };
    const response = await fetch(`${env.FIREBASE_DATABASE_URL.replace(/\/$/, "")}/rooms/${code}.json?access_token=${encodeURIComponent(token)}`, {
      method: "PUT", headers: { "Content-Type": "application/json", "If-Match": snapshot.etag || "null" },
      body: JSON.stringify(updated)
    });
    if (response.status === 412) continue;
    if (!response.ok) throw new Error("Could not commit the validated move.");
    if (result) await applyRatings(env, token, updated, code, result as "WHITE_WIN" | "BLACK_WIN" | "DRAW");
    return json({ ok: true, fen: nextPosition.fen, turn: nextPosition.turn, moveNumber: nextPosition.moveNumber, san: played.san, result });
  }
  return json({ error: "The match changed simultaneously. Please retry your move." }, 409);
}
async function settle(env: Env, code: string, uid: string) {
  const token = await googleAccessToken(env);
  const snapshot = await dbRequest<Room & { result?: "WHITE_WIN" | "BLACK_WIN" | "DRAW" }>(env, token, `rooms/${code}`);
  const room = snapshot.value;
  if (!room || room.status !== "FINISHED" || !room.result) return json({ error: "No completed result is available." }, 409);
  if (!playerColor(room, uid)) return json({ error: "You are not a player in this match." }, 403);
  await applyRatings(env, token, room, code, room.result);
  return json({ ok: true, result: room.result, ratingsSettled: true });
}
async function resign(request: Request, env: Env, code: string, uid: string) {
  const token = await googleAccessToken(env);
  const snapshot = await dbRequest<Room>(env, token, `rooms/${code}`);
  const room = snapshot.value;
  if (!room || room.status !== "ACTIVE") return json({ error: "Match is not active." }, 409);
  const color = playerColor(room, uid);
  if (!color) return json({ error: "You are not a player in this match." }, 403);
  const result = color === "WHITE" ? "BLACK_WIN" : "WHITE_WIN";
  const updated = { ...room, status: "FINISHED", result, finishReason: "RESIGNATION" };
  const response = await fetch(`${env.FIREBASE_DATABASE_URL.replace(/\/$/, "")}/rooms/${code}.json?access_token=${encodeURIComponent(token)}`, {
    method: "PUT", headers: { "Content-Type": "application/json", "If-Match": snapshot.etag || "null" },
    body: JSON.stringify(updated)
  });
  if (response.status === 412) return json({ error: "Match changed. Please try again." }, 409);
  if (!response.ok) throw new Error("Could not record resignation.");
  await applyRatings(env, token, updated, code, result);
  return json({ ok: true, result });
}
export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") return json({ ok: true, service: "Honey's Gambit match authority" });
    try {
      const uid = await verifyUser(request, env);
      const match = url.pathname.match(/^\/match\/([A-HJ-NP-Z2-9]{6})\/(move|resign|settle)$/);
      if (!match || request.method !== "POST") return json({ error: "Not found." }, 404);
      if (match[2] === "move") return await move(request, env, match[1], uid);
      if (match[2] === "resign") return await resign(request, env, match[1], uid);
      return await settle(env, match[1], uid);
    } catch (error) {
      return json({ error: error instanceof Error ? error.message : "Request failed." }, 401);
    }
  }
};
