"""Numbers independent of the generated table: measure three 125ms regions in every decoded Ogg."""
from pathlib import Path
import subprocess as sp
import sys
import numpy as np

raw = Path(__file__).resolve().parents[2] / "app/src/main/res/raw"
lines = []
for path in sorted(raw.glob("*.ogg")):
    channels = int(sp.check_output(["ffprobe","-v","error","-select_streams","a:0","-show_entries",
        "stream=channels","-of","csv=p=0",str(path)]))
    samples = np.frombuffer(sp.check_output(["ffmpeg","-v","error","-i",str(path),"-ar","24000",
        "-f","f32le","-"]),dtype="<f4").reshape(-1,channels)
    fields = [path.stem,str(round(len(samples)/24))]
    for ms in (1375,3250,7625):
        region = samples[ms*24:(ms+125)*24].astype(float)
        fields += [str(ms),str(np.linalg.norm(region)/np.sqrt(region.size)),str(np.abs(region).max())]
    lines.append(" ".join(fields))
Path(sys.argv[1]).write_text("\n".join(lines)+"\n")
