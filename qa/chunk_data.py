import io
def read_chunk(raw):
    f=io.BytesIO(raw)
    def number(n):
        return int.from_bytes(f.read(n),"big",signed=True)
    def string():
        return f.read(int.from_bytes(f.read(2),"big"))
    def tag(t):
        if 1<=t<=6: return number((1,2,4,8,4,8)[t-1])
        if t==8: return string()
        if t==9:
            subtype=number(1)
            return [tag(subtype) for _ in range(number(4))]
        if t==10:
            obj={}
            while subtype:=number(1):
                key=string()
                obj[key]=tag(subtype)
            return obj
        return f.read(number(4)*{7:1,11:4,12:8}[t])
    assert number(1)==10
    string()
    return tag(10)


import zlib
def read_region(world,layer,x,z):
    path=world/layer/f"r.{x//512}.{z//512}.mca"
    if not path.exists():return {}
    with path.open('rb') as f:
        f.seek(4*((x//16)%32+32*((z//16)%32)))
        off=int.from_bytes(f.read(3),'big')
        if not off:return {}
        f.seek(4096*off)
        size=int.from_bytes(f.read(4),"big")
        assert f.read(1)==bytes([2])
        return read_chunk(zlib.decompress(f.read(size-1)))
def block_entry(c,x,y,z):
    s=next(s for s in c[b"sections"] if s[b"Y"]==y//16)[b"block_states"]
    palette=s[b"palette"]
    bits=max(4,(len(palette)-1).bit_length())
    i=x%16+z%16*16+y%16*256
    n=64//bits
    k=i//n*8
    word=int.from_bytes(s.get(b"data",b"")[k:k+8],"big")
    return palette[(word>>(bits*(i%n)))&((1<<bits)-1)]

def block(c,x,y,z):
    return block_entry(c,x,y,z)[b"Name"].decode().removeprefix("minecraft:")


def largest_patch(mask):
    import numpy as np
    # Four-neighbour connectivity excludes diagonal contacts.
    labels=np.zeros_like(mask,dtype=int)
    areas=[0]
    for z,x in zip(*np.nonzero(mask)):
        if labels[z,x]:continue
        q=[(z,x)]
        labels[z,x]=len(areas)
        for a,b in q:
            for i,j in [(a+1,b),(a-1,b),(a,b+1),(a,b-1)]:
                if 0<=i<mask.shape[0] and 0<=j<mask.shape[1] and mask[i,j] and not labels[i,j]:
                    q.append((i,j))
                    labels[i,j]=len(areas)
        areas.append(len(q))
    assert sum(areas)==mask.sum()
    return labels==np.argmax(areas) if len(areas)>1 else mask.copy()


def section_ids(st):
    import numpy as np
    names=st[b"palette"]
    if len(names)==1:
        ids=np.zeros((16,16,16),dtype=int)
    else:
        bits=max(4,(len(names)-1).bit_length())
        n=64//bits
        words=np.frombuffer(st[b"data"],dtype=">u8")
        idx=np.arange(4096,dtype=np.uint64)
        ids=((words[idx//n]>>((idx%n)*bits))&((1<<bits)-1)).reshape(16,16,16)
    return ids
