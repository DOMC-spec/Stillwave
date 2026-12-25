package io.domc.stillwave;

import java.util.Arrays;
import java.util.Random;
import static io.domc.stillwave.SleepArrangement.ease;
import io.domc.stillwave.SleepArrangement.RandomSource;

/** Original owner-supplied B instrument adapted from stillwave.hpp. Only Sleep, at the actual
 * 24 kHz output rate. Control and sample cursors persist across arbitrary render boundaries. */
final class DeepSleepScore {
    private static final int RATE=EndlessScore.RATE, TICK=RATE/SleepArrangement.HZ;
    private static final float[] SINE=new float[4096];
    static {for(int i=0;i<SINE.length;i++)SINE[i]=(float)Math.sin(i*(2*Math.PI/SINE.length));}
    private static float wave(int phase){return SINE[phase>>>20];}
    private static double hz(int midi){return 440*Math.pow(2,(midi-69)/12.);}
    private static int step(double frequency){return (int)Math.round(frequency*(4294967296./RATE));}
    private static int phase(RandomSource rng){return (int)(long)(rng.next()*4294967296.);}
    private static final class Ramp {
        float value,delta;
        void to(float target){delta=(target-value)/TICK;}
        float next(){float v=value;value+=delta;return v;}
    }
    private static final class Drift {
        float a,b,t=1,dt;
        float tick(RandomSource rng,float min,float max){
            if(t>=1){a=b;b=rng.range(-1,1);t=0;dt=1/(100*rng.range(min,max));}
            float at=a+(b-a)*ease(t);t+=dt;return at;
        }
    }
    private static final class Pad {
        final double f;final float pan;final boolean root;
        final Drift motion=new Drift(),weight=new Drift(),tint=new Drift();
        final Ramp amp=new Ramp(),edge=new Ramp(),side=new Ramp();
        int p,q,dp,dq;boolean live;
        Pad(int note,float pan,boolean root,RandomSource rng){
            f=hz(note);this.pan=pan;this.root=root;p=phase(rng);q=phase(rng);
        }
        void tick(RandomSource rng,float level,float light,float width){
            live=level>0||Math.abs(amp.value)>1e-8f;
            if(!live){amp.value=amp.delta=0;return;}
            float pitch=motion.tick(rng,5,16),bow=weight.tick(rng,4,13),spec=tint.tick(rng,7,24);
            dp=step(.5*f*(1+.00079*pitch));dq=step(f*(1+.0017*bow-.00046*spec));
            amp.to(level*(.92f+.20f*bow));edge.to(.24f+.73f*light+.16f*spec);side.to(width*(.24f+.09f*pitch));
        }
        void add(float[] l,float[] r,int n){
            if(!live)return;
            for(int i=0;i<n;i++){
                p+=dp;q+=dq;int u=p*2;float c=edge.next(),w=pan*side.next(),k=amp.next();
                float body=wave(u)+(.22f+.39f*c)*wave(2*u)+c*(.30f*wave(3*u)+.09f*wave(5*u));
                if(root)body+=.35f*wave(p);
                float air=.40f*(wave(q)-.42f*wave(2*q)+c*.31f*wave(4*q));
                l[i]+=k*(body*(1-w)+air*(1+pan*.37f));
                r[i]+=k*(body*(1+w)+air*(1-pan*.37f));
            }
        }
    }
    /** One slowly blooming overtone voice; the reference's shortest inter-onset gap exceeds
     * the longest Sleep event after the first event, so a single fixed slot suffices. */
    private static final class Voice {
        float age,life,gain,pan;boolean live;
        final int[] p=new int[5],dp=new int[5];final Ramp[] env={new Ramp(),new Ramp(),new Ramp(),new Ramp(),new Ramp()};
        void start(SleepArrangement s,int shift,RandomSource rng){
            age=0;life=s.life;gain=.032f*s.gain;pan=s.pan;live=true;
            double f=hz(s.note+shift);rng.next(); // The reference evaluates the unused striking attack.
            dp[0]=step(f);dp[1]=step(f*rng.range(.9978f,.9993f));dp[2]=step(f*2.003);
            dp[3]=step(f*3.012);dp[4]=step(f*5.01);
            for(int j=0;j<5;j++){p[j]=phase(rng);env[j].value=env[j].delta=0;}
        }
        void tick(){
            if(!live)return;if(age>life+.02f){live=false;return;}
            age+=.01f;float attack=.32f*life;
            float base=gain*ease(age/attack)*ease((life-age)/(.40f*life));
            float z=Math.max(0,age-attack)/life,m=base*(float)Math.exp(-2.6*z);
            env[0].to(m);env[1].to(m*.29f);env[2].to(base*.24f*(float)Math.exp(-5.6*z));
            env[3].to(m*.12f);env[4].to(base*.08f*(float)Math.exp(-6*z));
        }
        void add(float[] l,float[] r,int n){
            if(!live)return;
            for(int i=0;i<n;i++){
                float s=0;for(int j=0;j<5;j++){p[j]+=dp[j];s+=env[j].next()*wave(p[j]);}
                l[i]+=s*(1-pan);r[i]+=s*(1+pan);
            }
        }
    }
    /** Four odd-length delay lines at 24 kHz. Hadamard/2 is orthogonal; feedback .88 and
     * one-pole damping keep the recirculated signal bounded. No allocation per sample. */
    private static final class Space {
        final float[][] data={new float[1033],new float[1357],new float[1673],new float[1957]};
        final int[] pos=new int[4];final float[] low=new float[4];
        final float damping=(float)(1-Math.exp(-2*Math.PI*2550/RATE));
        void put(int k,float value){data[k][pos[k]]=value;if(++pos[k]==data[k].length)pos[k]=0;}
        void mix(float[] left,float[] right,int frames){
            for(int i=0;i<frames;i++){
                for(int k=0;k<4;k++){
                    low[k]+=damping*(data[k][pos[k]]-low[k]);if(Math.abs(low[k])<1e-19f)low[k]=0;
                }
                float a=low[0]+low[1],b=low[0]-low[1],c=low[2]+low[3],d=low[2]-low[3];
                float l=left[i],r=right[i];
                put(0,.42f*l+.44f*(a+c));put(1,.42f*r+.44f*(b+d));
                put(2,-.42f*r+.44f*(a-c));put(3,.42f*l+.44f*(b-d));
                left[i]=l+.29f*(b+c);right[i]=r+.29f*(a-d);
            }
        }
    }
    /** Narrow, independently excited string resonances in the score's pitch collection, not
     * wind/noise playback. The prototype's optional broadband nature bus is intentionally absent. */
    private static final class Breath {
        long state;final float[] a=new float[4],b=new float[4],excite=new float[4],x=new float[4],y=new float[4];
        Breath(long seed,int shift){
            state=seed==0?1:seed;
            int[] pitches={50,57,62,69};double[] widths={3.7,4.6,6.2,8.6};
            for(int k=0;k<4;k++){
                double radius=Math.exp(-Math.PI*widths[k]/RATE),angle=2*Math.PI*hz(pitches[k]+shift)/RATE;
                a[k]=(float)(radius*Math.cos(angle));b[k]=(float)(radius*Math.sin(angle));
                excite[k]=(float)Math.sqrt(6*(1-radius*radius));
            }
        }
        float next(){
            state^=state<<13;state^=state>>>7;state^=state<<17;
            float noise=(state>>>40)*(2f/16777216)-1;
            for(int k=0;k<4;k++){
                float u=a[k]*x[k]-b[k]*y[k]+excite[k]*noise;
                y[k]=b[k]*x[k]+a[k]*y[k];x[k]=u;
            }
            return .72f*x[0]+.74f*x[1]+.50f*x[2]+.36f*x[3];
        }
    }

    private final SleepArrangement score;
    private final RandomSource rng;
    private final Pad[] pads=new Pad[5];
    private final Voice voice=new Voice();
    private final Space room=new Space();
    private final Drift swell=new Drift(),mist=new Drift();
    private final Ramp breath=new Ramp(),level=new Ramp();
    private final Breath leftBreath,rightBreath;
    private static final int[] PITCHES={50,57,59,62,64};
    private static final float[] PANS={-.28f,.61f,-.87f,.80f,-.68f};
    private final float[] left=new float[TICK],right=new float[TICK];
    private final int shift;
    private int current=64,before,overlap=1600,fadeTicks,remaining;
    DeepSleepScore(long seed){
        // A's G/A/B/D/E pentatonic collection already contains B's sustained D/A and all
        // foreground pitches. Apply the same 0..3 semitone session offset as both legacy faders.
        shift=new Random(seed).nextInt(4);
        int scoreSeed=(int)(seed^(seed>>>32));score=new SleepArrangement(scoreSeed);
        rng=new RandomSource(scoreSeed^0xb71ae66d);for(int i=0;i<5;i++)rng.next();
        for(int i=0;i<pads.length;i++)pads[i]=new Pad(PITCHES[i]+shift,PANS[i],i==0,rng);
        long salt=((scoreSeed&0xffffffffL)<<24)|1;
        leftBreath=new Breath(salt^0x7f4a7c159e3779b9L,shift);rightBreath=new Breath(salt^0xd9b4e019a1c9de44L,shift);
    }
    private void tick(){
        score.advance();float light=score.light,width=score.width;
        if(current!=score.field){before=current;current=score.field;overlap=0;}
        float in=1,out=0;
        if(overlap<1600){double angle=Math.PI*.5*ease(++overlap/1600f);in=(float)Math.sin(angle);out=(float)Math.cos(angle);}
        float x=swell.tick(rng,12,32),cloud=mist.tick(rng,6,16);
        pads[0].tick(rng,.033f*(1+.37f*x),light,width);pads[1].tick(rng,.034f*(1-.35f*x),light,width);
        for(int j=2;j<pads.length;j++){
            float g=PITCHES[j]==current?in:PITCHES[j]==before?out:0;
            pads[j].tick(rng,g*(.017f+.009f*light)*(1+.32f*cloud),light,width);
        }
        if(score.note!=0)voice.start(score,shift,rng);
        voice.tick();breath.to(.0106f*(1+.30f*cloud));
        // Reference calibration reduced ~2.8 dB to match the existing lane, before its soft knee.
        fadeTicks=Math.min(500,fadeTicks+1);level.to(.72f*(.94f-.12f*light)*ease(fadeTicks/500f));
    }
    private static short limit(float v){
        float m=Math.abs(v);if(m>.075f)m=.119f-.044f/(1+(m-.075f)/.044f);
        return (short)Math.round(Math.copySign(m,v)*32767);
    }
    void render(short[] pcm,int frames){
        if(frames<0||frames>pcm.length/2)throw new IllegalArgumentException("Invalid stereo frame count");
        for(int out=0;out<frames;){
            if(remaining==0){tick();remaining=TICK;}int n=Math.min(frames-out,remaining);
            Arrays.fill(left,0,n,0);Arrays.fill(right,0,n,0);
            for(Pad pad:pads)pad.add(left,right,n);voice.add(left,right,n);room.mix(left,right,n);
            for(int i=0;i<n;i++){
                float g=level.next(),air=breath.next();
                pcm[2*(out+i)]=limit(g*(left[i]+air*leftBreath.next()));
                pcm[2*(out+i)+1]=limit(g*(right[i]+air*rightBreath.next()));
            }
            remaining-=n;out+=n;
        }
    }
}
