package io.domc.stillwave;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import java.util.Arrays;

public final class WalkServiceHost {
    static void ok(boolean v,String m){if(!v)throw new AssertionError(m);}
    static void near(float v,float expected){ServiceHost.near(v,expected,"unexpected activity setting");}
    static void settings(){
        PlaybackService s=new PlaybackService(); s.onCreate();PlaybackService.State t=s.snapshot();
        ok(t.scene.equals("focus")&&!t.lofi&&!t.walkSync&&!t.walking,"cold settings");
        near(t.rhythm,0);near(t.walkBpm,108);near(t.effectiveBpm,108);
        ok(s.visualSignal()==AudioVisualSignal.SILENT,"idle service exposed a stale frame");
        float[] faders=t.baseLevels;
        s.setRhythm(.37f);s.setLofi(true);s.setRhythm(Float.NaN);s.setRhythm(1.01f);
        near(s.snapshot().rhythm,.37f);ok(Arrays.equals(faders,s.snapshot().baseLevels),"rhythm changed levels");
        s.selectScene("walk");near(s.snapshot().rhythm,.75f);ok(!s.snapshot().lofi,"lofi leaked across profiles");
        s.setRhythm(.26f);s.setWalkBpm(125.5f);s.setWalkBpm(Float.NaN);s.setWalkBpm(999);
        near(s.snapshot().walkBpm,125.5f);near(s.snapshot().effectiveBpm,125.5f);
        s.selectScene("relax");s.setRhythm(1);s.setLofi(true);
        near(s.snapshot().rhythm,0);ok(!s.snapshot().lofi,"active profile incorrectly available in relax");
        s.selectScene("focus");near(s.snapshot().rhythm,.37f);ok(s.snapshot().lofi,"lost focus style");
        ok(!s.snapshot().playing&&!s.snapshot().loading&&((Context)s).queued==null,"setting started playback");
        s.onDestroy();s=new PlaybackService();s.onCreate();near(s.snapshot().rhythm,.37f);
        s.selectScene("walk");near(s.snapshot().rhythm,.26f);near(s.snapshot().effectiveBpm,125.5f);
        s.getSharedPreferences("playback_audio_v1",0).d.put("walk_rhythm","wrong type");
        s.getSharedPreferences("playback_audio_v1",0).d.put("focus_lofi",3f);
        s.getSharedPreferences("playback_audio_v1",0).d.put("walk_bpm",Float.NaN);
        s.onDestroy();s=new PlaybackService();s.onCreate();ok(!s.snapshot().lofi,"malformed lofi");
        s.selectScene("walk");near(s.snapshot().rhythm,.75f);near(s.snapshot().walkBpm,108);
        s.onDestroy();System.out.println("PASS: real service activity state, per-scene persistence, malformed input, no transport/volume side effects");
    }
    public static void main(String[] args)throws Exception{settings();}
}
