const crypto = require('crypto');
const path = require('path');
const config = require('./config');
const { fetchJson } = require('./download');

const MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json';
const DEFAULT_ID = 'unk';
const LOADER_NAMES = { vanilla: 'Vanilla', fabric: 'Fabric', quilt: 'Quilt' };

// Fabric and Quilt both publish a ready-made version file for every game version they support.
const LOADER_META = {
  fabric: {
    games: 'https://meta.fabricmc.net/v2/versions/game',
    loaders: (game) => `https://meta.fabricmc.net/v2/versions/loader/${encodeURIComponent(game)}`,
    profile: (game, loader) => `https://meta.fabricmc.net/v2/versions/loader/${encodeURIComponent(game)}/${encodeURIComponent(loader)}/profile/json`,
  },
  quilt: {
    games: 'https://meta.quiltmc.org/v3/versions/game',
    loaders: (game) => `https://meta.quiltmc.org/v3/versions/loader/${encodeURIComponent(game)}`,
    profile: (game, loader) => `https://meta.quiltmc.org/v3/versions/loader/${encodeURIComponent(game)}/${encodeURIComponent(loader)}/profile/json`,
  },
};

const cache = new Map();
function cached(key, load) {
  if (!cache.has(key)) cache.set(key, load().catch((err) => {
    cache.delete(key);
    throw err;
  }));
  return cache.get(key);
}

const manifest = () => cached('manifest', () => fetchJson(MANIFEST));

/** The UNK Client instance always exists. It's the only one with the UNK mod and the bundled FPS mods. */
function defaultInstance() {
  return {
    id: DEFAULT_ID,
    name: 'UNK Client',
    version: config.minecraftVersion,
    type: 'release',
    loader: 'fabric',
    loaderVersion: config.fabricLoader,
    java: 21,
    unk: true,
    created: 0,
    lastPlayed: 0,
    playSeconds: 0,
  };
}

/** The UNK mod is built per version, so a Fabric instance can run it only if there's a build for its version. */
function canUseUnkMod(instance) {
  return instance.loader === 'fabric' && config.unkModVersions.includes(instance.version);
}

/** The UNK instance always has the mod. Other eligible instances have it unless you switched it off. */
function hasUnkMod(instance) {
  return Boolean(instance.unk) || (canUseUnkMod(instance) && instance.unkMod !== false);
}

/** The UNK instance keeps its old folder, so nobody loses their worlds or mods. */
function gameDir(userData, instance) {
  return instance.id === DEFAULT_ID ? path.join(userData, 'instance') : path.join(userData, 'instances', instance.id);
}

/** Minecraft versions you can make an instance for. Fabric and Quilt only list the versions they support. */
async function versions({ loader = 'vanilla', snapshots = false }) {
  const { versions: all } = await manifest();
  let list = all.filter((v) => v.type === 'release' || (snapshots && v.type === 'snapshot'));
  if (LOADER_META[loader]) {
    const supported = new Set((await cached(`${loader}-games`, () => fetchJson(LOADER_META[loader].games))).map((g) => g.version));
    list = list.filter((v) => supported.has(v.id));
  }
  return list.map((v) => ({ id: v.id, type: v.type }));
}

function newer(a, b) {
  const pa = a.split(/[.+-]/).map(Number);
  const pb = b.split(/[.+-]/).map(Number);
  for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
    if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) > (pb[i] || 0);
  }
  return false;
}

async function latestLoader(loader, game) {
  const found = await fetchJson(LOADER_META[loader].loaders(game));
  const stable = found.map((f) => f.loader).filter((l) => l.stable !== false && !l.version.includes('-'));
  const pick = (stable.length ? stable : found.map((f) => f.loader)).reduce((best, l) => (!best || newer(l.version, best.version) ? l : best), null);
  if (!pick) throw new Error(`${LOADER_NAMES[loader]} doesn't support ${game} yet`);
  return pick.version;
}

/** Which Java the version needs, straight from Mojang's version file. */
async function javaFor(game) {
  const entry = (await manifest()).versions.find((v) => v.id === game);
  if (!entry) throw new Error(`Minecraft ${game} doesn't exist`);
  const info = await cached(`version-${game}`, () => fetchJson(entry.url));
  return { java: info.javaVersion?.majorVersion || 8, type: entry.type };
}

async function create({ name, version, loader = 'vanilla', loaderVersion, source }) {
  if (!LOADER_NAMES[loader]) throw new Error(`${loader} isn't supported`);
  const { java, type } = await javaFor(version);
  return {
    id: crypto.randomUUID().slice(0, 8),
    name: String(name || '').trim().slice(0, 40) || `${LOADER_NAMES[loader]} ${version}`,
    version,
    type,
    loader,
    loaderVersion: loader === 'vanilla' ? null : loaderVersion || (await latestLoader(loader, version)),
    java,
    created: Date.now(),
    lastPlayed: 0,
    playSeconds: 0,
    source: source || null,
  };
}

async function loaderProfile(instance) {
  return fetchJson(LOADER_META[instance.loader].profile(instance.version, instance.loaderVersion));
}

module.exports = { DEFAULT_ID, LOADER_NAMES, defaultInstance, gameDir, canUseUnkMod, hasUnkMod, versions, create, loaderProfile };
