"""Paired 8-block Overworld offsets. Independent check on the 32-block OCEAN_FLOOR_WG grid."""
import sys
from pathlib import Path
import numpy as np
from chunk_data import largest_patch
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource,LinearSegmentedColormap

def read(folder):
    with (folder/"massif.csv").open() as f:
        # The first beta.13 probe emitted the sparse survey header on both files.
        skip=int(f.readline().startswith("x,z,"))
    profile=np.loadtxt(folder/"massif.csv",delimiter=",",skiprows=skip)
    grid=np.loadtxt(folder/"ground.csv",delimiter=",",skiprows=1,usecols=(0,1,2))
    assert profile.shape==(512,512) and grid.shape==(16384,3)
    assert np.isfinite(profile).all() and np.isfinite(grid).all()
    return profile,grid

(before,a),(after,b)=map(read,map(Path,sys.argv[1:3]))
assert np.array_equal(a[:,:2],b[:,:2])
assert np.all(np.diff(a[:,0].reshape(128,128),axis=1)==32)
assert np.all(np.diff(a[:,1].reshape(128,128),axis=0)==32)
x,z,h=a.T
land=h>=63
delta=b[:,2]-h
assert (delta[land]>10).any() and (delta[land]<-10).any()
for limit in [5,15,30,50]:
    print("land",land.sum(),"abs >=",limit,round(100*np.mean(np.abs(delta[land])>=limit),1))
for name,g in [("before",a),("after",b)]:
    y=g[:,2].reshape(128,128)
    print(name,"land above 145",np.sum(y>=145),"largest connected",largest_patch(y>=145).sum(),
          "low ground 63..90",np.sum((y>=63)&(y<=90)))
print("sea crossings",np.sum((h<63)!=(b[:,2]<63)))
# Use a sustained change over 160 by 160 blocks rather than a single cave entrance.
z0,x0=int(z.min()),int(x.min())
area=np.lib.stride_tricks.sliding_window_view(delta.reshape(128,128),(5,5)).mean(axis=(2,3))
sites=[]
for sign in [1,-1]:
    j,i=np.unravel_index(np.argmax(sign*area),area.shape)
    idx=(j+2)*128+i+2
    sites.append((int(x[idx]),int(z[idx]),int(h[idx]),int(b[idx,2])))
    print("site",int(x[idx]),int(z[idx]),"mean change",round(area[j,i],1),"centre",int(h[idx]),int(b[idx,2]))

fig,axes=plt.subplots(1,2,figsize=(13,8),facecolor="#fbf8f0")
fig.subplots_adjust(left=.055,right=.98,top=.905,bottom=.185,wspace=.115)
cm=LinearSegmentedColormap.from_list("upland",["#426344","#688a50","#a3af6a","#baab76","#877865","#8c8a83","#edece4","#ffffff"],N=1024)
for ax,grid,name in zip(axes,[before,after],["β13","β14"]):
    rgb=LightSource(azdeg=312,altdeg=42).shade(np.maximum(grid,63),cm,vmin=63,vmax=254,dx=8,dy=8,vert_exag=1.3,blend_mode="soft")
    water=grid<63
    rgb[water,:3]=plt.cm.GnBu(np.clip(.4+(63-grid[water])/67,.4,.92))[:,:3]
    ax.imshow(rgb,extent=(x0-4,x0+4092,z0+4092,z0-4),interpolation="nearest")
    for tag,(sx,sz,_,_) in zip("AB",sites):
        ax.plot(sx,sz,"o",ms=4,color="#252c32",mec="white")
        ax.annotate(tag,(sx,sz),xytext=(-28,20 if tag=="A" else -23),textcoords="offset points",
                    color="white",weight="bold",fontsize=9,ha="center",va="center",
                    arrowprops=dict(arrowstyle="-",color="#252c32",lw=1,shrinkB=2),
                    bbox=dict(boxstyle="circle,pad=.28",facecolor="#252c32",edgecolor="white",linewidth=1.1))
    ax.set_title(name,fontsize=15,pad=10)
    ax.tick_params(labelsize=8)
fig.suptitle("Homestead   /   Сид 25   /   Профиль рельефа на участке 4096 × 4096",fontsize=16,y=.958)
for pos,tag,(sx,sz,old,new) in zip((.285,.748),"AB",sites):
    fig.text(pos,.116,f"{tag}    X {sx}   Z {sz}      /      Грунт Y {old} → {new}",ha="center",weight="bold",fontsize=11,color="#26483c")
fig.text(.5,.072,"Метки показывают замеры грунта генератором Minecraft в центре участков с наибольшим средним подъёмом и понижением.",ha="center",fontsize=10)
fig.text(.5,.033,"Шаг карты 8 блоков    ·    Цвет показывает расчётную высоту до пещер и декораций    ·    Единая шкала для обеих карт",ha="center",fontsize=11)
fig.savefig(sys.argv[3],dpi=138)
