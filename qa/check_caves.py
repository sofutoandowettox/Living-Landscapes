"""Compare seed 25 against a previous release. Run the performance probe with -Dbushify.qa.caves=true."""
from collections import Counter, defaultdict
from itertools import islice
from pathlib import Path
import re,sys
import numpy as np
from check_optimization import chunks25
from chunk_data import block,read_region,section_ids

before,world,log=map(Path,sys.argv[1:4])
text=log.read_text(errors="replace")
assert re.search(r"TAB_OK count=(33|47|48)\b",text)
forms=Counter(int(i) for i in re.findall(r"CAVE_FORM (\d)",text))
print("Logged arch, pillar, ledge attempts with placements",forms)
assert forms and "SURVEY_READY chunks=196" in text
positions=defaultdict(list)
for x,y,z,name in re.findall(r"CAVE_ROCK BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\} Block\{minecraft:(\w+)\}",text):
    x,y,z=int(x),int(y),int(z)
    positions[x&~15,z&~15].append((x,y,z,name))
assert positions
karst={(int(x),int(z)) for x,z in re.findall(r"KARST x=(-?\d+) z=(-?\d+)",text)}
rivers=np.zeros((224,224),bool)
old_rivers=np.zeros_like(rivers)
measure_transition="--transitions" in sys.argv
plants=Counter()
columns=0
garden=Counter()
deposits={(int(x),int(z)):int(n) for x,z,n in re.findall(r"CAVE_GARDEN x=(-?\d+) z=(-?\d+) rock=(\d+)",text)}
resurfaced=Counter()
before_at_rocks=Counter()
ores=[Counter(),Counter()]
for x,z,c in islice(chunks25(world),196):
    old=read_region(before,"region",x,z)
    def starts(chunk):
        return {k for k,v in chunk[b"structures"][b"starts"].items() if v[b"id"]!=b"INVALID"}
    assert starts(c)==starts(old),(x,z)
    if measure_transition:
        assert old[b"Status"]==b"minecraft:full"
        assert {s[b"Y"]:s.get(b"biomes") for s in old[b"sections"]}=={s[b"Y"]:s.get(b"biomes") for s in c[b"sections"]},(x,z)
    if (x,z) in karst:
        assert not starts(c) and not any(c[b"structures"][b"References"].values())
        free=[]
        for sec in sorted(c[b"sections"],key=lambda s:s[b"Y"]):
            if sec[b"Y"] not in (-2,-1,0):continue
            st=sec[b"block_states"]
            names=np.array([p[b"Name"] for p in st[b"palette"]])[section_ids(st)]
            if sec[b"Y"]==-2:
                rivers[z+2848:z+2864,x-80:x-64]=names[4]==b"minecraft:water"
                if measure_transition:
                    prior=next(s[b"block_states"] for s in old[b"sections"] if s[b"Y"]==-2)
                    ids=section_ids(prior)[4]
                    old_rivers[z+2848:z+2864,x-80:x-64]=np.array([p[b"Name"] for p in prior[b"palette"]])[ids]==b"minecraft:water"
            free.append(np.isin(names,[b"minecraft:cave_air",b"minecraft:air"]))
            for species in (b"cave_vines",b"hanging_roots",b"moss_carpet",b"azalea",b"flowering_azalea",b"fern"):
                plants[species]+=int(np.sum(names==b"minecraft:"+species))
        run=np.zeros((16,16),int)
        highest=run.copy()
        for layer in np.concatenate(free):
            run=(run+1)*layer
            np.maximum(highest,run,out=highest)
        columns+=int(np.sum(highest>=25))
    for u,h,v,name in positions[x,z]:
        saved=block(c,u,h,v)
        if saved!=name:
            # The later garden pass can resurface exposed stone on a generated ledge.
            assert saved in ("bushify:gneiss","bushify:serpentinite") and (x,z) in deposits,(u,h,v,name,saved)
            resurfaced[x,z]+=1
            assert resurfaced[x,z]<=deposits[x,z]
        assert not starts(c) and not any(c[b"structures"][b"References"].values())
        before_at_rocks[block(old,u,h,v)]+=1
    for i,chunk in enumerate([old,c]):
        for sec in chunk[b"sections"]:
            if not -4<=sec[b"Y"]<=3:continue
            st=sec[b"block_states"]
            if i==1:
                for j,state in enumerate(st[b"palette"]):
                    if state[b"Name"] in {b"bushify:"+k for k in (b"maidenhair",b"spleenwort",b"liverwort",b"mycena",b"gneiss",b"serpentinite")}:
                        garden[state[b"Name"]]+=int(np.sum(section_ids(st)==j))
            interesting=[(j,s[b"Name"]) for j,s in enumerate(st[b"palette"])
                         if b"_ore" in s[b"Name"] or s[b"Name"].startswith(b"galosphere:")]
            if interesting:
                counts=np.bincount(section_ids(st).ravel().astype(int),minlength=len(st[b"palette"]))
                for j,k in interesting:ores[i][k]+=int(counts[j])
if re.search(r"TAB_OK count=(47|48)\b",text):
    print("Garden",garden,"resurfaced",resurfaced.total())
    assert garden.total()>0
print("Checked rocks",before_at_rocks)
for label in ("ores","Galosphere"):
    print(label,[sum(n for k,n in c.items() if (b"_ore" in k if label=="ores" else k.startswith(b"galosphere:"))) for c in ores])
assert before_at_rocks and all(c.total()>0 for c in ores)
if karst:
    # Newly excavated volumes were solid before. Compare actual waterways and structure exclusions.
    from chunk_data import largest_patch
    assert rivers.any()
    print("Water area, largest connected area, 25-block clear columns",rivers.sum(),largest_patch(rivers).sum(),columns)
    print("Cave vegetation",plants)
    if measure_transition:
        print("Water overlap",np.sum(old_rivers & rivers),"of",old_rivers.sum())
        assert old_rivers.any() and np.sum(old_rivers & rivers)>=.95*old_rivers.sum()
    assert plants.total()>0
else:
    assert not any(k.startswith("galosphere:") or "_ore" in k for k in before_at_rocks)
