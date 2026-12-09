const fs = require('fs');
const os = require('os');
const path = require('path');
const instances = require('./instances');
const { MODRINTH } = require('./mods');
const { fetchJson, downloadFile } = require('./download');
const { readZip } = require('./zip');

// The only download hosts the .mrpack format allows.
const ALLOWED_HOSTS = ['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com'];
const PACK_LOADERS = { 'fabric-loader': 'fabric', 'quilt-loader': 'quilt' };
const UNSUPPORTED = { forge: 'Forge', neoforge: 'NeoForge' };
const PARALLEL_DOWNLOADS = 6;
// What gets brought over from a Modrinth App profile. Logs, crash reports and screenshots stay behind.
const PROFILE_CONTENT = ['mods', 'resourcepacks', 'shaderpacks', 'config', 'saves', 'datapacks', 'options.txt', 'servers.dat'];

/** A pack can only write inside its own instance folder. */
function inside(dir, relative) {
  const root = path.resolve(dir);
  const target = path.resolve(root, relative);
  if (!relative || path.isAbsolute(relative) || !target.startsWith(root + path.sep)) throw new Error(`The pack tried to write outside its folder: ${relative}`);
  return target;
}

function allowedUrl(url) {
  try {
    const { protocol, hostname } = new URL(url);
    return protocol === 'https:' && ALLOWED_HOSTS.includes(hostname);
  } catch {
    return false;
  }
}

async function downloadAll(files, dir, status) {
  const queue = [...files];
  let done = 0;
  const skipped = [];
  const worker = async () => {
    while (queue.length) {
      const file = queue.shift();
      const url = (file.downloads || []).find(allowedUrl);
      if (!url || !file.hashes?.sha512) {
        skipped.push(path.basename(file.path));
        continue;
      }
      await downloadFile(url, inside(dir, file.path), file.hashes.sha512);
      status(`Downloading ${++done} of ${files.length}`);
    }
  };
  await Promise.all(Array.from({ length: PARALLEL_DOWNLOADS }, worker));
  return skipped;
}

/** Builds a new instance from a .mrpack: downloads every file it lists, then copies its overrides in. */
async function fromMrpack(data, userData, status, extra = {}) {
  const zip = readZip(data);
  const raw = zip.read('modrinth.index.json');
  if (!raw) throw new Error("That isn't a Modrinth pack (.mrpack)");
  const index = JSON.parse(raw.toString('utf8'));
  if (index.game !== 'minecraft' || !index.dependencies?.minecraft) throw new Error("That pack isn't for Minecraft");
  const deps = index.dependencies;
  for (const [key, name] of Object.entries(UNSUPPORTED)) {
    if (deps[key]) throw new Error(`${name} packs aren't supported yet. Fabric, Quilt and vanilla packs work.`);
  }
  const loaderKey = Object.keys(PACK_LOADERS).find((k) => deps[k]);

  status('Reading pack');
  const instance = await instances.create({
    name: index.name,
    version: deps.minecraft,
    loader: loaderKey ? PACK_LOADERS[loaderKey] : 'vanilla',
    loaderVersion: loaderKey ? deps[loaderKey] : null,
    source: 'modpack',
  });
  instance.pack = { name: index.name, version: index.versionId || '' };
  Object.assign(instance, extra);
  const dir = instances.gameDir(userData, instance);
  fs.mkdirSync(dir, { recursive: true });

  try {
    const files = (index.files || []).filter((f) => f.env?.client !== 'unsupported');
    const skipped = await downloadAll(files, dir, status);
    status('Copying pack settings');
    for (const prefix of ['overrides/', 'client-overrides/']) {
      for (const name of zip.names) {
        if (!name.startsWith(prefix) || name.endsWith('/')) continue;
        const dest = inside(dir, name.slice(prefix.length));
        fs.mkdirSync(path.dirname(dest), { recursive: true });
        fs.writeFileSync(dest, zip.read(name));
      }
    }
    return { instance, skipped };
  } catch (err) {
    fs.rmSync(dir, { recursive: true, force: true });
    throw err;
  }
}

/** Installs the newest Fabric or Quilt release of a modpack from Modrinth as its own instance. */
async function fromModrinth(project, userData, status) {
  const loaders = encodeURIComponent(JSON.stringify(['fabric', 'quilt']));
  const [info, versions] = await Promise.all([
    fetchJson(`${MODRINTH}/project/${encodeURIComponent(project)}`),
    fetchJson(`${MODRINTH}/project/${encodeURIComponent(project)}/version?loaders=${loaders}`),
  ]);
  const version = versions.find((v) => v.version_type === 'release') || versions[0];
  if (!version) throw new Error('This pack has no Fabric or Quilt version');
  const file = version.files.find((f) => f.primary) || version.files[0];
  if (!allowedUrl(file.url)) throw new Error('That pack downloads from somewhere UNK Client doesn\'t trust');

  status(`Downloading ${info.title}`);
  const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'unk-pack-'));
  try {
    const packFile = path.join(temp, 'pack.mrpack');
    await downloadFile(file.url, packFile, file.hashes.sha512);
    return await fromMrpack(fs.readFileSync(packFile), userData, status, { icon: info.icon_url || null, project: info.id });
  } finally {
    fs.rmSync(temp, { recursive: true, force: true });
  }
}

/* Modrinth App */
const modrinthAppDir = () => path.join(process.env.APPDATA || os.homedir(), 'ModrinthApp');

/** Reads names, versions and loaders from the Modrinth App's database. It's open while the app runs, so this reads a copy. */
function readAppDatabase(base) {
  const found = new Map();
  const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'unk-mr-'));
  try {
    for (const suffix of ['', '-wal', '-shm']) {
      const file = path.join(base, `app.db${suffix}`);
      if (fs.existsSync(file)) fs.copyFileSync(file, path.join(temp, `app.db${suffix}`));
    }
    const { DatabaseSync } = require('node:sqlite');
    const db = new DatabaseSync(path.join(temp, 'app.db'), { readOnly: true });
    const rows = db
      .prepare('SELECT i.path, i.name, s.game_version AS version, s.loader, s.loader_version AS loaderVersion FROM instances i LEFT JOIN instance_content_sets s ON s.id = i.applied_content_set_id')
      .all();
    db.close();
    for (const row of rows) found.set(row.path, { ...row });
  } catch {
    // Older or newer Modrinth App versions store this differently. The folders still show up, just without versions.
  } finally {
    fs.rmSync(temp, { recursive: true, force: true });
  }
  return found;
}

/** Older Modrinth App versions kept a profile.json in each profile folder. */
function readProfileJson(folder) {
  try {
    const { metadata } = JSON.parse(fs.readFileSync(path.join(folder, 'profile.json'), 'utf8'));
    return { name: metadata.name, version: metadata.game_version, loader: metadata.loader, loaderVersion: metadata.loader_version?.id || null };
  } catch {
    return {};
  }
}

function modrinthAppProfiles() {
  const base = modrinthAppDir();
  const profilesDir = path.join(base, 'profiles');
  if (!fs.existsSync(profilesDir)) return [];
  const known = readAppDatabase(base);
  return fs
    .readdirSync(profilesDir, { withFileTypes: true })
    .filter((d) => d.isDirectory())
    .map((d) => {
      const folder = path.join(profilesDir, d.name);
      const meta = known.get(d.name) || readProfileJson(folder);
      const modsDir = path.join(folder, 'mods');
      const mods = fs.existsSync(modsDir) ? fs.readdirSync(modsDir).filter((f) => /\.jar$/i.test(f)).length : 0;
      return { folder: d.name, name: meta.name || d.name, version: meta.version || null, loader: meta.loader || null, loaderVersion: meta.loaderVersion || null, mods };
    });
}

/** Copies a Modrinth App profile into a new instance: its mods, packs, config, worlds and options. */
async function fromModrinthApp(folder, userData, status) {
  const profile = modrinthAppProfiles().find((p) => p.folder === folder);
  if (!profile) throw new Error('That Modrinth App profile is gone');
  if (!profile.version) throw new Error("Couldn't tell which Minecraft version that profile uses");
  if (UNSUPPORTED[profile.loader]) throw new Error(`${UNSUPPORTED[profile.loader]} profiles aren't supported yet`);

  status('Reading profile');
  const instance = await instances.create({
    name: profile.name,
    version: profile.version,
    loader: profile.loader && profile.loader !== 'vanilla' ? profile.loader : 'vanilla',
    loaderVersion: profile.loaderVersion,
    source: 'modrinth-app',
  });
  const from = path.join(modrinthAppDir(), 'profiles', folder);
  const dir = instances.gameDir(userData, instance);
  fs.mkdirSync(dir, { recursive: true });
  try {
    for (const item of PROFILE_CONTENT) {
      const source = path.join(from, item);
      if (!fs.existsSync(source)) continue;
      status(`Copying ${item}`);
      await fs.promises.cp(source, path.join(dir, item), { recursive: true });
    }
  } catch (err) {
    fs.rmSync(dir, { recursive: true, force: true });
    throw err;
  }
  return { instance, skipped: [] };
}

module.exports = { fromMrpack, fromModrinth, modrinthAppProfiles, fromModrinthApp };
