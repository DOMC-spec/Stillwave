#!/usr/bin/env python3
"""Independent decoded-signal contract for the eight 1.2 additions."""
from pathlib import Path
import hashlib, json, subprocess
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
ADDED = dict(pink_noise=16, storm=27, creek=18, fireplace=17, night_forest=24,
             window_rain=18, recorded_sleep=64, recorded_relax=48)

def validate(raw):
    rows = []
    for key, seconds in ADDED.items():
        p = raw / (key + ".ogg")
        assert p.is_file(), f"missing {p.name}"
        meta = json.loads(subprocess.check_output(["ffprobe", "-v", "error", "-show_streams", "-of", "json", str(p)]))["streams"]
        assert len(meta) == 1 and meta[0]["codec_name"] == "vorbis", key
        sr, ch = int(meta[0]["sample_rate"]), meta[0]["channels"]
        x = np.frombuffer(subprocess.check_output(["ffmpeg", "-v", "error", "-i", str(p), "-f", "f32le", "-"]), dtype="<f4").reshape(-1, ch)
        assert abs(len(x)-sr*seconds)<=256 and 22050<=sr<=48000 and ch in (1,2), (key, len(x))
        peak = np.abs(x).max(axis=0)
        rms = np.sqrt(np.mean(x.astype(np.float64)**2, axis=0))
        cap = .12
        assert np.all(peak<cap) and np.all(rms>.010), (key, peak, rms)
        seam = np.abs(x[0]-x[-1])
        q = np.quantile(np.abs(np.diff(x,axis=0)),.99,axis=0)
        assert np.all(seam<=q), (key, seam, q)
        # Compare actual first/last 200ms of the decoded loop, not just endpoint zeros.
        power = lambda y: np.mean(y.astype(np.float64)**2)
        wrap_db = 10*np.log10(power(x[:sr//5])/power(x[-sr//5:]))
        assert abs(wrap_db)<6, (key,wrap_db)
        rows.append(dict(file=p.name, sha256=hashlib.sha256(p.read_bytes()).hexdigest(),
                    bytes=p.stat().st_size, sample_rate=sr, channels=ch,
                    decoded_frames=len(x), channel_peaks=peak.tolist(), rms_dbfs=(20*np.log10(rms)).tolist(),
                    wrap_step=seam.tolist(), p99_adjacent=q.tolist(), wrap_rms_delta_db=float(wrap_db)))
    assert sum(x["bytes"] for x in rows) <= 650 * 1024, sum(x["bytes"] for x in rows)
    return rows

if __name__ == "__main__":
    import sys
    rows = validate(Path(sys.argv[1]) if len(sys.argv)>1 else ROOT / "app/src/main/res/raw")
    if len(sys.argv)>2:
        Path(sys.argv[2]).write_text(json.dumps(rows,ensure_ascii=False,indent=2)+"\n")
    else:
        saved=json.loads((ROOT/"docs/expansion-manifest.json").read_text())
        assert [(a["file"],a["sha256"]) for a in rows] == [(b["file"],b["sha256"]) for b in saved]
    print(f'{len(rows)}/8 decoded loops, seams and headroom; {sum(x["bytes"] for x in rows):,} bytes.')
