import json,re
d=json.load(open("extract/locale_en.json",encoding="utf-8"))
groups=[
"srv_knocknock1","srv_knockknock1","srv_visitorsattackers1","srv_visitorstraders1","srv_visitorstraders2","srv_visitorstraders3",
"srv_visitorsmerrymen","srv_visitorsrefugees1","srv_visitorsdoctors","srv_visitorsmutant1","srv_visitorswolverines",
"srv_radiobroadcast1","srv_radiobroadcast2","srv_radiobroadcast4","srv_radioproblems",
"srv_spidertrouble","srv_roachattack1","srv_roachattack2","srv_rodents","srv_pipemalfunction","srv_flood","srv_fire","srv_earthquake","srv_mushroom",
"srv_heal1","srv_heal2","srv_fixfirstaid","srv_fixgasmask","srv_fixrifle","srv_fixmap","srv_fixtorch",
"srv_argumentfood1","srv_argumentfood2","srv_depressionquest","srv_panicattack","srv_insomnia","srv_thinair",
"srv_doggy1","srv_doggy2","srv_drops","srv_robbery1","srv_rescuemission11","srv_rescuemission12","srv_rescuemission13","srv_rescuemission21","srv_rescuemission22","srv_rescuemission31","srv_rescuemission32","srv_rescueradio","srv_rescuetime","srv_fakerescuetime",
"srv_spacesignal1","srv_spacesignal2","srv_spacesignal3","srv_telescope","srv_behindmap","srv_discoroach1","srv_discoroach2","srv_treasuremap","srv_secretroom","srv_huntingtrip","srv_lostammo","srv_hardcurrency","srv_highstakes1"
]
out=[]
for stem in groups:
    pat=re.compile("^"+re.escape(stem)+r"(?:_|$)")
    for k,v in d.items():
        if pat.match(k): out.append(k+"\t"+v.replace("\n","\\n"))
path="extract/selected_stories.txt"
open(path,"w",encoding="utf-8").write("\n".join(out))
print(len(groups),len(out),"lines",sum(len(x) for x in out),"chars")
