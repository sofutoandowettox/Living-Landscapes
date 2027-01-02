"""Rebuild the packaged atlas manually. Requires Pillow and NumPy, never runs at game startup."""
import hashlib
import math
from pathlib import Path
from urllib.request import urlopen
import numpy as np
from PIL import Image

root=Path(__file__).resolve().parent
cache=root/"build/earth"
# Centres in degrees north and east, ordered England / North Karelia / Swiss Alps / Norway / Altai / Scotland
# / Patagonia / New Zealand / Japan / Kansas / Serengeti / Tuscany. Negative latitudes are south of the equator.
areas=[
("N51_00_W002",[(51.885,-1.827),(51.788,-1.817),(51.53,-1.56),(51.333,-1.73)]),
("N63_00_E029",[(63.135,29.8),(63.18,29.55),(63.30,29.26),(63.05,29.87)]),
("N46_00_E007",[(46.57,7.912),(46.18,7.6),(46.48,7.69),(46.055,7.83)]),
("N62_00_E007",[(62.105,7.117),(62.29,7.11),(62.27,7.225),(62.267,7.37)]),
("N49_00_E086",[(49.825,86.55),(49.94,86.155),(49.71,86.38),(49.90,86.81)]),
("N56_00_W005",[(56.65,-4.90),(56.77,-4.755),(56.51,-4.45),(56.89,-4.5)]),
("S50_00_W073",[(-49.32,-72.93),(-49.17,-72.85),(-49.415,-72.56),(-49.71,-72.927)]),
("S44_00_E170",[(-43.64,170.16),(-43.53,170.29),(-43.39,170.64),(-43.76,170.32)]),
("N34_00_E135",[(34.165,135.88),(34.24,135.63),(34.075,135.74),(34.30,135.932)]),
("N38_00_W097",[(38.435,-96.57),(38.72,-96.59),(38.26,-96.72),(38.83,-96.37)]),
("S03_00_E034",[(-2.44,34.82),(-2.26,34.71),(-2.55,34.58),(-2.15,34.93)]),
("N43_00_E011",[(43.08,11.63),(43.24,11.55),(43.37,11.41),(43.16,11.78)])]
digests=[
    "231d2f57870274d62ab2ca523439462b83a789b4efa860c30b8bbc97f9323864",
    "bb32b2bdef6367842159ef74f015f13be88f17316aee5921ce3682216ed4a79b",
    "426e3d1492d94e4f23d444843f852ff5be675da5c4c14e661b5642006864047d",
    "b38ade86ae00078b2316ab0712782f86331a96d5ca134689983def7fd9187340",
    "17c48e048c2db14feebe90b877d5c53f5d4d7060324455a3d3402655dca8e6c1",
    "817329b8ee1eddbc269c716e3df57c231aa0d4013b5577d33c41c7125163059d",
    "1a2fc644fdc9ac7fd4a4e4c4e3d7899680839eb05d4e2cae1cb621aa7f418933",
    "63e80d603aa1ae5e5b63f700a899f9a2778cf284bba3ba319a91928ea8a64eb4",
    "c1d9053c534496b8de0f595d977c090c9a9d03ea62ad1e38c4d55ac51d9e298d",
    "d63c75b657ede294dd05879d49a6f8af7c5ca2a458908f634a3d43354f21e3a5",
    "f6d729c92523f1c0868ab5559fc7fcc6ccf01e3fb721be16eb71dc6bf6b854a5",
    "40c9f102b9a5731777456a78b5f5a8fc1c1b0f90421eaf625a3f3070d2ca4f98",
]

def source(area,digest):
    name=f"Copernicus_DSM_COG_10_{area}_00_DEM"
    f=cache/(area+".tif")
    if not f.exists():
        with urlopen(f"https://copernicus-dem-30m.s3.amazonaws.com/{name}/{name}.tif",timeout=180) as r:
            raw=r.read(64000001)
        if hashlib.sha256(raw).hexdigest()!=digest:raise ValueError(f"Unverified tile {area}")
        f.write_bytes(raw)
    if hashlib.sha256(f.read_bytes()).hexdigest()!=digest:raise ValueError(f"Changed tile {area}")
    return Image.open(f)

def sample(t,lat,lon,region):
    # GLO-30 is point registered. Convert the 10 km window to local angular spans.
    ox,oy=t.tag_v2[33922][3:5]
    dx,dy=t.tag_v2[33550][:2]
    # Check the hemisphere and tile before cropping the source.
    assert ox<=lon<ox+1 and oy-1<lat<=oy
    sx=5000/(111195*math.cos(math.radians(lat))*dx)
    sy=5000/(111195*dy)
    x,y=(lon-ox)/dx+.5,(oy-lat)/dy+.5
    assert 0<=x-sx<x+sx<=t.width and 0<=y-sy<y+sy<=t.height
    tile=t.resize((256,256),Image.Resampling.BILINEAR,box=(x-sx,y-sy,x+sx,y+sy))
    heights=np.asarray(tile,dtype=np.float64)
    assert np.isfinite(heights).all() and heights.max()<5000
    if region==3:
        # GLO-30 sea pixels are zero. Suppress isolated negative shoreline artefacts.
        assert heights.min()>-32 and .06<np.mean(heights==0)<.4
        heights=np.maximum(heights,0)
    else:
        assert heights.min()>0
    # A separable binomial filter suppresses isolated canopy and building spikes.
    for _ in range(5 if region in (9,10,11) else 3 if region==0 else 2):
        for axis in (0,1):
            v=np.pad(heights,((1,1),(0,0)),mode="reflect")
            heights=((v[:-2]+2*v[1:-1]+v[2:])*.25).T
    if region==1:
        # Keep the common flat surface of Lake Pielinen across all four windows.
        assert np.mean(abs(heights-92.5)<.2)>.1
        low,high=92.5,238.
    elif region==3:
        low,high=0.,1700.
    else:
        low,high=np.percentile(heights,[.25,99.75])
    return np.rint(np.clip((heights-low)/(high-low),0,1)*255).astype("uint8")

if __name__=="__main__":
    cache.mkdir(parents=True,exist_ok=True)
    data=bytearray()
    for i,((area,centres),digest) in enumerate(zip(areas,digests,strict=True)):
        with source(area,digest) as t:
            for lat,lon in centres:
                data.extend(sample(t,lat,lon,i).tobytes())
    assert len(data)==48*256*256
    (root/"earth.bin").write_bytes(data)
    print("earth.bin",len(data),hashlib.sha256(data).hexdigest())
