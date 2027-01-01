"""Compare topmost terrain materials in the 196 full chunks requested by checkValleys."""
from pathlib import Path
import sys
import numpy as np
from chunk_data import read_region,largest_patch,section_ids

ground=set("grass_block dirt coarse_dirt podzol moss_block dirt_path rooted_dirt stone granite andesite diorite gravel sand clay mud snow_block calcite tuff".split())

ox,oz=map(int,sys.argv[4:6]) if len(sys.argv)>4 else (80,-2848)
assert not ox%16 and not oz%16

def surface(world):
    heights=np.full((224,224),-999)
    starts=set()
    forest=np.zeros_like(heights,dtype=bool)
    river=np.zeros_like(forest)
    for x in range(ox,ox+224,16):
        for z in range(oz,oz+224,16):
            c=read_region(world,"region",x,z)
            assert c[b"Status"]==b"minecraft:full",(x,z)
            for k,v in c[b"structures"][b"starts"].items():
                if v.get(b"id")!=b"INVALID":starts.add((x,z,k.decode()))
            area=np.s_[z-oz:z-oz+16,x-ox:x-ox+16]
            tile=heights[area]
            for s in sorted(c[b"sections"],key=lambda t:-t[b"Y"]):
                if tile.min()>-999:break
                st=s.get(b"block_states")
                if not st:continue
                names=[v[b"Name"].decode().split(":")[1] for v in st[b"palette"]]
                if names==["air"]:continue
                ids=section_ids(st)
                forest[area]|=np.array([k.endswith("_leaves") for k in names])[ids].any(axis=0)
                if s[b"Y"]==3:
                    river[area]=np.array([k in {"water","ice"} for k in names])[ids[14]]
                cells=np.array([k in ground for k in names])[ids]
                for i in range(15,-1,-1):
                    tile[(tile==-999)&cells[i]]=16*s[b"Y"]+i
    # Compare connected canopy footprints, not the number of blocks in tall trees.
    print(world.name,"leaf columns",forest.sum(),"largest canopy",largest_patch(forest).sum(),
          "water or ice over low ground",np.sum(river & (heights<62)))
    return heights,starts

old,a=surface(Path(sys.argv[1]))
new,b=surface(Path(sys.argv[2]))
valid=(old>0)&(new>0)
assert valid.mean()>.95
if len(sys.argv)>3:
    assert valid.all(),"Incomplete surface"
    z,x=np.indices(old.shape)
    for label,grid in [("before",old),("after",new)]:
        np.savetxt(sys.argv[3]+"-"+label+".csv",np.stack([x+ox,z+oz,grid],axis=-1).reshape(-1,3),
                   delimiter=",",header="x,z,height",comments="",fmt="%d")
diff=new-old
print("terrain columns",valid.sum(),"abs>=5",round(100*np.mean(abs(diff[valid])>=5),1))
print("starts",len(a),len(b),"lost",a-b,"added",b-a)
print("villages",[s for s in b if "village" in s[2]])
# Select broad patches so that a single cave entrance cannot dominate the example.
for fn in [np.argmin,np.argmax]:
    avg=np.where(valid,diff,0).reshape(14,16,14,16).mean(axis=(1,3))
    j,i=np.unravel_index(fn(avg),avg.shape)
    z,x=j*16+8,i*16+8
    print("X Z before after chunk-mean delta",x+ox,z+oz,old[z,x],new[z,x],round(avg[j,i],1))
