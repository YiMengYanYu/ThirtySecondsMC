import sys
keys=sys.argv[1:]
for line in open("extract/selected_stories.txt",encoding="utf-8"):
    k,v=line.rstrip("\n").split("\t",1)
    if any(k.startswith(x) for x in keys):
        print(k,"=>",v[:560])
