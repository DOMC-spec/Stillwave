package io.domc.stillwave;

/** The clock is injected in elapsedRealtime milliseconds. Device wall-clock/DST never alters countdowns. */
final class SessionTimer {
    private static final long MIN=60_000L;
    private static final int NONE=0,SLEEP=1,POMODORO=2;
    private int mode=NONE,work=25,rest=5;
    private long elapsedBeforeResume,anchor,sleepLength;
    private boolean running;
    void resume(long now){if(!running){anchor=now;running=true;}}
    void pause(long now){if(running){elapsedBeforeResume=elapsed(now); running=false;}}
    private long elapsed(long now){return elapsedBeforeResume+(running?Math.max(0,now-anchor):0);}
    private void resetClock(long now){elapsedBeforeResume=0;anchor=now;}
    void clear(long now){mode=NONE;resetClock(now);}
    void stop(){running=false;clear(0);}
    void sleep(int minutes,long now){
        if(minutes==0){clear(now);return;} mode=SLEEP;
        sleepLength=Math.max(5,Math.min(120,minutes))*MIN;resetClock(now);
    }
    void pomodoro(int workMin,int restMin,long now){
        if(workMin==0){clear(now);return;}
        work=Math.max(1,Math.min(120,workMin));rest=Math.max(1,Math.min(60,restMin));
        mode=POMODORO;resetClock(now);
    }
    boolean armed(){return mode!=NONE;}
    boolean isPomodoro(){return mode==POMODORO;}
    int workMinutes(){return work;} int breakMinutes(){return rest;}
    long sleepLeft(long now){return mode==SLEEP?Math.max(0,sleepLength-elapsed(now)):0;}
    // A confirmed bedtime session may exceed the ordinary two-hour timer. Start its
    // monotonic deadline immediately, including while media prepares; never persist or replay it.
    void untilDawn(long ms,long now){mode=SLEEP;sleepLength=Math.max(0,ms);resetClock(now);resume(now);}
    // A gain envelope within the existing untilDawn deadline, not another job or wake source.
    private long nightIntroLength(){return Math.max(1,Math.min(20*MIN,sleepLength/2));}
    boolean nightSettling(long now){return elapsed(now)<nightIntroLength();}
    float nightGain(long now){
        float t=Math.max(0,Math.min(1,elapsed(now)/(float)nightIntroLength()));
        return 1f-.28f*t*t*(3-2*t);
    }
    static final long DAWN_LEAD=300_000L,DAWN_TAIL=4000L;
    // The prelude has a wall-time-derived length; the last four seconds are only a
    // release in case Android does not deliver the independent final alarm.
    void dawn(long untilFinal,long now){
        mode=SLEEP;sleepLength=Math.max(0,Math.min(DAWN_LEAD,untilFinal))+DAWN_TAIL;
        resetClock(now);resume(now);
    }
    static float dawnGain(long left,float target){
        float rise=Math.max(0f,Math.min(1f,(DAWN_LEAD+DAWN_TAIL-left)/(float)DAWN_LEAD));
        return target*.2f*rise*Math.max(0f,Math.min(1f,left/(float)DAWN_TAIL));
    }
    static float continuedWakeGain(long left,float target,float first){
        float offset=Math.max(0,Math.min(first,target));
        return wakeGain(left,target-offset)+offset*Math.max(0f,Math.min(1f,left/4000f));
    }
    static float wakeGain(long remainingMs,float target){
        return target*Math.max(0f,Math.min(1f,(600_000L-remainingMs)/60_000f))
            * Math.max(0f,Math.min(1f,remainingMs/4000f));
    }
    boolean expired(long now){return mode==SLEEP && sleepLeft(now)==0;}
    float sleepGain(long now){return mode==SLEEP?Math.min(1f,sleepLeft(now)/4000f):1;}
    String phase(long now){
        if(!isPomodoro()) return "off";
        return elapsed(now)%((work+rest)*MIN)<work*MIN?"work":"break";
    }
    String sceneIfPhaseChanged(String rendered,long now){
        if(!isPomodoro())return null;
        String actual=phase(now);
        return actual.equals(rendered)?null:"break".equals(actual)?"relax":"focus";
    }
    long phaseLeft(long now){
        if(!isPomodoro()) return 0;
        long cycle=(work+rest)*MIN,offset=elapsed(now)%cycle;
        return offset<work*MIN ? work*MIN-offset : cycle-offset;
    }
}
