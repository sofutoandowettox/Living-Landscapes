"""World-seeded horizontal relief for two mutually exclusive density adapters."""
import json

def terrain_pack(jar,put):
    for tectonic in (True,False):
        build_relief(jar,put,tectonic)

def build_relief(jar,put,tectonic):
    pack="packs/living_landscapes/" if tectonic else "packs/inland_relief/"
    jar.writestr(pack+"pack.mcmeta",json.dumps({"pack":{"pack_format":48,
        "description":"Living Landscapes / "+("Tectonic" if tectonic else "Overworld")}}))
    root=pack+"data/bushify/"
    def op(name,a,b):
        return {"type":"minecraft:"+name,"argument1":a,"argument2":b}
    def mul(a,b):return op("mul",a,b)
    def add(a,b):return op("add",a,b)
    def curve(source,*points):
        return {"type":"minecraft:spline","spline":{"coordinate":source,
            "points":[{"location":p[0],"value":p[1],"derivative":p[2] if len(p)==3 else 0} for p in points]}}
    def noise(key,octave,weights):
        put(root+"worldgen/noise/"+key,{"firstOctave":octave,"amplitudes":weights})
        return {"type":"minecraft:noise","noise":"bushify:"+key,"xz_scale":1,"y_scale":0}
    # Outside NoiseChunk, vanilla flat_cache and cache_2d are pass-through markers.
    shared=("valley_axis","uplands","unincised","carved","valley")
    def density(key,expr):
        if key in shared:
            expr={"type":"bushify:point_memo","slot":shared.index(key),"input":expr}
        put(root+"worldgen/density_function/"+key,{"type":"minecraft:flat_cache",
            "argument":{"type":"minecraft:cache_2d","argument":expr}})
        return "bushify:"+key

    def shifted(key):
        return {"type":"minecraft:shifted_noise","noise":"minecraft:"+key,
            "shift_x":"minecraft:shift_x","shift_y":0,"shift_z":"minecraft:shift_z","xz_scale":.25,"y_scale":0}
    def climate(key):
        return "minecraft:overworld/"+key if tectonic else density(key,shifted(key))

    if tectonic:
        base="tectonic:terrain_spline/offset/continents"
        channel="tectonic:noise/continent/ridges_folded"
        inland=mul("tectonic:blend_alpha","tectonic:continent_selector")
    else:
        # Overworld offset is measured from Y=128, one unit per 128 blocks.
        base=density("above_sea",add(.50375,"minecraft:overworld/offset"))
        channel=density("river_distance",{"type":"minecraft:abs","argument":"minecraft:overworld/ridges"})
        inland=mul({"type":"minecraft:blend_alpha"},curve("minecraft:overworld/continents",(-.19,0),(-.08,1)))
    elevation=curve(base,(0,0),(.055,.90),(.115,1),(.38,.85),(.76,0))
    banks=curve(channel,(.048,0),(.18,1))
    land=density("land",mul(inland,mul(elevation,banks)))
    # All inputs to the river wrapper must be upstream of ridges, including the distance gate.
    # Preserve the sign and every zero of the main river signal.
    trunk=density("trunk",{"type":"minecraft:abs","argument":noise("gullies",-8,[1,.42,.18])})
    branch=density("branch",{"type":"minecraft:abs","argument":noise("tributary",-7,[1,.36,.15])})
    def tributaries(main,continents):
        return {"type":"minecraft:flat_cache","argument":{"type":"bushify:tributaries","horizontal":True,
            "main":main,"continents":continents,"trunk":"bushify:gullies","branch":"bushify:tributary"}}
    if tectonic:
        put(root+"lithostitched/worldgen_modifier/tributaries",{
            "type":"lithostitched:wrap_density_function","target_function":"tectonic:noise/continent/ridges",
            "wrapper_function":tributaries({"type":"lithostitched:wrapped_marker"},"tectonic:noise/raw_continents")})
    else:
        put(pack+"data/minecraft/worldgen/density_function/overworld/ridges",
            tributaries(shifted("ridge"),"minecraft:overworld/continents"))

    # A warped divide spans many local watersheds. High erosion opens the belt into plains.
    erosion="tectonic:noise/continent/erosion" if tectonic else "minecraft:overworld/erosion"
    district=density("district",noise("district",-9,[1,.35]))
    divide=density("divide",{"type":"minecraft:abs","argument":add(
        noise("divide",-10,[1,.44,.17]),mul(.23,district))})
    belt=curve(divide,(0,1),(.12,.94),(.38,.38),(.65,0))
    uplands=density("uplands",mul(belt,curve(erosion,(-.48,1),(-.08,.90),(.32,.43),(.63,.08))))
    cold=curve(climate("temperature"),(-.55,1),(.20,0))
    humid=curve(climate("vegetation"),(-.55,.18),(.05,.70),(.46,1))
    strength=density("ruggedness",add(.17,add(mul(.18,curve(district,(-.6,0),(.38,1))),mul(.72,uplands))))
    rolls=noise("rolls",-7,[1,.45,.16])
    folds=noise("folds",-6,[1,.32])
    # Side valleys taper out uphill and meet the trunk at the same floor height.
    feeder=add(mul(1.48,branch),mul(.42,trunk))
    axis=density("valley_axis",op("min",trunk,feeder))
    ridge=density("ridge",{"type":"minecraft:abs","argument":noise("watershed",-8,[1,.52,.18])})
    crest=curve(ridge,(0,.235),(.095,.21),(.31,.075),(.62,-.045))
    spur=curve(axis,(0,0),(.16,.33),(.42,1))
    # A continuous shoulder carries smaller crests. Cold ridges rise above wide valley floors.
    shoulder=mul(uplands,add(.16,mul(.06,cold)))
    hills=add(mul(add(crest,shoulder),spur),add(.018,add(mul(.17,rolls),mul(.032,folds))))
    wet=mul(add(.34,mul(.66,humid)),add(.38,mul(.62,uplands)))
    cut=curve(axis,(0,-.254),(.033,-.23),(.095,-.133),(.21,-.055),(.40,0))
    # Retain low ground near water. A strong hill can sustain a deeper incision.
    # Soft saturation retains ridge detail instead of clipping the tops to a plateau.
    raw=density("rise",mul(strength,hills))
    # A Hermite segment evaluates x - 0.66 x² with a single reference to the upstream graph.
    rise=density("unincised",curve(raw,(-1,-1,1),(0,0,1),(.5/.66,.25/.66)))
    headroom=density("headroom",add(base,rise))
    valley=density("valley",mul(wet,curve(headroom,(.018,0),(.09,.47),(.20,1))))
    carved=density("carved",add(rise,mul(valley,cut)))
    # Smooth shelves approximately seven blocks apart. Distort the contour
    # vertically and fade it out at the centre, rim and main river channel.
    contour=density("contour",add(add(base,carved),mul(.023,folds)))
    shelves=[]
    for k in range(-2,15):
        h=.055*k
        shelves.extend([(h-.017,.012),(h+.017,-.012)])
    band=curve(axis,(.028,0),(.089,1),(.24,.90),(.43,0))
    river=curve(channel,(.05,0),(.125,.92),(.21,.6),(.32,0))
    weight=op("max",river,mul(valley,band))
    terraces=density("terraces",mul(weight,curve(contour,*shelves)))
    # The two sides of one meandering axis form a pair of ranges with an open valley between.
    spine=density("range_axis",{"type":"minecraft:abs","argument":add(
        noise("ranges",-11,[1,.39,.16]),mul(.14,district))})
    profile=curve(spine,(0,-.17),(.047,-.14),(.115,.05),(.19,.28),(.27,.21),(.44,0))
    flanks=curve(erosion,(-.42,1),(.03,.89),(.48,.16),(.72,0))
    relief_scale=curve(base,(.025,0),(.115,.64),(.22,1),(.62,.85),(.90,0))
    spurs=curve(axis,(0,.38),(.08,.58),(.28,1))
    ranges=density("ranges",mul(profile,mul(flanks,mul(relief_scale,spurs))))
    lower=curve(base,(0,-.006),(.06,-.045),(.19,-.165),(.32,-.205))
    relief=op("max",lower,op("min",.54,add(ranges,add(carved,terraces))))
    if tectonic:
        # Keep shallow foothills buildable while retaining the high crests and valley floors.
        relief=density("ungraded",relief)
        relief=curve(relief,(-.205,-.205,1),(-.01,-.01,1),(0,0,.52),(.37,.37*(.52+1.25*.37),1.445),(.54,.54,.75))
    delta=density("living_relief",mul(land,relief))
    noise("glacier",-9,[1,.43,.12])
    noise("basins",-8,[1,.52,.21])
    noise("grain",-6,[1,.48,.21])
    base_offset={"type":"lithostitched:wrapped_marker"} if tectonic else "minecraft:overworld/offset"
    profile={
        "type":"bushify:geography","horizontal":True,"surface":add(base_offset,delta),
        "spine":spine,"uplands":uplands,"trunk":"bushify:gullies","branch":branch,
        "continents":"tectonic:noise/raw_continents" if tectonic else "minecraft:overworld/continents",
        "river":channel,"temperature":"minecraft:overworld/temperature" if tectonic else "bushify:temperature",
        "blend":inland,"glacier":"bushify:glacier","basins":"bushify:basins","grain":"bushify:grain"}
    # Aquifer surface probes outside the flat grid scan many Y values at one X/Z.
    geography={"type":"minecraft:flat_cache","argument":{"type":"minecraft:cache_2d","argument":profile}}
    if not tectonic:
        gradient={"type":"minecraft:y_clamped_gradient","from_y":-64,"to_y":320,"from_value":1.5,"to_value":-1.5}
        put(pack+"data/minecraft/worldgen/density_function/overworld/depth",add(gradient,geography))
        return
    put(root+"lithostitched/worldgen_modifier/living_landscapes",{
        "type":"lithostitched:wrap_density_function",
        "target_function":"tectonic:terrain_spline/offset/final","wrapper_function":geography})
