const { app, BrowserWindow, dialog, ipcMain, session, shell } = require('electron');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { pathToFileURL } = require('url');
const { autoUpdater } = require('electron-updater');
const account = require('./account');
const config = require('./config');
const game = require('./game');
const instances = require('./instances');
const modpack = require('./modpack');
const mods = require('./mods');
const phone = require('./phone-window');
const elo = require('./elo');
const updater = require('./updater');
const servers = require('./servers');
const skins = require('./skins');

// The intro and music have to start on their own, before any click.
app.commandLine.appendSwitch('autoplay-policy', 'no-user-gesture-required');

/*
 * Profiles let a second copy of UNK Client run with its own accounts, settings and phone,
 * for example for an alt: "UNK Client.exe --profile=Alt". Its data lives in "UNK Client Alt".
 * The downloaded game files (Java, libraries, assets) stay shared with the main install.
 */
const MAIN_DATA = app.getPath('userData');
const PROFILE = (process.argv.find((a) => a.startsWith('--profile=')) || '').slice('--profile='.length).replace(/[^A-Za-z0-9 _-]/g, '').trim().slice(0, 24);
if (PROFILE) app.setPath('userData', path.join(app.getPath('appData'), `UNK Client ${PROFILE}`));

const DEFAULTS = {
  ramGb: 4,
  accounts: [],
  activeAccount: null,
  accent: 'grass',
  uiStyle: 'vanilla',
  // Customize (Settings): per-part colors, the font, your own font file and background picture.
  customColors: {},
  uiFont: 'pixel',
  customFont: '',
  customFontName: '',
  customBackground: '',
  // Favorite servers shown on Home and Servers. null = the built-in list until you change it.
  favorites: null,
  animations: true,
  sounds: true,
  intro: true,
  music: '',
  musicVolume: 40,
  musicFade: 3,
  keepMusic: false,
  gold: false,
  theme: 'dirt',
  petals: true,
  uiScale: 100,
  hideOnLaunch: true,
  pauseUnfocused: true,
  fullscreen: false,
  gameWidth: 1280,
  gameHeight: 720,
  jvmArgs: '',
  servers: [],
  recent: [],
  playSeconds: 0,
  lastPlayed: 0,
  instances: [],
  activeInstance: instances.DEFAULT_ID,
};
const MUSIC_FILE = /\.(mp3|ogg|wav|flac|m4a)$/i;
const EDITABLE = ['accent', 'uiStyle', 'customColors', 'uiFont', 'customFont', 'customFontName', 'customBackground', 'animations', 'sounds', 'intro', 'music', 'musicVolume', 'musicFade', 'keepMusic', 'gold', 'theme', 'petals', 'uiScale', 'hideOnLaunch', 'pauseUnfocused', 'fullscreen', 'gameWidth', 'gameHeight', 'jvmArgs'];
const CONSOLE_LIMIT = 3000;
const RECENT_LIMIT = 3;
const LOOKUP_TIMEOUT_MS = 10000;
const SECRET_FLAG = /(--(?:accessToken|xuid|clientId)\s+|-Dunk\.bridge=\d+:)\S+/g;

let win;
let playing = false;
let discord;
const consoleLines = [];

const paths = () => {
  // Java, game files and libraries live in the UNK instance's folder and are shared by every instance.
  const root = path.join(MAIN_DATA, 'instance');
  return {
    root,
    settings: path.join(app.getPath('userData'), 'settings.json'),
    skins: path.join(app.getPath('userData'), 'skins'),
    music: path.join(app.getPath('userData'), 'music'),
  };
};

const bundledJar = (version = config.minecraftVersion) => {
  const name = version === config.minecraftVersion ? 'unkclient.jar' : `unkclient-${version}.jar`;
  return app.isPackaged ? path.join(process.resourcesPath, 'mod', name) : path.join(__dirname, '..', 'resources', 'mod', name);
};

const clampScale = (value) => Math.max(80, Math.min(130, Math.round((Number(value) || 100) / 5) * 5));

/** Interface scale zooms the whole launcher, like Ctrl + in a browser. */
function applyScale() {
  if (win && !win.isDestroyed()) win.webContents.setZoomFactor(clampScale(readSettings().uiScale) / 100);
}

const maxRam = () => Math.max(2, Math.floor(os.totalmem() / 1024 ** 3) - 2);

function readSettings() {
  let saved = {};
  try {
    saved = JSON.parse(fs.readFileSync(paths().settings, 'utf8'));
  } catch {
    // First launch, so the defaults stand.
  }
  return { ...DEFAULTS, ramGb: Math.min(DEFAULTS.ramGb, maxRam()), ...saved };
}

function writeSettings(change) {
  const next = { ...readSettings(), ...change };
  fs.mkdirSync(path.dirname(paths().settings), { recursive: true });
  fs.writeFileSync(paths().settings, JSON.stringify(next));
  return next;
}

/** The UNK instance comes first and always matches this build. Only its play stats are saved. */
function instanceList(s = readSettings()) {
  const saved = s.instances.find((i) => i.id === instances.DEFAULT_ID) || {};
  const unk = { ...instances.defaultInstance(), lastPlayed: saved.lastPlayed || 0, playSeconds: saved.playSeconds || 0 };
  const list = [unk, ...s.instances.filter((i) => i.id !== instances.DEFAULT_ID)];
  return list.map((i) => ({ ...i, unkModReady: instances.canUseUnkMod(i), unkModOn: instances.hasUnkMod(i) }));
}

function activeInstance(s = readSettings()) {
  const list = instanceList(s);
  return list.find((i) => i.id === s.activeInstance) || list[0];
}

const gameDirOf = (instance) => instances.gameDir(app.getPath('userData'), instance);

function updateInstance(id, change) {
  const s = readSettings();
  if (id === instances.DEFAULT_ID) {
    const { lastPlayed, playSeconds } = instanceList(s)[0];
    writeSettings({ instances: [{ id, lastPlayed, playSeconds, ...change }, ...s.instances.filter((i) => i.id !== id)] });
  } else {
    writeSettings({ instances: s.instances.map((i) => (i.id === id ? { ...i, ...change } : i)) });
  }
}

function addInstance({ instance, skipped }) {
  writeSettings({ instances: [...readSettings().instances, instance], activeInstance: instance.id });
  // Eligible instances start with the UNK mod. Fabric API, if missing, comes on the first Play.
  if (instances.hasUnkMod(instance)) {
    const modsDir = path.join(gameDirOf(instance), 'mods');
    fs.mkdirSync(modsDir, { recursive: true });
    fs.copyFileSync(bundledJar(instance.version), path.join(modsDir, 'unkclient.jar'));
  }
  return { state: publicState(), skipped };
}

const favorites = (s = readSettings()) => (Array.isArray(s.favorites) ? s.favorites : config.featuredServers);

/** Keeps only sane server entries ({ name, address, tag }). */
const cleanServer = (x) => ({
  name: String(x?.name || x?.address || '').slice(0, 40),
  address: String(x?.address || '').trim().slice(0, 100),
  tag: String(x?.tag || '').slice(0, 20),
});

function publicState() {
  const s = readSettings();
  const accounts = s.accounts.map(({ name, uuid }) => ({ name, uuid }));
  const instance = activeInstance(s);
  return {
    ...Object.fromEntries(EDITABLE.map((k) => [k, s[k]])),
    ramGb: s.ramGb,
    maxRam: maxRam(),
    version: instance.version,
    instance,
    instances: instanceList(s),
    accounts,
    user: accounts.find((a) => a.uuid === s.activeAccount) || null,
    signInReady: account.isConfigured(),
    featured: favorites(s),
    servers: s.servers,
    recent: s.recent,
    playSeconds: s.playSeconds,
    lastPlayed: s.lastPlayed,
    playing,
  };
}

function send(channel, ...args) {
  if (win && !win.isDestroyed()) win.webContents.send(channel, ...args);
}

function pushConsole(text, secret) {
  for (const line of String(text).split(/\r?\n/)) {
    if (!line.trim()) continue;
    const safe = (secret ? line.split(secret).join('[hidden]') : line).replace(SECRET_FLAG, '$1[hidden]');
    consoleLines.push(safe);
    if (consoleLines.length > CONSOLE_LIMIT) consoleLines.shift();
    send('console:line', safe);
  }
}

function setDiscordStatus(details) {
  if (discord) discord.setActivity({ details, state: 'If Im not The Best, Then what am i?', largeImageKey: 'logo' }).catch(() => {});
}

function startDiscord() {
  if (!config.discordClientId) return;
  const { Client } = require('discord-rpc');
  const client = new Client({ transport: 'ipc' });
  client.on('ready', () => {
    discord = client;
    setDiscordStatus('In the launcher');
  });
  client.login({ clientId: config.discordClientId }).catch(() => {});
}

function rememberServer(address) {
  const known = [...favorites(), ...readSettings().servers].find((s) => s.address === address);
  if (!known) return;
  const recent = [known, ...readSettings().recent.filter((s) => s.address !== address)].slice(0, RECENT_LIMIT);
  writeSettings({ recent });
}

async function play(joinServer) {
  if (playing) return;
  const settings = readSettings();
  const active = settings.accounts.find((a) => a.uuid === settings.activeAccount);
  const instance = activeInstance(settings);
  const gameDir = gameDirOf(instance);
  playing = true;
  const log = fs.createWriteStream(path.join(app.getPath('userData'), 'launcher.log'));
  let startedAt = 0;
  let secret = null;
  const writeLog = (text) => {
    pushConsole(text, secret);
    log.write(`${String(text).replace(SECRET_FLAG, '$1[hidden]')}\n`);
  };
  try {
    if (!active) throw new Error('Sign in first');
    send('game:status', 'Signing in');
    const authorization = await account.launchAuth(active);
    secret = authorization.access_token;
    elo.useAuth(authorization);
    if (joinServer) rememberServer(joinServer);
    const launchedAt = Date.now();
    const code = await game.play({
      root: paths().root,
      gameDir,
      instance,
      bundledJar: bundledJar(instance.version),
      authorization,
      // The mod finds UNK Phone through this (friends, chat and calls in game).
      settings: { ...settings, jvmArgs: [settings.jvmArgs, phone.bridgeArg()].filter(Boolean).join(' ') },
      joinServer,
      onStatus: (text) => {
        send('game:status', text);
        pushConsole(`[UNK] ${text}`);
      },
      onProgress: (fraction, type) => send('game:progress', fraction, type),
      onStarted: () => {
        startedAt = Date.now();
        send('game:status', 'Playing');
        setDiscordStatus(instance.unk ? 'Playing Minecraft' : `Playing ${instance.name}`);
        if (settings.hideOnLaunch) win.hide();
      },
      onLog: writeLog,
    });
    if (startedAt) {
      const seconds = Math.round((Date.now() - startedAt) / 1000);
      const current = readSettings();
      writeSettings({ playSeconds: current.playSeconds + seconds, lastPlayed: Date.now() });
      const played = instanceList(current).find((i) => i.id === instance.id);
      if (played) updateInstance(instance.id, { playSeconds: (played.playSeconds || 0) + seconds, lastPlayed: Date.now() });
    }
    setDiscordStatus('In the launcher');
    const crash = code ? game.readCrash(gameDir, launchedAt) : null;
    send('game:closed', crash);
  } catch (err) {
    writeLog(`${err.stack || err}`);
    send('game:error', err.message);
  } finally {
    playing = false;
    log.end();
    // Whatever happened, the launcher never stays hidden once the game is gone.
    if (!win.isDestroyed() && !win.isVisible()) win.show();
    // An update that arrived mid-game is offered now.
    if (updater.hasUpdate()) updater.ask();
  }
}

async function imageData(url) {
  const res = await fetch(url.replace('http://', 'https://'), { signal: AbortSignal.timeout(LOOKUP_TIMEOUT_MS) });
  return `data:image/png;base64,${Buffer.from(await res.arrayBuffer()).toString('base64')}`;
}

/** Reads what the player is really wearing from Mojang: their skin, their cape, and their arm model. */
async function skinOf(uuid) {
  const id = uuid.replace(/-/g, '');
  const res = await fetch(`https://sessionserver.mojang.com/session/minecraft/profile/${id}`, { signal: AbortSignal.timeout(LOOKUP_TIMEOUT_MS) });
  if (!res.ok) return null;
  const profile = await res.json();
  const textures = profile.properties?.find((p) => p.name === 'textures');
  if (!textures) return null;
  const worn = JSON.parse(Buffer.from(textures.value, 'base64').toString()).textures;
  if (!worn?.SKIN?.url) return null;
  return {
    skin: await imageData(worn.SKIN.url),
    cape: worn.CAPE?.url ? await imageData(worn.CAPE.url) : null,
    slim: worn.SKIN.metadata?.model === 'slim',
  };
}

function openLink(url) {
  if (typeof url === 'string' && url.startsWith('https://')) return shell.openExternal(url);
  return undefined;
}

async function accountToken() {
  const settings = readSettings();
  const active = settings.accounts.find((a) => a.uuid === settings.activeAccount);
  if (!active) throw new Error('Sign in first');
  return (await account.launchAuth(active)).access_token;
}

function registerIpc() {
  ipcMain.handle('window:minimize', () => win.minimize());
  ipcMain.handle('window:maximize', () => (win.isMaximized() ? win.unmaximize() : win.maximize()));
  ipcMain.handle('window:close', () => win.close());
  ipcMain.handle('link:open', (_, url) => openLink(url));
  ipcMain.handle('state:get', publicState);
  ipcMain.handle('settings:set', (_, change) => {
    const allowed = Object.fromEntries(Object.entries(change).filter(([k]) => EDITABLE.includes(k)));
    if ('uiScale' in allowed) allowed.uiScale = clampScale(allowed.uiScale);
    // Your own font and picture are stored as data; keep them to a sensible size.
    for (const k of ['customFont', 'customBackground']) {
      if (k in allowed && (typeof allowed[k] !== 'string' || allowed[k].length > 12_000_000)) delete allowed[k];
    }
    if ('customColors' in allowed && (typeof allowed.customColors !== 'object' || allowed.customColors === null)) delete allowed.customColors;
    writeSettings(allowed);
    if ('uiScale' in allowed) applyScale();
    return publicState();
  });
  ipcMain.handle('settings:ram', (_, gb) => {
    writeSettings({ ramGb: Math.max(2, Math.min(maxRam(), Number(gb) || 2)) });
    return publicState();
  });

  ipcMain.handle('auth:login', async () => {
    try {
      const added = await account.login();
      const others = readSettings().accounts.filter((a) => a.uuid !== added.uuid);
      writeSettings({ accounts: [...others, added], activeAccount: added.uuid });
    } catch (err) {
      fs.appendFileSync(path.join(app.getPath('userData'), 'signin.log'), `${new Date().toISOString()} ${err.message}\n`);
      throw err;
    }
    return publicState();
  });
  ipcMain.handle('auth:switch', (_, uuid) => {
    writeSettings({ activeAccount: uuid });
    return publicState();
  });
  ipcMain.handle('auth:remove', (_, uuid) => {
    const s = readSettings();
    const accounts = s.accounts.filter((a) => a.uuid !== uuid);
    writeSettings({ accounts, activeAccount: s.activeAccount === uuid ? accounts[0]?.uuid ?? null : s.activeAccount });
    return publicState();
  });
  ipcMain.handle('skin:get', (_, uuid) => skinOf(uuid));
  ipcMain.handle('skins:list', () => skins.list(paths().skins));
  ipcMain.handle('skins:add', (_, file) => skins.add(paths().skins, file));
  ipcMain.handle('skins:remove', (_, id) => skins.remove(paths().skins, id));
  ipcMain.handle('skins:slim', (_, id, slim) => skins.setSlim(paths().skins, id, slim));
  ipcMain.handle('skins:wear', async (_, id) => skins.wear(paths().skins, id, await accountToken()));
  ipcMain.handle('capes:list', async () => skins.capes(await accountToken()));
  ipcMain.handle('capes:wear', async (_, id) => skins.wearCape(id, await accountToken()));

  ipcMain.handle('game:play', (_, joinServer) => {
    play(joinServer);
  });
  ipcMain.handle('console:get', () => consoleLines);
  ipcMain.handle('console:clear', () => {
    consoleLines.length = 0;
  });

  ipcMain.handle('servers:add', (_, server) => {
    writeSettings({ servers: [...readSettings().servers, server] });
    return publicState();
  });
  ipcMain.handle('servers:remove', (_, address) => {
    const s = readSettings();
    writeSettings({
      servers: s.servers.filter((x) => x.address !== address),
      recent: s.recent.filter((x) => x.address !== address),
    });
    return publicState();
  });
  ipcMain.handle('servers:ping', (_, address) => servers.ping(address));
  // Favorites: add, remove, move up/down, or go back to the built-in list.
  ipcMain.handle('favorites:add', (_, server) => {
    const fav = cleanServer(server);
    if (!fav.address) return publicState();
    const list = favorites().filter((f) => f.address !== fav.address);
    writeSettings({ favorites: [...list, fav] });
    return publicState();
  });
  ipcMain.handle('favorites:remove', (_, address) => {
    writeSettings({ favorites: favorites().filter((f) => f.address !== address) });
    return publicState();
  });
  ipcMain.handle('favorites:move', (_, address, by) => {
    const list = [...favorites()];
    const i = list.findIndex((f) => f.address === address);
    const j = i + (by < 0 ? -1 : 1);
    if (i >= 0 && j >= 0 && j < list.length) [list[i], list[j]] = [list[j], list[i]];
    writeSettings({ favorites: list });
    return publicState();
  });
  ipcMain.handle('favorites:reset', () => {
    writeSettings({ favorites: null });
    return publicState();
  });

  // Everything in Library and Browse works on the instance you have selected.
  const current = () => {
    const instance = activeInstance();
    return { instance, dir: gameDirOf(instance) };
  };
  const onlyType = (type) => (['mod', 'resourcepack', 'shader'].includes(type) ? type : 'mod');
  ipcMain.handle('mods:list', (_, type) => {
    const { instance, dir } = current();
    return mods.list(dir, onlyType(type), instance);
  });
  ipcMain.handle('mods:toggle', (_, type, file) => {
    const { instance, dir } = current();
    mods.toggle(dir, onlyType(type), file, instance);
  });
  ipcMain.handle('mods:trash', (_, type, file) => shell.trashItem(path.join(mods.folderOf(current().dir, onlyType(type)), path.basename(file))));
  ipcMain.handle('mods:add', (_, files, type) => mods.addFiles(current().dir, files, type));
  ipcMain.handle('mods:search', (_, options) => mods.search(options, current().instance));
  ipcMain.handle('mods:details', (_, project) => mods.details(project));
  ipcMain.handle('mods:install', (_, project, type) => {
    const { instance, dir } = current();
    return mods.install(dir, project, onlyType(type), instance);
  });

  const packStatus = (text) => send('instance:status', text);
  ipcMain.handle('instances:select', (_, id) => {
    if (instanceList().some((i) => i.id === id)) writeSettings({ activeInstance: id });
    return publicState();
  });
  ipcMain.handle('instances:versions', (_, options) => instances.versions(options || {}));
  ipcMain.handle('instances:create', async (_, { name, version, loader, fpsMods }) => {
    const instance = await instances.create({ name, version, loader });
    const dir = gameDirOf(instance);
    fs.mkdirSync(dir, { recursive: true });
    const skipped = fpsMods && loader === 'fabric' ? await mods.installFpsMods(dir, instance, packStatus) : [];
    return addInstance({ instance, skipped });
  });
  ipcMain.handle('instances:unkMod', async (_, id, on) => {
    const instance = instanceList().find((i) => i.id === id);
    if (!instance || instance.unk) return publicState();
    if (on && !instances.canUseUnkMod(instance)) throw new Error(`The UNK mod isn't out for ${instance.version} yet`);
    if (playing && activeInstance().id === id) throw new Error('Close the game first');
    updateInstance(id, { unkMod: Boolean(on) });
    // Applied straight away, so the mod list shows it before you press Play.
    await game.syncUnkMod(gameDirOf(instance), { ...instance, unkMod: Boolean(on) }, bundledJar(instance.version), (text) => send('instance:status', text));
    return publicState();
  });
  ipcMain.handle('instances:rename', (_, id, name) => {
    const clean = String(name || '').trim().slice(0, 40);
    if (clean && id !== instances.DEFAULT_ID) updateInstance(id, { name: clean });
    return publicState();
  });
  ipcMain.handle('instances:remove', async (_, id) => {
    if (id === instances.DEFAULT_ID) throw new Error("The UNK Client instance can't be removed");
    if (playing && activeInstance().id === id) throw new Error('Close the game first');
    const instance = instanceList().find((i) => i.id === id);
    if (!instance) return publicState();
    const dir = gameDirOf(instance);
    // Into the Recycle Bin, so a misclick can be undone.
    if (fs.existsSync(dir)) await shell.trashItem(dir);
    const s = readSettings();
    writeSettings({ instances: s.instances.filter((i) => i.id !== id), activeInstance: s.activeInstance === id ? instances.DEFAULT_ID : s.activeInstance });
    return publicState();
  });
  ipcMain.handle('instances:folder', () => {
    const { dir } = current();
    fs.mkdirSync(dir, { recursive: true });
    return shell.openPath(dir);
  });
  ipcMain.handle('instances:importFile', async (_, file) => {
    let chosen = file;
    if (!chosen) {
      const picked = await dialog.showOpenDialog(win, { title: 'Import a modpack', filters: [{ name: 'Modrinth modpack', extensions: ['mrpack'] }], properties: ['openFile'] });
      if (picked.canceled || !picked.filePaths.length) return null;
      [chosen] = picked.filePaths;
    }
    if (!chosen.toLowerCase().endsWith('.mrpack')) throw new Error('Pick a .mrpack file');
    return addInstance(await modpack.fromMrpack(fs.readFileSync(chosen), app.getPath('userData'), packStatus));
  });
  ipcMain.handle('instances:modpack', async (_, project) => addInstance(await modpack.fromModrinth(project, app.getPath('userData'), packStatus)));
  ipcMain.handle('instances:modrinthApp', () => modpack.modrinthAppProfiles());
  ipcMain.handle('instances:fromModrinthApp', async (_, folder) => addInstance(await modpack.fromModrinthApp(folder, app.getPath('userData'), packStatus)));

  ipcMain.handle('music:list', () => {
    fs.mkdirSync(paths().music, { recursive: true });
    return fs.readdirSync(paths().music)
      .filter((f) => MUSIC_FILE.test(f))
      .map((name) => ({ name, url: pathToFileURL(path.join(paths().music, name)).href }));
  });
  ipcMain.handle('music:open', () => {
    fs.mkdirSync(paths().music, { recursive: true });
    return shell.openPath(paths().music);
  });

}

/** Only UNK Phone gets the mic and the game window (see phone-window.js). Every other permission is denied. */
function startPhone() {
  // UNK ELO uses the signed-in Minecraft account to prove who you are (with Mojang, see elo.js).
  elo.setup({
    getAuth: async () => {
      const s = readSettings();
      const active = s.accounts.find((a) => a.uuid === s.activeAccount);
      return active ? account.launchAuth(active) : null;
    },
    activeUuid: () => readSettings().activeAccount,
  });
  phone.setup({
    profile: PROFILE,
    // "Change Skin" in game: bring the launcher up on a page (only known pages).
    openLauncher: (page) => {
      if (!win || win.isDestroyed()) return;
      win.show();
      win.focus();
      if (['wardrobe', 'home', 'settings', 'library', 'browse', 'servers'].includes(page)) win.webContents.send('nav:page', page);
    },
    currentUser: () => {
      const s = readSettings();
      const active = s.accounts.find((a) => a.uuid === s.activeAccount);
      return active ? { name: active.name, uuid: active.uuid } : null;
    },
  });
}

function createWindow() {
  win = new BrowserWindow({
    width: 1280,
    height: 800,
    minWidth: 1020,
    minHeight: 660,
    frame: false,
    show: false,
    backgroundColor: '#0b0714',
    icon: path.join(__dirname, 'renderer', 'logo.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, sandbox: true },
  });
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  win.webContents.on('will-navigate', (e) => e.preventDefault());
  win.once('ready-to-show', () => win.show());
  // The phone window stays open in the background, so closing the launcher has to end the app itself.
  win.on('closed', () => app.quit());
  win.webContents.on('did-finish-load', applyScale);
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
}

/** Auto-updates from the GitHub repo in config.updateRepo (see updater.js). */
function checkForUpdates() {
  const run = () => {
    if (updater.hasUpdate()) return; // already downloaded and waiting
    updater.check(config.updateRepo, { isPlaying: () => playing, log: (s) => pushConsole(`[UNK] ${s}`) });
  };
  setTimeout(run, 6000);
  // Keep checking while UNK Client stays open, so nobody has to reopen it to get an update.
  setInterval(run, 30 * 60 * 1000);
}

app.whenReady().then(() => {
  registerIpc();
  createWindow();
  startPhone();
  checkForUpdates();
  startDiscord();
});

app.on('before-quit', () => {
  phone.shutdown();
  updater.onQuit();
});
app.on('window-all-closed', () => app.quit());
