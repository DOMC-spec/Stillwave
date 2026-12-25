package io.domc.stillwave;

import java.util.Arrays;
import java.util.Random;

/** Original, session-seeded instrumental score. Its only output is signed 16-bit stereo PCM.
 * No recording, note file, network, or ever-growing sequence is needed to continue a session. */
final class EndlessScore {
    static final int RATE=24000;
    private static final int BLOCK=256, WAVE_BITS=12;
    private static final float[] SINE=new float[1<<WAVE_BITS];
    static {for(int i=0;i<SINE.length;i++)SINE[i]=(float)Math.sin(2*Math.PI*i/SINE.length);}
    private static float wave(int phase){return SINE[phase>>>(32-WAVE_BITS)];}
    private static int step(double hz){return (int)Math.round(hz*4294967296.0/RATE);}

    private final Random rng;
    private final float[] left=new float[BLOCK],right=new float[BLOCK];
    private final Tone[] pads={new Tone(),new Tone(),new Tone(),new Tone(),new Tone(),new Tone()};
    private final Tone[] lights={new Tone(),new Tone(),new Tone(),new Tone()};
    private final int[] motif=new int[4],recent={-1,-1,-1},voicing={-1,-1,-1};
    private int recentAt;
    private Mood lastMood;
    private long moodSince;
    // Two quiet stereo reflections with different short paths, not a stored music loop.
    private final float[] roomL=new float[3889],roomR=new float[5987];
    private int echoL,echoR;
    private final boolean wake;
    private enum Mood { SLEEP,FOCUS,RELAX,WAKE }
    private volatile Mood mood;
    private final int tonic;
    private long frame,nextHarmony,nextLight;
    private int bank,root,phrase,noteIndex,direction;
    private static final int[] SCALE={0,2,4,7,9};
    private int pitch(int degree){return tonic+(degree/5)*12+SCALE[degree%5];}

    EndlessScore(long seed,boolean wake){
        rng=new Random(seed);this.wake=wake;mood=wake?Mood.WAKE:Mood.SLEEP;
        // Both live faders from one mixer session share their pitch collection. The
        // dawn voice sits in the next octave, so raising both need not pit two keys against one another.
        tonic=(wake?55:43)+rng.nextInt(4);
    }
    void scene(String id){
        // Held notes finish naturally. New gestures take up the new scene without restarting time.
        mood=wake?Mood.WAKE:"focus".equals(id)?Mood.FOCUS:"relax".equals(id)?Mood.RELAX:Mood.SLEEP;
    }
    private void newMotif(){
        int shape=rng.nextInt(8);
        while(shape==recent[0]||shape==recent[1]||shape==recent[2])shape=(shape+1)&7;
        recent[recentAt]=shape;recentAt=(recentAt+1)%recent.length;
        motif[0]=0;motif[1]=1+(shape&1);
        motif[2]=motif[1]-1-((shape>>1)&1);
        motif[3]=motif[2]+((shape&4)==0?2:-1);
    }
    private void harmony(){
        Mood m=mood;
        int seconds=m==Mood.SLEEP?14:m==Mood.FOCUS?9:m==Mood.RELAX?11:7;
        int duration=(seconds+rng.nextInt(m==Mood.SLEEP?9:5))*RATE;
        root=(root+1+rng.nextInt(4))%5;
        int spread=m==Mood.RELAX?7:m==Mood.WAKE?6:4;
        for(int i=0;i<3;i++){
            int note=pitch(root+(i==0?0:i==1?2:spread))+(i==0?-12:0);
            // Keep each voice near its own register. Common notes stay present through the
            // two-second overlap rather than jumping a full octave with the new chord root.
            if(voicing[i]>=0){
                int floor=tonic+(i==0?-12:i==1?0:7),ceiling=floor+17;
                if(note-voicing[i]>6&&note-12>=floor)note-=12;
                else if(voicing[i]-note>6&&note+12<=ceiling)note+=12;
            }
            voicing[i]=note;
            pads[3*bank+i].start(note,duration+2*RATE,2*RATE,2*RATE,.058f-i*.006f,
                i==0?.45f:i==1?.2f:.75f,1.0008+rng.nextDouble()*.0015,false);
        }
        // Repeat a short question in its new harmony, invert the answer, then grow a new motif.
        if(phrase%4==0)newMotif();
        direction=(phrase%3==2)?-1:1;phrase=(phrase+1)%12;noteIndex=0;
        nextHarmony=frame+duration;bank=1-bank;
    }
    private void light(){
        Mood m=mood;
        if(lastMood!=m){lastMood=m;moodSince=frame;}
        float settled=Math.min(1,(frame-moodSince)/(RATE*240f));
        boolean resting=m==Mood.SLEEP?rng.nextInt(4)==0:
            m==Mood.FOCUS?noteIndex==3:rng.nextInt(8)==0;
        int step=motif[noteIndex];
        int register=m==Mood.WAKE?7:m==Mood.RELAX?7:m==Mood.FOCUS?5:6;
        int note=pitch(root+register+direction*step);
        float spacing=m==Mood.SLEEP?3.3f:m==Mood.RELAX?1.9f:m==Mood.FOCUS?1.6f:1.12f;
        // The bedroom score grows sparser over the first four audible minutes. Dawn does
        // the opposite gently, without overriding the alarm or user's volume envelope.
        if(m==Mood.SLEEP)spacing*=1+.43f*settled;
        if(m==Mood.WAKE)spacing*=1-.15f*settled;
        int duration=(int)((m==Mood.SLEEP?5.4:m==Mood.RELAX?3.5:m==Mood.FOCUS?2.3:2.7)*RATE);
        if(!resting)for(Tone voice:lights)if(voice.free()){
            int attack=m==Mood.SLEEP?RATE:m==Mood.RELAX?RATE/6:m==Mood.FOCUS?RATE/10:RATE/18;
            float amplitude=(m==Mood.SLEEP?.028f:m==Mood.FOCUS?.034f:.045f)*(.78f+rng.nextFloat()*.22f);
            if(m==Mood.SLEEP)amplitude*=1-.32f*settled;
            voice.start(note,duration,attack,duration/3,amplitude,.23f+rng.nextFloat()*.54f,
                1.001+rng.nextDouble()*.001,true);break;
        }
        noteIndex=(noteIndex+1)%motif.length;
        // A little space at the end of each answer. Focus has a steady, unaccented pulse.
        double breath=m==Mood.FOCUS?1:.86+.28*rng.nextDouble();
        nextLight=frame+(long)(RATE*spacing*breath*(noteIndex==0?1.5:1));
    }
    /** Linear below 0.075 FS; continuous soft knee with an asymptote at 0.119 FS,
     * below the 0.120 budget even after rounding. No other mixer's gain is touched. */
    private static short pcm(float sample){
        float mag=Math.abs(sample);
        if(mag>.075f)mag=.119f-.044f/(1+(mag-.075f)/.044f);
        return (short)Math.round(Math.copySign(mag,sample)*32767);
    }
    /** Consecutive calls continue from the exact previous frame, independent of write boundaries. */
    void render(short[] pcm,int frames){
        if(frames<0||frames>pcm.length/2)throw new IllegalArgumentException("Invalid stereo frame count");
        for(int out=0;out<frames;){
            if(frame==nextHarmony)harmony();
            if(frame==nextLight)light();
            int count=(int)Math.min(Math.min(BLOCK,frames-out),Math.min(nextHarmony,nextLight)-frame);
            Arrays.fill(left,0,count,0);Arrays.fill(right,0,count,0);
            for(Tone t:pads)t.add(left,right,count);
            for(Tone t:lights)t.add(left,right,count);
            for(int i=0;i<count;i++){
                float l=left[i]+.13f*roomR[echoR],r=right[i]+.13f*roomL[echoL];
                roomL[echoL]=l;roomR[echoR]=r;
                if(++echoL==roomL.length)echoL=0;if(++echoR==roomR.length)echoR=0;
                pcm[(out+i)*2]=pcm(l);pcm[(out+i)*2+1]=pcm(r);
            }
            out+=count;frame+=count;
        }
    }

    /** Sum of oscillator weights is one. Each voice's maximum amplitude is set at note onset. */
    private static final class Tone {
        int phase,twin,step,twinStep,life,age,attack,endRelease;
        float attackRate,releaseRate,l,r,decay,memory;
        boolean free(){return age>=life;}
        void start(int midi,int life,int attack,int release,float amplitude,float pan,double detune,boolean struck){
            double hz=440*Math.pow(2,(midi-69)/12.);
            step=step(hz);twinStep=step(hz*detune);phase=twin=0;
            this.life=life;this.attack=attack;endRelease=life-release;age=0;
            attackRate=1f/attack;releaseRate=1f/release;
            l=amplitude*(float)Math.sqrt(1-pan);r=amplitude*(float)Math.sqrt(pan);
            memory=1;decay=struck?(float)Math.exp(-2.2/life):1;
        }
        void add(float[] left,float[] right,int frames){
            int n=Math.min(frames,life-age);
            for(int i=0;i<n;i++,age++){
                float edge=age<attack?age*attackRate:age>=endRelease?(life-age)*releaseRate:1;
                float env=edge*edge*(3-2*edge);
                float body=decay==1?.67f*wave(phase)+.23f*wave(twin)+.10f*wave(2*phase)
                    :.75f*wave(phase)+.17f*wave(2*twin)+.08f*wave(3*twin);
                float sample=body*env*memory;
                left[i]+=sample*l;right[i]+=sample*r;
                phase+=step;twin+=twinStep;memory*=decay;
            }
        }
    }
}
