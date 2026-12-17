import re,pathlib
keys=set()
for p in pathlib.Path("src/main/kotlin").rglob("*.kt"):
    t=p.read_text(encoding="utf-8")
    keys.update(re.findall(r'"([a-z][a-z0-9_]*(?:\.[a-z0-9_]+)+)"',t))
    keys.update(re.findall(r'"([a-z][a-z0-9_]*\.[a-z0-9_.${}]+)"',t))
# dynamic families
prefixes=["rarity.","role.","status.","state.","supply.","ration.","event.","expedition.","stats.","result.","codex.","fullgear.","game.","resume.","book.","egg.","admin.","ending.","char.","help.","journal.","supply."]
print(len(keys))
for k in sorted(keys): print(k)
