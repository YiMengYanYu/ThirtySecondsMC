import csv,io,pathlib,collections
p=pathlib.Path("extract/game_strings_textasset.csv")
txt=p.read_text(encoding="utf-8-sig")
rows=list(csv.reader(io.StringIO(txt)))
h=rows[0]
bad=[(i,len(r),r[:3]) for i,r in enumerate(rows) if len(r)!=len(h)]
print("bad",len(bad),bad[:20])
for i,_,_ in bad[:6]: print(i,rows[i][:4])
keys={r[0]:r[1] for r in rows[1:] if len(r)>=2 and r and r[0]}
for k in ["item_soup","item_water","srv_day","srv_rationing","srv_outro_survival1","srv_ending_army","conclusion_survived_survival"]:
    print(k,"=>",keys.get(k))
print("conclusions",[(k,v) for k,v in keys.items() if k.startswith("conclusion")])
