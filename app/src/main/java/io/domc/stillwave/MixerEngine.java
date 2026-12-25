package io.domc.stillwave;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.IOException;

/**
 * Service-looper transport for local recordings and two optional worker-rendered original scores.
 * Music sources share the same envelope/focus/timer policy as the recorded faders.
 */
final class MixerEngine {
    interface Failure { void failed(String key); }
    static final AudioAttributes ATTRIBUTES=new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build();
    private final Context context;
    private final MediaPlayer[] players=new MediaPlayer[MixProfile.KEYS.length];
    private final MusicStream[] scores=new MusicStream[players.length];
    private final Handler main=new Handler(Looper.getMainLooper());
    private String scene="sleep";
    private boolean deepSleep=true;
    // Keep each scene's activity target even if its score has not needed a sink yet.
    private final float[] rhythms={0,.75f},bpms={108,108};
    private final boolean[] lofis={false,false};
    private final RecordedEnvelope[] envelopes=new RecordedEnvelope[players.length];
    private final float[] recordingGain=new float[players.length];
    private final AudioVisualSignal.Mix signalMix=new AudioVisualSignal.Mix();
    private long renderedAt;
    private final boolean[] started=new boolean[players.length];
    final boolean[] available=new boolean[players.length];
    private final int[] ids=new int[players.length];
    private final GainRamp ramp=new GainRamp(players.length);
    private final Failure failure;
    private final Runnable changed;
    private final boolean[] wanted=new boolean[players.length],decoded=new boolean[players.length];
    private final int[] position=new int[players.length];
    private final long[] onset=new long[players.length];
    private final Runnable[] timeouts=new Runnable[players.length];
    private Runnable opening;
    private int generation;
    private long scoreSeed=System.nanoTime();
    private boolean active;
    MixerEngine(Context context,Failure failure,Runnable changed){
        this.context=context;this.failure=failure;this.changed=changed;
        for(int i=0;i<ids.length;i++){
            String resource=MixProfile.recordingKey(MixProfile.KEYS[i]);
            if(resource==null){available[i]=true;continue;}
            ids[i]=context.getResources().getIdentifier(resource,"raw",context.getPackageName());
            available[i]=ids[i]!=0;
            if(available[i])envelopes[i]=RecordedEnvelopeData.forName(resource);
        }
    }
    private static boolean live(int i){return i==MixProfile.SLEEP_MUSIC||i==MixProfile.WAKE_MUSIC;}
    void scene(String id){
        scene=id;
        for(MusicStream score:scores)if(score!=null)configureScore(score);
    }
    private int activityScene(){return "focus".equals(scene)?0:"walk".equals(scene)?1:-1;}
    private void configureScore(MusicStream score){
        score.scene(scene,deepSleep);
        int k=activityScene();if(k>=0)score.activity(rhythms[k],lofis[k],bpms[k]);
    }
    void activity(float rhythm,boolean lofi,float bpm){
        int k=activityScene();if(k<0)return;
        if(!Float.isFinite(rhythm)||!Float.isFinite(bpm))return;
        rhythms[k]=Math.max(0,Math.min(1,rhythm));lofis[k]=lofi;bpms[k]=Math.max(55,Math.min(160,bpm));
        for(MusicStream score:scores)if(score!=null)score.activity(rhythms[k],lofi,bpms[k]);
    }
    void deepSleep(boolean enabled){
        deepSleep=enabled;
        if(scores[MixProfile.SLEEP_MUSIC]!=null)scores[MixProfile.SLEEP_MUSIC].scene(scene,enabled);
    }
    boolean hasAssets(){for(boolean b:available) if(b)return true;return false;}
    boolean audible(float[] levels){for(int i=0;i<levels.length;i++)if(available[i] && levels[i]>0)return true;return false;}
    void open(float[] targets,Runnable ready) throws IOException {
        opening=ready;active=false;
        for(int i=0;i<targets.length;i++)wanted[i]=targets[i]>0;
        refreshOpening();
    }
    private void refreshOpening() throws IOException {
        // Prepare only selected recordings. A new fader edit during an initial load
        // can cancel an obsolete preparation instead of waiting for an inaudible decoder.
        for(int i=0;i<players.length;i++)if(ids[i]!=0){
            if(wanted[i])prepare(i);else discardRecording(i,true);
        }
        finishOpening();
    }
    private void finishOpening(){
        if(opening==null)return;
        for(int i=0;i<players.length;i++)if(ids[i]!=0&&wanted[i]&&!decoded[i])return;
        Runnable notify=opening;opening=null;notify.run();
    }
    private void cancelTimeout(int i){
        if(timeouts[i]!=null){main.removeCallbacks(timeouts[i]);timeouts[i]=null;}
    }
    private void prepare(int i) throws IOException {
        if(players[i]!=null)return;
        final MediaPlayer p=new MediaPlayer();players[i]=p;
        try(AssetFileDescriptor fd=context.getResources().openRawResourceFd(ids[i])){
            if(fd==null)throw new IOException(MixProfile.KEYS[i]+": compressed resource cannot be opened");
            p.setAudioAttributes(ATTRIBUTES);
            p.setOnErrorListener((mp,what,extra)->{
                if(players[i]==mp)failure.failed(MixProfile.KEYS[i]);return true;
            });
            p.setOnPreparedListener(mp->{
                if(players[i]!=mp)return;
                try{
                    mp.setLooping(true);mp.setVolume(0,0);
                    if(position[i]>0){
                        // seekTo returns before the cursor actually arrives. Keep the stream
                        // silent and its preparation deadline live until Android acknowledges it.
                        mp.setOnSeekCompleteListener(seen->recordingReady(i,seen));
                        mp.seekTo(position[i],MediaPlayer.SEEK_CLOSEST);
                        return;
                    }
                }catch(RuntimeException problem){failure.failed(MixProfile.KEYS[i]);return;}
                recordingReady(i,mp);
            });
            timeouts[i]=()->{if(players[i]==p&&!decoded[i])failure.failed(MixProfile.KEYS[i]);};
            main.postDelayed(timeouts[i],15000);
            p.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
            p.prepareAsync();
        }catch(RuntimeException|IOException e){discardRecording(i,false);throw new IOException(MixProfile.KEYS[i],e);}
    }
    private void recordingReady(int i,MediaPlayer p){
        if(players[i]!=p||decoded[i])return;
        decoded[i]=true;cancelTimeout(i);
        if(opening!=null)finishOpening();else if(active)changed.run();
    }
    private void discardRecording(int i,boolean remember){
        MediaPlayer p=players[i];if(p==null)return;
        players[i]=null;recordingGain[i]=0;cancelTimeout(i);
        try{
            if(remember&&decoded[i]&&started[i])position[i]=p.getCurrentPosition();
        }catch(IllegalStateException ignored){/* disappearing routes may no longer expose a cursor */}
        try{p.setOnErrorListener(null);p.setOnPreparedListener(null);p.setOnSeekCompleteListener(null);p.release();}
        finally{decoded[i]=false;started[i]=false;}
    }
    private void updatePreparation(){
        if(opening!=null)try{refreshOpening();}catch(IOException|RuntimeException e){failure.failed("audio");}
    }
    void mix(float[] v,long now,long duration){
        ramp.to(v,now,duration);
        if(opening!=null){for(int i=0;i<v.length;i++)wanted[i]=v[i]>0;updatePreparation();}
    }
    void layer(int i,float v,long now,long duration){
        ramp.toLayer(i,v,now,duration);
        if(opening!=null){wanted[i]=v>0;updatePreparation();}
    }
    /** Publish the whole edit before preparation can notify the service. Equal targets keep their ramps. */
    void editLayers(float[] before,float[] after,long now,long duration){
        for(int i=0;i<after.length;i++)if(before[i]!=after[i]){
            ramp.toLayer(i,after[i],now,duration);
            if(opening!=null)wanted[i]=after[i]>0;
        }
        updatePreparation();
    }
    private static final long RECORDING_ATTACK_MS=120;
    boolean moving(long now){
        if(ramp.moving(now))return true;
        for(int i=0;i<players.length;i++)if(players[i]!=null&&started[i]&&now-onset[i]<RECORDING_ATTACK_MS)return true;
        return false;
    }
    void render(long now,float master){
        active=true;renderedAt=now;
        float[] raw=ramp.at(now);
        // A fixed gain calibrated to source peaks keeps different faders truly independent.
        float gain=MixProfile.TRACK_GAIN*Math.min(1,Math.max(0,master));
        for(int i=0;i<players.length;i++){
            float v=raw[i]*gain;
            if(live(i)){renderScore(i,v);continue;}
            if(ids[i]==0)continue;
            if(raw[i]<=0){discardRecording(i,true);continue;}
            try{prepare(i);}catch(IOException|RuntimeException e){throw new IllegalStateException(e);}
            if(!decoded[i])continue;
            MediaPlayer p=players[i];
            if(!started[i]){p.setVolume(0,0);p.start();started[i]=true;onset[i]=now;}
            float actual=v*Math.min(1f,(float)(now-onset[i])/RECORDING_ATTACK_MS);
            p.setVolume(actual,actual);recordingGain[i]=actual;
        }
    }
    private void renderScore(int i,float v){
        if(scores[i]==null&&v>0){
            final int request=generation;
            scores[i]=new MusicStream(scoreSeed,i==MixProfile.WAKE_MUSIC,AndroidScoreOutput::new,()->main.post(()->{
                if(request!=generation)return; // late error from a stopped session
                scores[i]=null;
                if(started[i])failure.failed(MixProfile.KEYS[i]);
            }),SystemClock::elapsedRealtime);
            configureScore(scores[i]);
        }
        started[i]=v>0;
        if(scores[i]!=null)scores[i].gain(v);
    }
    /** Called on the service/UI looper. Fixed-size scan, no device queries, audio locks or FFT.
     * A running recording does not publish PCM; map its estimated local phase to a measured
     * envelope, weighted by the last successful native setVolume (including the onset ramp). */
    AudioVisualSignal.Frame visualSignal(long now){
        if(!active)return AudioVisualSignal.SILENT;
        signalMix.clear();
        // The service normally renders at least once/second even for a steady recording mix.
        long age=Math.max(0,now-renderedAt);
        float fresh=age<=1450?1:age>=2200?0:(2200-age)/750f;
        for(int i=0;i<players.length;i++){
            if(!started[i])continue;
            if(scores[i]!=null)scores[i].addSignal(signalMix,now);
            else if(fresh>0&&envelopes[i]!=null&&recordingGain[i]>0)
                envelopes[i].addTo(signalMix,position[i]+Math.max(0,now-onset[i]),recordingGain[i]*fresh);
        }
        return signalMix.frame();
    }
    boolean hasRecordingOutput(){
        if(!active)return false;
        for(int i=0;i<started.length;i++)if(started[i]&&recordingGain[i]>0)return true;
        return false;
    }
    /** Parallel score lanes overlap; never sum their playing time. No native position polling. */
    long pollScoreMillis(long now){
        long frames=0;
        for(MusicStream score:scores)if(score!=null)frames=Math.max(frames,score.pollFrames(now));
        return frames*1000/EndlessScore.RATE;
    }
    void pause(){
        active=false;
        for(int i=0;i<scores.length;i++)if(scores[i]!=null){started[i]=false;scores[i].gain(0);}
        for(int i=0;i<players.length;i++)discardRecording(i,true);
    }
    void release(){
        generation++;scoreSeed=System.nanoTime();opening=null;active=false;
        for(int i=0;i<scores.length;i++)if(scores[i]!=null){scores[i].close();scores[i]=null;started[i]=false;}
        for(int i=0;i<players.length;i++){discardRecording(i,false);position[i]=0;wanted[i]=false;}
    }
}
