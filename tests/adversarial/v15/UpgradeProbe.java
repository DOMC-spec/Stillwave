package io.domc.stillwave;
import android.content.*;
import android.os.*;
import android.media.*;
import java.time.*;
import java.util.*;

/** No UI mocks that call the service for it: explicitly dispatch the real receiver's queued intent. */
public class UpgradeProbe {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void quiet(PlaybackService s,String event){
        PlaybackService.State st=s.snapshot();
        check(!st.playing&&!st.loading&&s.queued==null,"unexpected transport: "+event);
        check(((Context)s).audio.held==null,"audio focus leaked: "+event);
    }
    static void advance(long ms){SystemClock.time+=ms; Handler.drain();}
    static void ready(){MediaPlayer.finish();Handler.drain();}
    static void dispatch(PlaybackService s,Intent intent){s.queued=null;new WakeAlarmReceiver().onReceive(s,intent);}
    static AlarmTime.Preview later(){ZonedDateTime t=ZonedDateTime.now().plusMinutes(25);return AlarmTime.preview(System.currentTimeMillis(),ZoneId.systemDefault(),t.getHour(),t.getMinute());}
    public static void main(String[] args){
        PlaybackService s=new PlaybackService();
        s.getSharedPreferences("playback_audio_v1",0).edit().putBoolean("deep_sleep",false).putBoolean("shared_audio",true).putFloat("master_volume",0).putFloat("walk_bpm",107).putBoolean("walk_sync",true).apply();
        s.onCreate();s.onBind(new Intent(s,PlaybackService.class));s.onStartCommand(null,0,9);advance(90_000);
        quiet(s,"1.4 prefs + bind + OS null restart");PlaybackService.State st=s.snapshot();
        check(!st.deepSleep&&st.sharedAudio&&st.masterVolume==0&&st.walkBpm==107,"prior audio preferences lost");
        check(s.sensors.registered==0,"cold restore subscribed to sensor");
        for(int count:new int[]{6,8,18}){
            float[] levels=new float[count];for(int i=0;i<count;i++)levels[i]=((i+1)*3%11)*.05f;
            s.applyMix("nature",levels);st=s.snapshot();check(Arrays.equals(Arrays.copyOf(levels,18),st.baseLevels),"wrong legacy mix "+count);quiet(s,"loading a saved mix");
        }
        s.setMasterVolume(.4f); // already verified old app mute; audible alarm below has explicit headroom.
        AlarmTime.Preview plan=later();check(AlarmScheduler.scheduleAt(s,plan,"nature",.43f,.27f),"register exact one shot");
        Intent obsolete=s.am.clocks.keySet().iterator().next().i;
        check(AlarmScheduler.scheduleAt(s,plan,"sleep",.41f,.68f),"replace exact one shot");
        check(s.am.clocks.size()==1,"old exact not dropped"); Intent pending=s.am.clocks.keySet().iterator().next().i;
        dispatch(s,obsolete);quiet(s,"replaced exact receiver");
        // Existing user alarm lacks later keys; seed as already-due without rewriting product clocks.
        s.getSharedPreferences("wake_alarm_v1",0).edit().remove("music").putLong("at",System.currentTimeMillis()-10).apply();
        dispatch(s,pending);check(s.queued!=null&&PlaybackService.ACTION_WAKE.equals(s.queued.getAction()),"due old alarm lost");
        Intent accepted=s.queued;s.queued=null;s.onStartCommand(accepted,0,11);ready();advance(61_000);
        st=s.snapshot();check(st.playing&&st.waking&&st.masterVolume==.4f&&st.baseLevels[7]==0,"wrong upgraded wake snapshot");
        dispatch(s,pending);check(s.queued==null,"replayed same delivery");s.stopPlayback();s.onDestroy();
        s=new PlaybackService();s.onCreate();advance(300_000);quiet(s,"post-alarm cold process");s.onDestroy();
        System.out.println("PASS: real receiver -> service -> mixer; 1.4 preferences/6,8,18 levels; replaced late tokens; old due alarm once; mute, no stale restart or sensor on bind");
    }
}
