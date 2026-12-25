package io.domc.stillwave;

/** Independent interpolated layer envelopes. Replacing a fade starts at its audible point. */
final class GainRamp {
    private final float[] from, target, scratch;
    private final long[] start, duration;
    GainRamp(int n){from=new float[n];target=new float[n];scratch=new float[n];start=new long[n];duration=new long[n];}
    private float one(int i,long now){
        float t=duration[i]==0 ? 1f : Math.max(0f,Math.min(1f,(float)(now-start[i])/duration[i]));
        return t>=1?target[i]:from[i]+t*(target[i]-from[i]);
    }
    float[] at(long now) {
        for(int i=0;i<target.length;i++) scratch[i]=one(i,now);
        return scratch;
    }
    void to(float[] values,long now,long durationMs){
        for(int i=0;i<target.length;i++) toLayer(i,values[i],now,durationMs);
    }
    void toLayer(int i,float value,long now,long durationMs){
        from[i]=one(i,now);target[i]=value;start[i]=now;
        duration[i]=from[i]==value?0:Math.max(0,durationMs);
    }
    boolean moving(long now){for(int i=0;i<start.length;i++)if(now<start[i]+duration[i])return true;return false;}
}
