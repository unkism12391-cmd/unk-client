// UNK Phone: a small window that floats over Minecraft. Alt+P shows or hides it.
const { app, BrowserWindow, clipboard, desktopCapturer, globalShortcut, ipcMain, nativeImage, screen, session, shell, webContents } = require('electron');
const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const music = require('./music');
const coach = require('./coach');
const elo = require('./elo');

const HOTKEY = 'Alt+P';
const SMALL = { width: 352, height: 632 };
const BIG = { width: 980, height: 620 };
const LOOKUP_TIMEOUT_MS = 10000;
const MINECRAFT_TITLE = /^Minecraft\*?\s+\d/i;

let phoneWin;
let quitting = false;

/*
 * The bridge: a tiny web server on 127.0.0.1 that only the UNK mod in Minecraft talks to.
 * The game gets its port and a random password at launch (-Dunk.bridge=port:token),
 * so nothing else on the PC or network can use it.
 */
const BODY_LIMIT = 64 * 1024;
const POV_LIMIT = 2 * 1024 * 1024;
const COACH_LIMIT = 256 * 1024;
const FRAME_INTEREST_MS = 2000;
const GAME_CONTACT_MS = 4000;
let lastGameContact = 0;

/** True while Minecraft (with the UNK mod) is running and talking to this launcher. */
const gameConnected = () => Date.now() - lastGameContact < GAME_CONTACT_MS;
const bridge = { server: null, port: 0, token: crypto.randomBytes(18).toString('hex') };
let phoneState = { ready: false };
let frame = { seq: 0, data: null };
let frameWantedAt = 0;

/*
 * Ringtones: four built-in ones, plus any sound file you drop in the ringtones folder
 * (%APPDATA%\UNK Client\ringtones). Your pick and volume are kept in ringtone.json.
 */
const BUILT_IN_RINGTONES = ['Classic', 'Chime', 'Arcade', 'Soft'];
const RINGTONE_TYPES = { '.mp3': 'audio/mpeg', '.ogg': 'audio/ogg', '.wav': 'audio/wav', '.m4a': 'audio/mp4' };
const RINGTONE_MAX = 5 * 1024 * 1024;
const ringDir = () => path.join(app.getPath('userData'), 'ringtones');
const ringFile = () => path.join(app.getPath('userData'), 'ringtone.json');

function ringtoneSettings() {
  try {
    const s = JSON.parse(fs.readFileSync(ringFile(), 'utf8'));
    return { name: String(s.name || 'Classic'), volume: Math.max(0, Math.min(100, Number(s.volume) || 80)) };
  } catch {
    return { name: 'Classic', volume: 80 };
  }
}

function customRingtones() {
  try {
    return fs.readdirSync(ringDir()).filter((f) => RINGTONE_TYPES[path.extname(f).toLowerCase()]
      && fs.statSync(path.join(ringDir(), f)).size <= RINGTONE_MAX).sort();
  } catch {
    return [];
  }
}

/** Gives the phone page the chosen ringtone (and plays a few seconds of it if preview). */
function sendRingtone(preview, name = ringtoneSettings().name) {
  if (!phoneWin || phoneWin.isDestroyed()) return;
  const { volume } = ringtoneSettings();
  let data = null;
  let type = '';
  if (!BUILT_IN_RINGTONES.includes(name)) {
    // Only plain file names from the ringtones folder, never a path.
    if (path.basename(name) === name && customRingtones().includes(name)) {
      data = new Uint8Array(fs.readFileSync(path.join(ringDir(), name)));
      type = RINGTONE_TYPES[path.extname(name).toLowerCase()];
    } else {
      name = 'Classic';
    }
  }
  phoneWin.webContents.send('phone:action', { type: 'ringtone', name, volume, data, mime: type, preview });
}

function ringtoneAction(action) {
  if (action.type === 'openRingtones') {
    fs.mkdirSync(ringDir(), { recursive: true });
    shell.openPath(ringDir());
  } else if (action.type === 'setRingtone') {
    const cur = ringtoneSettings();
    const name = typeof action.name === 'string' ? action.name : cur.name;
    const volume = Number.isFinite(Number(action.volume)) ? Math.max(0, Math.min(100, Number(action.volume))) : cur.volume;
    const ok = BUILT_IN_RINGTONES.includes(name) || customRingtones().includes(name);
    fs.writeFileSync(ringFile(), JSON.stringify({ name: ok ? name : cur.name, volume }));
    sendRingtone(false);
  } else if (action.type === 'previewRingtone') {
    sendRingtone(true, typeof action.name === 'string' ? action.name : ringtoneSettings().name);
  }
}

/** Screenshot manager actions from the game. Only .png files in a "screenshots" folder inside UNK Client's data. */
function screenshotAction(action) {
  let file;
  try {
    file = fs.realpathSync(String(action.path || ''));
  } catch {
    return;
  }
  // Game folders live in UNK Client's data folder (the main one, even when a second profile is open).
  const roots = [app.getPath('userData'), path.join(app.getPath('appData'), 'UNK Client')];
  const inside = roots.some((r) => {
    try { return file.toLowerCase().startsWith(fs.realpathSync(r).toLowerCase() + path.sep); } catch { return false; }
  });
  if (!inside || path.extname(file).toLowerCase() !== '.png' || path.basename(path.dirname(file)).toLowerCase() !== 'screenshots') return;
  if (action.type === 'shotCopy') clipboard.writeImage(nativeImage.createFromPath(file));
  else if (action.type === 'shotReveal') shell.showItemInFolder(file);
  else if (action.type === 'shotTrash') shell.trashItem(file).catch(() => {});
}

function startBridge() {
  bridge.server = http.createServer((req, res) => {
    const reply = (code, body, type = 'application/json') => {
      res.writeHead(code, { 'Content-Type': type, 'Cache-Control': 'no-store' });
      res.end(body);
    };
    const given = Buffer.from(String(req.headers['x-unk-token'] || ''));
    const expected = Buffer.from(bridge.token);
    if (given.length !== expected.length || !crypto.timingSafeEqual(given, expected)) return reply(403, '{}');
    lastGameContact = Date.now();

    const url = new URL(req.url, 'http://127.0.0.1');
    // Your POV, as JPEG frames from the mod: only the world, never menus or HUD.
    if (req.method === 'POST' && url.pathname === '/pov') {
      let size = 0;
      const chunks = [];
      req.on('data', (c) => {
        size += c.length;
        if (size > POV_LIMIT) req.destroy();
        else chunks.push(c);
      });
      req.on('end', () => {
        if (phoneWin && !phoneWin.isDestroyed() && size > 0) phoneWin.webContents.send('phone:povFrame', new Uint8Array(Buffer.concat(chunks)));
        reply(204, '');
      });
      return undefined;
    }
    if (req.method === 'GET' && url.pathname === '/state') return reply(200, JSON.stringify({ ...phoneState, frameSeq: frame.seq }));
    if (req.method === 'GET' && url.pathname === '/elo/top') {
      elo.top(200, url.searchParams.get('all') === '1').then((out) => reply(200, JSON.stringify(out)));
      return undefined;
    }
    if (req.method === 'GET' && url.pathname === '/elo/me') {
      elo.isAdmin().then((admin) => reply(200, JSON.stringify({ admin })));
      return undefined;
    }
    if (req.method === 'POST' && url.pathname === '/elo/admin') {
      const chunks = [];
      req.on('data', (c) => { if (chunks.length < 64) chunks.push(c); });
      req.on('end', async () => {
        let body;
        try { body = JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { return reply(400, '{"error":"Bad request."}'); }
        const out = await elo.admin(String(body?.action || ''), body?.target, body?.value);
        return reply(200, JSON.stringify(out));
      });
      return undefined;
    }
    if (req.method === 'GET' && url.pathname === '/elo/player') {
      elo.profile(url.searchParams.get('uuid')).then((out) => reply(200, JSON.stringify(out)));
      return undefined;
    }
    if (req.method === 'GET' && url.pathname === '/ringtones') {
      return reply(200, JSON.stringify({ builtIn: BUILT_IN_RINGTONES, custom: customRingtones(), ...ringtoneSettings() }));
    }
    if (req.method === 'GET' && url.pathname === '/music') return reply(200, JSON.stringify(music.snapshot()));
    if (req.method === 'GET' && url.pathname === '/music/cover') {
      const img = music.coverImage();
      if (!img) return reply(204, '');
      res.writeHead(200, { 'Content-Type': img.type, 'Cache-Control': 'no-store' });
      return res.end(img.data);
    }
    if (req.method === 'GET' && url.pathname === '/frame') {
      frameWantedAt = Date.now();
      if (!frame.data || Number(url.searchParams.get('since')) === frame.seq) return reply(204, '');
      res.writeHead(200, { 'Content-Type': 'image/jpeg', 'X-Frame-Seq': String(frame.seq), 'Cache-Control': 'no-store' });
      return res.end(frame.data);
    }
    // Ask the Coach: the game sends a fight and a question, the answer comes back on the same request.
    if (req.method === 'POST' && url.pathname === '/coach/listen') {
      req.resume();
      coach.listen().then((out) => reply(200, JSON.stringify(out)));
      return undefined;
    }
    if (req.method === 'POST' && url.pathname === '/coach/hush') {
      req.resume();
      if (phoneWin && !phoneWin.isDestroyed()) phoneWin.webContents.send('phone:action', { type: 'speak', text: '' });
      return reply(200, '{}');
    }
    if (req.method === 'POST' && (url.pathname === '/coach' || url.pathname === '/coach/key')) {
      let size = 0;
      const chunks = [];
      req.on('data', (c) => {
        size += c.length;
        if (size > COACH_LIMIT) req.destroy();
        else chunks.push(c);
      });
      req.on('end', async () => {
        let body;
        try { body = JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { return reply(400, '{"error":"Bad request."}'); }
        const out = url.pathname === '/coach' ? await coach.ask(body) : coach.setKey(body?.key);
        // Voice on: the phone page reads the answer out loud with a Windows voice.
        if (out.answer && body?.voice && phoneWin && !phoneWin.isDestroyed()) {
          phoneWin.webContents.send('phone:action', { type: 'speak', text: out.answer });
        }
        return reply(200, JSON.stringify(out));
      });
      return undefined;
    }
    if (req.method === 'POST' && url.pathname === '/action') {
      let size = 0;
      const chunks = [];
      req.on('data', (c) => {
        size += c.length;
        if (size > BODY_LIMIT) req.destroy();
        else chunks.push(c);
      });
      req.on('end', () => {
        let action;
        try { action = JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { return reply(400, '{}'); }
        if (!action || typeof action.type !== 'string') return reply(400, '{}');
        if (action.type === 'showOverlay') show(true);
        else if (action.type === 'music') music.command(String(action.cmd || ''));
        else if (action.type === 'openLauncher') onOpenLauncher(String(action.page || ''));
        else if (['openRingtones', 'setRingtone', 'previewRingtone'].includes(action.type)) ringtoneAction(action);
        else if (['shotCopy', 'shotReveal', 'shotTrash'].includes(action.type)) screenshotAction(action);
        else if (action.type === 'eloKill') elo.reportKill(action.other, action.role, String(action.server || ''), action.queue === true);
        else if (phoneWin && !phoneWin.isDestroyed()) phoneWin.webContents.send('phone:action', action);
        return reply(200, '{}');
      });
      return undefined;
    }
    return reply(404, '{}');
  });
  bridge.server.listen(0, '127.0.0.1', () => { bridge.port = bridge.server.address().port; });
}

/** The JVM argument that tells the mod where the bridge is. */
const bridgeArg = () => (bridge.port ? `-Dunk.bridge=${bridge.port}:${bridge.token}` : '');

const isPhone = (contents) => Boolean(phoneWin && !phoneWin.isDestroyed() && contents && contents.id === phoneWin.webContents.id);

/** The Minecraft game window, if it's open. Its title looks like "Minecraft* 1.21.11 - Multiplayer". */
async function findGameWindow() {
  const sources = await desktopCapturer.getSources({ types: ['window'], thumbnailSize: { width: 0, height: 0 } });
  return sources.find((s) => MINECRAFT_TITLE.test(s.name))
    || sources.find((s) => /minecraft/i.test(s.name) && !/launcher|unk client|unk phone/i.test(s.name))
    || null;
}

const noDashes = (uuid) => String(uuid || '').replace(/-/g, '').toLowerCase();

async function lookup(name) {
  if (!/^[A-Za-z0-9_]{2,16}$/.test(String(name))) return null;
  const res = await fetch(`https://api.mojang.com/users/profiles/minecraft/${encodeURIComponent(name)}`, { signal: AbortSignal.timeout(LOOKUP_TIMEOUT_MS) });
  if (!res.ok) return null;
  const found = await res.json();
  return found?.id ? { name: found.name, uuid: noDashes(found.id) } : null;
}

async function profile(uuid) {
  const id = noDashes(uuid);
  if (!/^[0-9a-f]{32}$/.test(id)) return null;
  const res = await fetch(`https://sessionserver.mojang.com/session/minecraft/profile/${id}`, { signal: AbortSignal.timeout(LOOKUP_TIMEOUT_MS) });
  if (!res.ok) return null;
  const found = await res.json();
  return found?.name ? { name: found.name, uuid: id } : null;
}

function placeWindow(size) {
  const area = screen.getPrimaryDisplay().workArea;
  const margin = 18;
  phoneWin.setBounds({
    x: area.x + area.width - size.width - margin,
    y: area.y + area.height - size.height - margin,
    width: size.width,
    height: size.height,
  });
}

function show(focus = true) {
  if (!phoneWin || phoneWin.isDestroyed()) return;
  if (focus) phoneWin.show();
  else phoneWin.showInactive(); // an incoming call shouldn't pull you out of the game
  phoneWin.setAlwaysOnTop(true, 'screen-saver');
  phoneWin.webContents.send('phone:shown');
}

function toggle() {
  if (!phoneWin || phoneWin.isDestroyed()) return;
  if (phoneWin.isVisible()) phoneWin.hide();
  else show(true);
}

function createWindow(profile) {
  phoneWin = new BrowserWindow({
    ...SMALL,
    show: false,
    frame: false,
    transparent: true,
    resizable: false,
    maximizable: false,
    fullscreenable: false,
    alwaysOnTop: true,
    title: profile ? `UNK Phone (${profile})` : 'UNK Phone',
    backgroundColor: '#00000000',
    webPreferences: {
      preload: path.join(__dirname, 'phone-preload.js'),
      contextIsolation: true,
      sandbox: true,
      backgroundThrottling: false, // calls keep running while the phone is hidden
    },
  });
  placeWindow(SMALL);
  phoneWin.setAlwaysOnTop(true, 'screen-saver');
  phoneWin.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  phoneWin.webContents.on('will-navigate', (e) => e.preventDefault());
  // Closing only hides it, so calls stay up and people can still ring you.
  phoneWin.on('close', (e) => {
    if (!quitting) {
      e.preventDefault();
      phoneWin.hide();
    }
  });
  phoneWin.webContents.on('did-finish-load', () => sendRingtone(false));
  phoneWin.loadFile(path.join(__dirname, 'phone', 'phone.html'));
}

/** Sets up the phone. `currentUser` returns the signed-in account ({ name, uuid }) or null. */
let onOpenLauncher = () => {};

function setup({ currentUser, profile = '', openLauncher }) {
  if (openLauncher) onOpenLauncher = openLauncher;
  // Only the phone may use the microphone or capture the game window. Everything else stays denied.
  session.defaultSession.setPermissionRequestHandler((contents, permission, callback) => {
    callback(isPhone(contents) && (permission === 'media' || permission === 'display-capture'));
  });
  session.defaultSession.setDisplayMediaRequestHandler(async (request, callback) => {
    let from = null;
    try { from = webContents.fromFrame(request.frame); } catch { from = null; }
    if (!isPhone(from)) return callback({});
    const game = await findGameWindow().catch(() => null);
    return callback(game ? { video: game } : {});
  });

  ipcMain.handle('phone:me', () => {
    const user = currentUser();
    return user ? { name: user.name, uuid: noDashes(user.uuid) } : null;
  });
  ipcMain.handle('phone:lookup', (_, name) => lookup(name));
  ipcMain.handle('phone:profile', (_, uuid) => profile(uuid));
  ipcMain.handle('phone:hasGame', () => gameConnected());
  // An incoming call only pops this window up when you're not in Minecraft. In game, the mod shows it.
  ipcMain.handle('phone:show', () => {
    if (!gameConnected()) show(false);
  });
  ipcMain.handle('phone:hide', () => phoneWin?.hide());
  ipcMain.handle('phone:toggle', () => toggle());
  ipcMain.handle('phone:big', (_, big) => {
    if (phoneWin && !phoneWin.isDestroyed()) placeWindow(big ? BIG : SMALL);
  });
  // The phone page reports its state and the friend's POV frames here, for the mod to read.
  ipcMain.on('phone:state', (event, state) => {
    if (isPhone(event.sender) && state && typeof state === 'object') phoneState = { ...state, ready: true };
  });
  ipcMain.on('phone:frame', (event, data) => {
    if (!isPhone(event.sender) || !(data instanceof Uint8Array) || data.length > 2 * 1024 * 1024) return;
    frame = { seq: frame.seq + 1, data: Buffer.from(data) };
  });
  ipcMain.handle('phone:framesWanted', () => Date.now() - frameWantedAt < FRAME_INTEREST_MS);

  startBridge();
  music.start(app.getPath('userData'));
  createWindow(profile);
  globalShortcut.register(HOTKEY, toggle);
}

function shutdown() {
  quitting = true;
  globalShortcut.unregisterAll();
  bridge.server?.close();
  music.stop();
  if (phoneWin && !phoneWin.isDestroyed()) phoneWin.destroy();
}

module.exports = { setup, shutdown, toggle, bridgeArg, HOTKEY };
