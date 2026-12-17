"""Report TextAssets and interesting MonoBehaviour names in Unity data files."""
from __future__ import annotations

import collections
import os
import sys
from pathlib import Path

import UnityPy

ROOT = Path(os.environ.get("SIXTY_SECONDS_DATA", ""))


def main() -> None:
    if not str(ROOT):
        print("请先设置环境变量 SIXTY_SECONDS_DATA 指向原版游戏的 60Seconds_Data 目录")
        raise SystemExit(2)
    wanted = sys.argv[1:] or ["sharedassets0.assets"]
    for name in wanted:
        path = ROOT / name
        try:
            env = UnityPy.load(str(path))
        except Exception as exc:
            print(f"!! {name}: {type(exc).__name__}: {exc}")
            continue
        counts = collections.Counter(o.type.name for o in env.objects)
        print(f"### {name} {counts}")
        for obj in env.objects:
            if obj.type.name == "TextAsset":
                try:
                    data = obj.read()
                    script = data.m_Script
                    raw = script.encode("utf-8", "surrogatepass") if isinstance(script, str) else bytes(script)
                    preview = raw[:90].decode("utf-8", "replace").replace("\r", "\\r").replace("\n", "\\n")
                    print(f"  TEXT {obj.path_id} {data.m_Name!r} {len(raw)} :: {preview}")
                except Exception as exc:
                    print(f"  TEXT {obj.path_id} ERR {type(exc).__name__}: {exc}")
            elif obj.type.name == "MonoBehaviour":
                try:
                    data = obj.read(check_read=False)
                    mname = getattr(data, "m_Name", "")
                    if mname:
                        print(f"  MB {obj.path_id} {mname!r} raw={len(obj.get_raw_data())}")
                except Exception as exc:
                    print(f"  MB {obj.path_id} ERR {type(exc).__name__}: {exc}")


if __name__ == "__main__":
    main()
