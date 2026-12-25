package io.domc.stillwave;

/** Walk and rolled-key performers adapted from the supplied original Astra 6.3 Part.java.
 * Receives sixteenth events from ActivityScore; no clock, transport, thread or fixed D bed.
 * The original phrase planner, microtiming and synthesis are retained. */
final class ActivityPart {
    static final int LOFI=1, WALK=2;
    private static final int RATE=EndlessScore.RATE;
    private static final float[] SINE=new float[2049];
    static {
        for (int i=0;i<2048;i++) SINE[i]=(float)Math.sin(i*(2*Math.PI/2048));
    }
    // Unsigned Q0.32 phase. Overflow wraps; only oscillator phases use this.
    static float sine(int phase) {
        int i=phase>>>21;
        return SINE[i]+(SINE[i+1]-SINE[i])*((phase&2097151)*(1f/2097152));
    }
    static int increment(double hz) { return (int)(hz*(4294967296.0/RATE)+.5); }
    static double hz(int midi) { return 440*Math.pow(2,(midi-69)/12.0); }
    static float curve(float t) {
        return t<=0 ? 0 : t>=1 ? 1 : t*t*(3-2*t);
    }
    static final class Random {
        int x;
        Random(int seed) {
            x=seed==0 ? 0x7d1e73 : seed;
            for (int i=0;i<6;i++) bits();
        }
        int bits() { x^=x<<13; x^=x>>>17; x^=x<<5; return x; }
        float unit() { return (bits()>>>8)*(1f/16777216); }
        int pick(int count) { return (int)(unit()*count); }
        float between(float a, float b) { return a+(b-a)*unit(); }
    }

    private static final int[][] SOFT={
        {38,53,60,64,69,72}, {41,57,60,64,67,72}, {43,55,59,64,69,74},
        {33,55,60,64,67,74}, {36,52,55,62,67,69}, {40,55,59,62,66,71}};
    private static final int[][] BRIGHT={
        {38,54,57,62,64,69}, {35,54,57,62,66,71}, {43,55,59,62,69,71},
        {33,52,57,61,64,71}, {40,55,59,62,66,71}};
    private static final int[] PENTATONIC={0,0,2,2,4,4,7,7,7,9,9,12};
    private static final int KICK=0, SNAP=1, HAT=2, BASS=3, KEY=4;
    private static int bit(int n) { return 1<<n; }

    private final int style, tonic;
    private final int[][] palette;
    private final Random plan,play,noise;
    private final Voice[] pool=new Voice[24];
    private int chord,prior=-1,hold,phrase,anchor,contour,lastTop=-1;
    private int bassMask,keyMask,hatMask,kickMask,snapMask;
    private int step,wait=-1,barLength;
    private float shade,swing,duck;
    int dropped,size,bars,changed;
    float left,right,sendL,sendR;

    ActivityPart(int style,int seed,int tonic) {
        this.style=style;this.tonic=tonic;
        palette=style==LOFI?SOFT:BRIGHT;
        plan=new Random(seed); play=new Random(plan.bits()); noise=new Random(plan.bits());
        for(int i=0;i<pool.length;i++) pool[i]=new Voice();
    }
    void schedule(int s,double tempo) {
        step=s;
        if(s==0) planBar();
        double cell=RATE*15.0/tempo;
        barLength=(int)(16*cell);
        // Only odd sixteenths swing. Quarter notes always use the master clock.
        wait=(s&1)==0 ? 0 : (int)(cell*(swing+plan.between(0,.026f)));
    }
    void mutePending() { wait=-1; }
    private void planBar() {
        int oldBass=bassMask, oldKey=keyMask, oldHat=hatMask;
        if(hold==0) {
            if(bars!=0) {
                int n=(chord+1+plan.pick(palette.length-1))%palette.length;
                if(n==prior && plan.unit()<.62f) {
                    n=(n+1)%palette.length;
                    if(n==chord) n=(n+1)%palette.length;
                }
                prior=chord; chord=n;
            }
            hold=style==LOFI ? 2+plan.pick(2) : 1+plan.pick(3);
        }
        hold--;
        if(phrase==0) {
            phrase=4+plan.pick(6);
            anchor=1+plan.pick(3);
            contour=plan.pick(2)==0 ? 1 : -1;
            shade=plan.between(.66f,1.05f);
        }
        boolean space=phrase--==1;
        snapMask=bit(4)|bit(12);
        if(style==LOFI) {
            swing=plan.between(.105f,.17f);
            kickMask=1 | bit(plan.unit()<.57f?10:8);
            if(plan.unit()<.46f) kickMask|=bit(plan.unit()<.6f?7:14);
            bassMask=1 | bit(plan.unit()<.6f?8:10);
            if(plan.unit()<.47f) bassMask|=bit(6);
            hatMask=0x5555 ^ bit(2*plan.pick(8));
            if(plan.unit()<.6f)hatMask|=bit(3+4*plan.pick(4));
            keyMask=1 | bit(5+plan.pick(3));
            if(plan.unit()<.75f)keyMask|=bit(10+plan.pick(5));
            if(space) { hatMask&=0x0515; keyMask=1; }
        } else {
            swing=.025f;
            kickMask=bit(0)|bit(8);
            if(plan.unit()<.64f) kickMask|=bit(plan.unit()<.55f?6:14);
            bassMask=0x1111 | bit(6+8*plan.pick(2));
            hatMask=0x5555 | bit(3+4*plan.pick(4));
            keyMask=0x4444 ^ bit(2+4*plan.pick(4));
            keyMask|=bit(1+2*plan.pick(8));
            if(space) { keyMask&=0x0455; bassMask&=0x1555; }
        }
        if(bars>0 && oldKey==keyMask && oldBass==bassMask && oldHat==hatMask)
            hatMask^=bit(15);
        if(bars>0 && (oldBass!=bassMask || oldKey!=keyMask || oldHat!=hatMask)) changed++;
        bars++;
    }
    private void start(int kind,int midi,float level,float pan,float seconds,int delay,float color) {
        if(size==pool.length) { dropped++; return; }
        // Retune only musical voices (not drum resonances). Map each supplied voicing to
        // the nearest tone of the shared pentatonic collection, D2 -> session bass tonic.
        if(kind==KEY || kind==BASS) {
            int relative=midi-38,octave=Math.floorDiv(relative,12);
            midi=tonic-12+12*octave+PENTATONIC[Math.floorMod(relative,12)];
        }
        pool[size++].init(kind,midi,level,pan,seconds,delay,color,style);
    }
    private void playStep() {
        int mask=bit(step);
        boolean main=(step&3)==0;
        boolean soft=style==LOFI;
        int[] notes=palette[chord];
        float vel=play.between(.89f,1.04f);
        float beat=barLength/(4f*RATE);
        if((kickMask&mask)!=0) {
            start(KICK,0,vel*(main?1:.73f)*(soft?.046f:.057f),0,
                  .33f,0,1);
            duck=1;
        }
        if((snapMask&mask)!=0) {
            start(SNAP,0,vel*(soft?.025f:.028f),.055f,.24f,
                soft?play.pick(235)+108:0,1);
        }
        if((hatMask&mask)!=0) {
            boolean off=(step&3)==2;
            float v=vel*(soft?.013f:.019f)*(off?1:main?.69f:.46f);
            start(HAT,0,v,play.between(-.39f,.39f),.091f,play.pick(50),1);
        }
        if((bassMask&mask)!=0) {
            int pitch=notes[0];
            if(soft && step!=0 && play.unit()<.52f) pitch+=7;
            if(style==WALK && step!=0) pitch+=main?(step==8?0:7):12;
            float dur=soft?beat*1.48f:beat*.88f;
            start(BASS,pitch,vel*.032f*(main || soft || (step&3)==2?1:.73f),0,dur,0,shade);
        }
        if((keyMask&mask)==0) return;
        if(soft && (step==0 || (step>=5 && step<8 && play.unit()<.54f))) {
            // Lightly rolled electric piano, with a different voicing on the pickup.
            int first=step==0?1:2;
            int roll=play.pick(212)+92;
            for(int j=first;j<first+4;j++) {
                start(KEY,notes[j],.0145f*vel*play.between(.78f,1.08f),
                      (j-2.7f)*.16f,beat*play.between(2.2f,3.55f),roll*(j-first),shade);
            }
        } else {
            int top=anchor+(step>=8?contour:0)+play.pick(2);
            top=Math.max(1,Math.min(5,top));
            if(top==lastTop && play.unit()<.82f) top+=top==5?-1:1;
            lastTop=top;
            start(KEY,notes[top],vel*(soft?.017f:.023f),
                  play.between(-.36f,.36f),beat*(soft?1.50f:1.04f),0,shade);
            if(!soft && play.unit()<.46f)
                start(KEY,notes[top<=2?top+2:top-2],.011f,.24f,beat*.68f,184,shade);
        }
    }

    void tick(boolean playNow,float keys,float bass,float drums,float hats) {
        if(wait>=0 && wait--==0 && playNow) playStep();
        float dl=0,dr=0,kl=0,kr=0,sub=0;
        float n=noise.unit()*2-1;
        for(int i=0;i<size;) {
            Voice v=pool[i];
            float sample=v.next(n);
            if(v.kind==KEY) {
                kl+=sample*(1-v.pan); kr+=sample*(1+v.pan);
            } else if(v.kind==BASS) {
                sub+=sample;
            } else {
                sample*=v.kind==HAT?hats:drums;
                dl+=sample*(1-v.pan); dr+=sample*(1+v.pan);
            }
            if(v.remaining<=0) {
                pool[i]=pool[--size]; pool[size]=v;
            } else i++;
        }
        duck*=.99950f;
        if(duck<1e-8f) duck=0;
        sub*=bass*(1-.49f*drums*duck);
        float k=keys*(1-.27f*drums*duck);
        sendL=kl*k; sendR=kr*k;
        left=dl+sub+sendL; right=dr+sub+sendR;
    }

    private static final class Voice {
        int kind,remaining,delay,p,q,dp,dq,age;
        float pan,level,decay,attack,tail,filter,smoothed,tone,color,mod,modDecay;
        void init(int type,int note,float gain,float pos,float life,int lag,float shade,int style) {
            kind=type; pan=pos; delay=lag; remaining=(int)(life*RATE);
            p=q=age=0; filter=0;
            level=gain; color=shade;
            boolean soft=style==LOFI;
            smoothed=0;
            // Warm only the noise exciters; the pitched kick, FM attack and bass stay intact.
            // Raw B Walk's broadband snare/hat could exceed the app's adjacent-sample budget.
            tone=(type==SNAP||type==HAT)?(soft?.27f:.31f):(soft?.39f:.56f);
            double f=type==KICK?(soft?57:62):type==SNAP?(soft?169:202):hz(note);
            dp=increment(f);
            dq=increment(f*(type==SNAP?1.79:soft?2.002:2.992));
            float rise=type==KICK?.0018f:type==SNAP?.0024f:type==HAT?.0014f:
                       type==BASS?.006f:soft?.016f:.0055f;
            attack=1/(rise*RATE);
            tail=1/(RATE*Math.min(.042f,life*.22f));
            float falls=type==KICK?3.9f:type==SNAP?5.4f:type==HAT?5.1f:type==BASS?2.3f:3.85f;
            decay=(float)Math.exp(-falls/remaining);
            // FM depth stored in unsigned-phase units. Kick uses a decaying pitch offset.
            mod=type==KICK?increment(soft?79:112):(float)(683565276.0*shade*(soft?.53:.78));
            modDecay=(float)Math.exp(-1.0/(RATE*(type==KICK?.020:soft?.19:.075)));
        }
        float next(float noise) {
            if(delay>0) { --delay; return 0; }
            float sample;
            if(kind==KICK) {
                p+=dp+(int)mod;
                sample=sine(p)+.29f*sine(2*p)+.20f*sine(3*p)
                     +tone*(.24f*sine(4*p)+.19f*sine(5*p)+.13f*sine(7*p));
            } else if(kind==SNAP) {
                p+=dp; q+=dq;
                filter+=.21f*(noise-filter);
                smoothed+=tone*((noise-filter)-smoothed);
                sample=.58f*sine(p)+.34f*sine(q)+1.08f*smoothed;
            } else if(kind==HAT) {
                filter+=.48f*(noise-filter);
                smoothed+=tone*((noise-filter)-smoothed);
                sample=1.65f*smoothed;
            } else if(kind==BASS) {
                p+=dp;
                sample=sine(p)+color*(.43f*sine(2*p)+.32f*sine(3*p)+.19f*sine(4*p)+.11f*sine(6*p));
            } else {
                p+=dp; q+=dq;
                sample=sine(p+(int)(mod*sine(q)))+.22f*color*sine(2*p)
                      +.12f*sine(3*p)+tone*.16f*sine(5*p);
            }
            float v=sample*level*curve(++age*attack)*curve(remaining*tail);
            level*=decay; mod*=modDecay;
            --remaining;
            return v;
        }
    }

    // Damped, orthogonal four-line feedback. Each line is a fixed circular buffer.
    static final class Space {
        final float[] a=new float[1249], b=new float[1777], c=new float[2111], d=new float[2683];
        int i,j,k,m;
        float x,y,z,t,left,right;
        private boolean ringing;
        void mix(float weight,float l,float r) {
            if(weight==0){
                if(ringing){
                    // The return is already inaudible. Do not retain stale reflections, or
                    // spend cycles on a denormal feedback tail for the rest of a techno session.
                    java.util.Arrays.fill(a,0);java.util.Arrays.fill(b,0);
                    java.util.Arrays.fill(c,0);java.util.Arrays.fill(d,0);
                    i=j=k=m=0;x=y=z=t=left=right=0;ringing=false;
                }
                return;
            }
            ringing=true;
            x+=.47f*(a[i]-x); y+=.47f*(b[j]-y);
            z+=.47f*(c[k]-z); t+=.47f*(d[m]-t);
            float u=x+y,v=x-y,w=z+t,h=z-t;
            a[i]=l+.375f*(u+w); b[j]=r+.375f*(v+h);
            c[k]=-r+.375f*(u-w); d[m]=l+.375f*(v-h);
            if(++i==a.length)i=0;
            if(++j==b.length)j=0;
            if(++k==c.length)k=0;
            if(++m==d.length)m=0;
            left=.19f*(v+w); right=.19f*(u-h);
        }
    }
}
