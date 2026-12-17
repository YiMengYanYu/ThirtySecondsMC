import json
d=json.load(open("extract/locale_en.json",encoding="utf-8"))
for k,v in d.items():
    kl=k.lower()
    if any(x in kl for x in ["catlady","catdom","cats5doc","catagent","catc","cats1","discoroach","srv_tv","srv_tips_"]):
        if any(x in kl for x in ["catlady","catdom","cats5doc","catagent","cats1","discoroach","tv"]) or "statue" in v.lower() or "gold" in v.lower():
            print(k,"=>",v[:300].replace("\n","\\n"))
