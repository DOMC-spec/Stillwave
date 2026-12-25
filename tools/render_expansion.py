#!/usr/bin/env python3
"""Original Stillwave 1.2 sound design. Inputs: code and deterministic noise ONLY.
Usage: python3 tools/render_expansion.py OUTPUT_DIR (NumPy, FFmpeg/libvorbis).
Scores and synthesis are local; no recordings, MIDI, third-party model or network.
"""
from pathlib import Path
import math, subprocess, sys
import numpy as np
sys.dont_write_bytecode = True
from check_expansion import ADDED

SR = 22050
TAU = math.tau

def band(r, n, low, high, slope=0.):
    """Circular band-limited noise. 'slope' is the amplitude power of frequency."""
    f = np.fft.rfftfreq(n, 1/SR)
    safe = np.maximum(1., f)
    s = np.fft.rfft(r.normal(size=n))
    s *= safe**slope / np.sqrt((1+(low/safe)**6)*(1+(safe/high)**8))
    s[0] = 0
    x = np.fft.irfft(s, n=n)
    return x/np.std(x)

def wrap_add(x, at, v):
    pos = round(at*SR)%len(x)
    left = min(len(v), len(x)-pos)
    x[pos:pos+left] += v[:left]
    x[:len(v)-left] += v[left:]

def pulse_t(length):
    return np.arange(max(1, round(length*SR)))/SR

def texture(key, sec, r):
    n = sec*SR
    t = np.arange(n)/SR
    tau = TAU*t/sec
    if key == "pink_noise":
        return band(r,n,28,8300,-.50)
    if key == "storm":
        # Rolling, distant thunder, never the isolated near-field crack.
        bed = .21*band(r,n,160,3600,-.42)
        roll = .95*band(r,n,29,152,-.72)+.30*band(r,n,83,410,-.7)
        env = .19 + 1.05*np.exp(3.1*(np.cos(tau-1.42)-1)) + .66*np.exp(8*(np.cos(tau-3.18)-1))
        return bed + env*roll*(.81+.16*np.cos(5*tau-.8)+.03*np.cos(11*tau))
    if key == "creek":
        x = .38*band(r,n,470,5100,-.19)+.17*band(r,n,190,1150,.15)
        # Clusters of small bubbles; exponential glides give moving water its liquid pitch.
        for _ in range(round(29*sec)):
            at = r.uniform(0,sec); v = pulse_t(r.uniform(.022,.098)); f = r.uniform(330,1770)
            a = (1-np.exp(-v/.0025))*np.exp(-v/(v[-1]/4.5))
            ph = TAU*f*(v+r.uniform(.1,.45)*v*v/v[-1])
            wrap_add(x,at,r.uniform(.22,1.19)*a*(np.sin(ph)+.25*np.sin(1.91*ph)))
        return x
    if key == "fireplace":
        x = .38*band(r,n,58,420,-.4)+.09*band(r,n,470,2700,-.6)
        for _ in range(round(1.7*sec)):
            start = r.uniform(0,sec)
            for _ in range(r.integers(1,5)):
                v=pulse_t(r.uniform(.011,.067)); env=(1-np.exp(-v/.00055))*np.exp(-v/(v[-1]/5))
                noise = np.convolve(r.normal(size=len(v)),[.19,.47,.29,.05],mode="same")
                tone = np.sin(TAU*r.uniform(290,870)*v)
                wrap_add(x,start+r.uniform(0,.27),r.uniform(.35,2.1)*env*(noise+.55*tone))
        return x*(.89+.11*np.sin(3*tau-.5))
    if key == "night_forest":
        x = .19*band(r,n,130,2200,-.63)
        for center,repeat,carrier in [(2.6,.53,3372),(8.2,.69,4104),(17.3,.57,3170),(21,.79,3650)]:
            for j in range(10):
                length = r.uniform(.087,.166); v=pulse_t(length)
                trem = (.58+.42*np.cos(TAU*r.uniform(22,35)*v))**2
                env = np.sin(math.pi*v/length)**2*np.sin(math.pi*(j+.5)/10)**.65
                c=carrier+r.uniform(-53,53)
                wrap_add(x,center+j*repeat+r.uniform(-.03,.03),.66*env*trem*(np.sin(TAU*c*v)+.14*np.sin(TAU*(1.71*c)*v)))
        # A soft, unpitched canopy drifting behind the insects.
        return x+.065*band(r,n,780,5200,-.33)*(.5+.5*np.cos(3*tau))
    if key == "window_rain":
        x=.30*band(r,n,170,1820,-.28)+.085*band(r,n,1800,5900,-.30)
        for _ in range(round(6.6*sec)):
            at=r.uniform(0,sec); v=pulse_t(r.uniform(.029,.115))
            env=(1-np.exp(-v/.0011))*np.exp(-v/(v[-1]/4.9))
            # Three short modes of the pane, excited differently by each drop.
            f=r.uniform(445,1110)
            ring=np.sin(TAU*f*v)+.44*np.sin(TAU*1.63*f*v+.3)+.14*np.sin(TAU*2.39*f*v)
            wrap_add(x,at,r.uniform(.26,1.04)*env*ring)
        return x
    raise KeyError(key)

def music(key, sec):
    """Two original circular scores: bowed low strings versus gently articulated tines."""
    n=sec*SR
    x=np.zeros(n)
    if key == 'recorded_sleep':
        # «Тёплый фарфор». Low suspended sonorities unfurl as individual bow strokes;
        # no click or regular grid. Notes are (entry seconds, span seconds, MIDI pitch, strength).
        score=[(-5,17,50,.74),(0,14,57,.49),(3,12,64,.28),(9,17,47,.58),
               (13,12,59,.49),(17,11,62,.30),(20,17,52,.54),(25,12,57,.47),
               (28,15,66,.31),(33,16,45,.64),(37,14,59,.43),(41,12,64,.36),
               (46,16,48,.46),(49,13,55,.52),(52,10,62,.29),(56,12,57,.42)]
        for i,(at,span,midi,amp) in enumerate(score):
            t=pulse_t(span)
            f=440*2**((midi-69)/12); ph=TAU*f*t+.023*np.sin(TAU*.34*t+.3*i)
            env=np.sin(math.pi*t/span)**1.62
            v=env*(np.sin(ph)+.19*np.sin(2*ph+.53)+.072*np.sin(3*ph)+.037*np.sin(4*ph+.3))
            v+=.19*env*np.sin(TAU*1.0008*f*t+.36*i)
            wrap_add(x,at,amp*v)
    else:
        # «Сад после дождя». Four soft, overlapping broken voicings set against a
        # slowly changing bowed bass; gentle delayed repeats sit off-grid.
        chords=[(0,49,[61,68,71,66]),(12,54,[61,69,64,68]),(24,47,[59,66,73,64]),(36,52,[59,64,71,66])]
        for j,(at,bass,notes) in enumerate(chords):
            for i,(midi,start,span,amp) in enumerate([(bass,-1.7,15,.47)]+[(m,o,s,a) for m,o,s,a in zip(notes,
                    [0.85,3.8+j*.21,6.52-j*.18,9.3+j*.14],[5.2,5.8,7.4,6.1],[.51,.49,.40,.44])]):
                t=pulse_t(span); f=440*2**((midi-69)/12); ph=TAU*f*t
                if i==0:
                    env=np.sin(math.pi*t/span)**1.4
                    v=env*(np.sin(ph)+.24*np.sin(2*ph+.4)+.076*np.sin(3*ph))
                else:
                    env=(1-np.exp(-t/.06))*np.exp(-t/(span/4.5))*(.5+.5*np.cos(math.pi*t/span))
                    v=env*(np.sin(ph+.24*np.exp(-t/.7)*np.sin(2*ph))+.32*np.exp(-t/1.5)*np.sin(2.006*ph+.11*i))
                wrap_add(x,at+start,amp*v)
    dry=x.copy()
    for ms,gain in ((49,.105),(121,.065),(193,.050),(319,.031),(523,.016)):
        x += gain*np.roll(dry,round(ms*SR/1000))
    return x

def encode(key, sec, out, seed):
    r=np.random.default_rng(seed)
    x=music(key,sec) if key.startswith("recorded_") else texture(key,sec,r)
    x-=np.mean(x)
    # Softly round only the peaks before a fixed gain; preserve the relative dynamics.
    x=np.tanh(.37*x/np.sqrt(np.mean(x*x)))
    limit = .100 if key.startswith("recorded_") else (.078 if key=="creek" else .087)
    x*=limit/max(abs(x))
    # Pick a quiet zero crossing with similar envelope on each side before encoding.
    radius=SR//5
    samples=np.arange(radius,min(3*SR,len(x)-radius),31)
    sumsq=np.r_[0.,np.cumsum(x*x)]
    diff_db=np.abs(10*np.log10((sumsq[samples+radius]-sumsq[samples])/(sumsq[samples]-sumsq[samples-radius])))
    pos=samples[np.argmin(np.abs(x[samples])/limit+diff_db*.3)]
    x=np.roll(x,-pos)
    fade=.5-.5*np.cos(np.linspace(0,math.pi,round(SR*.003)))
    x[:len(fade)]*=fade; x[-len(fade):]*=fade[::-1]
    subprocess.run(["ffmpeg","-v","error","-nostdin","-y","-f","f32le","-ar",str(SR),"-ac","1","-i","pipe:0",
        "-map_metadata","-1","-c:a","libvorbis","-q:a","0","-fflags","+bitexact","-flags:a","+bitexact",
        str(out/(key+".ogg"))],input=x.astype('<f4').tobytes(),check=True)

if __name__=="__main__":
    out=Path(sys.argv[1]);out.mkdir(parents=True,exist_ok=True)
    for i,(key,sec) in enumerate(ADDED.items()):
        encode(key,sec,out,120000+i);print(key,(out/(key+".ogg")).stat().st_size,flush=True)
