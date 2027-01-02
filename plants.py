"""Original 16px material tiles and plant models, generated at build time."""
from random import Random
import harvest
from countryside import paint, hand_display
import struct
import zlib

EXOTICS={
    "red_oat_grass":("Темеда трёхтычинковая","Red Oat Grass"),
    "savanna_aloe":("Алоэ саванны","Savanna Aloe"),
    "bromeliad":("Бромелия","Bromeliad"),
    "heliconia":("Геликония","Heliconia")
}

def exotic(name,dot,rng):
    if name=="red_oat_grass":
        for i in range(19):
            x=rng.randrange(1,15)
            height=rng.randrange(5,11) if i<14 else rng.randrange(10,14)
            for k in range(height):
                dot(round(7.5+(x-7.5)*(k+3)/(height+3)),15-k,("796031","af833c","d3ae56")[i%3])
            if i>=14:
                for j,c in enumerate(("9c4326","ca6433","f4af64")):
                    dot(x,16-height-j,c)
                    dot(x+(-1 if i%2 else 1),15-height-j,c)
        return
    aloe=name=="savanna_aloe"
    tall=name=="heliconia"
    palette=("295045","45826b","7ab481","b5ce79") if aloe else (
        ("123f2a","176438","4d9937","a5cb50") if tall else ("143933","156047","309365","82bd52"))
    for side in (-1,1):
        for j,(reach,h) in enumerate([(7,5),(5,9),(3,6),(2,10)]):
            for k in range(h):
                t=k/(h-1)
                x=round(7.5+side*reach*t)
                y=15-k-(j%2*2 if tall else 0)
                if not aloe and not tall: y-=round(6*t*(1-t))
                width=round(6*t*(1-t)) if tall else int(k<h-2)
                for d in range(-width,width+1):
                    dot(x+d,y,palette[0 if k<2 else 3 if k==h-1 else 2 if d==0 else 1])
    if aloe:
        for x in (6,10):
            for y in range(3,10): dot(x,y,"8b933e")
            for y in range(4):
                dot(x,y+1,"fc9232" if y<2 else "c74520")
                dot(x-1,y+2,"ed6025")
    elif tall:
        for y in range(1,16): dot(8,y,"719132")
        for j in range(4):
            for i in range(4):
                x=8+(1 if j%2 else -1)*i
                dot(x,7-j*2-i//2,"fbc532" if i==3 else "ff6521")
                dot(x,8-j*2-i//2,"bb2820")
    else:
        for y,w in enumerate((1,2,4,3,2,1)):
            for x in range(-w,w+1):
                dot(8+x,4+y,("ec2852","ff7183","a41542")[(x+y)%3])
        dot(8,6,"ffd065")
        dot(7,7,"ffe282")

SHRUBS=("ground_rose","woodland_rose","blooming_rose","hazel","rhododendron","ivory_rhododendron","young_spruce")

BUSHES=SHRUBS[:4]

def shoot_tile(key,dot,side):
    # Leave the centre open above the fork, where the two branches meet.
    hazel=key=="hazel"
    colors=("314a22","536d2a","819e41","aac359") if hazel else ("244329","3c6736","608c43","90b957")
    tips=[(3,6),(11,4),(12,9)] if not side else [(5,4),(12,7)]
    for x,y in tips:
        for j in range(y,16):
            u=round(x+(7.5-x)*(j-y)/(15-y))
            dot(u,j,colors[0] if j<12 else "63452b")
    for x,y in tips+([(5,10)] if side else [(9,11)]):
        for v,row in enumerate(("..23.",".3232","22211",".110.","..0..")):
            for u,c in enumerate(row):
                if c!=".":dot(x+u-2,y+v-1,colors[int(c)])
    x,y=tips[0 if side else 1]
    if key=="blooming_rose":
        for v,row in enumerate((".22.","22*1","1101",".00.")):
            for u,c in enumerate(row):
                if c!=".":dot(x+u-2,y+v-1,"ffe27d" if c=="*" else ("ae3150","ec6280","ffa7aa")[int(c)])
    else:
        a,b,c=("deb15e","ae7834","815226") if hazel else ("fa8847","cd4228","972c24")
        dot(x,y+2,a);dot(x+1,y+2,b);dot(x,y+3,c)

def shrub_icon(key,dot):
    if key=="young_spruce":
        for y in range(2,16):dot(7,y,"553b26");dot(8,y,"88603c")
        for y,w in [(10,7),(7,5),(4,4),(1,2)]:
            for i in range(-w,w+1):
                for j in range(3):
                    dot(7+i,y+abs(i)//2+j-1,("70a57b","39725c","1e453e")[j])
        return
    low=key=="ground_rose"
    hazel=key=="hazel"
    colors=("24422a","396235","69943b","a4c852") if not hazel else ("39461d","647326","9baa39","d2d565")
    sprays=([(2,9),(6,6),(10,8),(13,6),(6,10)] if low else
            [(2,6),(5,3),(10,2),(13,6),(5,9),(10,8)] if hazel else
            [(2,7),(5,4),(8,2),(12,5),(10,9),(5,10)])
    for x,y in sprays:
        for j in range(y,16):
            u=round(x+(7.5-x)*(j-y)/(15-y))
            dot(u,j,"57412a")
            if j<13:dot(u+1,j,"826034")
    for x,y in sprays:
        for dy,row in enumerate(("..23.",".3232","23211",".110.","..0..")):
            for dx,c in enumerate(row):
                if c!=".":dot(x+dx-2,y+dy-1,colors[int(c)])
    if hazel:
        nuts=[(4,8),(12,9),(9,5)]
        for x,y in nuts:
            dot(x,y,"e2af55");dot(x+1,y,"ac6d30");dot(x,y+1,"7d4827")
    elif key in ("ground_rose","woodland_rose"):
        hips=[(3,9),(10,8)] if low else [(5,4),(12,6),(8,10)]
        for x,y in hips:
            dot(x,y,"f58847");dot(x+1,y,"bc3922");dot(x,y+1,"8c2826")
    else:
        palette={"blooming_rose":("a32745","e64868","ff9e99"),
                 "rhododendron":("952253","e05395","ffabd4"),
                 "ivory_rhododendron":("b77d52","f9d59b","fffbe1")}[key]
        flowers=[(3,6),(8,2),(12,5),(8,9)]
        for x,y in flowers:
            for dy,row in enumerate((".22.","21*1",".110","..0.")):
                for dx,c in enumerate(row):
                    if c!=".":dot(x-2+dx,y-1+dy,"ffdd64" if c=="*" else palette[int(c)])

def plant_item(jar,key,base):
    if key in SHRUBS:
        tex="bushify:item/"+key
        jar.writestr("assets/bushify/textures/item/"+key+".png",tile("icon_"+key))
        base["display"]=hand_display(key)
    elif key=="field_sunflower":
        tex="minecraft:block/sunflower_front"
    else:
        name={"reed":"reed_tip","field_corn":"corn_tip","royal_fern":"frond","hanging_bough":"bough"}.get(key,key)
        tex="bushify:block/"+name
    face={"texture":"#sprite","uv":[0,0,16,16]}
    if key in ("woodrush","bank_sedge","royal_fern"):face["tintindex"]=0
    gui={"textures":{"sprite":tex,"particle":tex},"gui_light":"front","ambientocclusion":False,
         "elements":[{"from":[0,0,8],"to":[16,16,8],"shade":False,"faces":{"south":face}}]}
    return {"loader":"neoforge:separate_transforms","gui_light":"front","textures":{"particle":tex},
            "base":base,"perspectives":{"gui":gui}}

def tile(name):
    rng = Random(name if name != "ivory" else "pink")
    pixels = [[None]*16 for _ in range(16)]
    def dot(x,y,c):
        if 0<=x<16 and 0<=y<16:
            pixels[y][x]=bytes.fromhex(c)+b"\xff"
    if name.startswith("cave_"):
        from botanica import draw_tile
        draw_tile(name[5:],dot,rng)
    elif name.startswith("icon_"):
        shrub_icon(name[5:],dot)
    elif name.startswith("wind_"):
        # Side view, bent along +Z. The front plane uses the ordinary grass texture.
        oat=name=="wind_red_oat_grass"
        colors=("70552a","a57934","d2a44c","e9ca83") if oat else ("786532","b08c43","dcba6a","f0db9d")
        for i in range(18):
            root=rng.randrange(2,10)
            height=rng.randrange(5,11) if i<14 else rng.randrange(11,14)
            reach=rng.randrange(-2,6) if i<14 else 6
            for k in range(height):
                x=root+round(reach*(k/height)**1.55)
                dot(x,15-k,colors[k*4//height])
            if i>=14:
                for j,col in enumerate(("9c4326","ca6433","f4af64") if oat else ("d6b465","f6df9e","fff2c3")):
                    dot(x+j//2,16-height-j,col)
                    dot(x+j//2+1,16-height-j,col)
    elif name.startswith("crown_"):
        from flowers import crown
        crown(name[6:],dot)
    elif name.startswith("stem_"):
        harvest.draw_crop(name[5:],dot,single=True)
    elif name.startswith("shoot_"):
        shoot_tile(name[6:-1],dot,name[-1]=="2")
    elif name.startswith("stump_"):
        from forest_floor import stump_tile
        stump_tile(name,dot,rng)
    elif name.startswith("bark_moss"):
        from forest_floor import bark_moss
        bark_moss(int(name[-1]) if name[-1].isdigit() else 0,dot,rng)
    elif name.startswith("leaf_litter"):
        from forest_floor import litter
        litter(int(name[-1]) if name[-1].isdigit() else 0,dot)
    elif name in EXOTICS:
        exotic(name,dot,rng)
    elif name in harvest.FLOWERS or name in harvest.ITEMS or "_stage" in name:
        harvest.draw_crop(name,dot)
    elif name in ("frond","bough"):
        for y in range(16):
            reach = min(7,1+y//2,16-y) if name!="bough" else min(7,1+(15-y)//2)
            center=7+(y//6 if name!="bough" else -y//7)
            dot(center,y,"d9d9d9" if name!="bough" else "55432e")
            if y%2: continue
            for sign in (-1,1):
                for i in range(1,reach+1):
                    x=center+i*sign
                    v=y+(i//2 if name=="bough" else -i//2)
                    if name=="bough":
                        dot(x,v,"335d48")
                        dot(x,v+1,"203e36")
                        if i%2: dot(x,v+2,"548161")
                    else:
                        dot(x,v,"eeeeee" if y<9 else "bcbcbc")
                        if i<reach-1: dot(x,v+1,"949494")
    elif name in ("woodrush","bank_sedge"):
        wet = name=="bank_sedge"
        palette = ("334c25","517333","7c9a45","b4bf68","d4cf82") if wet else (
            "354820","526a26","779233","9eb949","c6d961")
        for i in range(25):
            x = rng.randrange(3,13)
            h = rng.randrange(6,16) if wet else rng.randrange(3,10)
            dx = rng.randrange(-5,6)
            shade = rng.randrange(2)
            for k in range(h):
                dot(x+round(dx*(k/h)**1.6),15-k,palette[shade+int(k*4/h)])
        if wet:
            for x,y in [(4,2),(11,4)]:
                for k in range(y+3,16): dot(x,k,"90903e")
                for k,c in enumerate(["e7cb82","ba903f","98682f"]): dot(x,y+k,c)
    else:
        draw(name,rng,dot,pixels)
    if name in ("woodrush","bank_sedge"):
        for row in pixels:
            for i,c in enumerate(row):
                if c: row[i]=bytes([min(255,60+int(c[1]*1.12))])*3+b"\xff"
    def chunk(key,data):
        return struct.pack(">I",len(data))+key+data+struct.pack(">I",zlib.crc32(key+data))
    raw=b"".join(b"\0"+b"".join(px or bytes(4) for px in row) for row in pixels)
    return (b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0))
            +chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))

def draw(name,rng,dot,pixels):
    if name in ("corn_base","corn_tip","rapeseed","field_wheat"):
        paint(name,dot,rng)
        return
    if name=="firefly":
        for y in range(16):
            for x in range(16):
                r=((x-7.5)**2+(y-7.5)**2)**0.5
                if r<7.5:
                    pixels[y][x]=bytes((255,255,194,255)) if r<1.6 else bytes((209,255,53,int(148*(1-r/7.5)**2)))
        return
    if name.startswith("pine"):
        top=name.endswith("tip")
        for y in range(16):
            dot(8,y,"6d4933")
        for y in (1,5,9,13):
            reach=min(7, (2+y//3 if top else 6+y//6))
            for d in (-1,1):
                for i in range(reach+1):
                    x=8+i*d
                    v=y+i//3
                    for j in range(3 if i<reach else 1):
                        dot(x,v+j,("518568","30604c","193c35")[j])
                    if i%2==0: dot(x,v-1,"6e9a76")
        return
    if name.startswith("reed"):
        top=name.endswith("tip")
        for x,h in [(4,4),(8,1),(12,6)]:
            for y in range(h if top else 0,16):
                dot(x,y,"88963f" if x==8 else "657a32")
            if top:
                for i,c in enumerate(["e7cf91","995933","754027","633621","492d21"]):
                    dot(x,h+i,c)
                    if i in (1,2,3): dot(x+1,h+i,"ae7240")
        for x,dx,h in [(4,-3,21),(5,5,14),(6,-4,12),(9,5,22),(11,-6,19),(10,3,11)]:
            for k in range(h):
                a=x+round(dx*(k/h)**2)
                b=(31 if top else 15)-k
                dot(a,b,("3d592c","577938","85a547","b0be5c")[k*4//h])
        return
    if name in ("wild_lupine","yellow_iris","feather_grass"):
        dry=name=="feather_grass"
        for i in range(19):
            x,h,dx=rng.randrange(4,12),rng.randrange(4,12 if dry else 9),rng.randrange(-6,7)
            for k in range(h):
                dot(x+round(dx*(k/h)**1.6),15-k,(
                    ("8c652c","bb8c42","dfb866","f5d992") if dry else
                    ("25492f","396539","628d41","95b858"))[k*4//h])
        for x,y in [(3,5),(8,0),(12,3)]:
            for v in range(y,16): dot(x,v,"b79952" if dry else "658a37")
            if dry:
                for k in range(5):
                    dot(x-k//2,y+k,"ffecb6")
                    dot(x+1-k//2,y+k,"e4c378")
            elif name=="yellow_iris":
                for dx,dy,c in [(-2,1,"fbd337"),(2,1,"f9c432"),(1,2,"f4ad19"),(-1,2,"ffd83d"),
                                (0,0,"fff38a"),(0,1,"ffe445"),(0,2,"b86d25"),(-1,3,"eb9d22"),(1,3,"ffd244")]:
                    dot(x+dx,y+dy,c)
            else:
                for k,c in enumerate(["ead6ff","c5a5ff","a382e7","9272dc","7654bd","69449d","503184"]):
                    dot(x,y+k,c)
                    if k: dot(x+(-1 if k%2 else 1),y+k,c)
        return
    # Leaf sprays taper toward both tips. Empty texels keep the silhouette open.
    flowers=name in ("pink","ivory","rose")
    for x,y in [(7,1),(3,5),(12,4),(5,9),(11,10)]:
        for j in range(y,16):
            v=round(x+(8-x)*(j-y)/(16-y))
            dot(v,j,"727272" if not flowers else "354d29")
        for k in range(4):
            side=1 if k%2 else -1
            a=x+side*(1+k//2)
            b=y+1+k
            shade=rng.randrange(3)
            for dx,dy,l in [(0,1,0),(0,0,1),(side,0,1),(side,-1,2)]:
                t=l+shade
                dot(a+dx,b+dy,("284d27","356035","50833a","709746","98b755")[t] if flowers
                    else ("646464","888888","aaaaaa","d0d0d0","f6f6f6")[t])
    if flowers:
        palette={"pink":["b52f61","ed6292","ffaaca"],"rose":["ca4465","ff9eae","ffe1dd"],
                 "ivory":["c38f68","f8d7aa","fff9e2"]}[name]
        for x,y in [(7,2),(3,6),(12,5)]:
            for dx,dy,l in [(-1,0,1),(1,0,1),(0,1,0),(0,-1,2),(-1,-1,2),(1,1,0)]:
                dot(x+dx,y+dy,palette[l])
            dot(x,y,"ffdc66")

def spray(tex,x,z,w,y,h,angle,axis="y"):
    along=axis=="z"
    a=[x,y,z-w/2] if along else [x-w/2,y,z]
    b=[x,y+h,z+w/2] if along else [x+w/2,y+h,z]
    faces={}
    for side in (("east","west") if along else ("north","south")):
        face={"texture":"#"+tex,"uv":[0,0,16,16]}
        if tex in ("twig","twig2"): face["tintindex"]=0
        faces[side]=face
    return {"from":a,"to":b,"shade":False,"faces":faces,
            "rotation":{"origin":[x,y,z],"axis":axis,"angle":angle}}

TUFTS=set(EXOTICS)|set(harvest.FLOWERS)|{"wild_lupine","yellow_iris","woodrush","bank_sedge","feather_grass","rapeseed","field_wheat"}
def windswept(key,i):
    width,height=[(16,16),(13,12),(15,18)][i]
    side=spray("bent",8,10,16,0,height*.92,0,"z")
    side["faces"]["east"]["uv"]=[16,0,0,16]
    parts=[spray("stalk",8,7,width,0,height,22.5,"x"),side]
    if i==2: parts.append(spray("stalk",5,9,10,0,11,22.5,"x"))
    return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","ambientocclusion":False,
            "textures":{"particle":"#stalk","stalk":"bushify:block/"+key,"bent":"bushify:block/wind_"+key},"elements":parts}

def tuft(key,i):
    # Stems share a root plane, with uneven side shoots in the fuller variants.
    shapes=[[(8,8,16,16)],[(6,10,12,12)],[(10,6,14,17),(4,11,9,10)],
            [(7,5,14,14),(12,11,10,12)],[(10,10,13,13)]]
    parts=[]
    for x,z,width,h in shapes[i]:
        for d in (-1,1):
            part=spray(key,x,z,width,0,h,45*d)
            part["shade"]=False
            if key in ("woodrush","bank_sedge"):
                for face in part["faces"].values(): face["tintindex"]=0
            parts.append(part)
    return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","ambientocclusion":False,
            "textures":{"particle":"#"+key,key:"bushify:block/"+key},"elements":parts}

def foliage(key,half,i):
    if key in harvest.FLOWERS:
        from flowers import cluster,SHAPES,CROWNS
        parts=[p for x,z,w,h in SHAPES[i] for p in cluster(x,z,w,0,h,key)]
        textures={"particle":"#petals","petals":"bushify:block/stem_"+key}
        if key in CROWNS:textures["crown"]="bushify:block/crown_"+key
        return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","ambientocclusion":False,
                "textures":textures,"elements":parts}
    if key in TUFTS: return tuft(key,i)
    if key=="field_corn":
        tex="corn_tip" if half=="upper" else "corn_base"
        parts=[spray(tex,8,8,16,0,16,d) for d in (-45,45)]
        return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","ambientocclusion":False,
                "textures":{"particle":"#"+tex,tex:"bushify:block/"+tex},"elements":parts}
    top=half=="upper"
    conifer=key=="young_spruce"
    reed=key=="reed"
    if conifer or reed:
        tex=("pine" if conifer else "reed")+("_tip" if top else "_base")
        width=(14 if top else 20) if conifer else 16
        parts=[spray(tex,8,8,width,0,16,d) for d in (-45,45)]
        if conifer: parts.extend(spray(tex,8,8,width-2,0,16,0,axis) for axis in ("x","z"))
    elif key in BUSHES:
        # Two distinct branches meet at the root. Keep the low rose compact in both axes.
        size={"ground_rose":13,"woodland_rose":15,"blooming_rose":16,"hazel":17}[key]
        parts=[spray("shoot_"+key+str(1+(j+i)%2),8,8,size-j*2,0,size-j*2,angle)
               for j,angle in enumerate((45,-45))]
    else:
        bloom={"rhododendron":"pink","ivory_rhododendron":"ivory"}.get(key)
        parts=[spray(bloom if top and bloom else "twig",8,8,16,0,16,45),
               spray("twig2",8,8,16,0,16,-45)]
    refs={f["texture"][1:] for part in parts for f in part["faces"].values()}
    textures={t:"bushify:block/"+t for t in sorted(refs)}
    textures["particle"]="#"+sorted(refs)[-1]
    model={"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":textures,"elements":parts}
    if key in BUSHES:
        model["ambientocclusion"]=False
        textures["particle"]="#shoot_"+key+"1"
    return model

def add_plants(jar,put,languages):
    res="assets/bushify/"
    shoots=["shoot_"+key+n for key in BUSHES for n in ("1","2")]
    from flowers import CROWNS
    stems=["stem_"+key for key in harvest.FLOWERS]+["crown_"+key for key in CROWNS]
    for name in (*stems,*shoots,*EXOTICS,*harvest.FLOWERS,"field_wheat","rapeseed","corn_base","corn_tip","twig","twig2","rose","pink","ivory","reed_base","reed_tip","pine_base","pine_tip",
                 "woodrush","bank_sedge","wild_lupine","yellow_iris","feather_grass"):
        jar.writestr(res+"textures/block/"+name+".png",tile(name))
    jar.writestr(res+"textures/particle/firefly.png",tile("firefly"))
    put(res+"particles/firefly",{"textures":["bushify:firefly"]})
    for key,ru,en in [
        *((k,*v) for k,v in EXOTICS.items()),
        *((k,*v) for k,v in harvest.FLOWERS.items()),
        ("field_sunflower","Полевой подсолнечник","Field Sunflower"),
        ("field_wheat","Полевая пшеница","Field Wheat"),("field_corn","Полевая кукуруза","Field Corn"),
        ("rapeseed","Рапс","Rapeseed"),
        ("ground_rose","Низкий шиповник","Low Wild Rose"),("woodland_rose","Лесной шиповник","Woodland Rose"),
        ("blooming_rose","Цветущий шиповник","Blooming Wild Rose"),("hazel","Лещина","Hazel"),
        ("woodrush","Ожика лесная","Woodrush"),("bank_sedge","Прибрежная осока","Bank Sedge"),
        ("young_spruce","Молодая ель","Young Spruce"),("rhododendron","Розовый рододендрон","Pink Rhododendron"),
        ("ivory_rhododendron","Кремовый рододендрон","Ivory Rhododendron"),("reed","Камыш","Reed"),
        ("yellow_iris","Болотный ирис","Yellow Iris"),("wild_lupine","Дикий люпин","Wild Lupine"),
        ("feather_grass","Ковыль","Feather Grass")]:
        for code,title in [("ru_ru",ru),("en_us",en)]:
            languages[code]["block.bushify."+key]=title
        tall=key in ("field_sunflower","field_corn","rhododendron","ivory_rhododendron","young_spruce","reed")
        variants={}
        for half in (["lower","upper"] if tall else [""]):
            refs=[]
            if key=="field_sunflower":
                from flowers import WEIGHTS
                suffix="_top" if half=="upper" else "_bottom"
                names=["sunflower"+suffix+("_tuft"+str(i) if i else "") for i in range(len(WEIGHTS))]
                for i,name in enumerate(names):
                    refs.append({"model":("bushify" if i else "minecraft")+":block/"+name,"weight":WEIGHTS[i]})
            else:
                count=5 if key in TUFTS else 2 if key in BUSHES else 1
                for i in range(count):
                    name=key+("_"+half if half else "")+("_alt"+str(i) if i else "")
                    put(res+"models/block/"+name,foliage(key,half,i))
                    weight=(5,2,3,2,3)[i] if key in TUFTS else 1
                    refs.extend({"model":"bushify:block/"+name,"y":r,"weight":weight} for r in range(0,360,90))
            variants["half="+half if half else ""]=refs
        if key in ("feather_grass","red_oat_grass"):
            jar.writestr(res+"textures/block/wind_"+key+".png",tile("wind_"+key))
            variants={"wind=0":variants[""]}
            for i in range(3):
                put(res+"models/block/"+key+"_wind"+str(i),windswept(key,i))
            for n in range(4):
                variants["wind="+str(n+1)]=[{"model":"bushify:block/"+key+"_wind"+str(i),
                                           "y":n*90,"weight":weight} for i,weight in enumerate((5,3,2))]
        put(res+"blockstates/"+key,{"variants":variants})
        put(res+"models/item/"+key,plant_item(jar,key,{"parent":refs[0]["model"]}))
        cond=[{"condition":"minecraft:survives_explosion"}]
        if tall: cond.append({"condition":"minecraft:block_state_property","block":"bushify:"+key,"properties":{"half":"lower"}})
        if key in harvest.HARVEST:
            harvest.loot(put,key,cond)
            continue
        put("data/bushify/loot_table/blocks/"+key,{"type":"minecraft:block","pools":[{"rolls":1,
            "entries":[{"type":"minecraft:item","name":"bushify:"+key}],"conditions":cond}]})

    harvest.resources(jar,put,languages,tile)
