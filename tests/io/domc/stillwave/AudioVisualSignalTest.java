package io.domc.stillwave;

/** Synthetic PCM only. Observe the same normalized frame consumed by the immersion view. */
public final class AudioVisualSignalTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static AudioVisualSignal.Frame sample(AudioVisualSignal.Meter meter,long epoch,long now,float gain){
        AudioVisualSignal.Mix mix=new AudioVisualSignal.Mix();
        meter.addTo(mix,epoch,now,gain);return mix.frame();
    }
    static void near(float a,float b){check(Math.abs(a-b)<.0002,"actual "+a+" expected "+b);}
    static void meter(){
        AudioVisualSignal.Meter m=new AudioVisualSignal.Meter();
        check(sample(m,1,1000,1)==AudioVisualSignal.SILENT,"silent until a write");
        short[] pcm=new short[1600];java.util.Arrays.fill(pcm,Short.MAX_VALUE);
        java.util.Arrays.fill(pcm,10,1510,(short)1024);
        m.accept(pcm,10,1500,1,1000);
        AudioVisualSignal.Frame f=sample(m,1,1040,.1f);
        // Accepted rectangle is 1/32 full scale. Ignore the loud rejected head + tail.
        near(f.rms,48f/32*.1f);near(f.peak,18f/32*.1f);
        near(sample(m,1,1040,.05f).rms,f.rms/2);
        check(sample(m,1,1040,0)==AudioVisualSignal.SILENT,"queued samples after mute");
        check(sample(m,2,1040,1)==AudioVisualSignal.SILENT,"stale worker publication after resume");
        check(sample(m,1,1200,.1f).rms<f.rms,"stalled output did not decay");
        check(sample(m,1,1600,.1f)==AudioVisualSignal.SILENT,"stalled output never cleared");
        for(int i=0;i<pcm.length/2;i++)pcm[2*i]=pcm[2*i+1]=(short)((i%2==0?1:-1)*1024);
        m.accept(pcm,0,pcm.length,2,2200);AudioVisualSignal.Frame treble=sample(m,2,2200,.1f);
        check(f.low>f.high*3 && treble.high>treble.low*4,"low/high not driven by waveform");
        // Stereo analysis must not cancel opposite-polarity channels when measuring energy.
        for(int i=0;i<pcm.length/2;i++){pcm[2*i]=1024;pcm[2*i+1]=-1024;}
        m.accept(pcm,0,pcm.length,3,2420);near(sample(m,3,2420,.1f).rms,f.rms);
        AudioVisualSignal.Frame sanitized=new AudioVisualSignal.Frame(Float.NaN,Float.POSITIVE_INFINITY,-3,42);
        check(sanitized.rms==0 && Float.isFinite(sanitized.high) && sanitized.peak==1,"unsafe visual bounds");
    }
    public static void main(String[] args){meter();System.out.println("PASS: accepted stereo PCM, gain, spectral contrast, freshness and visual bounds");}
}
