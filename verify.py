"""Run after build.py with the 1.21.1 Prism client installed."""
from pathlib import Path
import os,json,zipfile,tomllib,hashlib
from plants import tile
import harvest

lib = Path(os.environ["APPDATA"])/"PrismLauncher/libraries/net/minecraft/client"
tall = {"field_sunflower","field_corn","reed","young_spruce","rhododendron","ivory_rhododendron"}
plants = {"heliconia","bromeliad","red_oat_grass","savanna_aloe"} | tall | set(harvest.FLOWERS) | {"field_wheat","rapeseed","wild_lupine","feather_grass","yellow_iris","hazel","royal_fern","hanging_bough","bank_sedge","woodrush","ground_rose","woodland_rose","blooming_rose"}
assets="assets/bushify/"
with zipfile.ZipFile("build/bushify-3.2.0-alpha.8.jar") as mod, zipfile.ZipFile(next(lib.glob("1.21.1-*/*-extra.jar"))) as mc:
    assert not mod.testzip()
    assert mod.read("icon.png")==Path("icon.png").read_bytes()
    assert not any("bushifyqa" in path.lower() for path in mod.namelist())
    meta=tomllib.loads(mod.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
    assert (meta["modId"],meta["version"])==("bushify","3.2.0-alpha.8")
    assert meta["displayName"]=="Living Landscapes"
    files={p:json.loads(mod.read(p)) for p in mod.namelist() if p.endswith(".json")}
    assert "data/bushify/neoforge/biome_modifier/caverns.json" not in files
    for lang in ("en_us","ru_ru"):
        assert files[assets+"lang/"+lang+".json"]["itemGroup.bushify"]=="Living Landscapes"
    carver=files["data/bushify/worldgen/configured_carver/karst.json"]
    assert carver["config"]["y"]=={"absolute":-28} and set(carver["config"]["replaceable"])=={
        "minecraft:"+s for s in ("stone","deepslate","andesite","granite","diorite","tuff",
                                  "deepslate_iron_ore","raw_iron_block","copper_ore","raw_copper_block")}
    assert files["data/bushify/neoforge/biome_modifier/karst.json"]["carvers"]=="bushify:karst"
    deps=tomllib.loads(mod.read("META-INF/neoforge.mods.toml").decode())["dependencies"]["bushify"]
    assert {d["modId"] for d in deps if d["type"]=="required"}=={"minecraft","neoforge"}
    for k,obj in files.items():
        if k.startswith("data/"):
            assert not any(ns+":" in json.dumps(obj) for ns in ("corn_delight","farmersdelight","tectonic","lithostitched")),k
    stands=[v for k,v in files.items() if "/worldgen/placed_feature/stands/" in k]
    assert len(stands)==8
    for v in stands:
        original=v["placement"][0]["original"].split(":")[1]
        assert json.loads(mc.read("data/minecraft/worldgen/placed_feature/"+original+".json"))["feature"]==v["feature"]
    road="data/bushify/neoforge/biome_modifier/village_roads.json"
    assert files[road]["biomes"]=="#minecraft:is_overworld"
    assert files[road.replace("village_roads","wild_paths")]["biomes"]=="#bushify:surface_landscapes"
    assert files[road.replace("village_roads","relief")]["biomes"]=="#bushify:landscapes"
    assert len({tile("leaf_litter"+s) for s in ("","_1","_2","_3")})==4
    assert files[road]["step"]=="top_layer_modification"
    assert "bushify/VillageRoads.class" in mod.namelist()
    assert "bushify/RoadPlanner.class" in mod.namelist()
    pack="packs/living_landscapes/data/bushify/"
    wrap=files[pack+"lithostitched/worldgen_modifier/living_landscapes.json"]
    assert wrap["target_function"]=="tectonic:terrain_spline/offset/final"
    def profile(wrapper):
        assert wrapper["type"]=="minecraft:flat_cache"
        column=wrapper["argument"]
        assert column["type"]=="minecraft:cache_2d" and column["argument"]["type"]=="bushify:geography"
        assert column["argument"]["horizontal"]
        return column["argument"]
    assert profile(wrap["wrapper_function"])["surface"]["argument1"]=={"type":"lithostitched:wrapped_marker"}
    assert not any(k.startswith("data/tectonic/") or "/noise_settings/" in k for k in files)
    assert json.loads(mod.read("packs/living_landscapes/pack.mcmeta"))["pack"]["pack_format"]==48
    for key in ["valley_axis","terraces","carved","contour","headroom","valley","living_relief"]:
        assert pack+"worldgen/density_function/"+key+".json" in files
    assert "bushify/Cascade.class" in mod.namelist()
    def check_terrain(obj):
        if isinstance(obj,dict):
            if obj.get("type")=="minecraft:noise":
                ns,key=obj["noise"].split(":")
                assert ns=="bushify" and pack+"worldgen/noise/"+key+".json" in files
                assert obj["y_scale"]==0
            if obj.get("type")=="minecraft:spline":
                pts=obj["spline"]["points"]
                assert all(a["location"]<b["location"] for a,b in zip(pts,pts[1:]))
            for name,val in obj.items():
                if name in {"bushify:tributaries":("trunk","branch"),"bushify:geography":("glacier","basins","grain","trunk")}.get(obj.get("type"),()):
                    assert pack+"worldgen/noise/"+val.split(":")[1]+".json" in files
                elif name not in ("type","noise"):check_terrain(val)
        elif isinstance(obj,list):
            for val in obj:check_terrain(val)
        elif isinstance(obj,str) and obj.startswith("bushify:"):
            assert pack+"worldgen/density_function/"+obj.split(":")[1]+".json" in files
    for k,obj in files.items():
        if k.startswith(pack):check_terrain(obj)
        if k.startswith(pack+"worldgen/density_function/"):
            assert obj["type"]=="minecraft:flat_cache"
    pack="packs/inland_relief/data/bushify/"
    depth="data/minecraft/worldgen/density_function/overworld/depth.json"
    inland=files["packs/inland_relief/"+depth]
    vanilla=json.loads(mc.read(depth))
    assert inland["argument1"]==vanilla["argument1"]
    assert profile(inland["argument2"])["surface"]["argument1"]==vanilla["argument2"]
    for fn in (inland["argument2"],wrap["wrapper_function"]):
        g=profile(fn)
        assert g["surface"]["argument2"]=="bushify:living_relief"
        assert g["trunk"]=="bushify:gullies"
        for field in ("spine","uplands","branch","glacier","basins","grain"):
            assert g[field]=="bushify:"+("range_axis" if field=="spine" else field)
    assert "bushify/Geography.class" in mod.namelist()
    assert "bushify/PointCache.class" in mod.namelist()
    assert "bushify/EarthAtlas.class" in mod.namelist()
    atlas=mod.read("bushify/earth.bin")
    assert len(atlas)==48*65536 and len({atlas[i:i+65536] for i in range(0,len(atlas),65536)})==48
    assert hashlib.sha256(atlas).hexdigest()=="a4e9cf171a2440781924179cf777cd1bd3d9d054281965ef6cea7bf91a6efbe7"
    assert mod.read("META-INF/EARTH-NOTICE.txt")==Path("EARTH-NOTICE.txt").read_bytes()
    assert "bushify/Shore.class" in mod.namelist()
    assert "bushify/Atmosphere.class" in mod.namelist()
    assert "bushify/mixin/BCLibFogMixin.class" in mod.namelist()
    assert files["bushify.client.mixins.json"]["client"]==["BCLibFogMixin"]
    for k,obj in files.items():
        if k.startswith("packs/inland_relief/"):
            assert "tectonic:" not in json.dumps(obj)
            check_terrain(obj)
    router=json.loads(mc.read("data/minecraft/worldgen/noise_settings/overworld.json"))["noise_router"]
    for key in ["temperature","vegetation"]:
        assert files[pack+"worldgen/density_function/"+key+".json"]["argument"]["argument"]==router[key]
    rivers=files["packs/living_landscapes/data/bushify/lithostitched/worldgen_modifier/tributaries.json"]
    assert rivers["target_function"]=="tectonic:noise/continent/ridges"
    assert rivers["wrapper_function"]["argument"]["main"]=={"type":"lithostitched:wrapped_marker"}
    assert rivers["wrapper_function"]["argument"]["continents"]=="tectonic:noise/raw_continents"
    path=depth.replace("/depth.json","/ridges.json")
    ridges=files["packs/inland_relief/"+path]["argument"]
    assert ridges["main"]==json.loads(mc.read(path))["argument"]
    assert "bushify/Tributaries.class" in mod.namelist()
    assert ridges["continents"]=="minecraft:overworld/continents"
    for channel in (ridges,rivers["wrapper_function"]["argument"]):
        assert channel["type"]=="bushify:tributaries"
        assert channel["horizontal"]
        assert (channel["trunk"],channel["branch"])==("bushify:gullies","bushify:tributary")
    for prefix in ["packs/living_landscapes/","packs/inland_relief/"]:
        for i,key in enumerate(["valley_axis","uplands","unincised","carved","valley"]):
            node=files[prefix+"data/bushify/worldgen/density_function/"+key+".json"]["argument"]["argument"]
            assert node["type"]=="bushify:point_memo" and node["slot"]==i
        for key in ["trunk","branch","divide","uplands","ruggedness","living_relief","ranges"]:
            assert prefix+"data/bushify/worldgen/density_function/"+key+".json" in files
        assert not any(k.startswith(prefix) and any(t in k for t in ("/biome/","/structure_set/","/world_preset/")) for k in files)
    assert "bushify/Downs.class" in mod.namelist()
    assert "bushify/Farmstead.class" in mod.namelist()
    downs=files["data/bushify/tags/worldgen/biome/english_downs.json"]["values"]
    assert len(downs)==8 and all(isinstance(v,str) or not v["required"] for v in downs)
    greens=files["data/c/tags/item/foods/leafy_green.json"]
    assert greens["replace"] is False and "bushify:rapeseed_greens" in greens["values"]
    cuts=[v for k,v in files.items() if k.startswith("packs/farmersdelight/data/bushify/recipe/cutting/")]
    assert len(cuts)==6
    for recipe in cuts:
        assert recipe["type"]=="farmersdelight:cutting"
        assert {"tag":"c:tools/knife"} in recipe["tool"]
        ingredient=recipe["ingredients"][0]["item"].split(":")[1]
        assert ingredient in plants
        item=recipe["result"][0]["item"]
        if ingredient in {"reed","feather_grass"}:
            assert item=={"id":"farmersdelight:straw","count":1}
        else:
            assert "assets/minecraft/models/item/"+item["id"].split(":")[1]+".json" in mc.namelist()
    from regional import REGIONS
    root="data/bushify/tags/worldgen/biome/"
    tags=files[root+"regional.json"]["values"]
    assert set(tags)=={"#bushify:region/"+k for k in REGIONS}
    assert "#bushify:regional" in files[root+"habitats.json"]["values"]
    assert "#bushify:regional" in files[root+"landscapes.json"]["values"]
    seen=set()
    for key in REGIONS:
        for entry in files[root+"region/"+key+".json"]["values"]:
            if isinstance(entry,str):
                assert entry.startswith("minecraft:") and "data/minecraft/worldgen/biome/"+entry.split(":")[1]+".json" in mc.namelist()
                name=entry
            else:
                assert entry["required"] is False
                name=entry["id"]
            assert name not in seen,name
            seen.add(name)
    print("Regional profiles:",len(tags),"unique biome IDs:",len(seen))
    for key in ["rotten_stump","leaf_litter","bark_moss","root_ball"]:
        variants=files[assets+"blockstates/"+key+".json"]["variants"]
        assert len(variants)==(4 if key=="bark_moss" else 1)
        for entries in variants.values():
            for e in entries:
                model=files[assets+"models/"+e["model"].split(":")[1]+".json"]
                for t in model["textures"].values():
                    if t.startswith("bushify:"):
                        assert key=="rotten_stump" or (key in ("leaf_litter","bark_moss") and model["render_type"]=="minecraft:cutout")
                        assert mod.read(assets+"textures/"+t.split(":")[1]+".png")==tile(t.split("/")[-1])
                    elif not t.startswith("#"):assert "assets/minecraft/textures/"+t.split(":")[1]+".png" in mc.namelist()
                for part in model["elements"]:
                    if key=="bark_moss":
                        assert len(model["elements"])==1 and set(part["faces"])=={"north"}
                        assert part["from"][2]==part["to"][2] and 15.9<part["to"][2]<16
                    else:assert all(0<=a<b<=16 for a,b in zip(part["from"],part["to"]))
                    assert all(f["texture"][1:] in model["textures"] for f in part["faces"].values())
        assert files[assets+"models/item/"+key+".json"]["parent"]==("minecraft:item/generated" if key=="bark_moss" else "bushify:block/"+key)
        assert files["data/bushify/loot_table/blocks/"+key+".json"]["pools"][0]["entries"][0]["name"]==("minecraft:rooted_dirt" if key=="root_ball" else "bushify:"+key)
        for lang in ["ru_ru","en_us"]: assert files[assets+"lang/"+lang+".json"]["block.bushify."+key]
    for id in sorted(plants):
        for lang in ["ru_ru","en_us"]:
            assert files[assets+"lang/"+lang+".json"]["block.bushify."+id]
        variants=files[assets+"blockstates/"+id+".json"]["variants"]
        grass=id in ("feather_grass","red_oat_grass")
        assert set(variants)==({"wind="+str(n) for n in range(5)} if grass else {"half=upper","half=lower"} if id in tall else {""})
        refs=set()
        for state,models in variants.items():
            if grass and state!="wind=0":
                assert len(models)==3 and {v["y"] for v in models}=={90*(int(state[-1])-1)}
            else:
                assert id=="field_sunflower" or {v["y"] for v in models}=={0,90,180,270}
            refs.update(v["model"] for v in models)
        item=files[assets+"models/item/"+id+".json"]
        assert item["loader"]=="neoforge:separate_transforms" and item["base"]["parent"] in refs
        gui=item["perspectives"]["gui"]
        ns,path=gui["textures"]["sprite"].split(":")
        assert len(gui["elements"])==1 and "south" in gui["elements"][0]["faces"]
        assert f"assets/{ns}/textures/{path}.png" in (mod if ns=="bushify" else mc).namelist()
        for ref in refs:
            if id=="field_sunflower": continue
            model=files[assets+"models/"+ref.split(":")[1]+".json"]
            if id in ("hazel","ground_rose","woodland_rose","blooming_rose"):
                assert not model["ambientocclusion"]
                assert gui["textures"]["sprite"]=="bushify:item/"+id
                assert {"shoot_"+id+"1","shoot_"+id+"2"} <= model["textures"].keys()
                assert len(model["elements"])==2 and all("rotation" in p for p in model["elements"])
                assert {p["rotation"]["angle"] for p in model["elements"][:2]}=={-45,45}
                assert all(("tintindex" in face)==face["texture"].startswith("#twig")
                           for part in model["elements"] for face in part["faces"].values())
            if id in harvest.FLOWERS:
                assert any("up" in p["faces"] for p in model["elements"])
            for tex in model.get("textures",{}).values():
                if tex.startswith("#"):
                    assert tex[1:] in model["textures"]
                    continue
                ns,path=tex.split(":")
                file=f"assets/{ns}/textures/{path}.png"
                if ns=="minecraft":
                    assert file in mc.namelist()
                else:
                    assert mod.read(file)==tile(path.split("/")[-1])
            for part in model.get("elements",[]):
                assert all(-16<=a<=b<=32 for a,b in zip(part["from"],part["to"]))
                # Every Bushify plant is built from open sprays rather than leaf cuboids.
                assert sum(a<b for a,b in zip(part["from"],part["to"]))==2
                assert len(part["faces"])==2
                assert all(face["texture"][1:] in model["textures"] for face in part["faces"].values())
        pool=files["data/bushify/loot_table/blocks/"+id+".json"]["pools"][0]
        if id=="field_corn":
            assert pool["entries"][0]["name"]=="bushify:field_corn"
            pool=files["packs/corn_delight/data/bushify/loot_table/blocks/field_corn.json"]["pools"][0]
        assert pool["entries"][0]["name"]==harvest.HARVEST.get(id,("bushify:"+id,))[0]
        if id in tall:
            assert pool["conditions"][-1]["properties"]["half"]=="lower"
    assert mod.read(assets+"textures/particle/firefly.png")==tile("firefly")
    assert files[assets+"particles/firefly.json"]["textures"]==["bushify:firefly"]
    for group in ("wetlands","meadows","drylands","countryside"):
        for value in files["data/bushify/tags/worldgen/biome/"+group+".json"]["values"]:
            if isinstance(value,str) and value.startswith("#"): continue
            if isinstance(value,str):
                assert "data/minecraft/worldgen/biome/"+value.split(":")[1]+".json" in mc.namelist()
            else:
                assert value["required"] is False
    from flowers import SMALL,TALL,HEADS
    for category,ids in [("small",SMALL),("tall",TALL)]:
        actual=json.loads(mc.read("data/minecraft/tags/block/"+category+"_flowers.json"))["values"]
        assert set(actual)=={"minecraft:"+k for k in ids}
        for id in ids:
            variants=json.loads(mc.read("assets/minecraft/blockstates/"+id+".json"))["variants"]
            for v in variants.values():
                path="assets/minecraft/models/"+v["model"].split(":")[-1]+".json"
                model=files[path]
                assert len(model["elements"])>=6
                for tex in model.get("textures",{}).values():
                    if not tex.startswith("#"):
                        ns,path=tex.split(":")
                        assert f"assets/{ns}/textures/{path}.png" in (mod if ns=="bushify" else mc).namelist()
    assert len([p for p in files if p.startswith("assets/minecraft/models/")])==len(SMALL)+2*len(TALL)
    for name in SMALL+TALL:
        variants=files["assets/minecraft/blockstates/"+name+".json"]["variants"]
        for refs in variants.values():
            assert len(refs)==5
            for ref in refs:
                ns,path=ref["model"].split(":")
                elements=files[f"assets/{ns}/models/{path}.json"]["elements"]
                if name in SMALL:
                    planes=[p for p in elements if "rotation" in p]
                    assert len(planes)%2==0 and all({a["rotation"]["angle"],b["rotation"]["angle"]}=={-45,45}
                        for a,b in zip(planes[::2],planes[1::2]))
                    if name in HEADS:assert sum("up" in p["faces"] for p in elements)==len(planes)//2
    print("Verified vanilla flower models for",len(SMALL)+len(TALL),"species")
    from botanica import HERBS,ROCKS
    minerals=files["data/minecraft/tags/block/mineable/pickaxe.json"]["values"]
    assert len(set(minerals))==len(ROCKS)*5
    for key in list(HERBS)+[s.split(":")[1] for s in minerals]:
        for lang in ("en_us","ru_ru"):assert files[assets+"lang/"+lang+".json"]["block.bushify."+key]
        assert "data/bushify/loot_table/blocks/"+key+".json" in files
        assert assets+"models/item/"+key+".json" in files
        states=files[assets+"blockstates/"+key+".json"]["variants"]
        if key.endswith("_stairs"):assert len(states)==40
        if key in HERBS:assert len(states[""])==3
        for value in states.values():
            for ref in value if isinstance(value,list) else [value]:
                assert assets+"models/"+ref["model"].split(":")[1]+".json" in files
    print("Release checks passed:",len(files),"JSON files,",len(plants)+len(HERBS),"plants")
