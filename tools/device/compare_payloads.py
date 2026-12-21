"""Compare the contents of two APKs, ignoring ZIP packing and signing metadata."""

import hashlib
from pathlib import Path
import re
import sys
from zipfile import ZipFile


def payload(path):
    with ZipFile(path) as apk:
        return {
            entry.filename: hashlib.sha256(apk.read(entry)).digest()
            for entry in apk.infolist()
            if not entry.is_dir()
            and not re.fullmatch(r"META-INF/(MANIFEST\.MF|[^/]+\.(RSA|DSA|EC|SF))", entry.filename, re.I)
        }


def compare(original, rebuilt):
    old, new = payload(original), payload(rebuilt)
    different = sorted(key for key in old.keys() | new.keys() if old.get(key) != new.get(key))
    print(f"Original: {len(old)} entries, rebuilt: {len(new)} entries, differences: {len(different)}")
    for name in different[:40]:
        print("added" if name not in old else "removed" if name not in new else "changed", name)
    return different


if __name__ == "__main__":
    original, rebuilt = map(Path, sys.argv[1:])
    sys.exit(2 if compare(original, rebuilt) else 0)
