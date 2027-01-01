"""Compare sampled OCEAN_FLOOR_WG on identical coordinates and scales."""
from pathlib import Path
import sys
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource, LinearSegmentedColormap

old_label,new_label=sys.argv[4:6] if len(sys.argv)>=6 else ("Bushify β6","Living Landscapes 2.1")
base,trial=[np.loadtxt(name,delimiter=",",skiprows=1,usecols=(0,1,2)) for name in sys.argv[1:3]]
assert base.shape==trial.shape and np.array_equal(base[:,:2],trial[:,:2])
n=int(np.sqrt(len(base)))
assert n in (128,224) and n*n==len(base)
x,z,h=(col.reshape(n,n) for col in base.T)
new=trial[:,2].reshape(n,n)
step=int(x[0,1]-x[0,0])
assert step>0 and np.all(np.diff(x,axis=1)==step) and np.all(np.diff(z,axis=0)==step)
size=n*step
stage="Грунт в сохранении" if step==1 else "Высота грунта до размещения объектов"
if step==32:
    before,after=[np.loadtxt(name,delimiter=",",skiprows=1,usecols=3,dtype=str) for name in sys.argv[1:3]]
    for ids in [before,after]:
        print("biomes",len(set(ids)),{ns:sum(b.startswith(ns+":") for b in set(ids)) for ns in sorted(set(b.split(":")[0] for b in ids))})
    old_river,new_river=[np.char.find(ids,"river")>=0 for ids in (before,after)]
    gained=new_river & ~old_river
    print("river samples",old_river.sum(),new_river.sum(),"gained",gained.sum(),"lost",(old_river&~new_river).sum(),
          "new below sea level",np.sum(gained & (new.ravel()<63)))
    print("same surface biome",int(np.sum(before==after)),"of",len(after),"missing",set(before)-set(after))
delta=new-h
assert np.any(delta),"No terrain change"
for name,grid in [("before",h),("after",new),("change",delta)]:
    print(name,np.quantile(grid,[0,.1,.5,.9,1]),"mean",round(grid.mean(),2))
print("abs>=5",round(np.mean(abs(delta)>=5)*100,1),"sea crossings",np.sum((h<63)!=(new<63)))
land=h>=63
if land.any():
    print("land samples",land.sum(),"abs>=5",round(100*np.mean(abs(delta[land])>=5),1))
for op in (np.argmin,np.argmax):
    i=np.unravel_index(op(delta),h.shape)
    print("x,z",x[i],z[i],h[i],new[i])
vertical=len(sys.argv)>7
profile=np.flatnonzero(x[0]==int(sys.argv[7]))[0] if vertical else np.argmax(abs(delta).mean(axis=1))
fig=plt.figure(figsize=(12,7.6),facecolor="#f9f8f2")
gs=fig.add_gridspec(2,3,height_ratios=[2,1],wspace=.1,hspace=.38,left=.06,right=.97,bottom=.1,top=.88)
cmap=LinearSegmentedColormap.from_list("relief",["#557e99","#b9d1c6","#739657","#bdd17a","#e6d69d","#997654","#f1eee1"])
lo,hi=min(50,h.min(),new.min()),max(100,h.max(),new.max())
if step==1:
    # Keep rare deep shafts in the geometry without flattening the colour range of the hills.
    cmap=LinearSegmentedColormap.from_list("ground",[((a-lo)/(hi-lo),c) for a,c in [
        (lo,"#376684"),(62,"#719f96"),(68,"#5a8650"),(78,"#93b467"),
        (90,"#d4c782"),(98,"#ae895e"),(hi,"#f1eee1")]])
if step==32:
    # Sea level must stay on the same colour boundary even where the mountains reach Y=300.
    ramp=[(lo,"#143259"),(51,"#2c7092"),(62,"#76afbb"),(63,"#47754f"),(80,"#86a75b"),
          (110,"#c0bd74"),(150,"#ac865d"),(205,"#877464"),(250,"#cac7bc")]
    hi=max(hi,251)
    cmap=LinearSegmentedColormap.from_list("region",[((a-lo)/(hi-lo),c) for a,c in ramp]+[(1,"#fffdfa")],N=1024)
for j,(grid,title) in enumerate([(h,old_label),(new,new_label),(delta,"Изменение высоты, блоки")]):
    ax=fig.add_subplot(gs[0,j])
    if j<2:
        ax.imshow(LightSource(azdeg=305,altdeg=42).shade(grid,cmap,vmin=lo,vmax=hi,dx=step,dy=step,vert_exag=1.6,blend_mode="soft"))
        (ax.axvline if vertical else ax.axhline)(profile,color="white",ls="--",lw=1)
    else:
        span=max(abs(delta).max(),1)
        im=ax.imshow(delta,cmap="BrBG_r",vmin=-span,vmax=span)
        fig.colorbar(im,ax=ax,orientation="horizontal",fraction=.05,pad=.03)
    ax.set_title(title,pad=10)
    ax.axis("off")
ax=fig.add_subplot(gs[1,:])
for grid,col,title in [(h,"#7f848a",old_label),(new,"#00664c",new_label)]:
    if vertical:ax.plot(z[:,profile],grid[:,profile],color=col,lw=2,label=title)
    else:ax.plot(x[profile],grid[profile],color=col,lw=2,label=title)
fixed=f"X = {int(x[0,profile])}" if vertical else f"Z = {int(z[profile,0])}"
ax.set(xlabel="Z, блоки" if vertical else "X, блоки",ylabel="Высота Y",title=f"Профиль вдоль пунктира, {fixed}")
ax.grid(alpha=.18)
ax.legend(ncol=2,fontsize=8)
profile_name=sys.argv[6] if len(sys.argv)>6 else "Homestead"
fig.suptitle(f"{profile_name}   /   Сид 25   /   {stage}   /   Шаг {step} бл.",fontsize=15,y=.96)
fig.savefig(sys.argv[3],dpi=150)
plt.close(fig)

# Render both surveys from the same camera, with equal units on all axes.
fig=plt.figure(figsize=(13,5.2),facecolor="#f9f8f2")
fig.suptitle(f"{profile_name}    /    Сид 25    /    Участок {size} × {size} блоков",fontsize=16,y=.95)
for i,(grid,title) in enumerate([(h,old_label),(new,new_label)]):
    ax=fig.add_axes([.49*i-.065,-.14,.64,1.14],projection="3d",facecolor="none")
    ax.set_proj_type("ortho")
    ax.view_init(elev=27,azim=-58)
    ax.set_box_aspect((size-step,size-step,hi-lo))
    colors=LightSource(azdeg=305,altdeg=38).shade(grid,cmap,vmin=lo,vmax=hi,dx=step,dy=step,blend_mode="soft")
    ax.plot_surface(x,-z,grid,rstride=1,cstride=1,facecolors=colors,shade=False,linewidth=0,antialiased=False)
    ax.set_zlim(lo,hi)
    ax.set_axis_off()
    fig.text(.255+i*.49,.78,title,ha="center",fontsize=15,weight="bold",color="#203e36")
fig.text(.5,.05,f"{stage}   ·   Шаг {step} бл.   ·   Единый масштаб",ha="center",fontsize=11)
fig.savefig(str(Path(sys.argv[3]).with_suffix(""))+"-3d.png",dpi=108)
