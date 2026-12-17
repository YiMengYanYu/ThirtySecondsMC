"""Search game data for a keyword and print nearby readable context (for recon only)."""
from __future__ import annotations

import re
import os
import sys
from pathlib import Path

ROOT = Path(os.environ.get("SIXTY_SECONDS_DATA", ""))
PRINTABLE = re.compile(rb"[\x20-\x7e]{4,}")


def main() -> None:
    if not str(ROOT):
        print("请先设置环境变量 SIXTY_SECONDS_DATA 指向原版游戏的 60Seconds_Data 目录")
        raise SystemExit(2)
    keywords = [k.lower().encode() for k in sys.argv[1:]]
    for path in sorted(ROOT.iterdir()):
        if not path.is_file() or path.suffix.lower() in {".ress", ".ress"}:
            continue
        if path.name.endswith(".resS") or path.name.endswith(".resource") or path.suffix.lower() in {".dll", ".mdb", ".txt"}:
            continue
        if not (path.name.startswith("sharedassets") or path.name.startswith("level") or path.name.startswith("resources") or path.name.startswith("globalgamemanagers")):
            continue
        data = path.read_bytes()
        low = data.lower()
        hits = [k for k in keywords if k in low]
        if not hits:
            continue
        print(f"### {path.name} ({len(data)//1024} KiB) hits={[h.decode() for h in hits]}")
        shown = 0
        for kw in hits:
            pos = low.find(kw)
            while pos != -1 and shown < 16:
                start = max(0, pos - 120)
                end = min(len(data), pos + 360)
                chunk = data[start:end]
                # printable preview
                preview = "".join(chr(b) if 32 <= b < 127 else "·" for b in chunk)
                print(f"  @{pos} {kw.decode()}: {preview}")
                shown += 1
                pos = low.find(kw, pos + 20000)


if __name__ == "__main__":
    main()
