"""Build the client companion against the installed Homestead mods."""
import os, json, zipfile, subprocess, shutil
from pathlib import Path
os.chdir(Path(__file__).resolve().parent.parent)
prism=Path(os.environ["APPDATA"])/"PrismLauncher"
mods=Path(os.environ.get("WINDWAVES_MODS",prism/"instances/Homestead NeoForge/minecraft/mods"))
out=Path("build/windwaves")
out.mkdir(parents=True,exist_ok=True)
sodium=out/"sodium.jar"
with zipfile.ZipFile(mods/"sodium-neoforge-0.8.15+mc1.21.1.jar") as z:
    sodium.write_bytes(z.read(next(n for n in z.namelist() if "net.caffeinemc.sodium-" in n)))
with zipfile.ZipFile(sodium) as z:
    material=z.read("assets/sodium/shaders/include/chunk_material.glsl")
    assert b"ALPHA_CUTOFF_OFFSET = 1u" in material and b"& 3u" in material
    assert b"vec3 position = _vert_position + translation;" in z.read("assets/sodium/shaders/blocks/block_layer_opaque.vsh")
cp=[sodium,next(mods.glob("connector-*.jar")),next(mods.glob("immersive-winds-*.jar")),next(mods.glob("iris-*.jar"))]
for pattern in ["net/fabricmc/sponge-mixin/*/*.jar","net/minecraft/client/1.21.1-*/*-srg.jar",
                "net/neoforged/neoforge/21.1.267/*-universal.jar","com/mojang/datafixerupper/8.0.16/*.jar",
                "com/mojang/brigadier/*/*.jar","org/joml/joml/*/*.jar","com/google/guava/guava/*/*.jar"]:
    cp.extend((prism/"libraries").glob(pattern))
# Check material round trips and the shared edge when the upper half wraps into a new section.
for base in range(16):
    for half in (0,1):
        for material in range(8):
            local=(base+half)%16
            bits=(5<<5)|(((local-half)&3)<<3)|material
            assert bits&7==material and bits>>5==5
            for vertex in (0,1):
                y=(local+vertex-((bits>>3)&3)+0.5)%4-0.5
                assert y==half+vertex
classes=out/"classes"
if classes.exists():shutil.rmtree(classes)
subprocess.run(["javac","--release","21","-proc:none","-cp",os.pathsep.join(map(str,cp)),
                "-d",str(classes),*map(str,Path("winds").glob("*.java"))],check=True)
jar=out/"windwaves-1.0.0.jar"
with zipfile.ZipFile(jar,"w",zipfile.ZIP_DEFLATED) as z:
    for f in classes.rglob("*.class"):z.write(f,f.relative_to(classes))
    z.write("winds/neoforge.mods.toml","META-INF/neoforge.mods.toml")
    z.writestr("windwaves.mixins.json",json.dumps(dict(required=True,minVersion="0.8",package="windwaves.mixin",
        compatibilityLevel="JAVA_21",client=["MarkPlants","ShaderSource","WindUniforms"],injectors=dict(defaultRequire=1))))
print(jar)
