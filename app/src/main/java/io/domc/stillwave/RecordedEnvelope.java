package io.domc.stillwave;

import java.util.Base64;

/** Small, immutable time-indexed description of one packaged recording. This is intentionally
 * approximate: phase comes from the last remembered seek and monotonic playback time, not
 * capture of MediaPlayer, system volume, route, or other apps. */
final class RecordedEnvelope {
    private static final int WINDOW_MS=125;
    private final int duration;
    private final byte[] bins;
    RecordedEnvelope(int duration,String encoded){
        this.duration=duration;bins=Base64.getDecoder().decode(encoded);
    }
    private float magnitude(int pos){float x=(bins[pos]&255)/255f;return x*x;}
    private float between(int a,int b,float f){
        float x=magnitude(a);return x+(magnitude(b)-x)*f;
    }
    void addTo(AudioVisualSignal.Mix mix,long phase,float gain){
        if(gain<=0)return;
        int ms=(int)(Math.max(0,phase)%duration),bin=ms/WINDOW_MS,a=4*bin,b=a+4;
        if(b==bins.length)b=0;
        // Last bin may be shorter. Interpolate through the wrap, not past the end of data.
        float f=(float)(ms%WINDOW_MS)/Math.min(WINDOW_MS,duration-bin*WINDOW_MS);
        mix.add(between(a,b,f),between(a+1,b+1,f),between(a+2,b+2,f),between(a+3,b+3,f),gain);
    }
}
