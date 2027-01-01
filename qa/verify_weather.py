"""Check actual fog planes after solid terrain on both isolated clients."""
from pathlib import Path
import re
import sys

for path in sys.argv[1:]:
    log=Path(path).read_text(errors="replace")
    assert "All dimensions are saved" in log and "FATAL" not in log
    measurements=[(int(t),float(a),float(b)) for t,a,b in re.findall(
        r"WEATHER_RENDER t=(\d+) near=([\d.]+) far=([\d.]+)",log)]
    assert measurements and all(0<=a<b for t,a,b in measurements)
    noon=[(a,b) for t,a,b in measurements if 6080<=t<6200][-1]
    dawn=[(a,b) for t,a,b in measurements if 24080<=t<24200][-1]
    assert dawn[0]<noon[0] and noon[1]*.85<dawn[1]<noon[1],(noon,dawn)
    colors=re.findall(r"WEATHER_SAMPLE t=24\d{3} .*red=([\d.]+) blue=([\d.]+)",log)
    assert colors and float(colors[-1][0])<.5<float(colors[-1][1])
    print(path,"near/far at dawn",dawn,"at noon",noon,"cold R/B sample",colors[-1])
