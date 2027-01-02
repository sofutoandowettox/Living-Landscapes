"""Check the two seed-25 Homestead surveys with sites and earth probes enabled."""
from collections import Counter
from pathlib import Path
import sys
import numpy as np
from chunk_data import read_region,section_ids

def chunks25(world):
    sites=[(-608,-3072),(960,-3232),(160,-3328),(96,-2560),
           (-512,-5120),(-384,-5120),(-512,-5248),(-384,-5248)]
    regions=[(80,-2848,224),(-608,-3664,224)]+[(x-64,z-64,128) for x,z in sites]
    for x0,z0,width in regions:
        for x in range(x0,x0+width,16):
            for z in range(z0,z0+width,16):
                c=read_region(world,"region",x,z)
                assert c[b"Status"]==b"minecraft:full" and (c[b"xPos"]*16,c[b"zPos"]*16)==(x,z)
                yield x,z,c

def survey(world):
    counts=Counter()
    chunks=set()
    starts=set()
    for x,z,c in chunks25(world):
        chunks.add((x,z))
        starts.update((x,z,k) for k,v in c[b"structures"][b"starts"].items() if v[b"id"]!=b"INVALID")
        for section in c[b"sections"]:
            st=section.get(b"block_states")
            if not st or section[b"Y"]<3:continue
            names=[p[b"Name"] for p in st[b"palette"]]
            if any(n.startswith(b"bushify:") for n in names):
                for i,count in enumerate(np.bincount(section_ids(st).ravel().astype(int))):
                    if count and names[i].startswith(b"bushify:"):counts[names[i]]+=int(count)
    assert len(chunks)==904 and counts
    print(world.name,len(chunks),"full chunks,",len(counts),"Living Landscapes block IDs,",counts.total(),"blocks at Y >= 48")
    return starts,counts

if __name__=="__main__":
    before,after,old,new=map(Path,sys.argv[1:])
    a,b=old.read_bytes(),new.read_bytes()
    assert len(a.splitlines())==16384 and a==b,"Ground survey changed"
    starts,plants=survey(before)
    other,current=survey(after)
    print("Changed structure starts",starts^other)
    print("Missing block types",set(plants)-set(current),"new",set(current)-set(plants))
