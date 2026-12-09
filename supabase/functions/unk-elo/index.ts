// UNK Client ELO server (Supabase Edge Function; deployed as "swift-processor").
// Proves who a player is with Mojang's own check (the same one Minecraft servers use), then lets
// that player send heartbeats (play time) and kill reports. A kill only changes Elo when BOTH
// players' UNK Clients report it (see report_kill in schema.sql).
//
// Needs one secret: UNK_SECRET (any long random string), set under Edge Functions > Secrets.
import { createClient } from "npm:@supabase/supabase-js@2";

const SECRET = Deno.env.get("UNK_SECRET") ?? "";
const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
const UUID = /^[0-9a-f]{32}$/;
const NAME = /^[A-Za-z0-9_]{2,16}$/;
const TOKEN_HOURS = 24;

const enc = new TextEncoder();
let keyPromise: Promise<CryptoKey> | null = null;
const key = () => (keyPromise ??= crypto.subtle.importKey("raw", enc.encode(SECRET), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]));

async function hmac(text: string): Promise<string> {
  const sig = await crypto.subtle.sign("HMAC", await key(), enc.encode(text));
  return Array.from(new Uint8Array(sig)).map((b) => b.toString(16).padStart(2, "0")).join("");
}

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

/** The serverId a player must "join" with Mojang; changes every minute. */
const serverId = async (name: string, minute: number) => (await hmac(`join:${name.toLowerCase()}:${minute}`)).slice(0, 40);

async function makeToken(uuid: string, name: string): Promise<string> {
  const payload = btoa(JSON.stringify({ u: uuid, n: name, e: Date.now() + TOKEN_HOURS * 3600_000 }));
  return `${payload}.${await hmac(`token:${payload}`)}`;
}

async function readToken(token: unknown): Promise<{ u: string; n: string } | null> {
  if (typeof token !== "string" || !token.includes(".")) return null;
  const [payload, sig] = token.split(".");
  if (sig !== (await hmac(`token:${payload}`))) return null;
  try {
    const t = JSON.parse(atob(payload));
    return t.e > Date.now() && UUID.test(t.u) ? t : null;
  } catch {
    return null;
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST" || !SECRET) return json({ error: "not set up" }, 400);
  let body: Record<string, unknown>;
  try {
    body = await req.json();
  } catch {
    return json({ error: "bad request" }, 400);
  }

  switch (body.op) {
    // 1. The launcher asks which serverId to join with Mojang.
    case "start": {
      const name = String(body.name ?? "");
      if (!NAME.test(name)) return json({ error: "bad name" }, 400);
      return json({ serverId: await serverId(name, Math.floor(Date.now() / 60000)) });
    }
    // 2. The launcher joined it; Mojang confirms this account really did.
    case "finish": {
      const name = String(body.name ?? "");
      if (!NAME.test(name)) return json({ error: "bad name" }, 400);
      const minute = Math.floor(Date.now() / 60000);
      for (const m of [minute, minute - 1]) {
        const id = await serverId(name, m);
        const res = await fetch(`https://sessionserver.mojang.com/session/minecraft/hasJoined?username=${encodeURIComponent(name)}&serverId=${id}`);
        if (res.status !== 200) continue;
        const profile = await res.json();
        if (!UUID.test(profile?.id ?? "") || !NAME.test(profile?.name ?? "")) continue;
        const { error } = await db.from("players").upsert(
          { uuid: profile.id, name: profile.name, last_seen: new Date().toISOString(), unk: true },
          { onConflict: "uuid", ignoreDuplicates: false },
        );
        if (error) return json({ error: "database" }, 500);
        return json({ token: await makeToken(profile.id, profile.name), uuid: profile.id, name: profile.name });
      }
      return json({ error: "Mojang couldn't confirm this account" }, 401);
    }
    // Play time: called every few minutes while UNK Client is open.
    case "beat": {
      const me = await readToken(body.token);
      if (!me) return json({ error: "sign in again" }, 401);
      const { data } = await db.from("players").select("last_seen, play_seconds").eq("uuid", me.u).single();
      if (!data) return json({ error: "unknown player" }, 404);
      const since = (Date.now() - new Date(data.last_seen).getTime()) / 1000;
      const add = Math.max(0, Math.min(Number(body.seconds) || 0, 300, since + 30));
      await db.from("players").update({ last_seen: new Date().toISOString(), play_seconds: data.play_seconds + Math.round(add) }).eq("uuid", me.u);
      return json({ ok: true });
    }
    // A kill, from the killer's or the victim's side.
    case "kill": {
      const me = await readToken(body.token);
      if (!me) return json({ error: "sign in again" }, 401);
      const other = String(body.other ?? "");
      if (!UUID.test(other) || other === me.u) return json({ error: "bad player" }, 400);
      const killer = body.role === "victim" ? other : me.u;
      const victim = body.role === "victim" ? me.u : other;
      const server = String(body.server ?? "").toLowerCase().slice(0, 80);
      // An opponent who isn't on UNK Client yet: make sure the account is real (Mojang), then add them with a hidden rating.
      const { data: known } = await db.from("players").select("uuid").eq("uuid", other).maybeSingle();
      if (!known) {
        const res = await fetch(`https://sessionserver.mojang.com/session/minecraft/profile/${other}`);
        if (res.status !== 200) return json({ counted: false, error: "not a real Minecraft account" });
        const profile = await res.json();
        if (profile?.id !== other || !NAME.test(profile?.name ?? "")) return json({ counted: false, error: "not a real Minecraft account" });
        await db.from("players").upsert({ uuid: other, name: profile.name, unk: false }, { onConflict: "uuid", ignoreDuplicates: true });
      }
      // The connection the report came from, hashed (never stored as the real address).
      const ip = (req.headers.get("x-forwarded-for") ?? "").split(",")[0].trim();
      const { data, error } = await db.rpc("report_kill", {
        p_killer: killer,
        p_victim: victim,
        p_reporter: me.u,
        p_server: server,
        p_queue: body.queue === true,
        p_ip: ip ? (await hmac(`ip:${ip}`)).slice(0, 32) : null,
      });
      if (error) return json({ error: "database" }, 500);
      return json({ counted: data !== null, change: data });
    }
    // Am I an admin? (The client shows the admin panel only if so; every admin action checks again.)
    case "whoami": {
      const me = await readToken(body.token);
      if (!me) return json({ error: "sign in again" }, 401);
      const { data } = await db.from("admins").select("uuid").eq("uuid", me.u).maybeSingle();
      return json({ uuid: me.u, admin: Boolean(data) });
    }
    // Admin tools. Only accounts in the admins table (checked here, by account ID).
    case "admin": {
      const me = await readToken(body.token);
      if (!me) return json({ error: "sign in again" }, 401);
      const { data: isAdmin } = await db.from("admins").select("uuid").eq("uuid", me.u).maybeSingle();
      if (!isAdmin) return json({ error: "not an admin" }, 403);
      const target = String(body.target ?? "");
      const value = body.value;
      if (body.action === "undoKill") {
        const id = Number(value);
        if (!Number.isInteger(id) || id <= 0) return json({ error: "bad kill" }, 400);
        const { data, error } = await db.rpc("admin_undo_kill", { p_id: id });
        return error ? json({ error: "database" }, 500) : json({ ok: data === true });
      }
      if (!UUID.test(target)) return json({ error: "bad player" }, 400);
      let change: Record<string, unknown>;
      switch (body.action) {
        case "setElo": {
          const elo = Math.round(Number(value));
          if (!Number.isFinite(elo) || elo < 100 || elo > 5000) return json({ error: "Elo must be 100-5000" }, 400);
          change = { elo };
          break;
        }
        case "resetStats":
          change = { elo: 1000, kills: 0, deaths: 0 };
          break;
        case "ban":
          change = { banned: true };
          break;
        case "unban":
          change = { banned: false };
          break;
        case "badge": {
          const badge = String(value ?? "").trim();
          if (badge && !/^[A-Za-z0-9 _-]{1,16}$/.test(badge)) return json({ error: "badge: 1-16 letters" }, 400);
          change = { badge: badge || null };
          break;
        }
        default:
          return json({ error: "unknown action" }, 400);
      }
      const { error } = await db.from("players").update(change).eq("uuid", target);
      return error ? json({ error: "database" }, 500) : json({ ok: true });
    }
    default:
      return json({ error: "unknown op" }, 400);
  }
});
