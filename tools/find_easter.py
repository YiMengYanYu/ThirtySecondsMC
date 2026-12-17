import json
d=json.load(open("extract/locale_en.json",encoding="utf-8"))
for k,v in d.items():
    kl=k.lower()
    if ("cat" in kl and any(x in kl for x in ["danc","party","disco","statue","gold","talk","feed","pet"])) or "morse" in kl or "behindmap" in kl or "telescope" in kl or "spacesignal" in kl or "television" in kl or "channel" in kl:
        print(k,"=>",v[:500].replace("\n","\\n"))
