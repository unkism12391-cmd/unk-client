// Auto-updates from GitHub Releases.
// Each release has latest.json ({ version, notes, files: { name: { sha256, size } } }) plus the files:
// app.asar (the launcher) and unkclient.jar (the in-game mod, with emotes and cosmetics).
// New files are downloaded next to the old ones as *.new, their SHA-256 is checked, and a small
// helper swaps them in once the launcher has closed (it can't replace its own files while open).
const { app, dialog } = require('electron');
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn, execFileSync } = require('child_process');

const CHECK_DELAY_MS = 6000;
const TIMEOUT_MS = 120000;
// Where each file goes, relative to the app's resources folder.
const TARGETS = { 'app.asar': 'app.asar', 'unkclient.jar': path.join('mod', 'unkclient.jar') };

let ready = null; // { version, files: [[newPath, targetPath]] }

function newer(a, b) {
  const pa = String(a).split('.').map(Number);
  const pb = String(b).split('.').map(Number);
  for (let i = 0; i < 3; i++) {
    if ((pa[i] || 0) !== (pb[i] || 0)) return (pa[i] || 0) > (pb[i] || 0);
  }
  return false;
}

async function download(url, dest, expectSha, maxSize) {
  const res = await fetch(url, { redirect: 'follow', signal: AbortSignal.timeout(TIMEOUT_MS) });
  if (!res.ok) throw new Error(`${url}: ${res.status}`);
  const buf = Buffer.from(await res.arrayBuffer());
  if (buf.length > maxSize) throw new Error('file too big');
  const sha = crypto.createHash('sha256').update(buf).digest('hex');
  if (sha !== String(expectSha).toLowerCase()) throw new Error(`checksum mismatch for ${path.basename(dest)}`);
  // original-fs: plain file writes, even for names ending in .asar.
  const ofs = require('original-fs');
  ofs.writeFileSync(dest, buf);
}

/** Looks for an update and downloads it. isPlaying() tells us not to bother the player mid-game. */
async function check(repo, { isPlaying, log }) {
  if (!repo || !app.isPackaged || !/^[\w.-]+\/[\w.-]+$/.test(repo)) return;
  try {
    const base = `https://github.com/${repo}/releases`;
    const res = await fetch(`${base}/latest/download/latest.json`, { redirect: 'follow', signal: AbortSignal.timeout(20000) });
    if (!res.ok) return;
    const latest = await res.json();
    if (!latest?.version || !newer(latest.version, app.getVersion())) return;
    const resources = process.resourcesPath;
    const files = [];
    for (const [name, info] of Object.entries(latest.files || {})) {
      if (!TARGETS[name] || !info?.sha256) continue;
      const target = path.join(resources, TARGETS[name]);
      const temp = `${target}.new`;
      await download(`${base}/download/v${latest.version}/${name}`, temp, info.sha256, 100 * 1024 * 1024);
      files.push([temp, target]);
    }
    if (!files.length) return;
    ready = { version: latest.version, files };
    log?.(`Update ${latest.version} downloaded`);
    if (isPlaying?.()) return; // asked again when the game closes, or installed on quit
    ask(latest);
  } catch (err) {
    log?.(`Update check failed: ${err.message}`);
  }
}

async function ask(latest = ready) {
  if (!ready) return;
  const { response } = await dialog.showMessageBox({
    type: 'info',
    title: 'UNK Client update',
    message: `UNK Client ${ready.version} is ready.`,
    detail: `${latest?.notes || 'New features and fixes.'}\n\nRestart now to install it? If not, it installs the next time you close UNK Client.`,
    buttons: ['Restart now', 'Later'],
    defaultId: 0,
    cancelId: 1,
  });
  if (response === 0) installAndQuit(true);
}

/** Swaps the downloaded files in after this process exits, then (optionally) reopens UNK Client. */
function installAndQuit(relaunch) {
  if (!ready) return false;
  const q = (s) => `'${s.replace(/'/g, "''")}'`;
  // Copy each new file over the old one, retrying while it's still locked; delete the .new only when it worked.
  const moves = ready.files.map(([from, to]) => [
    `for ($i = 0; $i -lt 20; $i++) {`,
    `  try { Copy-Item -LiteralPath ${q(from)} -Destination ${q(to)} -Force -ErrorAction Stop; Remove-Item -LiteralPath ${q(from)} -Force; break }`,
    `  catch { $err = $_.Exception.Message; Start-Sleep -Milliseconds 500 }`,
    `}`,
    `Add-Content -LiteralPath $log -Value ("${path.basename(to)}: " + $(if (Test-Path -LiteralPath ${q(from)}) { "FAILED $err" } else { 'ok' }))`,
  ].join('\n')).join('\n');
  const exe = process.execPath.replace(/'/g, "''");
  const script = [
    `$ErrorActionPreference = 'SilentlyContinue'`,
    // Wait for every UNK Client process (main, GPU, renderers) to be gone, not just the main one.
    `$deadline = (Get-Date).AddSeconds(30)`,
    `$log = ${q(path.join(app.getPath('userData'), 'update.log'))}`,
    `Set-Content -LiteralPath $log -Value "Installing ${ready.version} $(Get-Date)"`,
    `while ((Get-Process -Name 'UNK Client' -ErrorAction SilentlyContinue) -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 300 }`,
    // Anything still open after 30 s is a leftover UNK Client part holding the files: close it.
    `$left = Get-Process -Name 'UNK Client' -ErrorAction SilentlyContinue`,
    `if ($left) { Add-Content -LiteralPath $log -Value "Closing $($left.Count) leftover process(es)"; $left | Stop-Process -Force; Start-Sleep -Seconds 1 }`,
    `Start-Sleep -Milliseconds 500`,
    moves,
    // The first start right after a file swap sometimes closes straight away (Windows still
    // scanning the new file), so check it really opened and try once more if not.
    relaunch ? `Start-Process '${exe}'\nStart-Sleep -Seconds 8\nif (-not (Get-Process -Name 'UNK Client' -ErrorAction SilentlyContinue)) { Start-Process '${exe}' }` : '',
  ].join('\n');
  const file = path.join(os.tmpdir(), `unk-update-${Date.now()}.ps1`);
  fs.writeFileSync(file, script);
  // Started through WMI so Windows makes it a fully separate process; a normal child process
  // gets closed together with UNK Client, before it can swap the files.
  const cmd = `powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File "${file}"`.replace(/'/g, "''");
  // Waits (a second or two) until the helper has been started, so quitting can't cut it off.
  try {
    execFileSync('powershell.exe', ['-NoProfile', '-WindowStyle', 'Hidden', '-Command',
      `Invoke-CimMethod Win32_Process -MethodName Create -Arguments @{CommandLine='${cmd}'} | Out-Null`],
    { stdio: 'ignore', windowsHide: true, timeout: 20000 });
  } catch {
    // WMI unavailable: fall back to a plain detached process.
    spawn('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-WindowStyle', 'Hidden', '-File', file],
      { detached: true, stdio: 'ignore', windowsHide: true }).unref();
  }
  ready = null;
  if (relaunch) {
    app.quit();
    // If something keeps the app from quitting (a hidden window, a stuck handler), exit anyway.
    setTimeout(() => app.exit(0), 5000).unref();
  }
  return true;
}

/** On quit: if an update is waiting, install it (without reopening). */
function onQuit() {
  if (ready) installAndQuit(false);
}

module.exports = { check, ask, onQuit, hasUpdate: () => Boolean(ready) };
