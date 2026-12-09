const zlib = require('zlib');

const END_OF_DIRECTORY = 0x06054b50;
const DIRECTORY_ENTRY = 0x02014b50;
const LOCAL_HEADER = 0x04034b50;
const STORED = 0;
const DEFLATED = 8;

/** Reads a zip held in memory. Returns { names, read(name) }. Only plain zips, which is what .mrpack files are. */
function readZip(data) {
  let end = -1;
  for (let i = data.length - 22; i >= Math.max(0, data.length - 65557); i--) {
    if (data.readUInt32LE(i) === END_OF_DIRECTORY) {
      end = i;
      break;
    }
  }
  if (end < 0) throw new Error('Not a zip file');

  const count = data.readUInt16LE(end + 10);
  let at = data.readUInt32LE(end + 16);
  const entries = new Map();
  for (let i = 0; i < count; i++) {
    if (data.readUInt32LE(at) !== DIRECTORY_ENTRY) throw new Error('Broken zip file');
    const method = data.readUInt16LE(at + 10);
    const packed = data.readUInt32LE(at + 20);
    const nameLength = data.readUInt16LE(at + 28);
    const extraLength = data.readUInt16LE(at + 30);
    const commentLength = data.readUInt16LE(at + 32);
    const local = data.readUInt32LE(at + 42);
    const name = data.toString('utf8', at + 46, at + 46 + nameLength);
    entries.set(name, { method, packed, local });
    at += 46 + nameLength + extraLength + commentLength;
  }

  const read = (name) => {
    const entry = entries.get(name);
    if (!entry) return null;
    if (data.readUInt32LE(entry.local) !== LOCAL_HEADER) throw new Error('Broken zip file');
    const start = entry.local + 30 + data.readUInt16LE(entry.local + 26) + data.readUInt16LE(entry.local + 28);
    const body = data.subarray(start, start + entry.packed);
    if (entry.method === STORED) return Buffer.from(body);
    if (entry.method === DEFLATED) return zlib.inflateRawSync(body);
    throw new Error(`${name} uses a zip format UNK Client can't read`);
  };

  return { names: [...entries.keys()], read };
}

module.exports = { readZip };
