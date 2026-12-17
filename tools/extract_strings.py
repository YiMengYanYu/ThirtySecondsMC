"""Stream printable ASCII runs out of a binary without loading it into memory."""
from __future__ import annotations

import re
import sys
from pathlib import Path

RUN = re.compile(rb"[\x20-\x7e]{4,}")
CHUNK = 8 * 1024 * 1024


def extract(source: Path, target: Path) -> None:
    carry = b""
    with source.open("rb") as src, target.open("wb") as dst:
        while True:
            block = src.read(CHUNK)
            if not block:
                break
            data = carry + block
            carry = b""
            for match in RUN.finditer(data):
                if match.end() == len(data):
                    carry = match.group(0)
                    break
                dst.write(match.group(0) + b"\n")
        if carry:
            dst.write(carry + b"\n")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: extract_strings.py <source> <target>")
    src = Path(sys.argv[1])
    dst = Path(sys.argv[2])
    dst.parent.mkdir(parents=True, exist_ok=True)
    extract(src, dst)
    print(f"{src.name}: {src.stat().st_size} -> {dst} ({dst.stat().st_size} bytes)")
