package io.domc.stillwave;

/** A short in-memory window of step times; no step history is stored or exported. */
final class Cadence {
    private static final long WINDOW_MS=12_000, STALE_MS=2_200;
    // At most 41 valid events in 12s even at the 300ms debounce threshold.
    private final long[] times=new long[48];
    private int first,count;
    private long updated=-1;
    private float effective;

    void clear(){first=0;count=0;updated=-1;}
    private long newest(){return times[(first+count-1)%times.length];}
    void step(long ms){
        if(ms<0)return;
        if(count>0){
            long gap=ms-newest();
            if(gap<300)return;                   // duplicate, reversed or too close
            if(gap>1_400){first=0;count=0;}       // do not join separate walking bouts
        }
        while(count>0 && ms-times[first]>WINDOW_MS){first=(first+1)%times.length;count--;}
        times[(first+count)%times.length]=ms;count++;
    }
    boolean walking(long now){return count>=4 && now>=newest() && now-newest()<=STALE_MS;}
    float update(long now,float manual){
        float target=manual;
        if(walking(now)){
            float observed=(count-1)*60_000f/(newest()-times[first]);
            target=Math.max(55f,Math.min(160f,observed));
        }
        if(updated<0)effective=manual;
        else{
            double t=Math.max(0,now-updated);
            effective+=(target-effective)*(float)(-Math.expm1(-t/3000d));
            if(Math.abs(target-effective)<.02f)effective=target;
        }
        updated=now;return effective;
    }
}
