#!/usr/bin/env python3
"""Independent common-rate envelope upper bounds, not a hardware true-peak measurement."""
import json,re,subprocess,sys
from pathlib import Path
import numpy as np
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parents[3]
raw=root/'app/src/main/res/raw'
files=sorted(raw.glob('*.ogg'))
assert len(files)==16
g=float(re.search(r'TRACK_GAIN\s*=\s*([\d.]+)f',(root/'app/src/main/java/io/domc/stillwave/MixProfile.java').read_text())[1])
for rate in (48000,96000):
    total=np.array([.24,.24]) # two generators, each reserved at .12 per channel at its native rate
    for p in files:
        out=subprocess.check_output(['ffprobe','-v','error','-select_streams','a:0','-show_entries','stream=channels','-of','json',str(p)])
        channels=json.loads(out)['streams'][0]['channels']
        assert channels in [1,2]
        with subprocess.Popen(['ffmpeg','-nostdin','-v','error','-threads','1','-i',str(p),'-filter:a',f'aresample={rate}','-f','f32le','-'],
                              stdout=subprocess.PIPE) as proc:
            peak=np.zeros(channels)
            while b:=proc.stdout.read(1024*256*channels):
                pcm=np.frombuffer(b,dtype='<f4').reshape(-1,channels)
                peak=np.maximum(peak,np.abs(pcm).max(axis=0))
            assert proc.wait()==0 and np.all(np.isfinite(peak)) and np.all(peak>0),(p,peak)
        total+=peak
    total*=g
    print(f'{rate} Hz resampling: conservative sum of per-channel maxima plus live reservations: L={total[0]:.6f}, R={total[1]:.6f} FS',flush=True)
    assert total.max()<1.,'all-layer bound exceeds full scale at common output rate'
