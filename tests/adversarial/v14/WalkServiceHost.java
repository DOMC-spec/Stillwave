package io.domc.stillwave;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.hardware.SensorManager;
import android.hardware.SensorEventListener;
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
        s.setRhythm(.37f);s.setLofi(true);
        near(MixerEngine.instance.rhythm,.37f);ok(MixerEngine.instance.lofi,"initial Focus style not forwarded");
        s.setRhythm(Float.NaN);s.setRhythm(1.01f);
        near(s.snapshot().rhythm,.37f);ok(Arrays.equals(faders,s.snapshot().baseLevels),"rhythm changed levels");
        s.selectScene("walk");near(s.snapshot().rhythm,.75f);ok(!s.snapshot().lofi,"lofi leaked across profiles");
        s.setRhythm(.26f);s.setWalkBpm(125.5f);s.setWalkBpm(Float.NaN);s.setWalkBpm(999);
        near(s.snapshot().walkBpm,125.5f);near(s.snapshot().effectiveBpm,125.5f);
        s.selectScene("relax");s.setRhythm(1);s.setLofi(true);
        near(s.snapshot().rhythm,0);ok(!s.snapshot().lofi,"active profile incorrectly available in relax");
        s.selectScene("focus");near(s.snapshot().rhythm,.37f);ok(s.snapshot().lofi,"lost focus style");
        ok(!s.snapshot().playing&&!s.snapshot().loading&&((Context)s).queued==null,"setting started playback");
        s.onDestroy();s=new PlaybackService();s.onCreate();near(s.snapshot().rhythm,.37f);
        near(MixerEngine.instance.rhythm,.37f);ok(MixerEngine.instance.lofi,"cold saved Focus style not forwarded");
        s.setRhythm(.26f);s.setLofi(false);s.selectScene("walk");
        near(MixerEngine.instance.rhythm,.26f);ok(!MixerEngine.instance.lofi,"identical scene settings never forwarded");
        s.selectScene("focus");s.setLofi(true);
        s.selectScene("walk");near(s.snapshot().rhythm,.26f);near(s.snapshot().effectiveBpm,125.5f);
        s.getSharedPreferences("playback_audio_v1",0).d.put("walk_rhythm","wrong type");
        s.getSharedPreferences("playback_audio_v1",0).d.put("focus_lofi",3f);
        s.getSharedPreferences("playback_audio_v1",0).d.put("walk_bpm",Float.NaN);
        s.onDestroy();s=new PlaybackService();s.onCreate();ok(!s.snapshot().lofi,"malformed lofi");
        s.selectScene("walk");near(s.snapshot().rhythm,.75f);near(s.snapshot().walkBpm,108);
        s.onDestroy();System.out.println("PASS: real service activity state, per-scene persistence, malformed input, no transport/volume side effects");
    }
    static void lifecycle()throws Exception{
        PlaybackService s=new PlaybackService();s.onCreate();SensorManager sensor=s.sensors;
        ok(!s.snapshot().stepAvailable&&sensor.lookups==0,"no permission but detector queried");
        s.selectScene("walk");s.setWalkBpm(90);s.setWalkSync(true);
        ok(!s.snapshot().walkSync&&sensor.registered==0,"missing permission accepted opt-in");
        s.motionPermission=0;ok(s.snapshot().stepAvailable,"permission grant not visible");
        ServiceHost.play(s);ok(!s.snapshot().walkSync&&sensor.registered==0,"registered without opt-in");
        s.setWalkSync(true);ok(s.snapshot().walkSync&&sensor.listener!=null,"missing active listener");
        for(int i=0;i<32;i++){SystemClock.time+=500;sensor.emit(SystemClock.time);ServiceHost.advance(s,0);}
        ok(s.snapshot().walking&&s.snapshot().effectiveBpm>117,"live cadence didn't control tempo");
        near(MixerEngine.instance.bpm,s.snapshot().effectiveBpm);
        ok(s.visualSignal().rms>0,"real service did not forward live meter");
        SensorEventListener stale=sensor.listener;
        s.pause();ok(sensor.listener==null&&!s.snapshot().walking,"pause leaked walking sensor");
        ok(s.visualSignal()==AudioVisualSignal.SILENT,"pause leaked live meter");near(s.snapshot().effectiveBpm,90);
        s.play();s.onStartCommand(s.queued,0,1);ok(sensor.listener==null,"sensor while loading");
        MixerEngine.instance.prepare();ok(sensor.listener!=null&&sensor.listener!=stale,"resume didn't make new listener");
        for(int i=0;i<8;i++){SystemClock.time+=500;sensor.dispatch(stale,SystemClock.time);ServiceHost.advance(s,0);}
        ok(!s.snapshot().walking,"queued event from previous registration leaked");
        s.selectScene("focus");ok(sensor.listener==null,"scene switch left walking active");
        s.selectScene("walk");ok(sensor.listener!=null,"walk reentry missed sensor");
        s.motionPermission=-1;ServiceHost.advance(s,1001);
        ok(sensor.listener==null&&!s.snapshot().stepAvailable&&s.snapshot().playing,"revoked permission didn't fall back");
        near(s.snapshot().effectiveBpm,90);
        s.motionPermission=0;ServiceHost.advance(s,1001);ok(sensor.listener!=null,"permitted walk didn't reconnect");
        Intent alarm=new Intent(s,PlaybackService.class).setAction(PlaybackService.ACTION_WAKE)
                .putExtra(PlaybackService.EXTRA_WAKE_SCENE,"focus").putExtra(PlaybackService.EXTRA_WAKE_MUSIC,.4f);
        s.onStartCommand(WakeFixtures.finalWith(s,alarm),0,3);ok(sensor.listener==null,"wake prep leaked step sensor");
        MixerEngine.instance.prepare();ok(s.snapshot().waking&&s.snapshot().playing&&!s.snapshot().lofi,"wake inherited active style");
        near(MixerEngine.instance.rhythm,0);
        float[] beforeAlarmPad=s.snapshot().baseLevels;s.setContextBalance(.9f,.93f);
        ok(Arrays.equals(beforeAlarmPad,s.snapshot().baseLevels),"new context pad modified alarm levels");
        s.selectScene("walk");
        ok(!"walk".equals(MixerEngine.instance.scene)&&sensor.listener==null,"manual scene edit activated walking in alarm");
        near(MixerEngine.instance.rhythm,0);s.stopPlayback();ServiceHost.play(s);ok(sensor.listener!=null,"stop did not end wake");
        s.stopPlayback();ok(sensor.listener==null,"stop leaked sensor");
        ServiceHost.play(s);s.onDestroy();ok(sensor.listener==null,"service death leaked listener");
        s=new PlaybackService();s.onCreate();s.motionPermission=0;s.selectScene("walk");
        ok(s.snapshot().walkSync&&s.sensors.registered==0&&!s.snapshot().playing,"saved opt-in should not start anything");
        s.sensors.accept=false;ServiceHost.play(s);ServiceHost.advance(s,3000);
        ok(!s.snapshot().stepAvailable&&s.sensors.registered==1&&s.snapshot().playing,"register false busy loop or fake availability");near(s.snapshot().effectiveBpm,90);
        s.stopPlayback();s.setWalkSync(false);s.onDestroy();
        Build.VERSION.SDK_INT=28;s=new PlaybackService();s.onCreate();s.sensors.present=false;s.selectScene("walk");s.setWalkSync(true);
        ok(!s.snapshot().stepAvailable&&!s.snapshot().walkSync,"no detector but enabled");ServiceHost.play(s);near(s.snapshot().effectiveBpm,90);
        s.onDestroy();s=new PlaybackService();s.onCreate();s.selectScene("walk");s.setWalkSync(true);
        ServiceHost.play(s);ok(s.sensors.listener!=null,"API28 incorrectly requires API29 permission");
        s.setWalkSync(false);ok(s.sensors.listener==null,"opt-out did not unregister");s.onDestroy();Build.VERSION.SDK_INT=31;
        System.out.println("PASS: real service against simulated Android step detector: opt-in, permission, loading, cadence, stale callbacks, denial, wake, stop/death, manual fallback, pre-Q");
    }
    public static void main(String[] args)throws Exception{settings();lifecycle();}
}
