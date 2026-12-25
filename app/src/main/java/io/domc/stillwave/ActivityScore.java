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

    /** One pitched note with audible attack and release. A note never steals another tail.
     * The lightly modulated electric tine, hollow pluck and round bass use different spectra. */
    private static final class Tone {
        int phase,twin,inc,detune,remaining,age,voice;
        float panL,panR,env,decay,attack,release;
        void note(int midi,int voice,double seconds,float gain,float pan){
            this.voice=voice;inc=STEPS[midi];detune=(int)(inc*1.0016);phase=twin=age=0;
            remaining=(int)(seconds*RATE);env=1;
            decay=(float)Math.exp(-(voice==2?3.5:voice==1?3.0:1.55)/remaining);
            attack=1f/(voice==0?235:voice==1?100:305);release=1f/Math.min(1700,remaining/3);
            panL=gain*(1-pan);panR=gain*(1+pan);
        }
        float next(){
            float edge=Math.min(1,Math.min(++age*attack,remaining*release));
            float e=edge*edge*(3-2*edge)*env,x;
            if(voice==2){
                // Tine initially brightens the fundamental then recedes into a warm body.
                int tint=(int)(env*218000000*wave(twin*2));
                x=.73f*wave(phase+tint)+.21f*wave(twin)+.06f*env*wave(phase*3);
            }else if(voice==1){
                x=.60f*wave(phase)+(.20f+.07f*env)*wave(phase*2)+.13f*env*wave(phase*3);
            }else x=.79f*wave(phase)+.17f*wave(phase*2)+.04f*wave(phase*3);
            phase+=inc;twin+=detune;env*=decay;remaining--;return x*e;
        }
    }

    private static final class Ensemble {
        final Drums drums;final Tone[] tones;
        final float[] roomL,roomR;int lp,rp;float l,r;
        Ensemble(boolean soft,int seed){
            drums=soft?null:new Drums(false,seed);tones=new Tone[soft?14:10];
            for(int i=0;i<tones.length;i++)tones[i]=new Tone();
            roomL=new float[soft?4739:3583];roomR=new float[soft?5857:5347];
        }
        void note(int pitch,int voice,double seconds,float amp,float pan){
            for(Tone t:tones)if(t.remaining==0){t.note(pitch,voice,seconds,amp,pan);return;}
        }
        void sample(float groove){
            float left=0,right=0,bass=0;
            for(Tone t:tones)if(t.remaining>0){
                // Keep the original tint voice reservations/tails, but never synthesize its muted bass.
                if(drums==null&&t.voice==0){t.remaining--;continue;}
                float x=t.next();
                if(t.voice==0)bass+=t.panL*x; // Centered foundation, dry like the kick.
                else{left+=t.panL*x;right+=t.panR*x;}
            }
            // Small asymmetric reflections of the pitched parts only; the low drum stays central.
            float a=roomL[lp],b=roomR[rp];roomL[lp]=left+.16f*b;roomR[rp]=right+.16f*a;
            if(++lp==roomL.length)lp=0;if(++rp==roomR.length)rp=0;
            if(drums==null){l=left+.19f*b;r=right+.19f*a;return;} // original keys-only tint
            drums.tick();l=left+.19f*b+groove*(bass+drums.l);r=right+.19f*a+groove*(bass+drums.r);
        }
    }

    private static final int MORPH=RATE*6, DENSITY=RATE*2;
    private static final int TECHNO=0, SOFT=1, WALK=2;
    private final ActivityPart soft,walk;
    private final ActivityPart.Space space=new ActivityPart.Space();
    private final float[] weights={1,0,0}, from=new float[3];
    private int style=TECHNO, morphAge=MORPH;
    private float keys,bass,pulseLevel,hats,tint;
    private final Random form;
    private final int tonic;
    private final Ensemble pulse,loft;
    private double tickPhase,bpm=108,wantBpm=108;
    private long bar=-1;
    private int tick,grooveMix,wantGroove,home,away,reply,upper,color,swing,root;
    private boolean first=true;
    ActivityScore(long seed){
        // Identical session transposition to both legacy faders; independent phrase choices.
        tonic=43+new Random(seed).nextInt(4);form=new Random(seed^0x2400bc17L);
        pulse=new Ensemble(false,form.nextInt());loft=new Ensemble(true,form.nextInt());
        ActivityPart.Random parts=new ActivityPart.Random((int)(seed^(seed>>>32)));
        parts.bits(); // The supplied B ensemble's unused Techno seed.
        soft=new ActivityPart(ActivityPart.LOFI,parts.bits(),tonic);
        walk=new ActivityPart(ActivityPart.WALK,parts.bits(),tonic);
    }
    void style(boolean walking,boolean lofi,float tempo,float rhythm){
        int target=lofi?SOFT:walking?WALK:TECHNO;
        wantBpm=tempo;wantGroove=Math.round(rhythm*DENSITY);
        if(first){
            bpm=tempo;grooveMix=wantGroove;density();style=target;
            for(int i=0;i<3;i++)weights[i]=i==style?1:0;
        }else if(target!=style){
            System.arraycopy(weights,0,from,0,3);
            style=target;morphAge=0; // A reversal starts at the actual three-way blend.
        }
    }
    private void density(){
        float a=grooveMix/(float)DENSITY;
        keys=ActivityPart.curve(a/.74f);bass=ActivityPart.curve((a-.09f)/.72f);
        pulseLevel=ActivityPart.curve((a-.21f)/.72f);hats=ActivityPart.curve((a-.40f)/.60f);
        // Keep 1.4's original keys-only tint at zero. Roll into B's piano as density rises.
        tint=1-ActivityPart.curve(a/.4f);
    }
    /** Diagnostic for offline soak tests; no generated notes, identifiers or PCM leave the device. */
    int droppedBVoices(){return soft.dropped+walk.dropped;}
    private int note(int degree){return tonic+(degree/5)*12+SCALE[degree%5];}
    private void downbeat(){
        bar++;
        if((bar&7)==0){
            home=form.nextInt(3)==0?4:0;away=(home+1+form.nextInt(3))%5;
            reply=1+form.nextInt(2);upper=2+form.nextInt(3);swing=26+form.nextInt(4);
        }
        // Eight-bar sentence: establish the home, lift, answer, leave space before returning.
        int line=(int)(bar&7);
        root=line==2||line==3||line==6?away:line==4?(home+3)%5:home;
        color=form.nextInt(4);
    }
    private void event(){
        if(tick==0)downbeat();
        if(tick%12==0){soft.schedule(tick/12,bpm);walk.schedule(tick/12,bpm);}
        int t=tick%48,quarter=tick/48,line=(int)(bar&7);
        double length=60/bpm;
        Drums d=pulse.drums;
        if(t==0)d.foot(quarter==0?.081f:quarter==2?.077f:.073f);
        if(t==24)d.metal.hit(quarter==1||quarter==3?.030f:.023f);
        if(t==36&&quarter==3&&(color&1)!=0)d.metal.hit(.013f);
        if(tick==48||tick==144)d.skin.hit(.027f);
        // Offbeat bass leaves the kick a pocket. The high voice asks then answers on
        // alternate bars, with a shorter pickup at the end of selected phrases.
        if(t==24&&!(line==7&&quarter==3)){
            int degree=root+(quarter==3&&(line&1)!=0?reply:quarter==2&&color==3?3:0);
            pulse.note(note(degree)-12,0,.47*length,.055f,0);
        }
        if(tick==12||tick==84||(tick==156&&(line&1)==0)||(tick==180&&line==3)){
            int degree=root+5+(tick==12?upper:tick==84?upper+reply:tick==156?1:3);
            pulse.note(note(degree),1,(tick==84?.80:.55)*length,.029f,tick==84?.30f:-.23f);
            if(tick==12&&(line&1)==0)pulse.note(note(degree-2),1,.83*length,.015f,.33f);
        }

        // Original A keys-only tint (0% with lo-fi on), not the active B lo-fi rhythm.
        if(tick==0||tick==96||(tick==168&&(line&1)!=0)){
            int degree=root+(tick==96&&(line&1)==0?3:tick==168?reply:0);
            loft.note(note(degree)-12,0,(tick==168?.45:1.6)*length,.049f,0);
        }
        if(tick==2||tick==98&&line!=7||tick==144+swing&&line==5){
            int inversion=(line==3||line==4)?1:0;
            int base=root+4+inversion;
            double hold=(tick==2?2.45:1.65)*length;
            loft.note(note(base),2,hold,.029f,-.21f);
            loft.note(note(base+2),2,hold*.94,.022f,.29f);
            loft.note(note(base+(line==2?5:4)),2,hold*1.06,.018f,-.34f);
        }
        if(tick==48+swing&&(line==1||line==5)||tick==144+swing&&line==2)
            loft.note(note(root+8+(line==5?reply:0)),2,.89*length,.021f,.34f);
    }
    void render(short[] pcm,int n){
        if(first){first=false;event();}
        for(int i=0;i<n;i++){
            // Slew tempo without resetting beat phase or any voices.
            double diff=wantBpm-bpm;bpm+=Math.max(-10.0/RATE,Math.min(10.0/RATE,diff));
            // The one original tempo phase drives A and both B arrangers. Preserve the A
            // performers' cursors so switching back neither restarts the phrase nor cuts a tail.
            pulse.sample(1);loft.sample(0);
            float wA=weights[TECHNO],wTint=weights[SOFT]*tint,wB=weights[SOFT]*(1-tint),wWalk=weights[WALK];
            if(wB>0 || soft.size>0)soft.tick(wB>0,keys,bass,pulseLevel,hats);else soft.mutePending();
            if(wWalk>0 || walk.size>0)walk.tick(wWalk>0,keys,bass,pulseLevel,hats);else walk.mutePending();
            float wl=wB+wWalk;
            space.mix(wl,wB*soft.sendL+wWalk*walk.sendL,wB*soft.sendR+wWalk*walk.sendR);
            // Keep historical operation order for the 1.4 tint: in PCM16 even changing a
            // mathematically equivalent float expression can move the occasional LSB.
            pcm[2*i]=pcm(wA*pulse.l+wTint*(pulse.l+(loft.l-pulse.l))+wB*soft.left+wWalk*walk.left+wl*space.left);
            pcm[2*i+1]=pcm(wA*pulse.r+wTint*(pulse.r+(loft.r-pulse.r))+wB*soft.right+wWalk*walk.right+wl*space.right);
            if(morphAge<MORPH){
                float e=ActivityPart.curve(++morphAge/(float)MORPH);
                for(int k=0;k<3;k++)weights[k]=from[k]*(1-e)+(k==style?e:0);
            }
            if(grooveMix!=wantGroove){grooveMix+=Integer.compare(wantGroove,grooveMix);density();}
            tickPhase+=bpm*(48.0/(60.0*RATE));
            if(tickPhase>=1){tickPhase-=1;tick=(tick+1)%BAR;event();}
        }
    }
}
