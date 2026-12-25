#!/usr/bin/env python3
"""Render two original Stillwave v1.1 sound beds from analytic oscillators.
No input recordings, MIDI, remote models, extracted melodies or external assets.
Usage: python3 tools/render_music.py OUT_DIR   (requires NumPy, FFmpeg/Vorbis)
"""
import hashlib, json, math, os, pathlib, subprocess, sys
import numpy as np

OUT=pathlib.Path(sys.argv[1] if len(sys.argv)>1 else ".").resolve()
OUT.mkdir(parents=True,exist_ok=True)
SR=44100
TAU=math.tau

# Each voice: frequency ratio to a tonic, relative amplitude, stereo pan (-1..1),
# colour (reed/veil/glass), ebb depth, peak position on the circular score, and
# softness of the envelope. Each voice's phase and vibrato are repeatable.
# This is an original harmonic field score rather than a recording of a song.
SCORE={
    "sleep_music": dict(name="Тихие окна", duration=96, root=130.81278, voices=[
        (1, .34,-.08,"veil",.13,.14,1), (1.5,.27,.11,"reed",.37,.11,1),
        (2,.14,.08,"veil",.29,.90,1), (2.5,.23,-.33,"reed",.96,.21,2.4),
        (1.125,.17,.27,"veil",.98,.49,2.4), (4/3,.18,-.21,"veil",.94,.57,1.9),
        (5/3,.17,.28,"reed",.98,.77,2.7), (3,.09,.38,"glass",.93,.84,3.8),
        (2.25,.13,-.30,"reed",.97,.94,3.7), (10/3,.06,-.22,"glass",.98,.66,4.0),
    ]),
    "wake_music": dict(name="За окном светает", duration=96, root=164.81378, voices=[
        (1,.30,-.04,"veil",.23,.04,1), (1.5,.25,.13,"reed",.51,.22,1),
        (2,.15,-.13,"reed",.47,.35,1), (1.25,.21,-.19,"reed",.93,.23,1.7),
        (1.125,.16,.28,"veil",.92,.03,2.6), (5/3,.20,.24,"reed",.97,.53,2.5),
        (2.25,.17,-.41,"glass",.93,.56,2.5), (2.5,.20,.33,"reed",.95,.71,2.5),
        (3,.13,-.23,"glass",.93,.77,3.5), (10/3,.09,.28,"glass",.98,.57,3.6),
        (4,.055,-.31,"glass",.97,.62,3.6), (4/3,.13,-.14,"veil",.99,.92,3.4),
    ]),
}
# Soft upper partials: no pitched samples, transient hits, dramatic bass or clicks.
PARTIALS={"veil":(1.,.075,.03,.008), "reed":(1.,.16,.065,.028,.012),
          "glass":(1.,.09,.043,.012,.008,.004)}

def synth(spec):
    seconds=spec["duration"]; n=SR*seconds
    audio=np.empty((n,2),dtype=np.float32)
    for start in range(0,n,SR*2):
        end=min(start+SR*2,n)
        t=np.arange(start,end,dtype=np.float64)/SR
        phase=TAU*t/seconds
        out=np.zeros((len(t),2),dtype=np.float64)
        for k,(ratio,amp,pan,color,depth,center,soft) in enumerate(spec['voices']):
            bell=(.5+.5*np.cos(phase-TAU*center))**soft
            env=amp*(1-depth+depth*bell)
            # Tiny, circular brightness variation; not a repeated rhythmic pulse.
            glow=.91+.09*np.cos(phase*(2+k%3)+.63*k)
            env*=.966+.034*np.sin(phase*(1+k%2)+.9*k)
            f=round(spec['root']*ratio*seconds)/seconds
            angle=TAU*f*t+(.61*k+.27*k*k)%TAU
            angle+=.045*np.sin(phase*(k%4+2)+k)+.023*np.sin(phase*(7+k%5)-.8*k)
            voice=np.zeros_like(t)
            for h,power in enumerate(PARTIALS[color],1):
                voice+=power*(1 if h==1 else glow)*np.sin(h*angle+.19*h*(h-1))
            # A quiet, slightly detuned companion widens the organ/air combination.
            # Detune frequencies complete integer cycles in the loop. No stereo phase trickery.
            drift=(1+k%3)/seconds * (1 if k%2==0 else -1)
            companion=.10*np.sin(angle+TAU*drift*t+1.27+.23*k)
            left,right=math.sqrt((1-pan)/2),math.sqrt((1+pan)/2)
            out[:,0]+=env*(left*voice+right*companion)
            out[:,1]+=env*(right*voice+left*companion)
        audio[start:end]=out
    # Slight diffuse stereo space from low-level circular taps; no individual echoes.
    dry=audio.copy()
    for ms,g in ((31,.09),(59,.073),(97,.049),(157,.037),(227,.021),(349,.014)):
        audio += g*np.roll(dry[:,::-1],round(SR*ms/1000),axis=0)
    audio-=audio.mean(axis=0,dtype=np.float64)
    audio=np.tanh(1.65*audio)
    audio*=.108/np.max(np.abs(audio))
    # Pick a naturally quiet seam within 1.6 sec of score origin, minimising
    # local stereo amplitude *and* derivative. Tiny endpoint fades make a
    # player's restart discontinuity unobtrusive even with Vorbis priming.
    q=audio[800:round(1.6*SR)]
    j=800+int(np.argmin(np.max(np.abs(q[1:]),axis=1)+3*np.max(np.abs(np.diff(q,axis=0)),axis=1)))+1
    audio=np.roll(audio,-j,axis=0)
    m=round(.0017*SR); taper=(.5-.5*np.cos(np.linspace(0,math.pi,m))).astype(np.float32)
    audio[:m]*=taper[:,None];audio[-m:]*=taper[::-1,None]
    return np.ascontiguousarray(audio,dtype="<f4")

def encode(audio,path):
    subprocess.run(["ffmpeg","-v","error","-nostdin","-y","-f","f32le","-ar",str(SR),"-ac","2","-i","pipe:0","-map_metadata","-1","-c:a","libvorbis","-q:a","0","-fflags","+bitexact","-flags:a","+bitexact",str(path)],input=audio.tobytes(),check=True)
def qa(path,seconds):
    data=subprocess.check_output(["ffmpeg","-v","error","-i",str(path),"-map","0:a:0","-f","f32le","-c:a","pcm_f32le","-"])
    x=np.frombuffer(data,dtype="<f4").reshape(-1,2).astype(np.float64)
    rms=np.sqrt(np.mean(x*x,axis=0)); pk=np.max(np.abs(x),axis=0)
    delta=np.abs(x[-1]-x[0]); dist=np.abs(np.diff(x,axis=0))
    p99=np.quantile(dist,.99,axis=0)
    # 1-second RMS values, including wrap, measure genuine long fades not
    # compressed waveform amplitude variations: no sudden large level change.
    n=len(x)//SR
    rms_sec=np.sqrt(np.mean(x[:n*SR].reshape(n,SR,2)**2,axis=(1,2)))
    diff_db=np.max(np.abs(np.diff(np.r_[20*np.log10(rms_sec),20*np.log10(rms_sec[0])])))
    assert abs(len(x)/SR-seconds)<.01,(len(x),seconds)
    assert np.all(pk<.12) and np.all(rms>.015)
    assert np.all(delta<=p99), (delta,p99)
    assert diff_db<5 and np.min(rms_sec)>.01, (diff_db,np.min(rms_sec))
    return dict(file=path.name,title=SCORE[path.stem]['name'],sha256=hashlib.sha256(path.read_bytes()).hexdigest(),bytes=path.stat().st_size,format="Ogg Vorbis",channels=2,sample_rate=SR,decoded_samples=len(x),duration_seconds=round(len(x)/SR,5),channel_peak_fs=pk.tolist(),channel_rms_dbfs=(20*np.log10(rms)).tolist(),wrap_step=delta.tolist(),p99_adjacent_step=p99.tolist(),max_adjacent_1s_rms_delta_db=float(diff_db),min_1s_rms_dbfs=float(20*np.log10(np.min(rms_sec))))
def main():
    report=[]
    for stem,s in SCORE.items():
        path=OUT/(stem+".ogg"); a=synth(s);encode(a,path);del a
        entry=qa(path,s["duration"]);report.append(entry);print(json.dumps(entry,ensure_ascii=False),flush=True)
    (OUT/"music-manifest.json").write_text(json.dumps(report,indent=2,ensure_ascii=False)+"\n")
if __name__=="__main__":main()
