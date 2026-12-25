package io.domc.stillwave;
import android.content.*;import android.os.*;import android.media.*;import java.util.*;import java.util.function.BooleanSupplier;
/** All fake objects are at the Android framework boundary. No reflection or application stand-ins. */
public final class TransportProbe {
  static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
  static void waitFor(BooleanSupplier condition,String why)throws Exception{
    long end=System.nanoTime()+3_000_000_000L;while(!condition.getAsBoolean()&&System.nanoTime()<end)Thread.sleep(4);
    check(condition.getAsBoolean(),why);
  }
  static void step(long n){SystemClock.time+=n;Handler.drain();}
  static void play(PlaybackService s){
    s.play();Intent q=((Context)s).queued;check(q!=null,"missing foreground start");((Context)s).queued=null;
    s.onStartCommand(q,0,1);MediaPlayer.finish();Handler.drain();check(s.snapshot().playing,"cannot enter playback");step(500);
  }
  static Intent wake(PlaybackService s,float[] old,Float music){
    Intent i=new Intent(s,PlaybackService.class).setAction(PlaybackService.ACTION_WAKE)
      .putExtra(PlaybackService.EXTRA_WAKE_SCENE,"sleep").putExtra(PlaybackService.EXTRA_WAKE_GAIN,.55f);
    i.d.put(PlaybackService.EXTRA_WAKE_LEVELS,old);if(music!=null)i.putExtra(PlaybackService.EXTRA_WAKE_MUSIC,music);return WakeFixtures.finalWith(s,i);
  }
  static boolean near(float x,float y){return Math.abs(x-y)<1e-5;}
  static void run()throws Exception{
    PlaybackService s=new PlaybackService();s.onCreate();PlaybackService.State st;
    try{
      check(AudioTrack.tracks.isEmpty(),"cold service opened generator");
      float[] a=new float[18];a[6]=.6f;s.applyMix("sleep",a);s.setMasterVolume(.4f);play(s);
      waitFor(()->AudioTrack.tracks.size()==1&&AudioTrack.tracks.get(0).frames>0,"no sleep PCM output");
      AudioTrack d=AudioTrack.tracks.get(0);check(near(d.volume,.6f*.4f*MixProfile.TRACK_GAIN),"wrong PCM master gain");
      s.pause();int before=d.writes;Thread.sleep(120);check(!d.playing&&d.writes==before&&!s.snapshot().playing,"writer active after pause");
      play(s);waitFor(()->d.writes>before,"resume didn't continue stream");check(AudioTrack.tracks.size()==1,"resume unnecessarily replaced stream");
      s.setMasterVolume(0);step(200);int muted=d.writes;Thread.sleep(120);check(d.writes==muted&&!d.playing,"master mute still generating");
      s.setMasterVolume(1);step(200);waitFor(()->d.playing&&d.writes>muted,"silent after unmuting");
      // A paired six- / eight-entry historical payload traverses the actual service intent adapter.
      float[] six={.3f,0,.7f,0,0,.06f};s.onStartCommand(wake(s,six,null),0,2);MediaPlayer.finish();Handler.drain();step(1000);st=s.snapshot();
      check(st.playing&&st.waking&&st.baseLevels.length==18,"legacy 6 alarm didn't start");for(int k=0;k<18;k++)check(near(st.baseLevels[k],k<6?six[k]:0),"legacy alarm grew channel "+k);
      check(AudioTrack.tracks.size()==1&&!d.playing,"6-value alarm unexpectedly synthesizes music");
      float[] eight={.1f,0,.1f,.2f,.4f,0,.6f,.2f};s.onStartCommand(wake(s,eight,.73f),0,3);MediaPlayer.finish();Handler.drain();step(30000);st=s.snapshot();
      check(st.playing&&st.waking&&near(st.baseLevels[6],0)&&near(st.baseLevels[7],.73f),"wake music override");
      for(int k=8;k<18;k++)check(st.baseLevels[k]==0,"legacy 8 alarm grew extra layer "+k);
      waitFor(()->AudioTrack.tracks.size()==2&&AudioTrack.tracks.get(1).frames>0,"new wake engine silent");
      AudioTrack w=AudioTrack.tracks.get(1);check(w.volume>0&&w.volume<.55f*.73f*MixProfile.TRACK_GAIN,"wake attack missing");
      step(30001);check(near(w.volume,.55f*.73f*MixProfile.TRACK_GAIN),"actual sink skipped/doubled wake target");
      // Wrong payloads must not disrupt an already audible alarm.
      long rev=s.snapshot().mixRevision;
      for(float[] wrong:new float[][]{new float[7],new float[17],{Float.NaN,0,0,0,0,0}}){s.onStartCommand(wake(s,wrong,.8f),0,4);check(s.snapshot().playing&&s.snapshot().waking&&s.snapshot().mixRevision==rev,"malformed intent replaced active alarm");}
      float[] full=new float[18];full[0]=.08f;full[6]=.9f;full[14]=.6f;full[17]=.31f;
      s.onStartCommand(wake(s,full,.73f),0,5);MediaPlayer.finish();Handler.drain();step(2000);st=s.snapshot();
      check(st.playing&&st.baseLevels[6]==0&&near(st.baseLevels[7],.73f)&&near(st.baseLevels[14],.6f)&&near(st.baseLevels[17],.31f),"custom recorded tracks were added/dropped");
      // Real AudioTrack failure posts to the service thread and releases both kinds of sound.
      w.mode=-6;waitFor(()->w.released,"native dead object wasn't released");
      waitFor(()->{Handler.drain();return !s.snapshot().playing;},"dead writer left service Playing");
      check(!s.snapshot().error.isEmpty(),"native failure not surfaced");waitFor(()->d.released,"inactive sleep sink leaked");
      int n=AudioTrack.tracks.size();step(8000);check(AudioTrack.tracks.size()==n,"error auto-restarted");
      // A stale native failure pending on the service thread cannot cancel a STOP and fresh PLAY.
      s.applyMix("sleep",a);play(s);waitFor(()->AudioTrack.tracks.size()==3&&AudioTrack.tracks.get(2).frames>0,"retry failed");
      AudioTrack prior=AudioTrack.tracks.get(2);prior.mode=-6;waitFor(()->prior.released,"cannot produce pending failure");
      Thread.sleep(35);s.stopPlayback();s.applyMix("sleep",a);play(s);waitFor(()->AudioTrack.tracks.size()==4&&AudioTrack.tracks.get(3).frames>0,"late native error broke next play");
      AudioTrack backpressured=AudioTrack.tracks.get(3);backpressured.mode=0;
      // The service stays usable under ordinary temporary backpressure.
      Thread.sleep(150);check(s.snapshot().playing,"short backpressure incorrectly reported as a native failure");
      int accepted=backpressured.frames;backpressured.mode=1;waitFor(()->backpressured.frames>accepted,"temporary zero write dropped the output");
      s.setSleepTimer(5);step(301000);check(!s.snapshot().playing,"sleep timer didn't stop writer");
      waitFor(()->AudioTrack.tracks.stream().allMatch(t->t.released),"leaked AudioTrack after timed stop");
      s.applyMix("sleep",a);play(s);waitFor(()->AudioTrack.tracks.size()==5&&AudioTrack.tracks.get(4).frames>0,"retry after timer failed");
      AudioTrack stalled=AudioTrack.tracks.get(4);stalled.mode=0;
      long until=System.nanoTime()+7_000_000_000L;while(!stalled.released&&System.nanoTime()<until)Thread.sleep(25);
      check(stalled.released,"native sink returned 0 for 7s without release");
      waitFor(()->{Handler.drain();return !s.snapshot().playing;},"permanent backpressure left service playing");
      check(!s.snapshot().error.isEmpty(),"silent stalled-device failure");
      check(AudioTrack.tracks.stream().noneMatch(t->t.writeAfterMute),"native write happened after pause, stop or release");
      System.out.println("PASS: real service + actual generator/AudioTrack adapter; partial writes, pause/resume, muted writer, legacy intent restore, wake/master gain, invalid alarms, -6/stale failures, timed stop, release. Android framework simulated.");
    }finally{s.onDestroy();}
  }
  public static void main(String[] args)throws Exception{run();}
}
