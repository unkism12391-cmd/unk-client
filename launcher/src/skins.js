const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const API = 'https://api.minecraftservices.com/minecraft/profile';
const PNG_SIGNATURE = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
const MAX_SKIN_BYTES = 1024 * 1024;
const SKIN_ID = /^[0-9a-f]{32}$/;

const indexFile = (dir) => path.join(dir, 'index.json');

function readIndex(dir) {
  try {
    return JSON.parse(fs.readFileSync(indexFile(dir), 'utf8'));
  } catch {
    return [];
  }
}

function writeIndex(dir, index) {
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(indexFile(dir), JSON.stringify(index));
}

const skinPath = (dir, id) => {
  if (!SKIN_ID.test(id)) throw new Error('Unknown skin');
  return path.join(dir, `${id}.png`);
};

function list(dir) {
  return readIndex(dir).map((skin) => ({
    ...skin,
    data: `data:image/png;base64,${fs.readFileSync(skinPath(dir, skin.id)).toString('base64')}`,
  }));
}

function add(dir, file) {
  if (fs.statSync(file).size > MAX_SKIN_BYTES) throw new Error('That file is too big to be a skin');
  const data = fs.readFileSync(file);
  if (!data.subarray(0, 8).equals(PNG_SIGNATURE)) throw new Error('Skins have to be PNG files');
  const width = data.readUInt32BE(16);
  const height = data.readUInt32BE(20);
  if (width !== 64 || (height !== 64 && height !== 32)) throw new Error('Skins have to be 64x64 or 64x32');

  const id = crypto.randomBytes(16).toString('hex');
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(skinPath(dir, id), data);
  writeIndex(dir, [...readIndex(dir), { id, name: path.basename(file, path.extname(file)).slice(0, 32), slim: false }]);
}

function remove(dir, id) {
  fs.rmSync(skinPath(dir, id), { force: true });
  writeIndex(dir, readIndex(dir).filter((s) => s.id !== id));
}

function setSlim(dir, id, slim) {
  writeIndex(dir, readIndex(dir).map((s) => (s.id === id ? { ...s, slim } : s)));
}

async function mojang(route, token, options = {}) {
  const res = await fetch(`${API}${route}`, {
    ...options,
    headers: { Authorization: `Bearer ${token}`, ...options.headers },
    signal: AbortSignal.timeout(15000),
  });
  if (res.status === 429) throw new Error('Mojang says slow down. Wait a minute and try again');
  if (!res.ok) throw new Error(`Mojang refused that (error ${res.status})`);
  return res;
}

/** Changes the skin on the Minecraft account itself, so everyone in-game sees it. */
async function wear(dir, id, token) {
  const skin = readIndex(dir).find((s) => s.id === id);
  if (!skin) throw new Error('Unknown skin');
  const form = new FormData();
  form.append('variant', skin.slim ? 'slim' : 'classic');
  form.append('file', new Blob([fs.readFileSync(skinPath(dir, id))], { type: 'image/png' }), 'skin.png');
  await mojang('/skins', token, { method: 'POST', body: form });
}

async function capes(token) {
  const profile = await (await mojang('', token)).json();
  return Promise.all((profile.capes || []).map(async (cape) => ({
    id: cape.id,
    name: cape.alias,
    data: await imageData(cape.url).catch(() => null),
    active: cape.state === 'ACTIVE',
  })));
}

async function imageData(url) {
  const res = await fetch(url.replace('http://', 'https://'), { signal: AbortSignal.timeout(15000) });
  return `data:image/png;base64,${Buffer.from(await res.arrayBuffer()).toString('base64')}`;
}

async function wearCape(id, token) {
  if (id) {
    await mojang('/capes/active', token, { method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ capeId: id }) });
  } else {
    await mojang('/capes/active', token, { method: 'DELETE' });
  }
}

module.exports = { list, add, remove, setSlim, wear, capes, wearCape };
