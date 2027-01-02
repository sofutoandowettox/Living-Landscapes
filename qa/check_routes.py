"""Compare river and two-block travel space on seed 25 or at the protected wall (--rim)."""
from collections import deque,Counter
from pathlib import Path
import sys
import numpy as np
from chunk_data import read_region,section_ids,largest_patch

x0,z0,size=(208,240,64) if "--rim" in sys.argv else (80,-2848,224)
def measure(world):
    a=np.zeros((32,size,size),np.uint8)
    cover=Counter()
    for u in range(0,size,16):
        for v in range(0,size,16):
            c=read_region(world,'region',x0+u,z0+v)
            assert c[b'Status']==b'minecraft:full'
            for sec in c[b'sections']:
                if sec[b'Y'] not in (-2,-1):continue
                st=sec[b'block_states']
                names=[p[b'Name'].decode().removeprefix('minecraft:') for p in st[b'palette']]
                y=sec[b'Y']*16+32
                ids=section_ids(st)
                a[y:y+16,v:v+16,u:u+16]=np.array([2 if n=='water' else 1 if n in (
                    'air','cave_air','cave_vines','cave_vines_plant','hanging_roots','moss_carpet','fern',
                    'bushify:liverwort','bushify:mycena','bushify:maidenhair','bushify:spleenwort') else 0 for n in names])[ids]
                if not y:
                    for i,name in enumerate(names):
                        if name in ('clay','cobbled_deepslate','gravel','tuff'):
                            cover[name]+=int(((ids[4:14]==i)&(a[5:15,v:v+16,u:u+16]==1)).sum())
    # Feet on a solid floor or at river surface with clear space above.
    walk=(a[5:-2]==1)&(a[6:-1]==1)&(a[4:-3]!=1)
    river=largest_patch(walk[0]&(a[4]==2))
    def farthest(start):
        seen={start}
        q=deque([(start,0)])
        while q:
            (z,x),dist=q.popleft()
            for pair in ((z+1,x),(z-1,x),(z,x+1),(z,x-1)):
                if pair not in seen and min(pair)>=0 and max(pair)<size and river[pair]:
                    seen.add(pair)
                    q.append((pair,dist+1))
        return (z,x),dist
    start=tuple(map(int,np.argwhere(river)[0]))
    end,length=farthest(farthest(start)[0])
    seen={(0,*end)}
    q=deque(seen)
    while q:
        h,z,x=q.popleft()
        for u,v in ((z+1,x),(z-1,x),(z,x+1),(z,x-1)):
            if not (0<=u<size and 0<=v<size):continue
            for k in (h,h+1,h-1):
                p=k,u,v
                if 0<=k<len(walk) and walk[p] and p not in seen:
                    if k>h and a[h+7,z,x]!=1 or k<h and a[k+7,u,v]!=1:continue
                    seen.add(p)
                    q.append(p)
    print(world.name,'river cells',river.sum(),'route',length,'walk/swim',len(seen),'cover',cover)
    return int(river.sum()),length,len(seen)
old,new=map(measure,map(Path,sys.argv[1:3]))
assert new[0]>=old[0] and new[1]>=old[1] and new[2]>=old[2],(old,new)
