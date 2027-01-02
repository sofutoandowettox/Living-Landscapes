"""Check a freshly generated Homestead cave against the floating vein regression."""
import gzip
import sys
from collections import Counter
from pathlib import Path
from chunk_data import read_chunk, read_region, block

world = Path(sys.argv[1])
data = read_chunk(gzip.decompress((world/'level.dat').read_bytes()))[b'Data']
assert data[b'WorldGenSettings'][b'seed'] == -5847873744340940644
chunks = {}
def get(x,y,z):
    key = x//16,z//16
    if key not in chunks:
        chunks[key] = read_region(world,'region',x,z)
        assert chunks[key][b'Status'] == b'minecraft:full'
    return block(chunks[key],x,y,z)

counts = Counter()
floating = []
empty = {'air','cave_air','water','lava'}
sides = ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
for x in range(225,252):
    for z in range(261,291):
        for y in range(-28,0):
            name = get(x,y,z)
            counts[name] += 1
            if (name.endswith('_ore') or name in ('raw_iron_block','raw_copper_block')) and all(
                    get(x+i,y+j,z+k) in empty for i,j,k in sides):
                floating.append((x,y,z,name))
print('Isolated ores:',len(floating),'iron:',counts['deepslate_iron_ore'],'air:',counts['cave_air'],'water:',counts['water'])
assert counts['cave_air'] > 6000 and counts['water'] > 100 and counts['deepslate_iron_ore'] > 0
assert not floating, floating[:5]
if "--rim" in sys.argv:
    # The protected side starts at X=240. Sample projections from the original flat face.
    depth=[]
    for z in range(261,288):
        for y in range(-23,-7):
            depth.append(next((i for i in range(7) if get(239-i,y,z) in empty),7))
    print("Wall relief",Counter(depth))
    assert len(set(depth))>=4 and sum(d>=2 for d in depth)>50
    assert b"betterarcheology:underwater_2" in chunks[15,16][b"structures"][b"References"]
