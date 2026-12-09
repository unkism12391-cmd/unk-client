const dns = require('dns').promises;
const net = require('net');

const TIMEOUT_MS = 6000;
const SRV_TIMEOUT_MS = 1500;
const PROTOCOL = 774;

function varInt(value) {
  const bytes = [];
  let v = value >>> 0;
  do {
    let byte = v & 0x7f;
    v >>>= 7;
    if (v) byte |= 0x80;
    bytes.push(byte);
  } while (v);
  return Buffer.from(bytes);
}

function readVarInt(buf, start) {
  let value = 0;
  for (let i = 0; i < 5; i++) {
    if (start + i >= buf.length) return null;
    const byte = buf[start + i];
    value |= (byte & 0x7f) << (7 * i);
    if (!(byte & 0x80)) return { value, size: i + 1 };
  }
  return null;
}

const packet = (id, body) => {
  const data = Buffer.concat([varInt(id), body]);
  return Buffer.concat([varInt(data.length), data]);
};

/** Many servers publish their real host in an SRV record, the same way Minecraft looks them up. */
async function resolveAddress(address) {
  const [host, port] = address.trim().split(':');
  if (port) return { host, port: Number(port) };
  try {
    // Some DNS servers never answer SRV lookups, so this can't be left to wait forever.
    const giveUp = new Promise((_, reject) => setTimeout(reject, SRV_TIMEOUT_MS));
    const [record] = await Promise.race([dns.resolveSrv(`_minecraft._tcp.${host}`), giveUp]);
    return { host: record.name, port: record.port };
  } catch {
    return { host, port: 25565 };
  }
}

/** Asks a server for its player count with the normal Minecraft status request. */
async function ping(address) {
  const { host, port } = await resolveAddress(address);
  return new Promise((resolve) => {
    const socket = net.connect({ host, port });
    let received = Buffer.alloc(0);
    const finish = (result) => {
      socket.destroy();
      resolve(result);
    };
    socket.setTimeout(TIMEOUT_MS, () => finish({ online: false }));
    socket.on('error', () => finish({ online: false }));
    socket.on('connect', () => {
      const hostBytes = Buffer.from(host);
      const portBytes = Buffer.alloc(2);
      portBytes.writeUInt16BE(port);
      socket.write(packet(0, Buffer.concat([varInt(PROTOCOL), varInt(hostBytes.length), hostBytes, portBytes, varInt(1)])));
      socket.write(packet(0, Buffer.alloc(0)));
    });
    socket.on('data', (chunk) => {
      received = Buffer.concat([received, chunk]);
      const length = readVarInt(received, 0);
      if (!length || received.length < length.size + length.value) return;
      const id = readVarInt(received, length.size);
      const size = readVarInt(received, length.size + id.size);
      const start = length.size + id.size + size.size;
      try {
        const status = JSON.parse(received.subarray(start, start + size.value).toString());
        finish({ online: true, players: status.players?.online ?? 0, max: status.players?.max ?? 0, favicon: status.favicon });
      } catch {
        finish({ online: false });
      }
    });
  });
}

module.exports = { ping };
