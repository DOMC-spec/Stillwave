package io.domc.stillwave;

import android.content.*;
import android.media.*;
import static io.domc.stillwave.UpgradeProbe.*;
import static io.domc.stillwave.InteractionsProbe.*;

public final class PlaybackBoundaryProbe {
    static void loss(boolean noisy)throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();s.setSharedAudio(false);
        try{
            Morning m=new Morning(s);m.due(s,280000);dispatch(s,m.pre);sendQueued(s);ready();
            check(s.snapshot().playing&&s.snapshot().dawning,"dawn not active");
            AudioFocusRequest focus=((Context)s).audio.held;check(focus!=null,"missing dawn focus");
            if(noisy)s.route.onReceive(s,new Intent(s,PlaybackService.class).setAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            else focus.send(-2);
            focus.send(1);advance(60000);quiet(s,"old focus GAIN resumed dawn");
            check(s.am.clocks.keySet().stream().anyMatch(p->p.i==m.finale),"system interruption disarmed selected clock");
            int attempts=((Context)s).audio.asks;m.due(s,-1);dispatch(s,m.finale);sendQueued(s);ready();
            check(s.snapshot().playing&&s.snapshot().waking&&!s.snapshot().dawning&&((Context)s).audio.asks==attempts+1,"final must reacquire focus");
            s.pause();advance(1000);quiet(s,"paused final");start(s);check(s.snapshot().waking,"explicit resume lost final");
        }finally{s.stopPlayback();s.onDestroy();}
    }
    static void scoreStats()throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();AudioTrack.initialMode=0;
        try{
            float[] score=new float[18];score[MixProfile.SLEEP_MUSIC]=1;s.applyMix("sleep",score);
            int tracks=AudioTrack.tracks.size();s.setListeningStats(true);s.clearListeningStats();start(s);advance(200);
            long deadline=System.nanoTime()+2_000_000_000L;
            AudioTrack track=null;do{if(AudioTrack.tracks.size()<=tracks){Thread.sleep(10);continue;}track=AudioTrack.tracks.get(tracks);
                if(track.writes>0)break;Thread.sleep(10);}while(System.nanoTime()<deadline);
            check(track!=null&&track.writes>0&&track.frames==0,"negative case didn't hit blocked AudioTrack");
            renderTime(1600);check(total(s)==0,"blocked score-only sink was counted");
            track.mode=1;
            for(int i=0;i<30;i++){advance(50);Thread.sleep(35);}
            check(track.frames>0&&total(s)>0,"accepted PCM produced no score-only time");
            track.mode=0;renderTime(2000);long stalled=total(s);renderTime(1600);
            check(total(s)==stalled,"stale score meter continued accruing");
            s.setMasterVolume(0);advance(200);s.setMasterVolume(1);renderTime(1000);
            check(total(s)==stalled,"stale write survived a new gain epoch");
            score[MixProfile.SLEEP_MUSIC]=0;score[0]=1;s.applyMix("nature",score);advance(4500);ready();renderTime(2300);
            check(s.listeningMillis("nature")>0,"recording-only playback needs no PCM writer");
        }finally{AudioTrack.initialMode=1;s.stopPlayback();s.onDestroy();}
    }
    static String issue(PlaybackService s){return AlarmScheduler.finalIssue(s);}
    static void finalReport(int fault){
        PlaybackService s=new PlaybackService();s.onCreate();s.setMasterVolume(1);
        Morning m=new Morning(s);m.due(s,-1);
        switch(fault){case 0:s.allowForeground=false;break;case 1:s.promoteAllowed=false;break;case 2:((Context)s).audio.give=false;break;}
        dispatch(s,m.finale);if(s.queued!=null)sendQueued(s);
        if(fault==3)advance(16000);else ready();
        check(!issue(s).isEmpty(),"lost local final failure: "+fault);s.onDestroy();
        s=new PlaybackService();s.onCreate();quiet(s,"missed wake after process recreation");
        check(!issue(s).isEmpty(),"lost failure receipt on recreation");
        if(fault==1){AlarmScheduler.cancel(s);check(issue(s).isEmpty(),"clear by explicit cancellation");}
        m=new Morning(s);check(issue(s).isEmpty(),"new arm retained old warning");
        m.due(s,-1);dispatch(s,m.finale);sendQueued(s);ready();check(s.snapshot().waking&&issue(s).isEmpty(),"healthy final marked missed");
        s.stopPlayback();AlarmScheduler.cancel(s);s.onDestroy();
    }
    static void nightEase()throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();s.setMasterVolume(.8f);
        try{
            java.time.ZonedDateTime t=java.time.ZonedDateTime.now().plusHours(2);
            AlarmTime.Preview plan=AlarmTime.preview(System.currentTimeMillis(),java.time.ZoneId.systemDefault(),t.getHour(),t.getMinute());
            check(AlarmScheduler.scheduleAt(s,plan,"sleep",.55f,.5f,true),"night setup");quiet(s,"merely armed");
            check(s.startNightUntilDawn(plan.at),"explicit night refused");sendQueued(s);
            MediaPlayer rain=MediaPlayer.unprepared.get(0);ready();advance(1200);float initial=rain.volume;
            advance(10*60_000);float middle=rain.volume;advance(10*60_000);float steady=rain.volume;
            check(initial>middle&&middle>steady&&steady>initial*.55f,"no bedside easing from preparation to stable night");
            advance(25*60_000);check(rain.volume==steady&&s.snapshot().playing,"Sleep ended or continued fading at 45 minutes");
            check(s.snapshot().masterVolume==.8f&&s.snapshot().scenario==null,"intro replaced user controls or timer");
            s.pause();quiet(s,"night paused");check(AlarmScheduler.nextAt(s)==plan.at,"night pause disarmed clock");
        }finally{AlarmScheduler.cancel(s);s.stopPlayback();s.onDestroy();}
    }
    static void idleCivilTime(){
        java.util.TimeZone old=java.util.TimeZone.getDefault();java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
        PlaybackService s=new PlaybackService();s.onCreate();
        try{
            int m=java.time.LocalTime.now().toSecondOfDay()/60;
            s.setAutoSchedule((m+1440-10)%1440,(m+120)%1440);s.setSmartAuto(true);
            check(s.snapshot().scene.equals("sleep"),"expected idle night recommendation");
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("GMT+12:00"));
            check(s.snapshot().scene.equals("focus"),"idle preview ignored changed local civil minute");
            quiet(s,"refreshed idle recommendation");check(s.sensors.registered==0,"idle preview started sensor");
        }finally{s.setSmartAuto(false);s.onDestroy();java.util.TimeZone.setDefault(old);}
    }
    public static void main(String[] args)throws Exception{loss(false);loss(true);scoreStats();for(int k=0;k<4;k++)finalReport(k);nightEase();idleCivilTime();System.out.println("PASS: independently scheduled final survives route/focus interruptions; no score time from blocked writes; local failure receipts; explicit bedtime envelope and idle civil-time preview.");}
}
