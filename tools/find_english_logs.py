import re,pathlib
for p in pathlib.Path("src/main/kotlin").rglob("*.kt"):
    t=p.read_text(encoding="utf-8")
    for i,l in enumerate(t.splitlines(),1):
        if any(x in l for x in ["logger.","DataException(","sendMessage(","plain(","msg("]) and re.search(r'"[^"]*[A-Za-z]{4,}[^"]*"',l):
            # skip pure key args roughly; print lines with English words in message
            strs=re.findall(r'"([^"]*)"',l)
            if any(any(w in s for w in ["Could not","Failed","reload","Missing","Invalid","unknown","needs","has no","defines no","exceeds","must ","Expected","Required","enabled","Unsupported","is unavailable","blank effect","Malformed","Unknown","needs "]) for s in strs):
                print(f"{p.name}:{i}: {l.strip()[:220]}")
