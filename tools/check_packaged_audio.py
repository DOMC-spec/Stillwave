#!/usr/bin/env python3
"""Check eight checked-in Ogg files' integrity and per-channel worst-case mixer headroom."""
import hashlib
import json
from pathlib import Path
import subprocess
import numpy as np

root = Path(__file__).resolve().parents[1]
raw = root / 'app/src/main/res/raw'
entries = json.loads((root / 'docs/audio-manifest.json').read_text())
music = json.loads((root / 'docs/music/music-manifest.json').read_text())
assert len(entries) == 6 and len(music) == 2
maxima = []
for m in entries + music:
    is_music = 'file' in m
    p = raw / (m['file'] if is_music else m['name'] + '.ogg')
    assert hashlib.sha256(p.read_bytes()).hexdigest() == (m['sha256'] if is_music else m['output_sha256']), p
    pcm = np.frombuffer(subprocess.check_output(['ffmpeg', '-v', 'error', '-i', str(p), '-f', 'f32le', '-']), dtype='<f4').reshape(-1, m['channels'])
    peak = float(np.max(np.abs(pcm)))
    assert np.isfinite(peak) and peak > 0, p
    if is_music:
        assert len(pcm) == m['decoded_samples'] and peak < .121, p
        assert np.all(np.abs(pcm[0] - pcm[-1]) <= np.quantile(np.abs(np.diff(pcm,axis=0)), .999, axis=0)), p
    maxima.append(peak)
bound = .55 * sum(maxima)
assert bound < .946, bound
print(f'8/8 OGG hashes and decodes, both music loop seams; worst-case full mixer peak {bound:.6f} FS')
