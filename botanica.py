"""Cave Botanica and Earth Materials. All art is generated at build time."""
from math import sin,cos,pi

HERBS={"maidenhair":("Адиантум","Maidenhair Fern"),"spleenwort":("Костенец","Spleenwort"),
       "liverwort":("Печёночник","Liverwort"),"mycena":("Светящаяся мицена","Glow Mycena")}
ROCKS={"gneiss":("Гнейс","гнейса","Gneiss"),"serpentinite":("Серпентинит","серпентинита","Serpentinite")}

def draw_tile(key,dot,rng):
    if key in HERBS:
        if key=="mycena":
            for x,y,r in [(3,8,2),(11,6,3),(7,3,3),(5,11,2),(13,10,2)]:
                for j in range(y+1,16):
                    dot(x,j,"51928c" if j<13 else "32515a")
                    dot(x-1,j,"bceac9" if j<10 else "638b80")
                for i in range(-r,r+1):
                    h=round((1-(i/r)**2)*r*.8)
                    for j in range(h+1):
                        dot(x+i,y-j,("337e81","63cba9","99edc5","e2ffcf")[min(3,j+int(i<=0))])
                dot(x-1,y-1,"edffda")
        elif key=="liverwort":
            for x,y in [(4,9),(10,7),(8,11),(3,13),(12,12),(7,14)]:
                for i in range(-3,4):
                    for j in range(-2,2):
                        if abs(i)+abs(j)>4 or i==0 and j<0:continue
                        dot(x+i,y+j,("265246","347359","67a55c","a7c764")[min(3,1-j+int(i<0 and j==0))])
            for x,y in [(4,5),(11,3),(8,8)]:
                for j in range(4):dot(x,y+j,"729348")
                for i in range(-1,2):dot(x+i,y,"d9d478")
        else:
            fan=key=="maidenhair"
            colors=("233d31","416e42","81ad4d","c0d96b") if fan else ("183e3c","295950","4b9166","8bbd77")
            for end,h in [(1,7),(14,8),(3,11),(11,13),(7,14),(12,5),(4,5)]:
                for j in range(h):
                    x=round(7.5+(end-7.5)*(j/h)**1.5)
                    y=15-j
                    dot(x,y,"563b32" if fan else colors[1])
                    if j<h//3:continue
                    if fan and (j%3==1 or j==h-1):
                        d=1 if (j//3+end)%2 else -1
                        for i in (1,2,3):
                            dot(x+d*i,y,colors[1+int(i<3)])
                            dot(x+d*i,y-1,colors[2+int(i==2)])
                    elif not fan:
                        d=1 if j%2 else -1
                        dot(x+d,y,colors[2])
                        dot(x+2*d,y-1,colors[3 if j>6 else 2])
        return
    green="serpentinite" in key
    palette=("1b3234","294543","36574e","48695a","63836b","9fab83","d4cda1") if green else (
        "393640","494754","626170","787482","9a9398","b8acaa","d3c4b8")
    polished=key.startswith("polished")
    bricks=key.endswith("_bricks")
    for x in range(16):
        for y in range(16):
            u,v=x*pi/8,y*pi/8
            if green:
                line=abs(sin(u+v+.85*sin(2*u-v)+.23*sin(4*v)))
                shade=5+int(line<.052) if line<.14 else round(2.4+sin(u-v)+.5*cos(3*u+v))
            else:
                shade=round(3+1.4*sin(3*v+1.7*sin(u)+.45*sin(2*u+v))+.6*sin(6*v+2*u))
            shade+=rng.choice((-1,0,0,0,1))
            if polished or bricks:
                shade=round(shade*.56+1.25)
                a,b=(x+(y//8)*8)%16,y%8 if bricks else y
                if b==(7 if bricks else 15) or a==15:shade=0 if bricks else 1
                elif b==0 or a==0:shade+=1
                elif b==1:shade+=int(a<9)
            dot(x,y,palette[max(0,min(6,shade))])

def resources(jar,put,languages):
    from plants import tile,spray,plant_item
    from countryside import hand_display
    assets="assets/bushify/"
    data="data/bushify/"
    def texture(key):
        jar.writestr(assets+"textures/block/"+key+".png",tile("cave_"+key))
    def block(key,names,variants,item):
        for lang,text in zip(("ru_ru","en_us"),names):languages[lang]["block.bushify."+key]=text
        put(assets+"blockstates/"+key,{"variants":variants})
        put(assets+"models/item/"+key,item)
        entry={"type":"minecraft:item","name":"bushify:"+key}
        slab=key.endswith("_slab")
        pool={"rolls":1,"entries":[entry]}
        if slab:
            entry["functions"]=[{"function":"minecraft:set_count","count":2,"conditions":[
                {"condition":"minecraft:block_state_property","block":"bushify:"+key,"properties":{"type":"double"}}]},
                {"function":"minecraft:explosion_decay"}]
        else:pool["conditions"]=[{"condition":"minecraft:survives_explosion"}]
        put(data+"loot_table/blocks/"+key,{"type":"minecraft:block","pools":[pool]})
    for key,names in HERBS.items():
        texture(key)
        variants=[]
        size={"liverwort":5,"mycena":8,"maidenhair":13,"spleenwort":11}[key]
        for i in range(3):
            name=key+"_"+str(i)
            variants.append({"model":"bushify:block/"+name,"y":i*90})
            parts=[spray("leaf",8,8,14,0,size-i,45),spray("leaf",8,8,14,0,size-i,-45)]
            if i!=1:parts.append(spray("leaf",5 if i==0 else 11,10,9,0,size*.68,22.5))
            if key=="liverwort":
                parts=[]
                for x,z,h,r in [(6,8,2,-22.5),(10,9,2,22.5),(9,5,.65,0)]:
                    parts.append({"from":[x-5,h,z-5],"to":[x+5,h,z+5],"shade":False,
                        "rotation":{"origin":[x,h,z],"axis":"x","angle":r},
                        "faces":{side:{"texture":"#leaf","uv":[0,0,16,16]} for side in ("up","down")}})
                parts.append(spray("leaf",8,8,10,0,4,22.5))
            put(assets+"models/block/"+name,{"parent":"minecraft:block/block","render_type":"minecraft:cutout",
                "ambientocclusion":False,"textures":{"leaf":"bushify:block/"+key,"particle":"#leaf"},"elements":parts})
        block(key,names,{"":variants},plant_item(jar,key,{"parent":variants[0]["model"],"display":hand_display(key)}))
    mined=[]
    for base,(ru,gen,en) in ROCKS.items():
        polished="polished_"+base
        brick=base+"_bricks"
        slab=base+"_brick_slab"
        stair=base+"_brick_stairs"
        for key,names in [(base,(ru,en)),(polished,("Полированный "+ru.lower(),"Polished "+en)),
                          (brick,("Кирпичи из "+gen,en+" Bricks")),
                          (slab,("Кирпичная плита из "+gen,en+" Brick Slab")),
                          (stair,("Кирпичные ступени из "+gen,en+" Brick Stairs"))]:
            mined.append("bushify:"+key)
            model="bushify:block/"+key
            if key in (slab,stair):
                textures={k:"bushify:block/"+brick for k in ("top","bottom","side")}
                for suffix,parent in ([("","slab"),("_top","slab_top")] if key==slab else
                        [("","stairs"),("_inner","inner_stairs"),("_outer","outer_stairs")]):
                    put(assets+"models/block/"+key+suffix,{"parent":"minecraft:block/"+parent,"textures":textures})
                if key==slab:
                    variants={"type=bottom":{"model":model},"type=top":{"model":model+"_top"},
                              "type=double":{"model":"bushify:block/"+brick}}
                else:
                    variants={}
                    for i,facing in enumerate(("east","south","west","north")):
                        for half in ("bottom","top"):
                            for shape in ("straight","inner_left","inner_right","outer_left","outer_right"):
                                suffix="" if shape=="straight" else "_"+shape.split("_")[0]
                                top=half=="top"
                                rot=i*90-(90 if shape.endswith("left") else 0)+(90 if top and suffix else 0)
                                variants[f"facing={facing},half={half},shape={shape}"]={
                                    "model":model+suffix,"x":180 if top else 0,"y":rot%360,"uvlock":True}
            else:
                texture(key)
                put(assets+"models/block/"+key,{"parent":"minecraft:block/cube_all","textures":{"all":model}})
                variants={"":{"model":model}}
            block(key,names,variants,{"parent":model})
            if key!=base:
                count=2 if key==slab else 1
                for src in ([base,brick] if key in (slab,stair) else [base]):
                    put(data+"recipe/"+key+"_from_"+src,{"type":"minecraft:stonecutting","ingredient":{"item":"bushify:"+src},
                        "result":{"id":"bushify:"+key,"count":count}})
                if key in (brick,polished):
                    put(data+"recipe/"+key,{"type":"minecraft:crafting_shaped","pattern":["##","##"],
                        "key":{"#":{"item":"bushify:"+(base if key==polished else polished)}},"result":{"id":"bushify:"+key,"count":4}})
    put("data/minecraft/tags/block/mineable/pickaxe",{"replace":False,"values":mined})
    for family,ending in (("stairs","_stairs"),("slabs","_slab")):
        for kind in ("block","item"):
            put(f"data/minecraft/tags/{kind}/"+family,{"replace":False,"values":[n for n in mined if n.endswith(ending)]})
