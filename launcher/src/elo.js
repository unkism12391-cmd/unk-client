// UNK ELO: ranked Elo for kills between UNK players, a tier list of everyone, and profiles.
// The server is a Supabase project (see supabase/ in the source). To prove who you are, the
// launcher does the same Mojang "join" check a Minecraft server does; your Minecraft token goes
// only to Mojang, never to the ELO server. Kills count only when both players' clients report them.
const config = require('./config');
const fs = require('fs');
const path = require('path');

/** A short log in UNK Client's data folder (elo.log), so sign-in problems can be found. */
function log(text) {
  try {
    const file = path.join(require('electron').app.getPath('userData'), 'elo.log');
    fs.appendFileSync(file, `${new Date().toISOString()} ${text}\n`);
  } catch { /* logging is optional */ }
}

const UUID_OK = /^[0-9a-f]{32}$/;
const BEAT_MS = 5 * 60 * 1000;

let getAuth = null; // () => Promise<{ access_token, uuid, name }> for the signed-in account
let session = null; // { uuid, name, token, at }
let signingIn = null;
let lastBeat = Date.now();

const ready = () => Boolean(config.elo?.url && config.elo?.key);
const headers = () => ({ apikey: config.elo.key, Authorization: `Bearer ${config.elo.key}`, 'Content-Type': 'application/json' });

async function fn(body) {
  const res = await fetch(`${config.elo.url}/functions/v1/${config.elo.fn || 'unk-elo'}`, {
    method: 'POST', headers: headers(), body: JSON.stringify(body), signal: AbortSignal.timeout(15000),
  });
  const out = await res.json().catch(() => ({}));
  if (!res.ok) throw Object.assign(new Error(out.error || `ELO server error ${res.status}`), { status: res.status });
  return out;
}

async function rest(pathAndQuery) {
  const res = await fetch(`${config.elo.url}/rest/v1/${pathAndQuery}`, { headers: headers(), signal: AbortSignal.timeout(15000) });
  if (!res.ok) throw new Error(`ELO server error ${res.status}`);
  return res.json();
}

/** Proves who you are: Mojang confirms you joined the serverId the ELO server picked. */
async function signIn() {
  if (!ready() || !getAuth) return null;
  // Switched Minecraft accounts: sign in again as the new one.
  const active = String(activeUuid?.() || '').replace(/-/g, '').toLowerCase();
  if (session && active && session.uuid !== active) session = null;
  if (session && Date.now() - session.at < 20 * 3600 * 1000) return session;
  if (signingIn) return signingIn;
  signingIn = (async () => {
    try {
      // Reuse the sign-in from the last game launch (Minecraft tokens last about a day) before asking Xbox again.
      const auth = cachedAuth && Date.now() - cachedAuth.at < 12 * 3600 * 1000 ? cachedAuth.auth : await getAuth();
      if (!auth?.access_token) { log('no Minecraft sign-in'); return null; }
      const uuid = String(auth.uuid || '').replace(/-/g, '').toLowerCase();
      const { serverId } = await fn({ op: 'start', name: auth.name });
      const join = await fetch('https://sessionserver.mojang.com/session/minecraft/join', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ accessToken: auth.access_token, selectedProfile: uuid, serverId }),
        signal: AbortSignal.timeout(15000),
      });
      if (join.status !== 204) {
        log(`Mojang join failed: ${join.status} ${(await join.text()).slice(0, 200)}`);
        cachedAuth = null; // that token may be old: ask Xbox for a fresh one next time
        return null;
      }
      const out = await fn({ op: 'finish', name: auth.name });
      session = { uuid: out.uuid, name: out.name, token: out.token, at: Date.now() };
      log(`signed in as ${out.name}`);
      retries = 0;
      return session;
    } catch (err) {
      log(`sign-in failed: ${err.message}`);
      cachedAuth = null;
      // Microsoft may be rate-limiting: try again in a few minutes (up to 5 times).
      if (retries < 5) {
        retries++;
        setTimeout(() => signIn(), retries * 3 * 60 * 1000);
      }
      return null;
    } finally {
      signingIn = null;
    }
  })();
  return signingIn;
}

async function withSession(work) {
  let s = await signIn();
  if (!s) return { error: 'Could not sign in to UNK ELO.' };
  try {
    return await work(s);
  } catch (err) {
    if (err.status === 401) { // token expired: sign in once more
      session = null;
      s = await signIn();
      if (s) return work(s).catch((e) => ({ error: e.message }));
    }
    return { error: err.message };
  }
}

/** Play time: every 5 minutes while UNK Client is open. */
function beat() {
  if (!ready()) return;
  const seconds = Math.round((Date.now() - lastBeat) / 1000);
  lastBeat = Date.now();
  withSession((s) => fn({ op: 'beat', token: s.token, seconds })).catch(() => {});
}

/** A kill from the game: role 'killer' (you killed them) or 'victim' (they killed you). Quiet: nothing pops up. */
function reportKill(other, role, server, queue) {
  const id = String(other || '').replace(/-/g, '').toLowerCase();
  if (!ready() || !UUID_OK.test(id) || !['killer', 'victim'].includes(role)) return;
  withSession((s) => fn({ op: 'kill', token: s.token, other: id, role, server: String(server).slice(0, 80), queue: queue === true }))
    .then((out) => log(`kill reported (${role}, ${queue ? 'queue' : 'duel'}): ${JSON.stringify(out)}`))
    .catch(() => {});
}

const PLAYER_FIELDS = 'uuid,name,elo,kills,deaths,play_seconds,first_seen,last_seen,banned,badge';

/** Whether this account is an admin (asked once per sign-in; the server checks every admin action anyway). */
let adminState = { uuid: null, admin: false };
async function isAdmin() {
  const s = await signIn();
  if (!s) return false;
  if (adminState.uuid !== s.uuid) {
    try {
      const out = await fn({ op: 'whoami', token: s.token });
      adminState = { uuid: s.uuid, admin: out.admin === true };
    } catch {
      return false;
    }
  }
  return adminState.admin;
}

const ADMIN_ACTIONS = ['setElo', 'resetStats', 'ban', 'unban', 'badge', 'undoKill'];
async function admin(action, target, value) {
  if (!ready() || !ADMIN_ACTIONS.includes(action)) return { error: 'Unknown admin action.' };
  return withSession((s) => fn({ op: 'admin', token: s.token, action, target: String(target || ''), value }));
}

async function top(limit = 200, all = false) {
  if (!ready()) return { error: 'UNK ELO is not set up in this UNK Client yet.' };
  try {
    // Banned players are hidden from the tier list (admins see everyone).
    const showAll = all && (await isAdmin());
    const filter = showAll ? '&unk=is.true' : '&unk=is.true&banned=is.false';
    return {
      players: await rest(`players?select=${PLAYER_FIELDS}${filter}&order=elo.desc,kills.desc&limit=${Math.min(500, limit)}`),
      me: session?.uuid || null,
      admin: await isAdmin(),
    };
  } catch (err) {
    return { error: err.message };
  }
}

async function profile(uuid) {
  const id = String(uuid || '').replace(/-/g, '').toLowerCase();
  if (!ready() || !UUID_OK.test(id)) return { error: 'Unknown player.' };
  try {
    const [player] = await rest(`players?select=${PLAYER_FIELDS}&uuid=eq.${id}`);
    if (!player) return { error: 'This player has no ELO yet.' };
    // Rank = how many players have more Elo, plus one (counted by the server, not downloaded).
    const head = await fetch(`${config.elo.url}/rest/v1/players?select=uuid&unk=is.true&banned=is.false&elo=gt.${player.elo}`, {
      method: 'HEAD', headers: { ...headers(), Prefer: 'count=exact' }, signal: AbortSignal.timeout(15000),
    }).catch(() => null);
    const count = Number(String(head?.headers.get('content-range') || '').split('/')[1]) || 0;
    const recent = await rest(`kills?select=id,killer,victim,change,created_at&or=(killer.eq.${id},victim.eq.${id})&order=created_at.desc&limit=10`);
    const others = [...new Set(recent.flatMap((k) => [k.killer, k.victim]).filter((u) => u !== id))];
    const names = others.length ? await rest(`players?select=uuid,name&uuid=in.(${others.join(',')})`) : [];
    const nameOf = Object.fromEntries(names.map((n) => [n.uuid, n.name]));
    return {
      player,
      rank: count + 1,
      admin: await isAdmin(),
      recent: recent.map((k) => ({ id: k.id, won: k.killer === id, other: nameOf[k.killer === id ? k.victim : k.killer] || 'Player', change: k.change, at: k.created_at })),
    };
  } catch (err) {
    return { error: err.message };
  }
}

let activeUuid = null;
let cachedAuth = null; // { auth, at } from the last game launch
let retries = 0;

/** The launcher just signed in to start the game: remember it, and sign in to ELO with it if needed. */
function useAuth(auth) {
  if (!auth?.access_token) return;
  cachedAuth = { auth, at: Date.now() };
  if (!session) signIn();
}

function setup(opts) {
  getAuth = opts.getAuth;
  activeUuid = opts.activeUuid;
  setInterval(beat, BEAT_MS);
  log(ready() ? 'starting' : 'not set up');
  setTimeout(() => signIn(), 10000);
}

/** The signed-in account changed: start over. */
function reset() {
  session = null;
}

module.exports = { setup, reset, useAuth, reportKill, top, profile, ready, admin, isAdmin };
