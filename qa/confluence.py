"""Map the actual river surface in the river or fjord survey on seed 25."""
import sys
from pathlib import Path
import numpy as np
from chunk_data import read_region,block,largest_patch

world=Path(sys.argv[1])
fjord="--fjord" in sys.argv
x0,z0,size=(-576,-5312,256) if fjord else (-608,-3664,224)
wet=np.zeros((size,size),dtype=bool)
for i in range(0,size,16):
    for j in range(0,size,16):
        c=read_region(world,"region",x0+i,z0+j)
        assert c[b"Status"]==b"minecraft:full"
        for x in range(i,i+16):
            for z in range(j,j+16):
                wet[z,x]=block(c,x0+x,62,z0+z) in {"water","ice"}

assert wet.any()
main=largest_patch(wet)
print("wet",wet.sum(),"largest",main.sum(),"edges N E S W",
      [int(edge.sum()) for edge in [main[0],main[:,-1],main[-1],main[:,0]]])
if fjord:
    joined=main[-5120-z0,-512-x0] and main[0].any() and main[:,-1].any()
if len(sys.argv)>2 and sys.argv[2]!="--fjord":
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    from matplotlib.colors import ListedColormap
    fig,ax=plt.subplots(figsize=(7,7),facecolor="#fbf8ee")
    ax.imshow(wet.astype(int)+main,interpolation="nearest",
              cmap=ListedColormap(["#d5e0bb","#86bdd9","#186987"]),vmin=0,vmax=2,
              extent=(x0-.5,x0+size-.5,z0+size-.5,z0-.5))
    if fjord:
        ax.plot(-512,-5120,"o",color="#fffadd",markeredgecolor="#1e514b")
    ax.set(xlabel="X",ylabel="Z")
    ax.set_title(("Фьорд" if fjord else "Слияние рек")+"   /   Сид 25   /   Вода и лёд на Y = 62",pad=16)
    ax.grid(color="white",alpha=.32)
    fig.text(.5,.015,"Тёмно-синим показан крупнейший связный участок воды и льда",ha="center",fontsize=10)
    fig.savefig(sys.argv[2],dpi=138)
if fjord:assert joined, "Blocked fjord mouth"
