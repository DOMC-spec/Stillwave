package io.domc.stillwave;
import android.content.*;import java.time.*;
/** Manufacture only Android's due event, not an authorized service payload/grant. */
class WakeFixtures {
 static long arm(PlaybackService s,boolean pre){
    ZonedDateTime t=ZonedDateTime.now().plusMinutes(25);AlarmTime.Preview p=AlarmTime.preview(System.currentTimeMillis(),ZoneId.systemDefault(),t.getHour(),t.getMinute());
    if(!AlarmScheduler.scheduleAt(s,p,"sleep",.55f,.5f,pre))throw new AssertionError("arming clock");return p.at;
 }
 static Intent stage(PlaybackService s,boolean pre,long until){
    for(var e:s.am.times.entrySet()){
       Intent i=e.getKey().i;
       if(!(pre?AlarmScheduler.DAWN:AlarmScheduler.FIRE).equals(i.getAction()))continue;
       s.getSharedPreferences("wake_alarm_v1",0).edit().putLong("at",System.currentTimeMillis()+until).commit();
       return AlarmScheduler.consume(s,i);
    }return null;
 }
 static Intent finalWith(PlaybackService s,Intent payload){
    arm(s,false);Intent authorized=stage(s,false,-1);authorized.d.remove(PlaybackService.EXTRA_WAKE_SCENE);authorized.d.remove(PlaybackService.EXTRA_WAKE_MUSIC);authorized.d.remove(PlaybackService.EXTRA_WAKE_GAIN);
    authorized.d.putAll(payload.d);return authorized;
 }
}
