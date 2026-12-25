package io.domc.stillwave;

import android.media.MediaPlayer;
import android.os.Handler;
import android.os.SystemClock;

/** Actual service/engine, manually delivered native decoder callbacks and monotonic clock. */
public final class ContextLoadingHost {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void step(long ms){SystemClock.time+=ms;Handler.drain();}
    private static void start(PlaybackService s){
        s.play();check(s.queued!=null,"missing play request");s.onStartCommand(s.queued,0,1);s.queued=null;
    }
    private static void replaceWhileLoading(boolean contextual){
        PlaybackService s=new PlaybackService();s.onCreate();
        try{
            float[] levels=new float[MixProfile.KEYS.length];levels[contextual?0:MixProfile.WHITE_NOISE]=.5f;
            s.applyMix("relax",levels);s.setSleepTimer(5);start(s);
            check(s.snapshot().loading&&MediaPlayer.unprepared.size()==1,"missing initial decoder");
            MediaPlayer old=MediaPlayer.unprepared.get(0);
            MediaPlayer.OnPreparedListener stale=old.prepared;
            if(contextual)s.setContextBalance(1,0);else s.setNoiseBalance(0,.5f);
            check(s.snapshot().loading&&!s.snapshot().playing,"grouped edit reported ready before replacement");
            check(old.released&&MediaPlayer.unprepared.size()==2,"obsolete decoder not replaced");
            MediaPlayer replacement=MediaPlayer.unprepared.get(1);
            stale.onPrepared(old);step(2000);
            check(s.snapshot().loading&&!s.snapshot().playing&&!replacement.started&&
                s.snapshot().error.isEmpty()&&s.snapshot().sleepRemainingMs==300000,
                "stale callback changed loading, sound or timer");
            MediaPlayer.finish();step(500);
            check(!s.snapshot().loading&&s.snapshot().playing&&replacement.started&&
                s.snapshot().sleepRemainingMs==299500,"replacement failed to unlock transport and timer");
        }finally{s.onDestroy();}
    }
    private static void preserveUnrelatedFade(){
        PlaybackService s=new PlaybackService();s.onCreate();
        try{
            int rec=MixProfile.RECORDED_RELAX;
            float[] levels=new float[MixProfile.KEYS.length];levels[0]=.5f;levels[rec]=.2f;
            s.applyMix("relax",levels);start(s);
            MediaPlayer independent=MediaPlayer.unprepared.get(1);MediaPlayer.finish();step(500);
            levels[rec]=1;s.applyMix("relax",levels);step(1000);
            s.setContextBalance(.4f,0);step(1000);
            check(Math.abs(independent.volume-.6f*MixProfile.TRACK_GAIN)<.00001f,
                "grouped edit restarted another recording's four-second fade");
        }finally{s.onDestroy();MediaPlayer.finish();}
    }
    public static void main(String[] args){
        replaceWhileLoading(true);replaceWhileLoading(false);preserveUnrelatedFade();
        System.out.println("PASS: real service and mixer; replacement waits for current decoder, stale callback ignored, timer frozen, unrelated fade preserved");
    }
}
