"""Compare Homestead seed 25 across a river. See CONNECTOR.md for probe arguments."""
import sys
from pathlib import Path
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource, LinearSegmentedColormap

def read(folder):
    grid=Path(folder)/"ground.csv"
    x,z,y=np.loadtxt(grid,delimiter=",",skiprows=1,usecols=(0,1,2),dtype=int).T.reshape(3,128,128)
    biome=np.loadtxt(grid,delimiter=",",skiprows=1,usecols=3,dtype=str).reshape(128,128)
    relief=np.loadtxt(Path(folder)/"massif.csv",delimiter=",")
    assert relief.shape==(512,512) and np.isfinite(relief).all()
    assert np.all(x==np.arange(-3072,1024,32)) and np.all(z.T==np.arange(-5888,-1792,32))
    return x,z,y,biome,relief

x,z,old,biome,before=read(sys.argv[1])
_,_,new,now,after=read(sys.argv[2])
river=np.char.find(biome,"river")>=0
assert river.any() and np.array_equal(river,np.char.find(now,"river")>=0)
print("river",river.sum(),"same biomes",(biome==now).sum(),"sea crossings",((old<63)!=(new<63)).sum())
print("change range", (new-old).min(),(new-old).max())
near=np.lib.stride_tricks.sliding_window_view(np.pad(river,2),(5,5)).any(axis=(2,3))
for name,mask in [("land",old>=63),("river vicinity",(old>=63)&near&~river),("uplands",old>=135)]:
    change=(new-old)[mask]
    print(name,len(change),"mean delta",round(change.mean(),2),"lower by 5/15/30",*(sum(change<=-n) for n in (5,15,30)),
          "Y63..72",sum((old[mask]<=72)&(old[mask]>=63)),sum((new[mask]<=72)&(new[mask]>=63)))
assert np.any(new[near]<old[near]-5)
# Each 32-block cell is represented by 4 x 4 samples of the offset grid.
vicinity=near.repeat(4,axis=0).repeat(4,axis=1)
for profile,ground in [(before,old),(after,new)]:
    cliffs=np.hypot(*np.gradient(profile,8))>3
    slopes=np.hypot(*np.gradient(ground,32))[near&(old>=63)]
    print("offset slopes >3",cliffs.sum(),"in river cells",np.sum(cliffs&vicinity),
          "ground slope p50/p90",np.percentile(slopes,[50,90]).round(3))

# Select a single east-west transect with two flanking hills and pronounced incision.
def score(j,i):
    section=np.s_[j,i-8:i+9]
    h=new[section]
    return (np.clip(old[section]-h,0,45).sum()+min(h[:8].max(),h[9:].max())
            -8*np.sum(h<63))
candidates=np.argwhere(river&(new<63)&(old<63)&(x>=-2560)&(x<512)&(z>=-5376)&(z<-2304))
j,i=max(candidates,key=lambda p:score(*p))
cx,cz=x[j,i],z[j,i]
print("river at",cx,cz)
for a in [x,old,new]:
    print(*a[j,i-16:i+16])
fig=plt.figure(figsize=(11,8),facecolor="#fbf8ef")
gs=fig.add_gridspec(2,2,left=.09,right=.96,top=.88,bottom=.13,hspace=.33,wspace=.18,height_ratios=(3,1))
cm=LinearSegmentedColormap.from_list("rock",["#426344","#85a966","#c4bd87","#a4937d","#736c64","#c8c5c2","#fff"],N=512)
section=fig.add_subplot(gs[1,:])
for n,(field,y,label,col) in enumerate([(before,old,"β14","#a16643"),(after,new,"β15","#00614b")]):
    ax=fig.add_subplot(gs[0,n])
    tile=field[4*j-64:4*j+64,4*i-64:4*i+64]
    rgb=LightSource(azdeg=312,altdeg=42).shade(np.maximum(tile,63),cm,vmin=63,vmax=245,dx=8,dy=8,blend_mode="soft")
    rgb[tile<63,:3]=plt.cm.GnBu(np.clip(.4+(63-tile[tile<63])/60,.4,.92))[:,:3]
    ax.imshow(rgb,extent=(cx-516,cx+508,cz+508,cz-516),interpolation="bilinear")
    ax.axhline(cz,ls="--",color="white",lw=1)
    ax.plot(cx,cz,"o",ms=6,color="#154462",mec="white")
    ax.set_title(label,color=col,fontsize=15,weight="bold")
    ax.tick_params(labelsize=9)
    line=np.s_[j,i-16:i+16]
    section.plot(x[line],y[line],color=col,label=label,lw=2,marker=".",ms=6)
section.axhline(63,color="#4686ae",lw=1,ls="--",label="Y = 63")
section.set(xlim=(cx-512,cx+480),ylabel="Высота грунта Y",xlabel="X, блоки",title=f"Поперечный профиль по пунктиру, Z = {cz}")
section.legend(fontsize=9,ncol=3)
section.grid(alpha=.15)
fig.suptitle(f"Homestead    /    Сид 25    /    Речная долина у X = {cx}, Z = {cz}",fontsize=16,y=.96)
fig.text(.5,.028,"Вверху — расчёт высоты с шагом 8 блоков. Внизу — замеры грунта генератором с шагом 32 блока.",ha="center",fontsize=10)
fig.savefig(sys.argv[3],dpi=150)
