package io.domc.stillwave;

/** Sleep-only adaptation of the owner's Astra arrangement (score.hpp). Musical time is audible
 * time at 100 ticks/s, not wall time. No dynamic event queue or Android objects. */
final class SleepArrangement {
    static final int HZ=100;
    private static final int[] TONES={59,62,64,69,71}, FIELDS={59,62,64};
    static final class RandomSource {
        private int state;
        RandomSource(int seed){state=seed==0?1:seed;}
        float next(){state^=state<<13;state^=state>>>17;state^=state<<5;return (state>>>8)*(1f/16777216);}
        float range(float a,float b){return a+(b-a)*next();}
    }
    static float ease(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private final RandomSource spaces,notes,color;
    private long ticks;
    private int previousField,recent1,recent2,recent3;
    private float gapLeft,fieldLeft;
    int field=64,note;
    float light,width,life,gain,pan;
    SleepArrangement(int seed){
        spaces=new RandomSource(seed);notes=new RandomSource(seed^0x7f4a7c15);color=new RandomSource(seed^0x98abff23);
        for(int i=0;i<5;i++){spaces.next();notes.next();color.next();}
        gapLeft=spaces.range(.19f,.45f);fieldLeft=spaces.range(.68f,1.16f);
    }
    void advance(){
        float x=.60f*(1-.82f*ease(ticks++/(1080f*HZ)));
        light=.08f+.24f*x;width=.56f+.16f*x;
        if((fieldLeft-=1/(HZ*(180-84*x)))<=0){
            int choice=field;float total=0;
            for(int n:FIELDS)if(n!=field){
                float weight=n==previousField?.52f:1;total+=weight;
                if(spaces.next()*total<weight)choice=n;
            }
            previousField=field;field=choice;fieldLeft=spaces.range(.76f,1.30f);
        }
        note=0;
        if((gapLeft-=1/(HZ*(85-54*x)))>0)return;
        float total=0;
        for(int n:TONES)if(n!=recent1&&n!=recent2){
            int delta=Math.abs(field-n)%12;
            float w=delta==2||delta==10?.27f:1;
            if(n==recent3)w*=.24f;
            if(recent1!=0&&Math.abs(n-recent1)>7)w*=.22f;
            if(n==71)w*=.32f;
            if(n==field)w*=.60f;
            total+=w;if(notes.next()*total<w)note=n;
        }
        gain=color.range(.77f,1.10f);pan=color.range(-.46f,.46f);
        color.next(); // The reference shares a timbre RNG with its non-Sleep profiles.
        life=color.range(15,26);
        recent3=recent2;recent2=recent1;recent1=note;
        spaces.next(); // Original reply draw: Sleep has no replies.
        gapLeft=spaces.range(.72f,1.33f);
        if(spaces.next()<.16f)gapLeft+=spaces.range(.60f,1.12f);
    }
}
