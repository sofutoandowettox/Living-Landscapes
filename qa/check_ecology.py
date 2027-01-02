"""Verify generated seed 25 stands and wind directions against a sites probe with qa.forest."""
from collections import Counter, defaultdict
from pathlib import Path
import re,sys
import numpy as np
from check_optimization import chunks25
from chunk_data import block, section_ids

def ecology(world,log):
    roots=defaultdict(list)
    pattern=r"STAND_TREE age=(\w+) root=BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\} height=(\d+) pine=(true|false)"
    for age,x,y,z,h,pine in re.findall(pattern,log.read_text(errors="replace")):
        x,y,z,h=map(int,(x,y,z,h))
        lo,hi={"YOUNG":(3,5),"MATURE":(9,11),"OLD":(14,17)}[age] if pine=="true" else {
            "YOUNG":(2,4),"MATURE":(6,8),"OLD":(10,13)}[age]
        assert lo<=h<=hi
        roots[x&~15,z&~15].append((age,x,y,z,h))
    wind={}
    trees=Counter()
    for x,z,c in chunks25(world):
        for age,u,y,v,h in roots[x,z]:
            trunk=block(c,u,y,v)
            assert trunk.endswith(("_log","_stem","_wood")) and all(block(c,u,y+i,v)==trunk for i in range(1,h)),(age,u,y,v,h,trunk)
            trees[age]+=1
        for sec in c[b"sections"]:
            st=sec.get(b"block_states",{})
            for i,state in enumerate(st.get(b"palette",[])):
                if state[b"Name"] not in (b"bushify:feather_grass",b"bushify:red_oat_grass"):continue
                heading=int(state[b"Properties"][b"wind"])
                assert 0<=heading<=4
                if heading:
                    for dy,dz,dx in zip(*np.nonzero(section_ids(st)==i)):
                        wind[x+int(dx),z+int(dz)]=(sec[b"Y"]*16+int(dy),heading)
    print("Saved trunks",trees,"wind",Counter(d for y,d in wind.values()))
    assert len(trees)==3 and wind
    same=[]
    for (x,z),(y,d) in wind.items():
        for u,v in [(x+1,z),(x,z+1)]:
            if (u,v) in wind and (u//16,v//16)!=(x//16,z//16):
                same.append(wind[u,v][1]==d)
    print("Matching directions across seams",sum(same),"/",len(same))
    assert same and sum(same)>=.75*len(same)
    return wind

if __name__=="__main__":
    ecology(*map(Path,sys.argv[1:]))
