import pathlib,re
for p in pathlib.Path("src/main/kotlin").rglob("*.kt"):
    t=p.read_text(encoding="utf-8")
    for i,l in enumerate(t.splitlines(),1):
        if "logger." in l:
            print(f"{p.name}:{i}: {l.strip()}")
