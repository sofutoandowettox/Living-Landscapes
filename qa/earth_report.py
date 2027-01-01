"""Show the packaged relief examples, then compare ground transects on seed 25."""
import sys
from pathlib import Path
import numpy as np
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource,LinearSegmentedColormap

root=Path(__file__).resolve().parents[1]
tiles=np.fromfile(root/'earth.bin',dtype='uint8').reshape(9,4,256,256)/255
names=['Патагония','Новая Зеландия','Японские горные леса']
sub=['Окрестности Эль-Чальтена','Южные Альпы','Полуостров Кии']
cm=LinearSegmentedColormap.from_list('relief',['#2c5443','#659061','#9bab6e','#cbbd90','#a3977e','#958d8b','#e2ddd3','#fff'],N=512)
fig,axes=plt.subplots(1,3,figsize=(13,5.7),facecolor='#faf7ef')
fig.subplots_adjust(left=.027,right=.973,bottom=.15,top=.76,wspace=.04)
for n,ax in enumerate(axes):
    tile=tiles[n+6,0]
    rgb=LightSource(azdeg=312,altdeg=40).shade(tile,cm,vmin=0,vmax=1.27 if n==2 else 1,
                dx=.027,dy=.027,vert_exag=1,blend_mode="soft")
    ax.imshow(rgb)
    ax.axis("off")
    ax.set_title(names[n],fontsize=14,color='#164a3f',weight='bold',pad=10)
    ax.text(.5,-.075,sub[n],ha='center',transform=ax.transAxes,fontsize=11)
fig.suptitle("Living Landscapes 3.0   /   Новые регионы",fontsize=19,y=.95,weight='bold',color='#223a32')
fig.text(.5,.041,'Фрагменты по 10 × 10 км   ·   Относительные высоты   ·   Источник — Copernicus GLO-30',ha='center',fontsize=10,color='#535651')
fig.savefig(root/'build/Earth-33-atlas.png',dpi=129)
plt.close(fig)

if len(sys.argv)<4:sys.exit()
old,new=map(Path,sys.argv[1:3])
def read(file):
    x,z,y=np.loadtxt(file,delimiter=',',usecols=(0,1,2),dtype=int).T.reshape(3,128,128)
    bio=np.loadtxt(file,delimiter=',',usecols=5,dtype=str).reshape(128,128)
    return x,z,y,bio
x,z,h,b=read(old)
xx,zz,y,bio=read(new)
temp,land,river,base=np.loadtxt(new,delimiter=',',usecols=(4,6,7,8)).T.reshape(4,128,128)
profile=(np.loadtxt(sys.argv[3],delimiter=',')[::4,::4]-63.52)/128
assert np.array_equal(x,xx) and np.array_equal(z,zz) and np.isfinite(y).all()
r=np.char.find(b,'river')>=0
print("same biome",(b==bio).sum(),"rivers",r.sum(),"river changes",(r!=(np.char.find(bio,"river")>=0)).sum())
print("sea crossings",((h<63)!=(y<63)).sum(),"range",np.percentile(y-h,[0,10,50,90,100]))
assert np.array_equal(r,np.char.find(bio,"river")>=0), "River coverage changed"
assert np.array_equal(y[river<=.085],h[river<=.085]), "Riverbed changed"
delta=np.abs(y-h)
print("changed >=5",(delta>=5).sum(),"of",delta.size)
# The pre-atlas height is rounded, so allow a small margin around each band.
zones=[(land>.30)&(temp<-.59)&(profile>.54),
       (land<.35)&(temp>-.46)&(temp<-.28)&(profile>.46)&(profile<.90),
       (land<.34)&(temp>-.06)&(temp<.31)&(profile>.20)&(profile<.47)]
sites=[(-2432,-4800),(-800,-4896),(96,-3136)]
fig,axes=plt.subplots(3,1,figsize=(11,8),facecolor='#faf7ef')
fig.subplots_adjust(top=.875,hspace=.78,bottom=.105)
centres=[]
for i,(zone,ax) in enumerate(zip(zones,axes)):
    zone&=(river>.19)&~r
    sx,sz=sites[i]
    j,k=np.argwhere((x==sx)&(z==sz))[0]
    assert zone[j,k] and y[j,k]>=63 and np.any(delta[j-2:j+2,k-2:k+2]>=5),names[i]
    centres.append((j,k))
    line=np.s_[j,k-12:k+13]
    print(i,"zone",zone.sum(),"delta>=5",(zone&(delta>=5)).sum(),"water",(zone&(y<63)).sum(),
          "site",x[j,k],z[j,k],h[j,k],y[j,k],bio[j,k],"temperature",temp[j,k])
    for heights,col,label in [(h,'#a9744c','3.0 α2'),(y,'#155e53','3.0 α3')]:
        ax.plot(x[line],heights[line],label=label,color=col,lw=2,marker='.',markersize=5)
    ax.axvline(x[j,k],lw=1,ls=':',color='#526459')
    if min(h[line].min(),y[line].min())<63:ax.axhline(63,color='#4686ae',lw=1,ls='--')
    ax.set_title(f"{names[i]}    /    X {x[j,k]}, Z {z[j,k]}    /    Y {h[j,k]} → {int(y[j,k])}",fontsize=12,weight='bold')
    ax.set_ylabel("Высота Y")
    ax.set_xlim(x[line].min(),x[line].max())
    ax.grid(alpha=.14)
    ax.legend(ncol=2,fontsize=8)
fig.suptitle("Homestead   /   Сид 25   /   Высота грунта в Minecraft",fontsize=17,y=.962)
fig.text(.5,.028,'Ось X в блоках   ·   Шаг 32 блока   ·   Пунктир по вертикали отмечает пример внутри области влияния',ha='center',fontsize=10)
fig.savefig(root/'build/Earth-33-profiles.png',dpi=135)

# Both panels share the same scale and light, including the sea-level threshold.
fig,axes=plt.subplots(1,2,figsize=(13,7.4),facecolor='#faf7ef')
fig.subplots_adjust(left=.055,right=.985,bottom=.132,top=.835,wspace=.10)
for ax,grid,label in zip(axes,(h,y),('3.0 α2','3.0 α3')):
    terrain=np.maximum(grid.astype(float)-63,0.)
    rgb=LightSource(azdeg=315,altdeg=42).shade(terrain,cm,vmin=0,vmax=188,dx=32,dy=32,vert_exag=2,blend_mode="soft")
    rgb[grid<63,:3]=plt.cm.GnBu(np.clip(.55+(63-grid[grid<63])*.012,.55,.88))[:,:3]
    ax.imshow(rgb,extent=(x.min()-16,x.max()+16,z.max()+16,z.min()-16),interpolation='bilinear')
    ax.tick_params(labelsize=8,colors='#38554b',length=0)
    ax.set_title(label,fontsize=15,weight='bold',color='#164a3f',pad=8)
    for i,(j,k) in enumerate(centres):
        ax.text(x[j,k],z[j,k],str(i+1),ha='center',va='center',weight='bold',color='#243c33',
                bbox=dict(boxstyle='circle,pad=.32',fc='#fff8e6',ec='#174537',lw=1.3))
fig.suptitle("Homestead   /   Сид 25   /   Рельеф до и после",fontsize=18,y=.957,weight='bold',color='#223a32')
fig.text(.5,.074,'1   Патагония         2   Новая Зеландия         3   Японские горные леса',ha='center',fontsize=12,weight='bold',color='#164a3f')
fig.text(.5,.03,'4096 × 4096 блоков   ·   Шаг 32 блока   ·   Синим показан грунт ниже уровня моря   ·   Север сверху',ha='center',fontsize=10,color='#535651')
fig.savefig(root/'build/Earth-33-region.png',dpi=134)
