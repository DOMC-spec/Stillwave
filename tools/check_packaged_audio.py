#!/usr/bin/env python3
"""Verify the shipped catalogue and conservative 18-layer output headroom."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

import numpy as np
sys.dont_write_bytecode = True
from check_expansion import validate

root = Path(__file__).resolve().parents[1]
raw = root / 'app/src/main/res/raw'
entries = json.loads((root / 'docs/audio-manifest.json').read_text())
music = json.loads((root / 'docs/music/music-manifest.json').read_text())
added = validate(raw)
manifest = json.loads((root / 'docs/expansion-manifest.json').read_text())
assert [(e["file"],e["bytes"],e["sha256"]) for e in added] == [(e["file"],e["bytes"],e["sha256"]) for e in manifest]
assert len(entries)==6 and len(music)==2 and len(added)==8
seen=set()
# Two live streams, each with a mathematical ceiling of .12, in both channels.
worst = np.full(2,.24)
for e in added:
    worst+=np.array(e["channel_peaks"]) # mono is deliberately counted in BOTH channels
    seen.add(e["file"])
for m in entries + music:
    is_music = 'file' in m
    p = raw / (m['file'] if is_music else m['name'] + '.ogg')
    assert hashlib.sha256(p.read_bytes()).hexdigest() == (m['sha256'] if is_music else m['output_sha256']), p
    pcm = np.frombuffer(subprocess.check_output(['ffmpeg','-v','error','-i',str(p),'-f','f32le','-']), dtype='<f4').reshape(-1,m['channels'])
    peaks = np.max(np.abs(pcm),axis=0)
    assert np.all(np.isfinite(peaks)) and np.all(peaks>0),p
    if is_music:
        assert len(pcm)==m['decoded_samples'] and np.all(peaks<.121),p
        assert np.all(np.abs(pcm[0]-pcm[-1])<=np.quantile(np.abs(np.diff(pcm,axis=0)),.999,axis=0)),p
    worst+=peaks
    seen.add(p.name)
assert len(seen)==16 and seen=={p.name for p in raw.glob('*.ogg')}
profile=(root/'app/src/main/java/io/domc/stillwave/MixProfile.java').read_text()
gain=float(re.search(r'TRACK_GAIN\s*=\s*([.\d]+)f',profile)[1])
assert np.all(worst*gain<.946),worst*gain
print(f'16/16 OGG hashes and decodes, both live caps included; all-fader channel bounds {worst[0]*gain:.6f}/{worst[1]*gain:.6f} FS at gain {gain}.')
