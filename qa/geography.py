"""Locate examples in two seed-25 surveys. Connectivity is approximate at 32-block resolution."""
import sys
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource,LinearSegmentedColormap

def read(name,cols):
    return np.loadtxt(name,delimiter=",",skiprows=1,usecols=cols).T.reshape(-1,128,128)

px,pz,old=read(sys.argv[1],(0,1,2))
x,z,y,land,temp,h,delta=read(sys.argv[2],(0,1,2,4,5,6,7))
assert np.array_equal(px,x) and np.array_equal(pz,z)
assert np.all(np.diff(x,axis=1)==32) and np.all(np.diff(z,axis=0)==32)
assert np.isfinite(delta).all() and delta.max()<=128*.42+.001 and delta.min()>=-128*.72-.001
biomes=np.loadtxt(sys.argv[2],delimiter=",",skiprows=1,usecols=3,dtype=str).reshape(y.shape)
water=y<63
sea=water & (np.char.find(biomes,"ocean")>=0)
queue=list(zip(*sea.nonzero()))
for i,j in queue:
    for a,b in [(i+1,j),(i-1,j),(i,j-1),(i,j+1)]:
        if 0<=a<128 and 0<=b<128 and water[a,b] and not sea[a,b]:
            queue.append((a,b))
            sea[a,b]=True

def window(grid,r):
    return np.lib.stride_tricks.sliding_window_view(np.pad(grid,r,mode="edge"),(2*r+1,2*r+1))

# Favour features with several affected neighbours over a single deep shaft.
lower=water & (old>=64) & (delta<-6)
# Look for a pair of flanking slopes rather than the foot of a single mountain.
w=window(y,5)
bank=np.minimum(w,w[:,:,::-1,::-1]).max(axis=(2,3))
shore=window(sea,2).any(axis=(2,3))
cases=[
    ("Фьорд",lower & sea & (land<.05) & (temp<.08) & (bank>85),bank-y),
    ("Озёрный край",lower & ~sea & (land>.12) & (h<.32),-delta),
    ("Альпийская долина",(h>.45) & (land>.1) & (y>80) & (old-y>10) & (delta<-10) & (bank-y>25),bank-y),
    ("Скалистый мыс",shore & (land<.05) & (delta>9) & (y-old>7) & (y>80),y-63)]
cmap=LinearSegmentedColormap.from_list("geo",["#426e45","#9ab763","#dcc685","#927762","#dddfdf","#ffffff"])
surface=LightSource(azdeg=302,altdeg=42).shade(y,cmap,vmin=63,vmax=245,dx=32,dy=32,blend_mode="soft")
surface[water,:3]=plt.cm.Blues(np.clip(.4+(63-y[water])/60,.4,.94))[:,:3]
fig,axes=plt.subplots(2,2,figsize=(10,10),facecolor="#fbf8f0")
fig.subplots_adjust(left=.06,right=.94,top=.886,bottom=.07,wspace=.10,hspace=.28)
fig.suptitle("Living Landscapes   /   Homestead   /   Сид 25",fontsize=18,y=.965)
for ax,(label,mask,contrast) in zip(axes.flat,cases):
    print(label,int(mask.sum()))
    assert mask.any(),label
    score=window(mask,2).sum(axis=(2,3))*6+contrast
    i,j=np.unravel_index(np.argmax(np.where(mask,score,-1)),mask.shape)
    cx,cz=int(x[i,j]),int(z[i,j])
    print("X Z",cx,cz,"Y",int(old[i,j]),"->",int(y[i,j]),"biome",biomes[i,j])
    ax.imshow(surface,extent=(x.min()-16,x.max()+16,z.max()+16,z.min()-16),interpolation="bilinear")
    ax.contour(x,z,y,levels=[62.5],colors="#ecf4de",linewidths=1.1)
    ax.contour(x,z,y,levels=[90,120,150,180,210,240,270],colors="#302623",linewidths=.65,alpha=.52)
    ax.scatter(cx,cz,s=130,facecolors="none",edgecolor="white",linewidth=2)
    ax.set_title(f"{label}    ·    X {cx}    Z {cz}",fontsize=12,pad=10)
    a=np.clip(cx,x.min()+304,x.max()-304)
    b=np.clip(cz,z.min()+304,z.max()-304)
    ax.set(xlim=(a-320,a+320),ylim=(b+320,b-320))
    ax.axis("off")
fig.text(.5,.028,"Каждый участок 640 × 640 блоков  ·  Шаг 32  ·  Горизонтали через 30 блоков  ·  Синим показан грунт ниже уровня моря",ha="center")
fig.savefig(sys.argv[3],dpi=138)
