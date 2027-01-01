"""Verify the coastal sites on seed 25 and compare their actual sea level in saved chunks."""
from pathlib import Path
from collections import Counter
import re,sys
import numpy as np
from chunk_data import read_region,block,block_entry,section_ids,largest_patch

world=Path(sys.argv[1])
pack=len(sys.argv)>2
folder=world.parent.parent
camera=(folder/"coast13.log").read_text(errors="ignore")
assert "COAST_SURF " in camera,"No coastal spray observed"
log=(folder/"base13.log").read_text(errors="ignore") if pack else camera
assert "All dimensions are saved" in log and "FATAL" not in log
if pack:
    assert "All dimensions are saved" in (Path(sys.argv[2]).parent.parent/"base12.log").read_text(errors="ignore")
areas=[(-1728,-1216,224),(768,-3968,128)] if pack else [(1600,-2368,224),(-1696,-1728,128)]
def water_or_ice(state):
    return state[b"Name"] in {b"minecraft:water",b"minecraft:ice"} or state.get(b"Properties",{}).get(b"waterlogged")==b"true"

sites=[]
for kind,x,y,z,n in re.findall(r"COAST_SITE (wood|rock) BlockPos\{x=(-?\d+), y=(\d+), z=(-?\d+)\} size=(\d+)",log):
    x,y,z,n=map(int,(x,y,z,n))
    if not any(a<=x<a+s and b<=z<b+s for a,b,s in areas):continue
    c=read_region(world,"region",x,z)
    assert c[b"Status"]==b"minecraft:full"
    assert 63<=y<=65 and block(c,x,y-1,z) not in {"water","air","ice"}
    def next_to_sea(u,v):
        return any(a//16==x//16 and b//16==z//16 and water_or_ice(block_entry(c,a,62,b))
                   for a,b in [(u+1,v),(u-1,v),(u,v+1),(u,v-1)])
    if kind=="rock":
        assert next_to_sea(x,z),(x,y,z)
        assert block(c,x,y,z) in {"stone","andesite","tuff"},(x,y,z)
    else:
        def supported(dx,dz):
            for i in range(n):
                u,v=x+dx*i,z+dz*i
                if u//16!=x//16 or v//16!=z//16 or not block(c,u,y,v).endswith("_log"):return False
                if block(c,u,y-1,v) in {"water","air","ice"}:return False
            return any(next_to_sea(x+dx*i,z+dz*i) for i in range(n))
        assert any(supported(a,b) for a,b in [(1,0),(0,1),(-1,0),(0,-1)]),(x,y,z)
    sites.append((kind,x,z,n))
print("Verified",Counter(k for k,*_ in sites))
assert {k for k,*_ in sites}=={"wood","rock"}
for k in ["wood","rock"]:
    print(sorted([s for s in sites if s[0]==k],key=lambda s:-s[3])[:4])

def surface(save,x,z,size):
    water=np.zeros((size,size),dtype=bool)
    height=np.full((size,size),-65)
    starts=set()
    ground=set("stone gravel andesite granite tuff diorite sand red_sand sandstone grass_block coarse_dirt dirt podzol mud clay".split())
    for i in range(0,size,16):
        for j in range(0,size,16):
            chunk=read_region(save,"region",x+i,z+j)
            assert chunk[b"Status"]==b"minecraft:full",(i,j)
            for k,v in chunk[b"structures"][b"starts"].items():
                if v.get(b"id")!=b"INVALID":starts.add((i,j,k))
            for s in chunk[b"sections"]:
                if b"block_states" not in s:continue
                st=s[b"block_states"]
                names=[p[b"Name"].decode().removeprefix("minecraft:") for p in st[b"palette"]]
                if names==["air"]:continue
                ids=section_ids(st)
                if s[b"Y"]==3:
                    water[j:j+16,i:i+16]=np.array([water_or_ice(state) for state in st[b"palette"]])[ids[14]]
                terrain=np.array([name in ground for name in names])[ids]
                tile=height[j:j+16,i:i+16]
                high=np.where(terrain,16*s[b"Y"]+np.arange(16)[:,None,None],-65).max(axis=0)
                np.maximum(tile,high,out=tile)
    return water,height,starts

if pack:
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from matplotlib.colors import LightSource,LinearSegmentedColormap
    cmap=LinearSegmentedColormap.from_list("coast",["#dec991","#92aa6e","#628965","#858475","#b1a593","#e2ddd5"])
    fig,axes=plt.subplots(1,2,figsize=(12,6.6),facecolor="#fbf8f0")
    fig.subplots_adjust(left=.055,right=.98,top=.86,bottom=.15,wspace=.13)
    for index,(x,z,size) in enumerate(areas):
        before,old,a=surface(Path(sys.argv[2]),x,z,size)
        after,new,b=surface(world,x,z,size)
        changed=(before!=after).sum()
        print(x,z,"sea crossings",changed,"starts",len(a),len(b),"lost",a-b,"gained",b-a)
        if index:continue
        connected=largest_patch(after)
        print("new water connected to largest sea",np.sum(connected & ~before))
        assert changed and (connected & ~before).any()
        for ax,water,h,title in zip(axes,[before,after],[old,new],["β12","β13"]):
            rgb=LightSource(azdeg=318,altdeg=49).shade(np.maximum(h,62),cmap,vmin=62,vmax=116,blend_mode="soft")
            rgb[water,:3]=plt.cm.GnBu(np.clip(.4+(63-h[water])/35,.4,.95))[:,:3]
            ax.imshow(rgb,extent=(x-.5,x+size-.5,z+size-.5,z-.5))
            ax.set_title(title,fontsize=14)
            ax.tick_params(labelsize=8)
        for k,col,marker in [("wood","#ffad42","o"),("rock","#fffbed","^")]:
            coords=[(u,v) for kind,u,v,n in sites if kind==k and x<=u<x+size and z<=v<z+size]
            if coords:axes[1].scatter(*zip(*coords),marker=marker,s=25,color=col,edgecolor="#253e3b",linewidth=.7)
        axes[1].set(xlim=(x-.5,x+size-.5),ylim=(z+size-.5,z-.5))
    fig.suptitle("Homestead   /   Сид 25   /   Изменение береговой линии",fontsize=16,y=.967)
    fig.text(.5,.042,"Круги — стволы на берегу     ·     Треугольники — валуны     ·     Вода на Y = 62     ·     224 × 224 блока",ha="center")
    fig.savefig(sys.argv[3],dpi=125)
else:
    for area in areas:surface(world,*area)
