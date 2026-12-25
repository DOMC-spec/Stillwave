package io.domc.stillwave;

/** One transient arrangement. Its clock counts only actual playback. Civil time and the
 * alarm scheduler deliberately have no connection to this object. */
final class ScenarioTimeline {
    private static final long TRANSITION=2400;
    private ScenarioPlan plan;
    private boolean running;
    private long anchor,accumulated,duration;
    // On replacement or manual cancel an audible arrangement dissolves into the next gain.
    private float from=1f;
    private boolean transition;
    ScenarioPlan plan(){return plan;}
    private long elapsed(long now){return accumulated+(running?Math.max(0,now-anchor):0);}
    void start(ScenarioPlan next,int minutes,long now,boolean playing){
        if(next==null||minutes<1||minutes>120)return;
        from=gain(now);plan=next;transition=playing;duration=minutes*60_000L;
        accumulated=0;anchor=now;running=playing;
    }
    void cancel(long now,boolean playing){
        if(plan==null)return;
        from=gain(now);plan=null;transition=playing;running=playing;accumulated=0;anchor=now;
    }
    void reset(){plan=null;transition=false;from=1;running=false;accumulated=0;}
    void resume(long now){if(!running){anchor=now;running=true;}}
    void pause(long now){if(running){accumulated=elapsed(now);running=false;}}
    long remaining(long now){return plan==null?0:Math.max(0,duration-elapsed(now));}
    boolean expired(long now){return plan!=null&&remaining(now)==0;}
    private float progress(long now){return Math.min(1f,(float)elapsed(now)/duration);}
    String phase(long now){
        if(plan==null)return "";
        float p=progress(now);
        return p<.22f?"Начало":p<.78f?"Основная часть":"Завершение";
    }
    private static float smooth(float t){
        t=Math.max(0f,Math.min(1f,t));return t*t*(3-2*t);
    }
    private static float blend(float a,float b,float t){return a+(b-a)*smooth(t);}
    /** Relative prominence of the live score. Focus builds and releases the melody;
     * sleep and restorative programs thin it out rather than becoming more insistent. */
    float scorePresence(long now){
        if(plan==null)return 1f;
        boolean builds=plan==ScenarioPlan.DEEP_WORK||plan==ScenarioPlan.READING||plan==ScenarioPlan.PROGRAMMING||plan==ScenarioPlan.RELAX;
        float p=progress(now),first=builds?.56f:.92f,middle=builds?1f:.62f,last=builds?.58f:.28f;
        return p<.48f?blend(first,middle,p/.48f):p<.68f?middle:blend(middle,last,(p-.68f)/.32f);
    }
    float gain(long now){
        if(plan==null&&!transition)return 1f;
        long ms=elapsed(now);
        float target=1f;
        if(plan!=null){
            float p=progress(now);
            if(p<.44f)target=blend(plan.entry,plan.body,p/.44f);
            else if(p<.68f)target=plan.body;
            else target=blend(plan.body,plan.settle,(p-.68f)/.32f);
            // The final six seconds tend all the way to silence, not a sounding abrupt stop.
            target*=smooth(remaining(now)/6000f);
        }
        return transition&&ms<TRANSITION?blend(from,target,ms/(float)TRANSITION):target;
    }
    long nextTick(long now){
        if(transition&&elapsed(now)<TRANSITION)return 45;
        if(plan==null)return 1000;
        long left=remaining(now);
        return Math.max(1,Math.min(left,left<=6200?45:duration<=300_000?250:1000));
    }
}
