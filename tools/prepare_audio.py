# Edit existing licensed recordings only: trim, rotate for a smooth seam, set gain, encode.
import numpy as np,subprocess as sp, pathlib as P,json,hashlib,sys
import argparse
parser=argparse.ArgumentParser(description="Trim and level the six published CC0 sources; never synthesize audio.")
parser.add_argument("input_dir",type=P.Path); parser.add_argument("output_dir",type=P.Path)
args=parser.parse_args(); raw=args.output_dir; raw.mkdir(parents=True,exist_ok=True)
items={'rain':('rain.ogg',1,24,1,-29),'forest':('birds.ogg',5,73,2,-27),'wind':('wind.ogg',.25,14.2,1,-29),'brown_noise':('brown_noise.ogg',.5,29,1,-26),'white_noise':('bigsoundmp.mp3',5,40,1,-30),'ocean':('atlantic.mp3',4,80,2,-28)}
for n in items:
 f,skip,t,x,target=items[n]; src=args.input_dir/f
 ch=int(sp.check_output(['ffprobe','-v','error','-select_streams','a','-show_entries','stream=channels','-of','csv=p=0',str(src)]).decode().strip().strip(','))
 sr=44100
 def dec(a,s):
  return np.frombuffer(sp.check_output(['ffmpeg','-v','error','-ss',str(s),'-i',str(a),'-t',str(t),'-ar',str(sr),'-ac',str(ch),'-f','f32le','pipe:1']),dtype='<f4').copy().reshape(-1,ch)
 a=dec(src,skip); l=round(sr*x); w=np.linspace(0,1,l)[:,None]; blend=a[-l:]*np.sqrt(1-w)+a[:l]*np.sqrt(w)
 out=np.vstack((a[l:-l],blend)); gain=min(10**(target/20)/np.sqrt(np.mean(out**2)),10**(-8/20)/max(1e-8,np.max(np.abs(out)))); out=(gain*out).astype('<f4'); dest=raw/(n+'.ogg')
 sp.run(['ffmpeg','-y','-v','error','-f','f32le','-ar',str(sr),'-ac',str(ch),'-i','pipe:0','-c:a','libvorbis','-q:a','4','-map_metadata','-1',str(dest)],input=out.tobytes(),check=True)
 decoded=dec(dest,0); assert len(decoded)==len(out),(len(decoded),len(out)); peaks=np.max(np.abs(decoded),axis=0); jumps=np.abs(decoded[0]-decoded[-1]); ref=np.percentile(np.abs(np.diff(decoded,axis=0)),[99.9],axis=0)[0]; assert (jumps<ref).all() and (peaks<.53).all() and np.std(decoded)>.012,(jumps,ref,peaks)
 r=dict(name=n,seconds=len(out)/sr,channels=ch,bytes=dest.stat().st_size,source_file=f,source_sha256=hashlib.sha256(src.read_bytes()).hexdigest(),output_sha256=hashlib.sha256(dest.read_bytes()).hexdigest(),start=skip,trim=t,overlap=x,gain_db=round(20*np.log10(gain),3),peak_dbfs=round(20*np.log10(max(peaks)),2),loop_jump=round(float(max(jumps)),6),p999_step=round(float(min(ref)),6))
 print(json.dumps(r,ensure_ascii=False,default=float),flush=True)
