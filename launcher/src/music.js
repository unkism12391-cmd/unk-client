// What's playing in Spotify or Apple Music, read through Windows' media controls by a small
// PowerShell helper (music-helper.ps1), plus synced lyrics from LRCLIB. The UNK mod reads this
// through the phone bridge (GET /music, GET /music/cover) and controls playback with actions.
const { spawn } = require('child_process');
const fs = require('fs');
const path = require('path');
const readline = require('readline');

const LYRICS_API = 'https://lrclib.net/api';
const LOOKUP_TIMEOUT_MS = 10000;
const LYRICS_CACHE = 50;

let helper = null;
let restartDelay = 2000;
let stopped = false;
let state = { active: false };
let cover = { key: '', data: null, type: '' };
const lyrics = new Map(); // track key -> { status, lines }

function start(userData) {
  if (process.platform !== 'win32') return;
  // The script lives inside the app archive, where PowerShell can't read it, so it's copied out.
  const script = path.join(userData, 'music-helper.ps1');
  try {
    fs.mkdirSync(userData, { recursive: true });
    fs.writeFileSync(script, fs.readFileSync(path.join(__dirname, 'music-helper.ps1')));
  } catch {
    return;
  }
  run(script);
}

function run(script) {
  if (stopped) return;
  helper = spawn('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-File', script], {
    windowsHide: true,
    stdio: ['pipe', 'pipe', 'ignore'],
  });
  const lines = readline.createInterface({ input: helper.stdout });
  lines.on('line', onLine);
  helper.on('exit', () => {
    helper = null;
    state = { active: false };
    if (stopped) return;
    setTimeout(() => run(script), restartDelay);
    restartDelay = Math.min(restartDelay * 2, 60000);
  });
  helper.on('error', () => {});
}

function onLine(line) {
  let msg;
  try { msg = JSON.parse(line); } catch { return; }
  restartDelay = 2000;
  if (msg.type === 'cover') {
    const data = msg.data ? Buffer.from(msg.data, 'base64') : null;
    const type = data && data[0] === 0x89 ? 'image/png' : 'image/jpeg';
    cover = { key: String(msg.key || ''), data, type };
  } else if (msg.type === 'state') {
    const before = state.key;
    state = msg.active ? {
      active: true,
      app: String(msg.app || ''),
      title: String(msg.title || ''),
      artist: String(msg.artist || ''),
      album: String(msg.album || ''),
      playing: Boolean(msg.playing),
      positionMs: Number(msg.positionMs) || 0,
      durationMs: Number(msg.durationMs) || 0,
      updatedAt: Number(msg.updatedAt) || Date.now(),
      key: String(msg.key || ''),
    } : { active: false };
    if (state.active && state.key !== before) findLyrics(state);
  }
}

/** Play/pause, next or previous, in whichever app is playing. */
function command(cmd) {
  if (helper && ['toggle', 'next', 'prev'].includes(cmd)) helper.stdin.write(`${cmd}\n`);
}

/* ---------- Lyrics ---------- */

/** "[01:23.45] words" lines into [{ t: ms, text }]. */
function parseLrc(lrc) {
  const out = [];
  for (const raw of String(lrc || '').split(/\r?\n/)) {
    const stamps = [...raw.matchAll(/\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?\]/g)];
    if (!stamps.length) continue;
    const text = raw.replace(/\[[^\]]*\]/g, '').trim();
    for (const m of stamps) {
      const frac = m[3] ? Number(m[3].padEnd(3, '0')) : 0;
      out.push({ t: Number(m[1]) * 60000 + Number(m[2]) * 1000 + frac, text });
    }
  }
  return out.sort((a, b) => a.t - b.t);
}

/** Drops "(feat. X)", "- Remastered 2011" and the like, which often stop a lyrics match. */
const cleanTitle = (t) => t.replace(/\s*[([](feat\.?|ft\.?|with|prod\.?)[^)\]]*[)\]]/gi, '').replace(/\s+-\s+.*(remaster|version|edit|live|mix).*$/i, '').trim();

async function lrclib(endpoint, params) {
  const url = `${LYRICS_API}/${endpoint}?${new URLSearchParams(params)}`;
  const res = await fetch(url, { headers: { 'User-Agent': 'UNK Client (Minecraft launcher)' }, signal: AbortSignal.timeout(LOOKUP_TIMEOUT_MS) });
  if (!res.ok) return null;
  return res.json();
}

async function findLyrics(track) {
  if (lyrics.has(track.key)) return;
  lyrics.set(track.key, { status: 'loading', lines: [] });
  if (lyrics.size > LYRICS_CACHE) lyrics.delete(lyrics.keys().next().value);
  const artist = track.artist.split(/,|&| x | feat\.? /i)[0].trim() || track.artist;
  let found = null;
  try {
    found = await lrclib('get', {
      track_name: track.title,
      artist_name: track.artist,
      album_name: track.album,
      duration: String(Math.round(track.durationMs / 1000)),
    });
    if (!found?.syncedLyrics) {
      const results = await lrclib('search', { track_name: cleanTitle(track.title), artist_name: artist });
      const near = Array.isArray(results)
        ? results.filter((r) => r.syncedLyrics && (!track.durationMs || Math.abs(r.duration * 1000 - track.durationMs) < 8000))
        : [];
      found = near[0] || found;
    }
  } catch {
    found = null;
  }
  const lines = parseLrc(found?.syncedLyrics);
  let status = 'none';
  if (found?.instrumental) status = 'instrumental';
  else if (lines.length) status = 'synced';
  lyrics.set(track.key, { status, lines });
}

/** Everything the mod needs, in one object. */
function snapshot() {
  if (!state.active) return { active: false };
  const l = lyrics.get(state.key) || { status: 'loading', lines: [] };
  return { ...state, hasCover: cover.key === state.key && Boolean(cover.data), lyricsStatus: l.status, lyrics: l.lines };
}

function coverImage() {
  return cover.key === state.key && cover.data ? cover : null;
}

function stop() {
  stopped = true;
  if (helper) helper.kill();
}

module.exports = { start, stop, command, snapshot, coverImage };
