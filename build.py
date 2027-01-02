from pathlib import Path
import os, subprocess, json, zipfile, sys

root = Path(__file__).resolve().parent
os.chdir(root)
lib = Path(os.environ["APPDATA"])/"PrismLauncher/libraries"
patterns = ["net/fabricmc/sponge-mixin/*/*.jar","org/apache/maven/maven-artifact/3.8.5/*.jar","net/neoforged/mergetool/2.0.3/*-api.jar","net/minecraft/client/1.21.1-*/*-srg.jar",
            "net/neoforged/neoforge/21.1.267/*-universal.jar",
            "net/neoforged/fancymodloader/loader/4.0.45/*.jar",
            "net/neoforged/bus/8.0.5/*.jar", "com/mojang/datafixerupper/8.0.16/*.jar",
            "com/mojang/brigadier/*/*.jar","com/google/guava/guava/*/*.jar",
            "it/unimi/dsi/fastutil/8.5.12/*.jar","com/mojang/authlib/*/*.jar"]
cp = os.pathsep.join(str(p) for pattern in patterns for p in lib.glob(pattern))
qa = "--qa" in sys.argv
if qa: cp+=os.pathsep+"build/bushify-3.2.0-alpha.8.jar"
folder = Path("qa" if qa else "src")
classes = Path("build")/("connector-probe" if qa else folder.name)
classes.mkdir(exist_ok=True, parents=True)
subprocess.run(["javac","-encoding","UTF-8","--release","21","-proc:none","-cp",cp,
                "-d",str(classes),*map(str,[folder/"ConnectorProbe.java"] if qa else folder.glob("*.java"))],check=True)
name = "bushifyqa" if qa else "bushify"
target = Path("build")/(name+"-3.2.0-alpha.8.jar")
def put(path, obj):
    jar.writestr(path+".json", json.dumps(obj,ensure_ascii=False,indent=2))

def assets():
    data = "data/bushify/"
    res = "assets/bushify/"
    languages = {"ru_ru":{}, "en_us":{}}
    put(data+"worldgen/configured_carver/karst",{"type":"bushify:karst","config":{
        "probability":1.0,"y":{"absolute":-28},"yScale":1.0,"lava_level":{"absolute":-54},
        "replaceable":["minecraft:"+stone for stone in ("stone","deepslate","andesite","granite","diorite","tuff",
            # Vanilla noise veins exist before carvers. Leaving their cores behind suspends them in air.
            "deepslate_iron_ore","raw_iron_block","copper_ore","raw_copper_block")]}})
    put(data+"neoforge/biome_modifier/karst",{"type":"neoforge:add_carvers",
        "biomes":"#minecraft:is_overworld","carvers":"bushify:karst","step":"air"})
    from botanica import resources as cave_resources
    cave_resources(jar,put,languages)
    from regional import regional_tags
    regional_tags(put)
    from forest_floor import resources
    resources(jar,put,languages)
    from living import terrain_pack
    terrain_pack(jar,put)
    from countryside import landscape
    landscape(put)
    for tree in ["trees_birch_and_oak","trees_birch","trees_flower_forest","birch_tall",
                 "trees_taiga","trees_old_growth_pine_taiga","trees_old_growth_spruce_taiga","trees_grove"]:
        configured="birch_bees_0002" if tree=="trees_birch" else tree
        put(data+"worldgen/placed_feature/stands/"+tree,{"feature":"minecraft:"+configured,
            "placement":[{"type":"bushify:canopy","original":"minecraft:"+tree}]})
        put(data+"neoforge/biome_modifier/stands/"+tree,{"type":"bushify:forest",
            "replacement":"bushify:stands/"+tree})
    put("data/c/tags/item/foods/leafy_green",{"replace":False,"values":["bushify:rapeseed_greens"]})
    for pack in ["farmersdelight","corn_delight"]:
        jar.writestr("packs/"+pack+"/pack.mcmeta",json.dumps({"pack":{"pack_format":48,"description":"Living Landscapes / "+pack}}))
    for plant,output in {"reed":"farmersdelight:straw","feather_grass":"farmersdelight:straw",
                         "harebell":"minecraft:blue_dye","buttercup":"minecraft:yellow_dye",
                         "wild_lupine":"minecraft:purple_dye","red_clover":"minecraft:pink_dye"}.items():
        put("packs/farmersdelight/"+data+"recipe/cutting/"+plant,{"type":"farmersdelight:cutting",
            "ingredients":[{"item":"bushify:"+plant}],
            "tool":[{"type":"farmersdelight:item_ability","action":"knife_dig"},{"tag":"c:tools/knife"}],
            "result":[{"item":{"id":output,"count":1 if output.endswith(":straw") else 2}}]})
    # Xaero skips double plants unless they are flowers. Only tag flowering field forms.
    put("data/minecraft/tags/block/flowers",{"replace":False,"values":[
        "bushify:field_sunflower","bushify:field_corn"]})
    from plants import add_plants
    add_plants(jar, put, languages)
    from flowers import flowers
    flowers(put)
    from woodland import decorate
    decorate(jar,put,languages)
    for lang,values in languages.items():
        values["itemGroup.bushify"]="Living Landscapes"
        put(res+"lang/"+lang,values)
    put(data+"tags/worldgen/biome/woodlands",{"values":["#minecraft:is_forest","#minecraft:is_taiga",
        "minecraft:grove","minecraft:river",*({"id":s,"required":False} for s in [
        "natures_spirit:taiga_river","natures_spirit:alpine_river","natures_spirit:fir_forest",
        "natures_spirit:redwood_forest","regions_unexplored:old_growth_forest",
        "regions_unexplored:boreal_taiga","regions_unexplored:deciduous_forest"])]})
    put(data+"worldgen/configured_feature/thicket",{"type":"bushify:thicket","config":{}})
    put(data+"worldgen/placed_feature/thicket",{"feature":"bushify:thicket","placement":[
        {"type":"minecraft:count","count":2},{"type":"minecraft:in_square"},
        {"type":"minecraft:heightmap","heightmap":"MOTION_BLOCKING_NO_LEAVES"},{"type":"minecraft:biome"}]})
    put(data+"neoforge/biome_modifier/thicket",{"type":"neoforge:add_features",
        "biomes":"#bushify:woodlands","features":"bushify:thicket","step":"vegetal_decoration"})

with zipfile.ZipFile(target,"w",zipfile.ZIP_DEFLATED) as jar:
    for f in classes.rglob("*.class"): jar.write(f,f.relative_to(classes).as_posix())
    meta=f"""modLoader="javafml"
loaderVersion="[4,)"
license="All Rights Reserved (mod code). Copernicus GLO-30 terms for relief data, see META-INF/EARTH-NOTICE.txt"
[[mods]]
modId="{name}"
version="3.2.0-alpha.8"
displayName="{'Living Landscapes QA' if qa else 'Living Landscapes'}"
logoFile="icon.png"
description="Forests of different ages, wildflower clearings, mountain streams and rolling farmland. Formerly Bushify."
[[dependencies.{name}]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
[[dependencies.{name}]]
modId="neoforge"
type="required"
versionRange="[21.1.219,21.2)"
[[dependencies.{name}]]
modId="farmersdelight"
type="optional"
versionRange="[1.3.4,)"
ordering="AFTER"
side="BOTH"
[[dependencies.{name}]]
modId="corn_delight"
type="optional"
versionRange="[1.2.10,)"
ordering="AFTER"
side="BOTH"
"""
    if qa: meta=meta.split("[[dependencies.bushifyqa]]\nmodId=\"farmersdelight\"")[0]
    else:
        meta+='[[mixins]]\nconfig="bushify.client.mixins.json"\n'
        put("bushify.client.mixins",{"required":False,"minVersion":"0.8","package":"bushify.mixin",
            "compatibilityLevel":"JAVA_21","client":["BCLibFogMixin"]})
    jar.writestr("META-INF/neoforge.mods.toml",meta)
    jar.write("icon.png","icon.png")
    if not qa:
        jar.write("earth.bin","bushify/earth.bin")
        jar.write("EARTH-NOTICE.txt","META-INF/EARTH-NOTICE.txt")
        assets()
print(target)
