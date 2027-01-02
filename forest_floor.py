"""Small forest props. Materials reference the active resource pack."""
def part(a,b,side,top=None):
    return {"from":a,"to":b,"faces":{d:{"texture":"#"+(top if top and d=="up" else side)}
            for d in ("up","down","north","south","west","east")}}

def litter(index,dot):
    # Angled blades, lobed leaves and narrow birch leaves. Digits run from shadow to sunlit edge.
    shapes=[("...3.",".3433","23432","1222.","1...."),
            ("..3..","23433",".243.","22332","..1.."),
            ("..3.","..43",".242",".22.","1...")]
    colors=[("543920","88512b","b9783e","e3ac60"),("47321f","664029","945a37","bd8050"),
            ("534324","83662e","b89643","dbc071"),("393b22","57582c","797b3b","a6a354")]
    layouts=[
        [(1,1,0,0,0),(9,2,2,1,3),(5,8,1,2,1),(10,10,0,3,2)],
        [(0,6,2,3,1),(6,2,1,1,2),(10,6,0,2,0),(4,10,2,0,3)],
        [(1,0,2,2,2),(8,1,0,1,1),(4,5,0,0,3),(10,9,1,3,0),(1,10,2,1,1)],
        [(2,3,1,3,3),(9,0,2,0,0),(7,6,0,3,1),(3,10,0,1,0)]]
    twigs=[[(1,12),(2,11),(3,10),(3,9),(4,8),(2,9),(1,9)],
           [(12,14),(11,14),(10,13),(9,13),(8,12),(10,12),(10,11)],
           [(9,7),(10,7),(11,6),(12,6),(13,5),(12,7),(12,8)],
           [(1,9),(2,9),(3,8),(4,8),(5,7),(6,7),(6,6),(7,5)]]
    for i,(x,y) in enumerate(twigs[index]):
        dot(x,y,"513622" if i%3 else "87633b")
    for x,y,shape,turn,palette in layouts[index]:
        for j,row in enumerate(shapes[shape]):
            for i,ch in enumerate(row):
                if ch==".":
                    continue
                u,v=i,j
                for _ in range(turn):u,v=4-v,u
                dot(x+u,y+v,colors[palette][int(ch)-1])

def stump_tile(name,dot,rng):
    # Coordinate-aligned UVs join the four broken rims around the hollow.
    bark=("33231c","503124","6f4731","86583a","a9774c","bc8956")
    rings=("68402c","95613a","b98150","d59d63","edc487")
    for y in range(16):
        for x in range(16):
            if name=="stump_bark":
                groove=(x+(y//5 if x in (4,10) else 0))%16
                tone=(2,3,1,2,4,3,1,0,3,4,2,1,3,2,4,2)[groove]
                color=bark[max(0,min(5,tone+rng.choice((-1,0,0,0,1))-(y>12)))]
                if y>=14-(x*7%5) and (x+y//2)%7<3:
                    color=("414824","667432","869642")[rng.randrange(3)]
            elif name=="stump_ring":
                d=max(abs(x-7.5),abs(y-7.5))+.28*min(abs(x-7.5),abs(y-7.5))
                color=rings[(1,3,2,4,2,3,1,0)[min(7,int(d))]]
                if (x==6 and y<5) or (x>=11 and y==9) or (y>11 and x==9):color="573421"
            else:
                color=rng.choice(("241b17","32231b","402a1d","493122"))
                if (x,y) in ((6,8),(7,8),(10,5),(8,10)):color="87613b"
            dot(x,y,color)

def resources(jar,put,languages):
    root="assets/bushify/"
    def prop(key,ru,en,textures,shapes):
        for locale,name in (("ru_ru",ru),("en_us",en)):
            languages[locale]["block.bushify."+key]=name
        tex={}
        for k,t in textures.items():
            local=t.startswith("stump_")
            tex[k]=("bushify:" if local else "minecraft:")+"block/"+t
            if local:
                from plants import tile
                jar.writestr(root+"textures/block/"+t+".png",tile(t))
        if tex:tex["particle"]="#"+next(iter(tex))
        names=[]
        for i,parts in enumerate(shapes):
            name=key+("_"+str(i) if i else "")
            names.append("bushify:block/"+name)
            model={"parent":"minecraft:block/block","textures":tex,"elements":parts}
            if key=="leaf_litter":
                from plants import tile
                jar.writestr(root+"textures/block/"+name+".png",tile(name))
                model.update(render_type="minecraft:cutout",textures={"leaf":"bushify:block/"+name,"particle":"#leaf"})
            put(root+"models/block/"+name,model)
        dirs=("north","east","south","west")
        variants={"facing="+d:[{"model":n,"y":i*90} for n in names] for i,d in enumerate(dirs)} if key=="bark_moss" else {
            "":[{"model":n,"y":a} for n in names for a in range(0,360,90)]}
        put(root+"blockstates/"+key,{"variants":variants})
        put(root+"models/item/"+key,{"parent":names[0]})
        put("data/bushify/loot_table/blocks/"+key,{"type":"minecraft:block","pools":[{"rolls":1,
            "entries":[{"type":"minecraft:item","name":"bushify:"+key}],
            "conditions":[{"condition":"minecraft:survives_explosion"}]}]})
    stump=[part([2,0,2],[14,5,14],"bark","rot"),part([2,5,2],[5,12,14],"bark","ring"),
        part([11,5,2],[14,10,14],"bark","ring"),part([5,5,2],[11,11,5],"bark","ring"),
        part([5,5,11],[11,9,14],"bark","ring"),part([2,12,5],[4,14,8],"bark","ring"),
        part([0,0,6],[2,4,10],"bark"),part([8,0,0],[12,3,2],"bark"),
        part([14,0,9],[16,3,12],"bark"),part([4,0,14],[7,4,16],"bark")]
    prop("rotten_stump","Трухлявый пень","Hollow Stump",{"bark":"stump_bark","ring":"stump_ring",
        "rot":"stump_heart","moss":"moss_block"},[stump,stump+[part([2,12,8],[5,13,14],"moss"),part([5,9,11],[9,10,14],"moss")]])
    moss=[]
    for patches in [[(1,1,7,6),(4,6,9,11),(7,2,13,6),(9,6,11,8),(5,11,7,15)],
                    [(6,0,13,8),(3,3,6,6),(9,8,15,12),(1,8,4,11),(10,12,13,15)],
                    [(2,4,6,10),(6,2,9,8),(3,10,5,13),(9,5,12,7)]]:
        moss.append([part([x,y,15-i%2*.5],[a,b,16],"green") for i,(x,y,a,b) in enumerate(patches)])
    prop("bark_moss","Мох на коре","Bark Moss",{"green":"moss_block"},moss)
    layer={"from":[0,.12,0],"to":[16,.22,16],"faces":{
        side:{"texture":"#leaf","uv":[0,0,16,16]} for side in ("up","down")}}
    prop("leaf_litter","Лесная подстилка","Leaf Litter",{},[[layer]]*4)
    put("data/minecraft/tags/block/mineable/axe",{"replace":False,"values":["bushify:rotten_stump"]})
