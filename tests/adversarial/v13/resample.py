"""Quantify actual rendered 24k profiles and all stored files after FFmpeg 48/96k resampling."""
import subprocess,sys,json,glob
import numpy as np
from pathlib import Path
root,tmp=map(Path,sys.argv[1:]); raw=root/'app/src/main/res/raw'
files=sorted(raw.glob('*.ogg')); assert len(files)==16
from re import search
gain=float(search(r'TRACK_GAIN\s*=\s*([\d.]+)f',(root/'app/src/main/java/io/domc/stillwave/MixProfile.java').read_text())[1])
for rate in (48000,96000):
 def peak(path,flags,channels):
  vals=np.zeros(channels); rem=b''
  with subprocess.Popen(['ffmpeg','-nostdin','-v','error','-threads','1',*flags,'-i',str(path),'-filter:a',f'aresample={rate}','-f','f32le','-'],stdout=subprocess.PIPE) as p:
   while part:=p.stdout.read(262144):
    part=rem+part;n=len(part)//(4*channels)*4*channels;rem=part[n:];v=np.frombuffer(part[:n],dtype='<f4').reshape(-1,channels); vals=np.maximum(vals,np.abs(v).max(axis=0))
   assert not rem and p.wait()==0 and np.all(np.isfinite(vals)) and np.all(vals>0);return vals
 measured=[]
 for file in sorted(tmp.glob('*.s16')):
  v=peak(file,['-f','s16le','-ar','24000','-ac','2'],2);measured.append(v);print(rate,file.name, 'resampled live peaks L/R',v,flush=True)
 assert len(measured)==6 and np.max(measured)<.12
 total=np.full(2,.24)
 for file in files:
  ch=int(subprocess.check_output(['ffprobe','-v','error','-select_streams','a:0','-show_entries','stream=channels','-of','csv=p=0',str(file)]));total+=peak(file,[],ch)
 total*=gain;assert total.max()<1;print(rate,'conservative all-16 recording peaks + 2 full .12 live reservations after gain',total,flush=True)
