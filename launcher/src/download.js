const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const USER_AGENT = 'UNK-Client/1.0.0';

async function fetchJson(url) {
  const res = await fetch(url, { headers: { 'User-Agent': USER_AGENT } });
  if (!res.ok) throw new Error(`${url} returned ${res.status}`);
  return res.json();
}

/** Downloads to a temp file first, so a failed download never leaves a broken jar behind. */
async function downloadFile(url, dest, sha512) {
  const res = await fetch(url, { headers: { 'User-Agent': USER_AGENT } });
  if (!res.ok) throw new Error(`${url} returned ${res.status}`);
  const data = Buffer.from(await res.arrayBuffer());
  if (sha512) {
    const actual = crypto.createHash('sha512').update(data).digest('hex');
    if (actual !== sha512) throw new Error(`Checksum failed for ${path.basename(dest)}`);
  }
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  const temp = `${dest}.part`;
  fs.writeFileSync(temp, data);
  fs.renameSync(temp, dest);
}

module.exports = { fetchJson, downloadFile };
