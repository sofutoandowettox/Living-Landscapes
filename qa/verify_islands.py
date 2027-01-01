"""Count actual rooted vegetation on the two seed-25 islands, within the cold ocean only."""
import sys
from pathlib import Path
from collections import Counter
from chunk_data import read_region,block

def biome(section,x,y,z):
    data=section[b"biomes"]
    palette=data[b"palette"]
    if len(palette)==1:return palette[0]
    bits=(len(palette)-1).bit_length()
    n=64//bits
    i=x//4%4+z//4%4*4+y//4%4*16
    k=i//n*8
    word=int.from_bytes(data[b"data"][k:k+8],"big")
    return palette[(word>>(bits*(i%n)))&((1<<bits)-1)]

def survey(world,x,z):
    plants=Counter()
    for i in range(x//16-2,x//16+3):
        for j in range(z//16-2,z//16+3):
            c=read_region(world,"region",i*16,j*16)
            assert c.get(b"Status")==b"minecraft:full",(i,j)
            for s in c[b"sections"]:
                if s[b"Y"]<3:continue
                if b"minecraft:cold_ocean" not in s[b"biomes"][b"palette"]:continue
                if not any(t[b"Name"]==b"minecraft:grass_block" for t in s[b"block_states"][b"palette"]):continue
                for u in range(i*16,i*16+16):
                    for v in range(j*16,j*16+16):
                        for h in range(s[b"Y"]*16+15,max(63,s[b"Y"]*16)-1,-1):
                            if block(c,u,h,v)!="grass_block":continue
                            if biome(s,u,h,v)==b"minecraft:cold_ocean":plants[block(c,u,h+1,v)]+=1
                            break
    return plants

for x,z in [(-1216,-388),(-1424,-173)]:
    result=[]
    for path in sys.argv[1:]:
        data=survey(Path(path),x,z)
        total=sum(data.values())
        roots=sum(n for k,n in data.items() if k in {"fern","short_grass","tall_grass","spruce_log",
            "bushify:hazel","bushify:bank_sedge","bushify:woodrush","bushify:yarrow","bushify:royal_fern",
            "regions_unexplored:grass_sprouts","wilderflowers:clovers","wilderflowers:moody_wildflowers",
            "pumpkin","corn_delight:wild_corn","farmersdelight:wild_carrots","poppy","dandelion","natures_spirit:anemone"})
        print(x,z,"grass",total,"plant bases",roots,"spruce",data["spruce_log"],"cover",round(100*roots/max(total,1),2),data.most_common(10))
        result.append((total,roots))
    if len(result)==2:
        (a,b),(c,d)=result
        assert a>0 and c>0 and d/c>b/a
        assert data["bushify:woodrush"]+data["bushify:hazel"]+data["bushify:bank_sedge"]>0
