package io.domc.stillwave;

import java.time.*;
import android.content.Context;

/** Real scheduler and service against deterministic framework boundaries, without device alarms. */
public final class AlarmReviewProbe {
    private static void check(boolean valid,String label){if(!valid)throw new AssertionError(label);System.out.println("PASS "+label);}
    public static void main(String[] args){
        PlaybackService s=new PlaybackService();s.onCreate();
        ZonedDateTime t=ZonedDateTime.now().plusMinutes(25);
        AlarmTime.Preview plan=AlarmTime.preview(System.currentTimeMillis(),ZoneId.systemDefault(),t.getHour(),t.getMinute());
        check(AlarmScheduler.planIdentity(s)==null,"no alarm initially");
        check(AlarmScheduler.scheduleReviewedAt(s,plan,"nature",.55f,.5f,true,null),"reviewed new plan");
        String initial=AlarmScheduler.planIdentity(s);
        check(initial!=null&&s.am.clocks.size()==2&&AlarmScheduler.hasDawn(s),"two independent OS alarms installed");
        check(AlarmScheduler.scheduleReviewedAt(s,plan,"sleep",.55f,.5f,false,initial),"reviewed replacement at same instant");
        String replaced=AlarmScheduler.planIdentity(s);
        check(replaced!=null&&!initial.equals(replaced)&&s.am.clocks.size()==1,"replacement drops old dawn and signal, retaining only new signal");
        check(!AlarmScheduler.scheduleReviewedAt(s,plan,"focus",.55f,.5f,true,initial)&&replaced.equals(AlarmScheduler.planIdentity(s))&&s.am.clocks.size()==1,"stale replacement cannot mutate current alarm");
        t=ZonedDateTime.now().plusMinutes(2);
        AlarmTime.Preview near=AlarmTime.preview(System.currentTimeMillis(),ZoneId.systemDefault(),t.getHour(),t.getMinute());
        check(!AlarmScheduler.scheduleReviewedAt(s,near,"nature",.55f,.5f,true,replaced)&&replaced.equals(AlarmScheduler.planIdentity(s))&&s.am.clocks.size()==1,"expired Dawn review rolls back new registration, preserves old");
        check(AlarmScheduler.scheduleReviewedAt(s,near,"nature",.55f,.5f,false,replaced)&&s.am.clocks.size()==1&&!AlarmScheduler.hasDawn(s),"new explicit short-horizon main signal installs");
        check(!s.snapshot().playing&&!s.snapshot().loading,"schedule has not started playback");
        AlarmScheduler.cancel(s);check(AlarmScheduler.planIdentity(s)==null&&s.am.clocks.isEmpty(),"cancel removes current plan");
        s.onDestroy();
    }
}
