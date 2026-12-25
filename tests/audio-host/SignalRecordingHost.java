package io.domc.stillwave;

import android.content.Context;
import android.media.MediaPlayer;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Independent reference measurements come from decoded Ogg windows, not the Java envelope. */
public final class SignalRecordingHost {
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static void near(float v,float target,String why){
        check(Math.abs(v-target)<.015f,why+": got "+v+" vs "+target);
    }
    static void elapsedAfterSuspend()throws Exception{
        // Intentionally far from the JVM nanoTime clock. An Android stream must stamp its
        // accepted PCM in exactly the elapsedRealtime domain used by the service.
        long now=123456789012L;android.os.SystemClock.time=now;
        MixerEngine engine=new MixerEngine(new Context(),e->{throw new AssertionError(e);},()->{});
        float[] f=new float[MixProfile.KEYS.length];f[MixProfile.SLEEP_MUSIC]=.7f;
        try{
            engine.scene("walk");engine.activity(.81f,true,123);engine.mix(f,now,0);engine.open(f,()->{});
            AndroidScoreOutput.budget=40;AndroidScoreOutput.drained=new java.util.concurrent.CountDownLatch(1);
            engine.render(now,1);check(AndroidScoreOutput.drained.await(4,java.util.concurrent.TimeUnit.SECONDS),"no PCM after wake");
            check(engine.visualSignal(now).rms>.002f,"mixed clock domains suppressed fresh live signal");
            check(engine.visualSignal(now+2000)==AudioVisualSignal.SILENT,"stale native signal");
            engine.render(now,0);check(engine.visualSignal(now)==AudioVisualSignal.SILENT,"master muted live signal");
            engine.render(now,1);check(engine.visualSignal(now)==AudioVisualSignal.SILENT,"resume resurrected old write");
            check(AndroidScoreOutput.opens==1,"reconfigured/restarted live sink");
        }finally{engine.release();}
        check(engine.visualSignal(now)==AudioVisualSignal.SILENT,"retained stopped stream");
    }
    public static void main(String[] args)throws Exception{
        elapsedAfterSuspend();
        int cases=0;boolean moving=false;
        for(String row:Files.readAllLines(Paths.get(args[0]))){
            String[] fields=row.split(" ");String key=fields[0];long duration=Long.parseLong(fields[1]);
            int idx=0;while(idx<MixProfile.KEYS.length && !key.equals(MixProfile.recordingKey(MixProfile.KEYS[idx])))idx++;
            check(idx<MixProfile.KEYS.length,"asset not in mixer: "+key);
            float[] levels=new float[MixProfile.KEYS.length];levels[idx]=.47f;
            MixerEngine engine=new MixerEngine(new Context(),error->{throw new AssertionError(error);},()->{});
            long start=15000L;
            try{
                engine.mix(levels,start,0);engine.open(levels,()->{});
                check(engine.visualSignal(start)==AudioVisualSignal.SILENT,"before preparation");
                MediaPlayer player=MediaPlayer.all.get(MediaPlayer.all.size()-1);
                player.pending.ready(player);engine.render(start,1);
                check(engine.visualSignal(start)==AudioVisualSignal.SILENT,"during native zero attack");
                float last=-1;float first=0;
                for(int i=2;i<fields.length;i+=3){
                    long phase=Long.parseLong(fields[i]);long n=start+phase;
                    engine.render(n,.8f);AudioVisualSignal.Frame result=engine.visualSignal(n);
                    float gain=MixProfile.TRACK_GAIN*levels[idx]*.8f;
                    near(result.rms,Math.min(1,Float.parseFloat(fields[i+1])*gain*48),key+" RMS "+phase);
                    near(result.peak,Math.min(1,Float.parseFloat(fields[i+2])*gain*18),key+" peak "+phase);
                    if(last>=0 && Math.abs(last-result.rms)>.05)moving=true;
                    last=result.rms;if(i==2)first=result.rms;
                }
                // Automatically looping, no per-frame MediaPlayer polling needed.
                long n=start+duration+1375;engine.render(n,.8f);
                near(engine.visualSignal(n).rms,first,key+" wrap");
                engine.render(n,.4f);near(engine.visualSignal(n).rms,first/2,key+" master");
                engine.render(n,0);check(engine.visualSignal(n)==AudioVisualSignal.SILENT,key+" native mute");
                engine.render(n,.8f);check(engine.visualSignal(n+5000)==AudioVisualSignal.SILENT,key+" no mixer heartbeat");
                // Seek completes asynchronously. Do not invent signal from an unready decoder.
                player.pos=1250;engine.pause();check(engine.visualSignal(n)==AudioVisualSignal.SILENT,key+" pause");
                engine.open(levels,()->{});MediaPlayer back=MediaPlayer.all.get(MediaPlayer.all.size()-1);
                back.pending.ready(back);check(!back.playing && engine.visualSignal(n)==AudioVisualSignal.SILENT,key+" seek");
                back.finishSeek();engine.render(n,.8f);engine.render(n+125,.8f);
                near(engine.visualSignal(n+125).rms,first,key+" resumed phase");
            }finally{engine.release();}
            check(engine.visualSignal(start)==AudioVisualSignal.SILENT,key+" release");cases++;
        }
        check(cases==16 && moving,"all recorded layers must contain actual envelopes, not a phase oscillator");
        System.out.println("PASS: 16 Ogg envelopes vs independent PCM windows; gain, freshness, looping and acknowledged seek");
    }
}
