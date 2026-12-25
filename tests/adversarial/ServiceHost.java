package io.domc.stillwave;
import android.content.*;import android.os.*;import android.media.*;import java.util.*;import java.lang.reflect.*;
public class ServiceHost {
 static void ck(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 static void near(float v,float expected,String msg){ck(Float.isFinite(v)&&Math.abs(v-expected)<.0002f,msg+": "+v+" vs "+expected);}
 static void play(PlaybackService s){s.play();Intent q=((Context)s).queued;ck(q!=null,"missing explicit service request");s.onStartCommand(q,0,1);((Context)s).queued=null;MixerEngine.instance.prepare();ck(s.snapshot().playing,"cannot play");}
 static void advance(PlaybackService s,long delta)throws Exception{SystemClock.time+=delta;Field f=PlaybackService.class.getDeclaredField("main");f.setAccessible(true);((Handler)f.get(s)).runDue();}
 static void noisy(PlaybackService s)throws Exception{Field f=PlaybackService.class.getDeclaredField("unplug");f.setAccessible(true);((BroadcastReceiver)f.get(s)).onReceive(s,new Intent(s,PlaybackService.class).setAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY));}
 static void test()throws Exception{
  PlaybackService s=new PlaybackService();s.onCreate();AudioManager os=((Context)s).audio;
  ck(!s.snapshot().playing&&os.asks==0,"autoplay on create");float[] orig=s.snapshot().baseLevels;
  s.setMasterVolume(.01f);near(s.snapshot().masterVolume,.01f,"one-percent stored exactly");s.setMasterVolume(.4f);s.setSharedAudio(true);ck(os.asks==0&&!s.snapshot().playing&&Arrays.equals(orig,s.snapshot().baseLevels),"settings changed playback");play(s);advance(s,600);
  near(MixerEngine.instance.master,.4f,"shared gain");ck(os.asks==0,"shared mode asked Android for focus");
  s.setSharedAudio(false);ck(os.asks==1&&os.held!=null&&s.snapshot().playing,"grab exclusive");AudioFocusRequest old=os.held;
  ck(!old.willPause,"music opted out of Android notification ducking");old.send(-3);
  ck(s.snapshot().playing&&os.held==old,"notification duck paused/released music");
  s.setSharedAudio(true);old.send(-1);ck(s.snapshot().playing&&os.held==null,"stale loss paused shared session");s.setSharedAudio(false);AudioFocusRequest active=os.held;old.send(-1);ck(s.snapshot().playing,"stale callback paused newly acquired token");active.send(-1);ck(!s.snapshot().playing,"lost focus but did not pause");active.send(1);ck(!s.snapshot().playing,"auto-resumed on gain");
  play(s);active=os.held;active.send(-2);ck(!s.snapshot().playing,"non-duck transient loss left music playing");
  active.send(1);ck(!s.snapshot().playing,"transient loss auto-resumed music");
  s.play();s.onStartCommand(((Context)s).queued,0,2);active=os.held;active.send(-3);
  ck(s.snapshot().loading,"duck cancelled preparation");active.send(-2);MixerEngine.instance.prepare();
  ck(!s.snapshot().playing&&!s.snapshot().loading,"non-duck transient didn't cancel preparation");
  play(s);s.setSharedAudio(true);os.give=false;s.setSharedAudio(false);ck(!s.snapshot().playing&&!s.snapshot().sharedAudio,"refused exclusive kept playing");os.give=true;
  s.setSharedAudio(true);s.setMasterVolume(0);play(s);advance(s,600);near(MixerEngine.instance.master,0,"resumed from mute nonzero");s.selectScene("sleep");advance(s,600);near(MixerEngine.instance.master,0,"changing scene bypassed mute");
  Intent wake=new Intent(s,PlaybackService.class).setAction(PlaybackService.ACTION_WAKE).putExtra(PlaybackService.EXTRA_WAKE_SCENE,"sleep").putExtra(PlaybackService.EXTRA_WAKE_GAIN,.55f).putExtra(PlaybackService.EXTRA_WAKE_MUSIC,.35f);
  int asks=os.asks;s.onStartCommand(WakeFixtures.finalWith(s,wake),0,3);MixerEngine.instance.prepare();advance(s,600);
  ck(!s.snapshot().waking&&s.snapshot().playing,"muted alarm stole transport");near(MixerEngine.instance.master,0,"alarm bypassed master mute");s.setMasterVolume(1);
  s.onStartCommand(WakeFixtures.finalWith(s,wake),0,3);MixerEngine.instance.prepare();advance(s,61_000);ck(s.snapshot().waking&&s.snapshot().playing&&os.asks==asks,"shared wake transport/focus");near(s.snapshot().levels[7],.35f,"alarm altered music snapshot");
  s.setMasterVolume(1);advance(s,200);near(MixerEngine.instance.master,.55f,"wake target envelope master");s.setMasterVolume(.5f);advance(s,200);near(MixerEngine.instance.master,.275f,"applied master twice or not at all");noisy(s);ck(!s.snapshot().playing,"noisy route was ignored in shared mode");s.stopPlayback();int asksAtEnd=os.asks;s.onDestroy();
  s=new PlaybackService();s.onCreate();ck(s.snapshot().sharedAudio&&!s.snapshot().playing&&((Context)s).audio.asks==0,"lost preferences or autoplay on restart");near(s.snapshot().masterVolume,.5f,"volume persistence");
  s.setSharedAudio(false);s.play();s.onStartCommand(((Context)s).queued,0,4);AudioManager os2=((Context)s).audio;AudioFocusRequest pending=os2.held;s.setSharedAudio(true);pending.send(-1);ck(s.snapshot().loading,"stale during prepare cancelled legitimate shared playback");os2.give=false;s.setSharedAudio(false);ck(!s.snapshot().loading&&!s.snapshot().playing,"refused focus while preparing did not cancel");MixerEngine.instance.prepare();ck(!s.snapshot().playing,"late onPrepared revived canceled session");s.stopPlayback();s.onDestroy();
  System.out.println("PASS: actual PlaybackService host integration: media focus opt-in and denial before/during play, old callbacks, unplug, no resume on gain, master & wake envelopes, silence at zero across sessions, state persisted, no startup play.");
 }
 static void sleepProfile(){
  PlaybackService s=new PlaybackService();s.onCreate();
  ck(s.snapshot().deepSleep,"existing installation without a profile did not default to Deep");
  float[] levels=s.snapshot().baseLevels;s.setDeepSleep(false);
  ck(!s.snapshot().deepSleep&&!s.snapshot().playing&&!s.snapshot().loading&&Arrays.equals(levels,s.snapshot().baseLevels)&&((Context)s).queued==null,"profile selection started playback or overwrote the mix");
  s.selectScene("sleep");ck(!s.snapshot().deepSleep,"scene reset profile");
  s.applyMix("sleep",new float[]{.4f,0,0,0,0,0});ck(!s.snapshot().deepSleep&&s.snapshot().levels.length==18,"old mix changed choice or layer count");
  s.onDestroy();s=new PlaybackService();s.onCreate();ck(!s.snapshot().deepSleep&&!s.snapshot().playing,"profile did not persist across service recreation");
  s.getSharedPreferences("playback_audio_v1",0).edit().putFloat("deep_sleep",.7f).apply();
  s.onDestroy();s=new PlaybackService();s.onCreate();ck(s.snapshot().deepSleep&&!s.snapshot().playing,"malformed preference failed to default safely");
  s.onDestroy();System.out.println("PASS: cold/malformed profile defaults, saved Classic choice, existing mix, no auto-start");
 }
 public static void main(String[] args)throws Exception{test();sleepProfile();}
}
