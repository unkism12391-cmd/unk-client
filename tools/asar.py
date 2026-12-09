"""Minimal asar extract/pack tool (no Node needed).

Usage:
  python asar.py extract <archive.asar> <out_dir>
  python asar.py pack <src_dir> <archive.asar>

Files marked "unpacked" in the archive live in <archive>.unpacked/ and are
copied out on extract; on pack everything is stored inside the archive.
"""
import json
import os
import shutil
import struct
import sys


def _read_header(f):
    # Pickle-style header: [4: size=4][4: header_pickle_size][4: pickle payload size][4: json len][json]
    data = f.read(16)
    _, header_pickle_size, _, json_len = struct.unpack("<IIII", data)
    header = json.loads(f.read(json_len).decode("utf-8"))
    base = 8 + header_pickle_size
    return header, base


def extract(archive, out_dir):
    unpacked_root = archive + ".unpacked"
    with open(archive, "rb") as f:
        header, base = _read_header(f)

        def walk(node, rel):
            for name, entry in node.get("files", {}).items():
                path = os.path.join(rel, name)
                dest = os.path.join(out_dir, path)
                if "files" in entry:
                    os.makedirs(dest, exist_ok=True)
                    walk(entry, path)
                elif "link" in entry:
                    continue
                else:
                    os.makedirs(os.path.dirname(dest), exist_ok=True)
                    if entry.get("unpacked"):
                        src = os.path.join(unpacked_root, path)
                        if os.path.exists(src):
                            shutil.copyfile(src, dest)
                        continue
                    f.seek(base + int(entry["offset"]))
                    with open(dest, "wb") as o:
                        o.write(f.read(entry["size"]))

        os.makedirs(out_dir, exist_ok=True)
        walk(header, "")


def pack(src_dir, archive):
    blobs = []
    offset = 0

    def build(d):
        nonlocal offset
        node = {"files": {}}
        for name in sorted(os.listdir(d)):
            p = os.path.join(d, name)
            if os.path.isdir(p):
                node["files"][name] = build(p)
            else:
                size = os.path.getsize(p)
                node["files"][name] = {"size": size, "offset": str(offset)}
                blobs.append(p)
                offset += size
        return node

    header = build(src_dir)
    hjson = json.dumps(header, separators=(",", ":")).encode("utf-8")
    json_len = len(hjson)
    pad = (4 - json_len % 4) % 4
    payload_size = 4 + json_len + pad
    header_pickle_size = 4 + payload_size
    with open(archive, "wb") as o:
        o.write(struct.pack("<IIII", 4, header_pickle_size, payload_size, json_len))
        o.write(hjson + b"\0" * pad)
        for p in blobs:
            with open(p, "rb") as i:
                shutil.copyfileobj(i, o)


def _long(p):
    # Windows MAX_PATH workaround: use the \\?\ prefix on absolute paths.
    p = os.path.abspath(p)
    if os.name == "nt" and not p.startswith("\\\\?\\"):
        p = "\\\\?\\" + p
    return p


if __name__ == "__main__":
    cmd, a, b = sys.argv[1:4]
    a, b = _long(a), _long(b)
    {"extract": extract, "pack": pack}[cmd](a, b)
