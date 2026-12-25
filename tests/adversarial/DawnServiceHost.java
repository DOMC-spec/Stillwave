package io.domc.stillwave;
import android.content.*;import android.os.*;
public class DawnServiceHost {
 static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
 static PlaybackService open(){PlaybackService s=new PlaybackService();s.onCreate();return s;}
 static void send(PlaybackService s,Intent i){ok(i!=null,"missing ticket");s.onStartCommand(i,0,12);MixerEngine.instance.prepare();}
 static void pre(PlaybackService s){WakeFixtures.arm(s,true);send(s,WakeFixtures.stage(s,true,299000));ok(s.snapshot().playing&&s.snapshot().dawning,"dawn not playing");}
 public static void main(String[] args)throws Exception{
    PlaybackService s=open();long t=WakeFixtures.arm(s,true);
    ok(!s.snapshot().playing&&s.queued==null,"arming played Sleep automatically");
    ok(!s.startNightUntilDawn(t-1),"unconfirmed date");
    ok(s.startNightUntilDawn(t)&&s.queued!=null,"explicit night");
    s.onStartCommand(s.queued,0,1);MixerEngine.instance.prepare();
    ok(s.snapshot().playing&&!s.snapshot().waking&&"sleep".equals(s.snapshot().scene)&&s.snapshot().sleepRemainingMs>0,"night should be bounded and not Wake");
    s.pause();ok(!s.snapshot().playing&&AlarmScheduler.nextAt(s)==t,"night pause must leave independently chosen morning armed");
    Intent dawn=WakeFixtures.stage(s,true,299000);send(s,dawn);ServiceHost.advance(s,148000);
    float half=MixerEngine.instance.master;ok(half>.04f&&half<.07f,"rising dawn envelope "+half);
    long rev=s.snapshot().mixRevision;int asks=((Context)s).audio.asks;Intent finalWake=WakeFixtures.stage(s,false,-1);
    send(s,finalWake);ServiceHost.advance(s,1);
    ok(s.snapshot().playing&&s.snapshot().waking&&!s.snapshot().dawning&&s.snapshot().mixRevision==rev&&((Context)s).audio.asks==asks,"main reopened sound or duplicated focus");
    ok(Math.abs(MixerEngine.instance.master-half)<.001f,"main dropped or jumped");
    send(s,dawn);send(s,finalWake);ok(s.snapshot().mixRevision==rev,"service replay");
    ServiceHost.advance(s,60001);ServiceHost.near(MixerEngine.instance.master,.55f,"final never reached target");
    s.pause();long frozen=s.snapshot().wakeRemainingMs;ServiceHost.advance(s,45000);
    ok(!s.snapshot().playing&&s.snapshot().wakeRemainingMs==frozen,"final auto-resumed after pause");ServiceHost.play(s);
    ok(s.snapshot().waking&&!s.snapshot().dawning,"explicit Resume lost final");
    s.stopPlayback();pre(s);s.pause();ok(WakeFixtures.stage(s,false,-1)==null&&!s.snapshot().playing,"dawn pause replay");
    pre(s);AlarmScheduler.cancel(s);ServiceHost.advance(s,1001);ok(!s.snapshot().playing,"cancel leaked prelude");
    pre(s);s.setMasterVolume(0);ok(!s.snapshot().playing&&WakeFixtures.stage(s,false,-1)==null,"mute left hidden ritual");
    s.setMasterVolume(1);WakeFixtures.arm(s,true);send(s,WakeFixtures.stage(s,true,20000));ServiceHost.advance(s,25000);
    ok(!s.snapshot().playing,"prelude became an unconfirmed final");send(s,WakeFixtures.stage(s,false,-1));ok(s.snapshot().playing&&!s.snapshot().dawning,"independent main lost on natural pre-release");
    s.stopPlayback();WakeFixtures.arm(s,true);Intent early=s.am.last.i;
    s.getSharedPreferences("wake_alarm_v1",0).edit().putLong("at",System.currentTimeMillis()+240000).commit();
    s.queued=null;s.allowForeground=false;new WakeAlarmReceiver().onReceive(s,early);
    ok(s.queued==null&&!s.snapshot().playing,"denied FGS played pre");s.allowForeground=true;
    Intent last=s.am.times.keySet().iterator().next().i;
    s.getSharedPreferences("wake_alarm_v1",0).edit().putLong("at",System.currentTimeMillis()-1).commit();
    new WakeAlarmReceiver().onReceive(s,last);send(s,s.queued);ok(s.snapshot().playing&&!s.snapshot().dawning,"receiver after denied pre did not deliver exact final");
    s.stopPlayback();s.setMasterVolume(0);WakeFixtures.arm(s,false);send(s,WakeFixtures.stage(s,false,-1));s.setMasterVolume(1);ServiceHost.advance(s,1001);
    ok(!s.snapshot().playing&&!s.snapshot().loading,"unmute resumed skipped alarm");s.onDestroy();
    System.out.println("PASS: real scheduler + real service, explicit bounded bedtime, rising dawn, gapless same-stream final, dismiss/replacement/replay/0% and independent fallback (simulated framework).");
 }
}
