import csv,io,json,pathlib,re,collections
txt=pathlib.Path("extract/game_strings_textasset.csv").read_text(encoding="utf-8-sig",errors="replace")
rows=list(csv.reader(io.StringIO(txt)))
out={}
for r in rows[1:]:
    if len(r)==len(rows[0]) and r and r[0].startswith(("srv_","item_","name_","ach_","conclusion_","tut_","cha_","menu_","intro_")):
        out[r[0]]=r[1]
pathlib.Path("extract/locale_en.json").write_text(json.dumps(out,ensure_ascii=False,indent=1),encoding="utf-8")
pathlib.Path("extract/locale_en.tsv").write_text("\n".join(k+"\t"+v.replace("\n","\\n") for k,v in out.items()),encoding="utf-8")
stems=collections.Counter()
for k in out:
    if k.startswith("srv_"):
        m=re.match(r"srv_([a-z]+?)(?:_|$)",k[4:])
        stems[m.group(1) if m else k]+=1
print("entries",len(out),"srv",sum(v for k,v in stems.items() if k!=''))
print(stems.most_common(50))
