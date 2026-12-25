package io.domc.stillwave;

import java.util.Random;

/** Original instrumental ensemble. All timing is in audible samples; no files, wall clock,
 * sensors or Android dependencies. Only SceneScore's existing writer owns this instrument. */
final class ActivityScore {
    private static final int RATE=EndlessScore.RATE, BAR=192; // 48 ticks per quarter.
    private static final float[] SINE=new float[4096];
    private static final int[] SCALE={0,2,4,7,9};
    static {for(int i=0;i<SINE.length;i++)SINE[i]=(float)Math.sin(2*Math.PI*i/SINE.length);}
    private static float wave(int phase){return SINE[phase>>>20];}
    private static int step(double hz){return (int)Math.round(hz*(4294967296.0/RATE));}
    private static final int[] STEPS=new int[128];
    static {for(int i=0;i<STEPS.length;i++)STEPS[i]=step(440*Math.pow(2,(i-69)/12.0));}
    // Reserved reconstruction headroom in addition to the .12 lane budget.
    private static short pcm(float s){
        float m=Math.abs(s);
        if(m>.065f)m=.105f-.040f/(1+(m-.065f)/.040f);
        return (short)Math.round(Math.copySign(m,s)*32767);
    }

    /** Difference of two decays: retriggering adds zero at the onset, without cutting the tail. */
    private static final class Strike {
        private final float slow,fast;
        private float s,f;
        Strike(double attackMs,double decayMs){slow=decay(decayMs);fast=decay(attackMs);}
        static float decay(double ms){return (float)Math.exp(-1000/(RATE*ms));}
        void hit(float gain){s+=gain;f+=gain;}
        float next(){
            if(s<1e-8f){s=f=0;return 0;}
            float v=s-f;s*=slow;f*=fast;return v;
        }
    }

    private static final class Drums {
        private final Strike kick,metal,skin;
        private final int lowKick,rim,swipe;
        private final float fall;
        private int kp,rp,noise;private float pitch,lo,mid,air;
        float l,r;
        Drums(boolean soft,int seed){
            noise=seed==0?1:seed;
            kick=new Strike(soft?5:3,soft?94:83);metal=new Strike(3,soft?34:27);skin=new Strike(4,soft?69:51);
            lowKick=step(soft?51:54);swipe=step(soft?41:67);rim=step(soft?183:208);
            fall=Strike.decay(soft?24:17);
        }
        void foot(float accent){kick.hit(accent);pitch=1;}
        void tick(){
            // Band-shaped brush and tick from a seeded exciter, not a sampled drum loop.
            noise^=noise<<13;noise^=noise>>>17;noise^=noise<<5;
            float w=noise*(1f/2147483648f);air+=.56f*(w-air);mid+=.19f*(air-mid);lo+=.050f*(mid-lo);
            float bottom=kick.next()*wave(kp);
            if(pitch>1e-8f)pitch*=fall;else pitch=0;
            kp+=lowKick+(int)(swipe*pitch);rp+=rim;
            float brush=skin.next()*(.40f*wave(rp)+1.4f*(mid-lo));
            float hat=metal.next()*(air-mid);
            l=bottom+brush*.93f+hat*.76f;r=bottom+brush+hat;
        }
    }

    private final Random form;
    private final int tonic;
    private final Drums beat;
    private double tickPhase,bpm=108,wantBpm=108;
    private int tick;private boolean first=true;
    ActivityScore(long seed){
        // Identical session transposition to both legacy faders; independent phrase choices.
        tonic=43+new Random(seed).nextInt(4);form=new Random(seed^0x2400bc17L);
        beat=new Drums(false,form.nextInt());
    }
    void style(boolean lofi,float tempo){wantBpm=tempo;if(first)bpm=tempo;}
    private void event(){
        int t=tick%48;
        if(t==0)beat.foot(.078f);
        if(t==24)beat.metal.hit(.028f);
        if(tick==48||tick==144)beat.skin.hit(.031f);
    }
    void render(short[] pcm,int n){
        if(first){first=false;event();}
        for(int i=0;i<n;i++){
            // Slew tempo without resetting beat phase or any voices.
            double diff=wantBpm-bpm;bpm+=Math.max(-10.0/RATE,Math.min(10.0/RATE,diff));
            beat.tick();pcm[2*i]=pcm(beat.l);pcm[2*i+1]=pcm(beat.r);
            tickPhase+=bpm*(48.0/(60.0*RATE));
            if(tickPhase>=1){tickPhase-=1;tick=(tick+1)%BAR;event();}
        }
    }
}
