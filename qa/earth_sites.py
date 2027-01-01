"""Inspect the three 8x8-chunk samples actually saved by the Earth QA probe."""
from collections import Counter
from pathlib import Path
import sys
import numpy as np
from chunk_data import read_region,section_ids,largest_patch
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import to_rgb,LightSource

world=Path(sys.argv[1])
sites=[(-2432,-4800,"Патагония"),(-800,-4896,"Новая Зеландия"),(96,-3136,"Японские горные леса")]
palette={"water":"#317cab","ice":"#8ec3d7","snow":"#d7e4f0","leaves":"#355c32","spruce":"#21493e",
         "grass":"#8cb753","stone":"#837e77","dirt":"#8b6947","sand":"#cdbc8e","gravel":"#a8a196",
         "light":"#bfc1ba","wheat":"#cfb666","flower":"#ecc549","wood":"#6c523b","moss":"#62883e"}
def material(name):
    name=name.split(":")[-1]
    if name in {"air","cave_air","void_air","light"}:return None
    if "leaves" in name:return "spruce" if any(species in name for species in ("spruce","fir","sugi","pine")) else "leaves"
    if name in ("packed_ice","blue_ice","ice","frosted_ice"):return "ice"
    if name in ("water","seagrass","tall_seagrass","kelp","kelp_plant","bubble_column"):return "water"
    if "snow" in name:return "snow"
    if "wheat" in name:return "wheat"
    if "grass" in name or "fern" in name:return "grass"
    if "diorite" in name or "calcite" in name:return "light"
    if "moss" in name:return "moss"
    if "sand" in name:return "sand"
    if "log" in name or "wood" in name or "planks" in name:return "wood"
    if "dirt" in name or "mud" in name or "podzol" in name:return "dirt"
    if any(w in name for w in ("flower","dandelion","daisy","tulip")):return "flower"
    if name=="gravel":return "gravel"
    if any(w in name for w in ("stone","granite","andesite","slate","ore","tuff")):return "stone"
    return "moss"

def surface(cx,cz):
    height=np.full((128,128),-999)
    color=np.zeros((128,128,3))
    lake=np.zeros((128,128),dtype=bool)
    top=Counter()
    forest=Counter()
    for x in range(0,128,16):
        for z in range(0,128,16):
            chunk=read_region(world,"region",cx-64+x,cz-64+z)
            assert chunk[b"Status"]==b"minecraft:full"
            if (cx,cz)==(96,-3136):
                # Count the actual understorey, including plants obscured by the canopy.
                for section in chunk[b"sections"]:
                    st=section.get(b"block_states")
                    if not st or section[b"Y"]<4:continue
                    for i,entry in enumerate(st[b"palette"]):
                        name=entry[b"Name"].decode()
                        if name.endswith((":sugi_log",":fern",":lush_fern",":royal_fern",":moss_carpet",":azalea",":flowering_azalea")):
                            forest[name]+=int((section_ids(st)==i).sum())
            sl=np.s_[z:z+16,x:x+16]
            h=height[sl]
            for section in sorted(chunk[b"sections"],key=lambda s:-s[b"Y"]):
                if not (h==-999).any():break
                st=section.get(b"block_states")
                if not st:continue
                names=[entry[b"Name"].decode() for entry in st[b"palette"]]
                materials=[material(name) for name in names]
                if not any(materials):continue
                ids=section_ids(st)
                occupied=np.array([v is not None for v in materials])[ids]
                heights=15-np.argmax(occupied[::-1],axis=0)
                hit=(h==-999)&occupied.any(axis=0)
                a,b=np.nonzero(hit)
                which=ids[heights[hit],a,b]
                h[hit]=16*section[b"Y"]+heights[hit]
                color[sl][hit]=np.array([to_rgb(palette[v]) if v else (0,0,0) for v in materials])[which]
                lake[sl][hit]=np.array([v in ("water","ice") for v in materials])[which]
                top.update(names[int(i)] for i in which)
    assert height.min()>-999
    print(cx,cz,"top",top.most_common(5),"Y",height.min(),height[64,64],height.max(),"water/ice",lake.sum(),
          "connected",largest_patch(lake).sum() if lake.any() else 0,"centre wet",lake[64,64])
    if (cx,cz)==(96,-3136):
        print("Kii forest",forest)
        assert forest["natures_spirit:sugi_log"] and sum(v for k,v in forest.items() if not k.endswith("log"))
    return height,color

fig,axes=plt.subplots(1,3,figsize=(13,5.7),facecolor="#faf7ef")
fig.subplots_adjust(left=.027,right=.973,bottom=.15,top=.76,wspace=.04)
for ax,(x,z,label) in zip(axes,sites):
    heights,rgb=surface(x,z)
    shade=LightSource(azdeg=315,altdeg=49).hillshade(heights.astype(float),vert_exag=.72)
    ax.imshow(np.clip(rgb*(.49+.64*shade[:,:,None]),0,1),interpolation="nearest")
    if heights.max()-heights.min()>26:
        ax.contour(heights,levels=np.arange(80,260,20),colors="#314638",alpha=.32,linewidths=.55)
    ax.axis("off")
    ax.set_title(label,fontsize=14,color="#164a3f",weight="bold",pad=10)
    ax.text(.5,-.075,f"X {x}   /   Z {z}      ·      Y {heights.min()}–{heights.max()}",ha="center",transform=ax.transAxes,fontsize=11)
fig.suptitle("Homestead   /   Сид 25   /   Поверхность в сохранении",fontsize=18,y=.95,weight="bold",color="#223a32")
fig.text(.5,.041,"Три участка по 128 × 128 блоков   ·   Север сверху   ·   Цвет по верхнему блоку, горизонтали через 20 блоков",ha="center",fontsize=10,color="#535651")
fig.savefig(sys.argv[2],dpi=129)
