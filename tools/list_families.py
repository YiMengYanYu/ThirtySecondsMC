import json,re
d=json.load(open("extract/locale_en.json",encoding="utf-8"))
done=set()
for k in d:
    if not k.startswith("srv_"): continue
    stem=re.sub(r"_(?:d|s|f)\d+(?:_short\d*)?$","",k)
    stem=re.sub(r"_(?:d|s|f)$","",stem)
    if stem in done: continue
    done.add(stem)
    if any(stem.startswith(x) for x in ["srv_dad","srv_mom","srv_daughter","srv_son","srv_tut","srv_expedition","srv_cat","srv_info","srv_noises","srv_short","srv_outro","srv_intro","srv_journal","srv_absence"]): continue
    print(stem)
