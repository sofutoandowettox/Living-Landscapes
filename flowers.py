"""World models only. Vanilla items, potted flowers and growing crops stay unchanged."""
SMALL=("dandelion poppy blue_orchid allium azure_bluet red_tulip orange_tulip white_tulip "
       "pink_tulip oxeye_daisy cornflower lily_of_the_valley wither_rose torchflower").split()
TALL="lilac peony rose_bush sunflower pitcher_plant".split()

# UV windows over the heads in the original sprites. Reuse the active texture pack.
HEADS={"cornflower":(4,4,11,7),"dandelion":(5,7,11,11),"poppy":(5,5,11,9),
       "allium":(4,2,11,8),"oxeye_daisy":(4,2,11,9),"wither_rose":(6,5,11,9),
       "blue_orchid":(5,4,9,7),"azure_bluet":(5,6,9,9),"torchflower":(6,1,10,5),
       **{k:(6,3,9,6) for k in SMALL if k.endswith("_tulip")},
       "harebell":(7,2,10,5),"red_clover":(7,2,10,5),"buttercup":(7,2,10,5),"yarrow":(6,2,12,5)}

CROWNS={"cornflower":("273887","394fc3","5576e5","8eaeff"),
        "harebell":("5042a5","7060c9","9992ef","d5cfff")}

def crown(name,dot):
    rows=("..3.3..","32.22.3",".21112.","3210123",".21112.","32.22.3","..2.2..") if name=="cornflower" else (
          "...3...",".32323.",".21112.","3210123","..212..",".23.32.",".......")
    for y,row in enumerate(rows):
        for x,c in enumerate(row):
            if c!=".":dot(x,y,CROWNS[name][int(c)])

def cluster(x,z,width,y,h,name):
    for yaw in (45,-45):
        yield {"from":[x-width/2,y,z],"to":[x+width/2,y+h,z],"shade":False,
               "rotation":{"axis":"y","origin":[x,0,z],"angle":yaw},
               "faces":{side:{"texture":"#petals","uv":[0,0,16,16]} for side in ("north","south")}}

    if name in HEADS:
        u,v,a,b=HEADS[name]
        r=(a-u)*width/36
        height=y+h*(1-(v+(b-v)*.43)/16)
        face={"texture":"#petals","uv":[u,v,a,b]}
        if name in CROWNS:
            face={"texture":"#crown","uv":[0,0,7,7]}
            r=width*(.23 if name=="cornflower" else .13)
        yield {"from":[x-r,height,z-r],"to":[x+r,height,z+r],"shade":False,
               "faces":{side:face for side in ("up","down")}}

# Corresponding halves use the same order and weights. DoublePlantBlock
# derives the model seed for both halves from the lower position.
SHAPES=[
    [(8,4,16,16),(3.5,11,12,12),(12.5,11,13,13)],
    [(7,9,15,15)],
    [(5,5,15,15),(11,11,12,12)],
    [(4,6,13,13),(12,7,14,14),(7,13,11,11)],
    [(11,5,14,14),(5,11,12,12)]]
WEIGHTS=[1,8,3,1,3]

def flowers(put):
    for name in SMALL+TALL:
        variants={}
        for suffix in (["_bottom","_top"] if name in TALL else [""]):
            refs=[]
            for i,shape in enumerate(SHAPES):
                model=name+suffix+("_tuft"+str(i) if i else "")
                ns="bushify" if i else "minecraft"
                put("assets/"+ns+"/models/block/"+model,flower_model(name,suffix,shape,i))
                refs.append({"model":ns+":block/"+model,"weight":WEIGHTS[i]})
            variants[{"_bottom":"half=lower","_top":"half=upper","":""}[suffix]]=refs
        put("assets/minecraft/blockstates/"+name,{"variants":variants})

def flower_model(name,suffix,stems,index):
    top=suffix=="_top"
    tall=bool(suffix)
    pitcher=name=="pitcher_plant"
    tile="pitcher_crop"+suffix+"_stage_4" if pitcher else name+suffix
    textures={"particle":"#petals","petals":"minecraft:block/"+tile}
    if name in CROWNS:textures["crown"]="bushify:block/crown_"+name
    parts=[]
    if name=="sunflower":
        stems=[[(8,8,16,16),(8,2,10,10),(8,14,9,7)],
               [(7,8,16,15)],[(8,5,15,16),(7,12,10,10)],
               [(8,9,15,15),(9,2,9,8),(7,14,9,11)],
               [(8,11,13,13),(7,4,11,9)]][index]
    for x,z,width,h in stems:
        y=0
        if pitcher:
            y=-5 if top else 11-h
        elif tall and not top:
            h=16
        parts.extend(cluster(x,z,width,y,h,name if not tall else None))
        if top and name=="sunflower":
            textures.update(front="minecraft:block/sunflower_front",back="minecraft:block/sunflower_back")
            r=width*.49
            parts.append({"from":[x+.5,h*.57-r,z-r],"to":[x+.5,h*.57+r,z+r],
                "rotation":{"origin":[x,h*.57,z],"axis":"z","angle":22.5},"shade":False,
                "faces":{side:{"texture":"#"+tex,"uv":[0,0,16,16]}
                         for side,tex in [("east","front"),("west","back")]}})
    return {"ambientocclusion":False,"render_type":"minecraft:cutout","textures":textures,"elements":parts}
