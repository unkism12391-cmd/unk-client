const fs = require('fs');
const path = require('path');
const config = require('./config');
const { fetchJson, downloadFile } = require('./download');
const { hasUnkMod } = require('./instances');

const MODRINTH = 'https://api.modrinth.com/v2';
const DISABLED = '.disabled';
const REQUIRED = /^(unkclient|fabric-api)/i;
const PAGE_SIZE = 20;
const FOLDERS = { mod: 'mods', resourcepack: 'resourcepacks', shader: 'shaderpacks' };
const EXTENSIONS = { mod: /\.jar(\.disabled)?$/i, resourcepack: /\.zip(\.disabled)?$/i, shader: /\.zip(\.disabled)?$/i };
const FILE_PATTERN = /\.(jar|zip)(\.disabled)?$/i;

function safeName(file) {
  const name = path.basename(file);
  if (name !== file || !FILE_PATTERN.test(name)) throw new Error(`Bad file name: ${file}`);
  return name;
}

/** Fabric mods load on Quilt too, so Quilt instances look for both. */
function modLoaders(instance) {
  return instance.loader === 'quilt' ? ['quilt', 'fabric'] : [instance.loader];
}

/** The UNK instance can't lose its mod or Fabric API. In other instances the UNK mod is handled by its switch instead. */
function isLocked(file, type, instance) {
  if (type !== 'mod' || !hasUnkMod(instance)) return false;
  return instance.unk ? REQUIRED.test(file) : /^unkclient/i.test(file);
}

function folderOf(gameDir, type) {
  return path.join(gameDir, FOLDERS[type] || 'mods');
}

function list(gameDir, type, instance) {
  const dir = folderOf(gameDir, type);
  fs.mkdirSync(dir, { recursive: true });
  return fs
    .readdirSync(dir)
    .filter((f) => (EXTENSIONS[type] || EXTENSIONS.mod).test(f))
    .map((file) => ({
      file,
      name: file.replace(/\.disabled$/i, '').replace(/\.(jar|zip)$/i, ''),
      enabled: !file.toLowerCase().endsWith(DISABLED),
      required: isLocked(file, type, instance),
    }))
    .sort((a, b) => a.name.localeCompare(b.name));
}

function toggle(gameDir, type, file, instance) {
  const name = safeName(file);
  if (isLocked(name, type, instance)) throw new Error(`${name} is required by UNK Client`);
  const dir = folderOf(gameDir, type);
  const next = name.toLowerCase().endsWith(DISABLED) ? name.slice(0, -DISABLED.length) : name + DISABLED;
  fs.renameSync(path.join(dir, name), path.join(dir, next));
}

/** Dropped .jar files go to mods. A .zip goes to shaders if that's the tab you're on, otherwise resource packs. */
function addFiles(gameDir, files, type) {
  for (const file of files) {
    const lower = file.toLowerCase();
    if (!lower.endsWith('.jar') && !lower.endsWith('.zip')) throw new Error(`${path.basename(file)} is not a .jar or .zip`);
    const dir = folderOf(gameDir, lower.endsWith('.jar') ? 'mod' : type === 'shader' ? 'shader' : 'resourcepack');
    fs.mkdirSync(dir, { recursive: true });
    fs.copyFileSync(file, path.join(dir, path.basename(file)));
  }
}

/** Searches Modrinth for things that work in the selected instance. Modpacks make their own instance, so any version goes. */
async function search({ query = '', type = 'mod', category = '', sort = 'relevance', page = 0 }, instance) {
  const facets = [[`project_type:${type}`]];
  if (type === 'modpack') facets.push(['categories:fabric', 'categories:quilt']);
  else facets.push([`versions:${instance.version}`]);
  if (type === 'mod') facets.push(modLoaders(instance).map((l) => `categories:${l}`));
  if (category) facets.push([`categories:${category}`]);
  const url =
    `${MODRINTH}/search?query=${encodeURIComponent(query)}&facets=${encodeURIComponent(JSON.stringify(facets))}` +
    `&index=${encodeURIComponent(sort)}&limit=${PAGE_SIZE}&offset=${page * PAGE_SIZE}`;
  const { hits, total_hits: total } = await fetchJson(url);
  return {
    total,
    pages: Math.ceil(total / PAGE_SIZE),
    hits: hits.map((h) => ({
      id: h.project_id,
      slug: h.slug,
      title: h.title,
      description: h.description,
      author: h.author,
      icon: h.icon_url,
      downloads: h.downloads,
      follows: h.follows,
      categories: h.display_categories || h.categories,
    })),
  };
}

async function details(project) {
  const p = await fetchJson(`${MODRINTH}/project/${encodeURIComponent(project)}`);
  return {
    id: p.id,
    slug: p.slug,
    type: p.project_type,
    title: p.title,
    description: p.description,
    icon: p.icon_url,
    downloads: p.downloads,
    follows: p.followers,
    categories: p.categories,
    updated: p.updated,
    license: p.license?.name,
    gallery: (p.gallery || []).map((g) => g.url),
    source: p.source_url,
  };
}

async function latestVersion(project, type, instance) {
  const versions = encodeURIComponent(JSON.stringify([instance.version]));
  const loaders = type === 'mod' ? `&loaders=${encodeURIComponent(JSON.stringify(modLoaders(instance)))}` : '';
  const found = await fetchJson(`${MODRINTH}/project/${encodeURIComponent(project)}/version?game_versions=${versions}${loaders}`);
  if (!found.length) throw new Error(`Nothing for ${instance.version} yet`);
  return found[0];
}

/** Installs a Modrinth project and anything it requires. Returns true if a new file was downloaded. */
async function install(gameDir, project, type, instance, seen = new Set()) {
  if (seen.has(project)) return false;
  seen.add(project);
  if (type === 'mod' && instance.loader === 'vanilla') throw new Error('Vanilla instances can\'t run mods. Make a Fabric instance in Library.');
  if (type === 'shader' && instance.loader === 'vanilla') throw new Error('Shaders need a Fabric instance.');

  const dir = folderOf(gameDir, type);
  const version = await latestVersion(project, type, instance);
  const file = version.files.find((f) => f.primary) || version.files[0];
  const dest = path.join(dir, safeName(file.filename));
  const present = fs.existsSync(dest) || fs.existsSync(dest + DISABLED);
  if (!present) await downloadFile(file.url, dest, file.hashes.sha512);

  for (const dep of version.dependencies) {
    if (dep.dependency_type === 'required' && dep.project_id) await install(gameDir, dep.project_id, 'mod', instance, seen);
  }
  if (type === 'shader') await install(gameDir, 'iris', 'mod', instance, seen);
  return !present;
}

/** Adds the UNK FPS mods that exist for this version. Ones that don't are skipped. */
async function installFpsMods(gameDir, instance, status) {
  const skipped = [];
  for (const project of config.bundledMods) {
    status(`Adding ${project}`);
    try {
      await install(gameDir, project, 'mod', instance);
    } catch {
      skipped.push(project);
    }
  }
  return skipped;
}

/** Keeps the mods listed in your hosted pack.json up to date on every launch. */
async function syncPack(modsDir, packDir) {
  if (!config.packUrl) return;
  const pack = await fetchJson(config.packUrl);
  const stateFile = path.join(packDir, 'pack-state.json');
  const previous = fs.existsSync(stateFile) ? JSON.parse(fs.readFileSync(stateFile, 'utf8')) : { files: [] };
  const current = pack.mods.map((m) => safeName(m.file));

  for (const mod of pack.mods) {
    const dest = path.join(modsDir, safeName(mod.file));
    if (!fs.existsSync(dest) && !fs.existsSync(dest + DISABLED)) await downloadFile(mod.url, dest, mod.sha512);
  }
  for (const old of previous.files.filter((f) => !current.includes(f))) {
    fs.rmSync(path.join(modsDir, safeName(old)), { force: true });
  }
  fs.mkdirSync(packDir, { recursive: true });
  fs.writeFileSync(stateFile, JSON.stringify({ version: pack.version, files: current }));
}

module.exports = { MODRINTH, list, toggle, addFiles, folderOf, search, details, install, installFpsMods, syncPack };
