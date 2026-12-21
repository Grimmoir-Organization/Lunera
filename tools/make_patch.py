"""Build a Lunera .lpatch from two signed APKs, preserving every target byte."""

import gzip
from hashlib import sha256
from pathlib import Path
import struct
import sys
from zipfile import ZipFile


def entries(apk):
    with ZipFile(apk) as archive, apk.open("rb") as stream:
        for info in archive.infolist():
            stream.seek(info.header_offset + 26)
            name_size, extra_size = struct.unpack("<HH", stream.read(4))
            start = stream.tell() + name_size + extra_size
            yield info.filename, (start, info.compress_size)


def build(base, candidate, output):
    if output.resolve() in {base.resolve(), candidate.resolve()}:
        raise ValueError("Choose a separate output file")
    old, new = base.read_bytes(), candidate.read_bytes()
    source = dict(entries(base))
    cursor = 0
    with gzip.GzipFile(str(output), "wb", compresslevel=5, mtime=0) as patch:
        patch.write(struct.pack(">4sQ32s", b"LPC1", len(new), sha256(old).digest()))
        for name, (start, size) in sorted(entries(candidate), key=lambda entry: entry[1][0]):
            offset, count = source.get(name, (-1, 0))
            if size < 128 or count != size or old[offset:offset + size] != new[start:start + size]:
                continue
            if start > cursor:
                patch.write(struct.pack(">qq", -1, start - cursor))
                patch.write(new[cursor:start])
            patch.write(struct.pack(">qq", offset, size))
            cursor = start + size
        if cursor < len(new):
            patch.write(struct.pack(">qq", -1, len(new) - cursor))
            patch.write(new[cursor:])
    print(f"{output.stat().st_size:,} bytes vs {len(new):,} bytes, target {sha256(new).hexdigest()}")


if __name__ == "__main__":
    build(*map(Path, sys.argv[1:]))
