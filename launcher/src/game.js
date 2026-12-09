const { execFile } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { Client } = require('minecraft-launcher-core');
const config = require('./config');
const instances = require('./instances');
const mods = require('./mods');
const { downloadFile } = require('./download');

// Adoptium has no Java 16 for every platform, and 1.17 runs fine on 17.
const JAVA_BUILDS = { 16: 17 };
const jreUrl = (major) => `https://api.adoptium.net/v3/binary/latest/${major}/ga/windows/x64/jre/hotspot/normal/eclipse`;

// G1 tuning for smooth frame times. Every flag works on Java 8 through 25.
const JVM_ARGS = [
  '-XX:+UseG1GC',
  '-XX:+UnlockExperimentalVMOptions',
  '-XX:+AlwaysActAsServerClassMachine',
  '-XX:+PerfDisableSharedMem',
  '-XX:ReservedCodeCacheSize=400M',
  '-XX:+ParallelRefProcEnabled',
  '-XX:+DisableExplicitGC',
  '-XX:MaxGCPauseMillis=30',
  '-XX:G1NewSizePercent=30',
  '-XX:G1MaxNewSizePercent=40',
  '-XX:G1HeapRegionSize=8M',
  '-XX:G1ReservePercent=20',
  '-XX:G1MixedGCCountTarget=4',
  '-XX:+AlwaysPreTouch',
  '-XX:+UseStringDeduplication',
];

function javaMajor(java) {
  return new Promise((resolve) => {
    execFile(java, ['-version'], (err, stdout, stderr) => {
      const match = !err && /version "(?:1\.)?(\d+)/.exec(stderr);
      resolve(match ? Number(match[1]) : 0);
    });
  });
}

function findJre(dir) {
  if (!fs.existsSync(dir)) return null;
  const found = fs.readdirSync(dir).find((d) => d.includes('jre') && fs.existsSync(path.join(dir, d, 'bin', 'javaw.exe')));
  return found ? path.join(dir, found, 'bin', 'javaw.exe') : null;
}

/** Each Minecraft version gets the Java it was made for, downloaded once and shared. */
async function ensureJava(root, wanted, status) {
  const major = JAVA_BUILDS[wanted] || wanted;
  const dir = path.join(root, 'runtime', `java-${major}`);
  // Older launcher builds kept Java 21 straight in runtime/.
  const existing = findJre(dir) || (major === 21 ? findJre(path.join(root, 'runtime')) : null);
  if (existing) return existing;
  if ((await javaMajor('java')) === major) return 'java';

  status(`Downloading Java ${major}`);
  const zip = path.join(dir, 'jre.zip');
  await downloadFile(jreUrl(major), zip);
  await new Promise((resolve, reject) => {
    execFile('tar', ['-xf', zip, '-C', dir], (err) => (err ? reject(err) : resolve()));
  });
  fs.rmSync(zip, { force: true });
  const installed = findJre(dir);
  if (!installed) throw new Error(`Java ${major} could not be installed`);
  return installed;
}

/** Writes the Fabric or Quilt version file. Returns its id, or null for vanilla. */
async function ensureLoader(root, instance, status) {
  if (instance.loader === 'vanilla') return null;
  const id = `${instance.loader}-loader-${instance.loaderVersion}-${instance.version}`;
  if (fs.existsSync(path.join(root, 'versions', id, `${id}.json`))) return id;
  status(`Installing ${instances.LOADER_NAMES[instance.loader]}`);
  const profile = await instances.loaderProfile(instance);
  const dir = path.join(root, 'versions', profile.id);
  fs.mkdirSync(dir, { recursive: true });
  fs.writeFileSync(path.join(dir, `${profile.id}.json`), JSON.stringify(profile));
  return profile.id;
}

/** Puts the UNK mod and Fabric API into an instance, or takes the UNK mod back out. */
async function syncUnkMod(gameDir, instance, bundledJar, status) {
  const modsDir = path.join(gameDir, 'mods');
  const jar = path.join(modsDir, 'unkclient.jar');
  if (!instances.hasUnkMod(instance)) {
    fs.rmSync(jar, { force: true });
    return;
  }
  fs.mkdirSync(modsDir, { recursive: true });
  fs.copyFileSync(bundledJar, jar);
  status('Checking fabric-api');
  await mods.install(gameDir, 'fabric-api', 'mod', instance);
}

/** The UNK instance also gets the FPS pack. Other instances keep exactly what you put in them, plus the UNK mod if it's on. */
async function ensureMods(gameDir, instance, bundledJar, status) {
  await syncUnkMod(gameDir, instance, bundledJar, status);
  if (!instance.unk) return;
  const modsDir = path.join(gameDir, 'mods');
  for (const project of config.bundledMods) {
    status(`Checking ${project}`);
    await mods.install(gameDir, project, 'mod', instance);
  }
  status('Syncing mod pack');
  await mods.syncPack(modsDir, gameDir);
}

/** Pulls the useful lines out of the newest crash report, if the game left one. */
function readCrash(gameDir, startedAt) {
  const dir = path.join(gameDir, 'crash-reports');
  if (!fs.existsSync(dir)) return null;
  const newest = fs
    .readdirSync(dir)
    .map((name) => ({ name, time: fs.statSync(path.join(dir, name)).mtimeMs }))
    .filter((f) => f.time >= startedAt)
    .sort((a, b) => b.time - a.time)[0];
  if (!newest) return null;
  const text = fs.readFileSync(path.join(dir, newest.name), 'utf8');
  const reason = /Description: (.+)/.exec(text)?.[1] || 'Unknown';
  const exception = text.split('\n').find((l) => /Exception|Error:/.test(l))?.trim() || '';
  const suspects = /Suspected Mods?: (.+)/.exec(text)?.[1];
  const mixinMod = /mixin[^\n]*from mod ([\w-]+)/i.exec(text)?.[1];
  return { file: newest.name, reason, exception, suspect: suspects || mixinMod || null };
}

/** Quick Play joins a server straight from the launcher. Versions before 1.20 use the old --server flag. */
function joinOption(version, address) {
  const release = /^1\.(\d+)/.exec(version);
  const modern = !release || Number(release[1]) >= 20;
  return { type: modern ? 'multiplayer' : 'legacy', identifier: address };
}

/** Installs whatever is missing, then starts the game. Resolves with the exit code once the game closes. */
async function play({ root, gameDir, instance, bundledJar, authorization, settings, joinServer, onStatus, onProgress, onStarted, onLog }) {
  const javaPath = await ensureJava(root, instance.java || 21, onStatus);
  const custom = await ensureLoader(root, instance, onStatus);
  await ensureMods(gameDir, instance, bundledJar, onStatus);

  onStatus('Starting Minecraft');
  const launcher = new Client();
  launcher.on('progress', (e) => {
    if (e.total) onProgress(e.task / e.total, e.type);
  });
  launcher.on('debug', onLog);
  launcher.on('data', onLog);

  const extra = (settings.jvmArgs || '').split(/\s+/).filter(Boolean);
  const options = {
    authorization,
    root,
    javaPath,
    version: { number: instance.version, type: instance.type || 'release', ...(custom && { custom }) },
    // Same min and max: the game gets all its memory up front and never stutters while growing it.
    memory: { max: `${settings.ramGb}G`, min: `${settings.ramGb}G` },
    customArgs: [...JVM_ARGS, ...extra],
    overrides: { gameDirectory: gameDir },
    window: settings.fullscreen
      ? { fullscreen: true }
      : { width: settings.gameWidth, height: settings.gameHeight },
  };
  if (joinServer) options.quickPlay = joinOption(instance.version, joinServer);

  return new Promise((resolve, reject) => {
    launcher.on('close', resolve);
    launcher
      .launch(options)
      .then((child) => {
        if (!child) reject(new Error('Minecraft failed to start. Check launcher.log.'));
        else {
          // Gives the game first claim on your CPU over background apps.
          os.setPriority(child.pid, os.constants.priority.PRIORITY_ABOVE_NORMAL);
          onStarted(child);
        }
      })
      .catch(reject);
  });
}

module.exports = { play, readCrash, syncUnkMod };
