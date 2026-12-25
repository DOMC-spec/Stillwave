package io.domc.stillwave;
import java.util.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
import android.content.*;import android.os.*;import android.media.*;
final class ProfileWire {
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void until(java.util.function.BooleanSupplier f,String m)throws Exception{long limit=System.nanoTime()+4_000_000_000L;while(!f.getAsBoolean()&&System.nanoTime()<limit)Thread.sleep(4);ok(f.getAsBoolean(),m);}
 static void step(long n){SystemClock.time+=n;Handler.drain();}
 static void start(PlaybackService s){s.play();Intent i=((Context)s).queued;ok(i!=null,"No start requested");((Context)s).queued=null;s.onStartCommand(i,0,1);MediaPlayer.finish();Handler.drain();ok(s.snapshot().playing,"not Playing");step(800);}
 static void semantics()throws Exception{
  PlaybackService s=new PlaybackService();SharedPreferences p=s.getSharedPreferences("playback_audio_v1",0);
  for(Object bad:new Object[]{"classic",Float.valueOf(.1f),Integer.valueOf(0)}){p.d.put("deep_sleep",bad);s.onCreate();ok(s.snapshot().deepSleep,"bad prefs should default Deep");s.onDestroy();s=new PlaybackService();}
  p.d.clear();s.onCreate();ok(s.snapshot().deepSleep&&AudioTrack.tracks.isEmpty(),"cold state");float[] mix=new float[18];mix[6]=.9f;s.applyMix("sleep",mix);s.setMasterVolume(.68f);s.setSleepTimer(5);long revision=s.snapshot().mixRevision;
  for(int k=0;k<200;k++)s.setDeepSleep((k&1)==0);
  ok(AudioTrack.tracks.isEmpty()&&!s.snapshot().playing&&((Context)s).queued==null&&((Context)s).audio.asks==0,"selection started playback");PlaybackService.State st=s.snapshot();ok(!st.deepSleep&&Arrays.equals(st.baseLevels,mix)&&st.masterVolume==.68f&&st.sleepRemainingMs>0&&st.sleepRemainingMs<=300000&&st.mixRevision==revision,"selection mutated session");
  s.onDestroy();s=new PlaybackService();s.onCreate();ok(!s.snapshot().deepSleep&&s.snapshot().masterVolume==.68f,"cold restart lost profile/other settings");s.applyMix("sleep",mix);start(s);until(()->AudioTrack.tracks.size()==1&&AudioTrack.tracks.get(0).frames>0,"no lane");AudioTrack a=AudioTrack.tracks.get(0);
  s.pause();int paused=a.writes;s.setDeepSleep(true);for(int k=0;k<51;k++)s.setDeepSleep((k&1)==0);Thread.sleep(130);ok(!a.playing&&paused==a.writes&&!s.snapshot().playing,"hot paused retarget rendered/resumed");
  start(s);until(()->a.writes>paused,"resume inactive");s.setLevel(6,0);step(901);int muted=a.writes;for(int k=0;k<11;k++)s.setDeepSleep((k&1)==0);Thread.sleep(130);ok(!a.playing&&a.writes==muted,"zero fader retarget rendered");s.setLevel(6,.9f);step(901);until(()->a.writes>muted,"unmute failed");
  s.setMasterVolume(0);step(901);int master0=a.writes;s.setDeepSleep(false);Thread.sleep(130);ok(!a.playing&&a.writes==master0,"zero master retarget rendered");s.setMasterVolume(.68f);step(901);until(()->a.writes>master0,"restore gain failed");
  int beforeStop=a.writes;s.stopPlayback();until(()->a.released,"device not released");int stop=a.writes;s.setDeepSleep(true);step(60000);Thread.sleep(130);ok(a.writes==stop&&AudioTrack.tracks.size()==1&&!a.writeAfterMute,"stop/selection leaked a writer");s.onDestroy();
  System.out.println("PASS actual service/engine, malformed prefs x3, 200 cold toggles, settings across re-create, independent master/levels/timer/session, retarget muted/paused/stopped and resource release (framework host doubles)");
 }
 static final class Tap implements MusicStream.Sink{
  MusicStream s;int pos,calls,opens;volatile boolean live,closed;int sequence;volatile Throwable mismatch;
  final CountDownLatch[] waits={new CountDownLatch(1),new CountDownLatch(1),new CountDownLatch(1),new CountDownLatch(1),new CountDownLatch(1)};
  final boolean[] choices={true,false,true,false,true};final String[] ids={"sleep","sleep","sleep","sleep","nature"};final int[] ends={1024*12+111,1024*14+17,1024*14+113,1024*15+99,1024*68+123};final short[] data=new short[2*ends[4]];
  public void start(){live=true;}public void pause(){live=false;}public void gain(float v){}public void close(){closed=true;live=false;}
  public int write(short[] p,int off,int n){
   if(!live||closed){mismatch=new AssertionError("write after mute/close");return -1;}
   int frames=Math.min(n/2,ends[sequence]-pos);System.arraycopy(p,off,data,pos*2,frames*2);pos+=frames;calls++;
   if(pos==ends[sequence]){s.gain(0);waits[sequence].countDown();sequence++;}return frames*2;
  }
 }
 static void wirePcm()throws Exception{
  long seed=0x5ca157;Tap t=new Tap();AtomicInteger open=new AtomicInteger(),errors=new AtomicInteger();t.s=new MusicStream(seed,false,()->{open.incrementAndGet();return t;},errors::incrementAndGet);t.s.scene("sleep",true);Thread.sleep(60);ok(open.get()==0,"profile opened muted stream");
  for(int i=0;i<t.choices.length;i++){t.s.scene(t.ids[i],t.choices[i]);t.s.gain(.5f);ok(t.waits[i].await(3,TimeUnit.SECONDS),"writer timeout phase="+i);int calls=t.calls;Thread.sleep(65);ok(calls==t.calls&&!t.live,"partial buffer moved during pause");}
  t.s.close();until(()->t.closed,"not released");ok(t.mismatch==null&&open.get()==1&&errors.get()==0,"stream failure");
  SceneScore expected=new SceneScore(seed,false);expected.scene("sleep",true);short[] block=new short[2*MusicStream.FRAMES];int pos=0,phase=0;
  while(pos<t.data.length/2){while(phase+1<t.choices.length&&t.ends[phase]<=pos){phase++;expected.scene(t.ids[phase],t.choices[phase]);}expected.render(block,MusicStream.FRAMES);int n=Math.min(MusicStream.FRAMES,t.data.length/2-pos);for(int i=0;i<n*2;i++)if(block[i]!=t.data[pos*2+i])throw new AssertionError("partial write changed PCM @"+(pos+i/2));pos+=n;}
  System.out.println("PASS actual writer reuses one sink; partial 1024-frame block survives rapid retarget, pause/resume, no lost/duplicated samples or mute writes across "+pos+" stereo frames");
 }
 public static void main(String[] args)throws Exception{semantics();wirePcm();}
}
