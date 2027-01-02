"""Verify generated sites and supports in the actual 14 x 14 chunk QA sample."""
from chunk_data import read_region,block
from collections import Counter
import re,sys
from pathlib import Path
import numpy as np

log=Path(sys.argv[1]).read_text(errors="ignore")
world=Path(sys.argv[2])
assert "All dimensions are saved" in log
ox,oz=map(int,re.search(r"FOREST_SITE x=(-?\d+) z=(-?\d+)",log).groups())
moss_only="--moss-only" in sys.argv[3:]
sites={}
for k,x,y,z,n in re.findall(r"FLOOR_SITE (\w+) BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\} size=(\d+)",log):
    if moss_only:break
    x,y,z,n=map(int,(x,y,z,n))
    sites.setdefault((x//16,z//16),[]).append((k,x,y,z,n))
dirs={"north":(0,1),"south":(0,-1),"east":(-1,0),"west":(1,0)}
totals=Counter()
examples={}
points=[]
for x in range(ox-112,ox+112,16):
    for z in range(oz-112,oz+112,16):
        c=read_region(world,"region",x,z)
        assert c[b"Status"]==b"minecraft:full"
        for k,a,b,d,n in sites.get((x//16,z//16),[]):
            def at(i=0,h=0,j=0):
                return block(c,a+i,b+h,d+j) if x<=a+i<x+16 and z<=d+j<z+16 else ""
            if k=="fallen":
                assert at().endswith("_log") and at(0,2)==at()
                assert any(at(-i,0,-j)==at(-i,1,-j)=="bushify:root_ball" and
                    all(at(i*t,0,j*t)==at() for t in range(n)) for i,j in dirs.values()),(k,a,b,d,n)
            elif k=="snag":
                assert at().endswith("_log") and all(at(0,h)==at() for h in range(n))
            elif k=="stump":assert at()=="bushify:rotten_stump"
            elif k=="fungi":
                assert at() in ("red_mushroom","brown_mushroom")
                assert sum(at(i,h,j)==at() and at(i,h-1,j)=="podzol"
                    for i in range(-7,8) for j in range(-7,8) for h in range(-2,3))>=n,(a,b,d,n)
            points.append((k,a,b,d))
            totals[k]+=1
            examples.setdefault(k,(a,b,d,n))
        for s in c[b"sections"]:
            st=s.get(b"block_states")
            if not st:continue
            pal=st[b"palette"]
            for t,entry in enumerate(pal):
                name=entry[b"Name"].decode()
                if moss_only and name!="bushify:bark_moss":continue
                if name not in ("bushify:bark_moss","bushify:leaf_litter"):continue
                bits=max(4,(len(pal)-1).bit_length())
                n=64//bits
                words=np.frombuffer(st[b"data"],dtype=">u8")
                idx=np.arange(4096,dtype=np.uint64)
                cells=(words[idx//n]>>((idx%n)*bits))&((1<<bits)-1)
                for pos in np.flatnonzero(cells==t):
                    a,b,d=x+int(pos%16),s[b"Y"]*16+int(pos//256),z+int(pos//16%16)
                    if name.endswith("moss"):
                        assert entry[b"Properties"][b"facing"]==b"north"
                        i,j=0,1
                        assert block(c,a+i,b,d+j).endswith("_log"),(name,a,b,d)
                    else:assert block(c,a,b-1,d) in ("grass_block","podzol","coarse_dirt","moss_block","dirt")
                    points.append((name,a,b,d))
                    totals[name]+=1
                    examples.setdefault(name,(a,b,d))
print(totals,examples)
if moss_only:
    assert totals["bushify:bark_moss"]>0
    sys.exit(0)
assert len(totals)==6

if len(sys.argv)>3:
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    import matplotlib.ticker as ticker
    symbols=[("bushify:leaf_litter","Опад","#b88b49",".",5),
             ("bushify:bark_moss","Мох","#458355",".",14),
             ("fungi","Грибная поляна","#ca453c","o",62),
             ("stump","Пень","#81502e","s",42),
             ("snag","Сухостой","#303747","^",66),
             ("fallen","Валежник","#176884","X",85)]
    fig,ax=plt.subplots(figsize=(7,8),facecolor="#fbf8ee")
    ax.set_facecolor("#f6f0dc")
    ax.set(xlim=(ox-112,ox+112),ylim=(oz+112,oz-112),aspect="equal")
    for axis in (ax.xaxis,ax.yaxis):
        axis.set_major_locator(ticker.MultipleLocator(32))
        axis.set_major_formatter(ticker.FormatStrFormatter("%d"))
    ax.set_axisbelow(True)
    ax.grid(color="#e0d9c6",linewidth=.7)
    for k,label,color,marker,size in symbols:
        xs,zs=zip(*[(a,d) for kind,a,b,d in points if k==kind])
        ax.scatter(xs,zs,c=color,s=size,marker=marker,edgecolor="white" if size>20 else "none",
                   linewidth=.6,label=label)
    ax.set_xlabel("X")
    ax.set_ylabel("Z")
    ax.legend(loc="upper center",bbox_to_anchor=(.5,-.10),ncol=3,frameon=False)
    ax.set_title("Living Landscapes   /   "+sys.argv[4]+"   /   Сид 25",pad=16,color="#274232",fontsize=15)
    fig.subplots_adjust(left=.14,right=.96,top=.93,bottom=.18)
    fig.savefig(sys.argv[3],dpi=144)
    clusters=[]
    for kind,a,b,d in points:
        if kind!="fallen":continue
        near=[p for p in points if (p[1]-a)**2+(p[3]-d)**2<32**2]
        clusters.append((len(set(p[0] for p in near)),len(near),a,b,d))
    print("Most types within 32 blocks",max(clusters))
