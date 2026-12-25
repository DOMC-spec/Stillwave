package io.domc.stillwave;

import java.util.function.LongSupplier;

/** One optionally active score and one bounded PCM writer. The service never composes on its
 * looper. Pausing keeps the cursor and the partly written buffer; Stop invalidates the session. */
final class MusicStream {
    static final int FRAMES=1024;
    interface Factory {Sink open();}
    interface Sink {
        void start();void pause();void gain(float gain);void close();
        /** Nonblocking, interleaved stereo. Zero means the device buffer is currently full. */
        int write(short[] samples,int offset,int length);
    }

    private final SceneScore score;
    private final Factory factory;
    private final Runnable error;
    private Thread worker;
    private Sink sink;
    private boolean closed;
    private final AudioVisualSignal.Meter meter=new AudioVisualSignal.Meter();
    private final LongSupplier clock;
    private volatile long epoch;
    private volatile float level;

    MusicStream(long seed,boolean wake,Factory factory,Runnable error){
        this(seed,wake,factory,error,()->System.nanoTime()/1_000_000L);
    }
    MusicStream(long seed,boolean wake,Factory factory,Runnable error,LongSupplier clock){
        score=new SceneScore(seed,wake);this.factory=factory;this.error=error;this.clock=clock;
    }
    void scene(String id,boolean deepSleep){score.scene(id,deepSleep);}
    void activity(float rhythm,boolean lofi,float bpm){score.activity(rhythm,lofi,bpm);}
    void addSignal(AudioVisualSignal.Mix mix,long now){meter.addTo(mix,epoch,now,level);}
    long pollFrames(long now){return meter.pollFrames(epoch,now,level);}
    synchronized void gain(float value){
        if(closed||value==level)return;
        if(!(value>=0&&value<=1))throw new IllegalArgumentException("Invalid music volume");
        float old=level;level=value;if(value==0)epoch++;
        try{
            if(sink!=null){
                // Native per-track volume applies to PCM already queued, so it follows the same
                // service fader/master envelopes as recordings (rather than a buffer-length late).
                sink.gain(value);
                if(value==0)sink.pause();else if(old==0)sink.start();
            }
            if(value>0&&worker==null){
                worker=new Thread(this::stream,"Stillwave score");worker.start();
            }
        }catch(RuntimeException problem){closed=true;level=0;epoch++;error.run();}
        if(old==0||value==0||closed)notifyAll();
    }
    synchronized void close(){
        if(closed)return;
        closed=true;level=0;epoch++;
        if(sink!=null)try{sink.gain(0);sink.pause();}catch(RuntimeException ignored){/* dispose below */}
        notifyAll();
    }
    private void stream(){
        Sink device=null;boolean failed=false;
        try{
            device=factory.open();
            synchronized(this){
                if(closed)return;
                sink=device;
                if(level>0){sink.gain(level);sink.start();}
            }
            short[] samples=new short[FRAMES*2];int offset=samples.length;
            long stalledSince=0;
            while(true){
                synchronized(this){
                    while(!closed&&level==0){stalledSince=0;wait();}
                    if(closed)return;
                }
                // Outside the transport lock: user pause/stop never waits for a block to synthesize.
                if(offset==samples.length){score.render(samples,FRAMES);offset=0;}
                int begin=offset,count=samples.length-offset,n;
                long writeEpoch,at=0;
                synchronized(this){
                    if(closed)return;if(level==0)continue;
                    n=device.write(samples,begin,count);
                    if(n<0||n>count||(n&1)!=0)throw new IllegalStateException("Music device write failed");
                    offset+=n;writeEpoch=epoch;
                    if(n==0){
                        long now=System.nanoTime();
                        if(stalledSince==0)stalledSince=now;
                        else if(now-stalledSince>4_000_000_000L)throw new IllegalStateException("Music device stalled");
                    }else{stalledSince=0;at=clock.getAsLong();}
                }
                // Outside the transport lock: never charge filtering to the UI/controls. A mute
                // invalidates this generation even if it races publication after native write.
                if(n>0)meter.accept(samples,begin,n,writeEpoch,at);
                // Three blocks of native buffering. Sleep on backpressure, never spin.
                if(n<count)synchronized(this){if(!closed&&level>0)wait(32);}
            }
        }catch(InterruptedException e){Thread.currentThread().interrupt();failed=true;}
        catch(RuntimeException e){failed=true;}
        finally{
            boolean report;
            synchronized(this){report=failed&&!closed;closed=true;level=0;epoch++;sink=null;}
            try{if(device!=null)device.close();}
            catch(RuntimeException ignored){/* do not crash the process on a lost audio route */}
            if(report)error.run();
        }
    }
}
