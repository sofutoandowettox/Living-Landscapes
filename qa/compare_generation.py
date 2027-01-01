"""Compare full Homestead seed-25 chunks from two identical survey workloads."""
from pathlib import Path
import sys
import numpy as np
from chunk_data import read_region,section_ids

def states(section):
    return section[b"block_states"]

def compare(before,after,areas=((5,-178),(-38,-229))):
    counts={}
    for x0,z0 in areas:
        copies=changed=height=biomes=0
        starts=[set(),set()]
        for x in range(x0,x0+14):
            for z in range(z0,z0+14):
                chunks=[read_region(w,"region",x*16,z*16) for w in (before,after)]
                layers=[]
                for c,ids in zip(chunks,starts):
                    assert c[b"Status"]==b"minecraft:full" and (c[b"xPos"],c[b"zPos"])==(x,z)
                    ids.update((x,z,k) for k,v in c[b"structures"][b"starts"].items() if v[b"id"]!=b"INVALID")
                    layers.append({s[b"Y"]:s for s in c[b"sections"] if b"block_states" in s})
                assert layers[0].keys()==layers[1].keys() and layers[0]
                if chunks[0][b"Heightmaps"]!=chunks[1][b"Heightmaps"]:height+=1
                for y,a in layers[0].items():
                    b=layers[1][y]
                    biomes+=a.get(b"biomes")!=b.get(b"biomes")
                    copies+=4096
                    if states(a)==states(b):continue
                    palettes=[np.array([entry[b"Name"] for entry in states(s)[b"palette"]]) for s in (a,b)]
                    old,new=[p[section_ids(states(s))] for p,s in zip(palettes,(a,b))]
                    diff=old!=new
                    changed+=int(diff.sum())
                    for pair in zip(old[diff],new[diff]):counts[pair]=counts.get(pair,0)+1
        print("origin",x0,z0,"block IDs",copies,"changed",changed,"different heightmap chunks",height,
              "different biome sections",biomes,"structure start changes",starts[0]^starts[1])
    print("most common differences",sorted(counts.items(),key=lambda entry:-entry[1])[:10])

def check_columns(baseline,columns):
    grid=np.loadtxt(baseline/"ground.csv",delimiter=",",skiprows=1,usecols=(0,1,2),dtype=int)
    profile=np.loadtxt(baseline/"massif.csv",delimiter=",",dtype=int)
    samples=np.loadtxt(columns,delimiter=",",dtype=int)
    assert grid.shape==(16384,3) and profile.shape==(512,512) and samples.shape==(1024,4)
    reference=grid.reshape(128,128,3)[::4,::4].reshape(-1,3)
    assert np.array_equal(reference,samples[:,:3]),"Ground height or position changed"
    assert np.array_equal(profile[::16,::16].ravel(),samples[:,3]),"Offset profile changed"
    print("Matching ground heights and rounded offsets",len(samples))

if __name__=="__main__":
    if len(sys.argv)==5:check_columns(*map(Path,sys.argv[3:5]))
    compare(*map(Path,sys.argv[1:3]))
