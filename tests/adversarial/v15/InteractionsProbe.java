package io.domc.stillwave;

import android.app.PendingIntent;
import android.content.*;
import android.media.*;
import android.os.*;
import java.time.*;
import java.util.*;
import static io.domc.stillwave.UpgradeProbe.*;

/** Independent public-boundary interactions, including the hand-off from the actual alarm receiver. */
public final class InteractionsProbe {
    static int sequence;
    static final class Morning {
        final long at; Intent pre,finale;
        Morning(PlaybackService s){
            AlarmTime.Preview plan=later();at=plan.at;
            check(AlarmScheduler.scheduleAt(s,plan,"nature",.45f,.68f,true),"cannot register dawn");
            check(s.am.clocks.size()==2,"expected distinct dawn and exact final clocks");
            for(Map.Entry<PendingIntent,Long> e:s.am.clocks.entrySet()){
                if(e.getValue()==at)finale=e.getKey().i;
                else if(e.getValue()==at-300_000)pre=e.getKey().i;
            }
            check(pre!=null&&finale!=null,"wrong wall-clock instants");
        }
        // Synthesize the OS delivery clock in the persisted ticket; same token and receiver
        // as a real registration. No real-time punctuality or Android power guarantee is implied.
        void due(PlaybackService s,long in){s.getSharedPreferences("wake_alarm_v1",0).edit().putLong("at",System.currentTimeMillis()+in).commit();}
    }
    static void sendQueued(PlaybackService s){Intent q=s.queued;check(q!=null,"missing queued service dispatch");s.queued=null;s.onStartCommand(q,0,++sequence);}
    static void start(PlaybackService s){s.play();sendQueued(s);ready();check(s.snapshot().playing,"explicit Play didn't resolve");}
    static long total(PlaybackService s){long n=0;for(String scene:new String[]{"focus","relax","nature","sleep","walk","wake"})n+=s.listeningMillis(scene);return n;}
    static void renderTime(long ms){while(ms>0){long step=Math.min(ms,50);advance(step);ms-=step;}}
    static void near(long actual,long expected,String note){check(Math.abs(actual-expected)<=1100,note+": "+actual+" vs "+expected);}
    static void coldNight(PlaybackService s){int m=LocalTime.now().toSecondOfDay()/60;s.setAutoSchedule((m+1440-60)%1440,(m+180)%1440);s.setSmartAuto(true);}
    static void autoScenarioStats(){
        PlaybackService s=new PlaybackService();s.onCreate();quiet(s,"fresh 1.5");
        check(!s.snapshot().smartAuto&&!s.listeningStatsEnabled(),"monitoring opted in by default");
        s.setListeningStats(true);s.setMasterVolume(.45f);coldNight(s);
        check(s.snapshot().smartAuto&&"sleep".equals(s.snapshot().scene),"night auto failed");quiet(s,"night auto");
        s.setLevel(6,0);s.setScenario(ScenarioPlan.POWER_NAP,1);
        s.play();sendQueued(s);advance(7_500);
        check(s.snapshot().loading&&total(s)==0&&s.snapshot().scenarioRemainingMs==60_000,"loading counted toward scenario or stats");
        ready();renderTime(15_000);check(s.snapshot().levels[6]==0,"user mute lost in scenario");
        near(total(s),15_000,"actual audible stats");check(s.snapshot().scenarioRemainingMs==45_000,"playback progress");
        s.pause();long seen=total(s);advance(180_000);check(total(s)==seen&&s.snapshot().scenarioRemainingMs==45_000,"idle time counted");
        for(int i=0;i<1000;i++){s.snapshot();check(total(s)==seen,"render-free UI reads mutated totals");}
        start(s);renderTime(15_000);near(total(s)-seen,15_000,"resume stats");check(s.snapshot().scenario==ScenarioPlan.POWER_NAP,"resume clock");
        float[] mix=new float[8];mix[1]=.39f;mix[5]=.70f;
        s.applyMix("nature",mix);
        check(s.snapshot().scenario==null&&!s.snapshot().smartAuto,"manual named mix did not exit automation");
        check(Arrays.equals(s.snapshot().baseLevels,Arrays.copyOf(mix,18)),"manual mix overwritten");
        ready();renderTime(5_000);s.stopPlayback();long all=total(s);near(all,35_000,"aggregates not additive");
        s.onDestroy();advance(9*60*60*1000L);PlaybackService fresh=new PlaybackService();fresh.onCreate();
        check(total(fresh)==all&&fresh.listeningStatsEnabled(),"service downtime added or lost checkpointed time");quiet(fresh,"recreate after named mix");
        fresh.clearListeningStats();check(total(fresh)==0,"clear totals");fresh.setListeningStats(false);fresh.onDestroy();
        System.out.println("PASS: night auto + muted layer + pending decoder -> Nap -> pause/read x1000/resume -> legacy manual mix; opted-in totals exclude 7.5s buffering, 3min pause and 9h downtime");
    }
    static void race(int mode){
        PlaybackService s=new PlaybackService();s.onCreate();s.setListeningStats(false);s.setMasterVolume(mode==6?0:.55f);
        s.setScenario(ScenarioPlan.WIND_DOWN,1);Morning alarm=new Morning(s);
        dispatch(s,alarm.pre);quiet(s,"T-25min premature dawn");dispatch(s,alarm.finale);quiet(s,"premature final");
        alarm.due(s,220_000);dispatch(s,alarm.pre);check(s.queued!=null,"valid dawn delivery lost");Intent pre=s.queued;s.queued=null;
        if(mode==0){AlarmScheduler.cancel(s);s.onStartCommand(pre,0,++sequence);ready();quiet(s,"cancel in receiver->service gap");dispatch(s,alarm.finale);quiet(s,"canceled exact");}
        if(mode==1){s.onStartCommand(pre,0,++sequence);ready();advance(15_000);
            check(s.snapshot().playing&&s.snapshot().dawning&&s.snapshot().scenario==null,"dawn didn't preempt armed Wind-down");
            s.pause();advance(60_000);quiet(s,"user pause in dawn");dispatch(s,alarm.finale);quiet(s,"final after dismissing dawn");}
        if(mode==2){
            alarm.due(s,-5);dispatch(s,alarm.finale);Intent finalTicket=s.queued;check(finalTicket!=null,"selected-time event missing while dawn queued");s.queued=null;
            s.onStartCommand(pre,0,++sequence);ready();quiet(s,"stale queued dawn outran final");
            s.onStartCommand(finalTicket,0,++sequence);ready();advance(60_100);
            check(s.snapshot().playing&&s.snapshot().waking&&!s.snapshot().dawning&&s.snapshot().scenario==null,"final did not supersede queued dawn");check(s.snapshot().masterVolume==.55f,"unexpected master override");
            s.stopPlayback();dispatch(s,alarm.finale);quiet(s,"replayed final");s.onStartCommand(finalTicket,0,++sequence);ready();quiet(s,"replayed final ticket");}
        if(mode==3){
            start(s); // User starts the separately armed sleep scene, not the queued auto alarm.
            s.onStartCommand(pre,0,++sequence);ready();check(s.snapshot().playing&&s.snapshot().dawning,"no dawn during Wind-down");
            alarm.due(s,-5);dispatch(s,alarm.finale);sendQueued(s);ready();check(s.snapshot().playing&&s.snapshot().waking&&!s.snapshot().dawning,"no exact promotion during dawn");
            dispatch(s,alarm.pre);check(s.queued==null,"late pre after final");s.stopPlayback();quiet(s,"manual stop at final");}
        if(mode==4){s.am.exact=false;s.onStartCommand(pre,0,++sequence);ready();quiet(s,"revoked in dispatch gap");dispatch(s,alarm.finale);quiet(s,"revoked exact");}
        if(mode==5){s.onStartCommand(pre,0,++sequence);ready();check(s.snapshot().dawning,"failed dawn setup");s.onDestroy();
            PlaybackService restarted=new PlaybackService();restarted.onCreate();quiet(restarted,"cold process during prelude");
            alarm.due(restarted,-8);dispatch(restarted,alarm.finale);sendQueued(restarted);ready();check(restarted.snapshot().playing&&restarted.snapshot().waking&&!restarted.snapshot().dawning,"independent OS final lost at process recreation");
            restarted.stopPlayback();restarted.onDestroy();return;}
        if(mode==6){s.onStartCommand(pre,0,++sequence);ready();quiet(s,"muted dawn disallowed");
            alarm.due(s,-5);dispatch(s,alarm.finale);sendQueued(s);ready();quiet(s,"muted final disallowed");
            for(AudioTrack track:AudioTrack.tracks)check(!track.playing||track.volume==0,"mute bypassed by wake");
            s.setMasterVolume(.40f);advance(90_000);quiet(s,"unmute replayed old morning");}
        s.stopPlayback();s.onDestroy();
    }
    static void queuedPreludeTransport(int mode){
        PlaybackService s=new PlaybackService();s.onCreate();s.setMasterVolume(.55f);
        try{
            Morning alarm=new Morning(s);
            if(mode==2){check(s.startNightUntilDawn(AlarmScheduler.nextAt(s)),"night setup");sendQueued(s);ready();}
            else start(s);
            alarm.due(s,220_000);dispatch(s,alarm.pre);Intent pre=s.queued;s.queued=null;
            check(pre!=null&&!s.snapshot().dawning,"prelude queued but not active");
            if(mode==1)s.stopPlayback();else if(mode==2)check(s.clearSessionTimer(s.snapshot().sessionRevision),"night clear refused");else s.pause();
            check(s.am.clocks.keySet().stream().anyMatch(p->p.i==alarm.finale),"ordinary transport disarmed independent main: "+mode);
            s.onStartCommand(pre,0,++sequence);ready();quiet(s,"ordinary transport must revoke queued prelude");
            alarm.due(s,-1);dispatch(s,alarm.finale);sendQueued(s);ready();
            check(s.snapshot().playing&&s.snapshot().waking&&!s.snapshot().dawning,"independent main did not fire");
        }finally{s.stopPlayback();AlarmScheduler.cancel(s);s.onDestroy();}
    }
    static void replacedMorning(){
        PlaybackService s=new PlaybackService();s.onCreate();s.setMasterVolume(.55f);
        try{
            Morning old=new Morning(s);long at=AlarmScheduler.nextAt(s);String oldId=AlarmScheduler.planIdentity(s);
            java.time.ZonedDateTime date=java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault());
            AlarmTime.Preview same=AlarmTime.preview(System.currentTimeMillis(),date.getZone(),date.getHour(),date.getMinute());
            check(AlarmScheduler.scheduleAt(s,same,"sleep",.55f,.5f,true),"same-time replacement refused");
            check(!s.startNightUntilDawn(at,oldId),"stale night offer started a replacement");
            quiet(s,"stale night offer");
            check(s.startNightUntilDawn(at,AlarmScheduler.planIdentity(s)),"current offer refused");
            sendQueued(s);ready();s.pause();check(AlarmScheduler.nextAt(s)==at,"bedtime pause cancelled current clock");
            AlarmScheduler.cancel(s);
            old=new Morning(s);old.due(s,220000);dispatch(s,old.pre);sendQueued(s);ready();
            check(s.snapshot().dawning,"old prelude not active");
            Morning newAlarm=new Morning(s);String newId=AlarmScheduler.planIdentity(s);
            s.stopPlayback();check(newId.equals(AlarmScheduler.planIdentity(s)),"stale active Dawn stopped new clock");
        }finally{s.stopPlayback();AlarmScheduler.cancel(s);s.onDestroy();}
    }
    static void timerIdentity(){
        PlaybackService s=new PlaybackService();s.onCreate();
        try{
            s.setSleepTimer(30);long old=s.snapshot().sessionRevision;
            s.setSleepTimer(30);check(s.snapshot().sessionRevision!=old,"same-duration replacement preserved stale timer identity");
            check(!s.clearSessionTimer(old)&&s.snapshot().sleepRemainingMs>0,"old clear removed new sleep");
            long replacement=s.snapshot().sessionRevision;s.setPomodoro(25,5);
            check(!s.clearSessionTimer(replacement)&&s.snapshot().pomodoro,"old clear removed new Pomodoro");
            check(s.clearSessionTimer(s.snapshot().sessionRevision)&&!s.snapshot().pomodoro,"current clear refused");
        }finally{s.stopPlayback();s.onDestroy();}
    }
    public static void main(String[] args){timerIdentity();replacedMorning();for(int mode=0;mode<3;mode++)queuedPreludeTransport(mode);autoScenarioStats();for(int i=0;i<7;i++)race(i);System.out.println("PASS: 7 cross-boundary Dawn/sleep races: stale receiver & service, cancel, pause, reversed delivery, live promotion, revoked permission, recreated service; real 18-lane mixer/adapter, simulated OS");}
}
