package io.domc.stillwave;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Real score, writer and meter; only the native nonblocking sink and monotonic clock are faked. */
public final class SignalTransportTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    static void await(CountDownLatch latch)throws Exception{check(latch.await(4,TimeUnit.SECONDS),"worker timeout");}
    static AudioVisualSignal.Frame view(MusicStream s,long now){
        AudioVisualSignal.Mix mix=new AudioVisualSignal.Mix();s.addSignal(mix,now);return mix.frame();
    }
    static class Device implements MusicStream.Sink {
        final CountDownLatch filled=new CountDownLatch(1),freed=new CountDownLatch(1);
        volatile int remaining=37*2048+218;
        volatile double rms,peak;
        public void start(){}public void gain(float level){}public void pause(){}public void close(){freed.countDown();}
        public int write(short[] pcm,int off,int count){
            if(remaining<=0){filled.countDown();return 0;}
            int n=Math.min(remaining,count);remaining-=n;
            double sum=0,p=0;for(int j=off;j<off+n;j++){
                double v=pcm[j]/32768.;sum+=v*v;p=Math.max(p,Math.abs(v));
            }
            rms=Math.sqrt(sum/n);peak=p;return n;
        }
    }
    public static void main(String[] args)throws Exception{
        Device device=new Device();AtomicInteger opened=new AtomicInteger(),errors=new AtomicInteger();
        AtomicLong clock=new AtomicLong(1000);
        MusicStream s=new MusicStream(948,false,()->{opened.incrementAndGet();return device;},errors::incrementAndGet,clock::get);
        try{
            check(view(s,1000)==AudioVisualSignal.SILENT,"idle has energy");
            s.gain(.2f);await(device.filled);AudioVisualSignal.Frame frame=view(s,1000);
            AudioVisualSignalTest.near(frame.rms,(float)Math.min(1,device.rms*.2*48));
            AudioVisualSignalTest.near(frame.peak,(float)Math.min(1,device.peak*.2*18));
            check(frame.rms>.005 && frame.peak>.005,"no response to accepted audio");
            s.gain(.1f);AudioVisualSignalTest.near(view(s,1000).rms,frame.rms/2);
            clock.set(2200);check(view(s,2200)==AudioVisualSignal.SILENT,"zero writes refreshed the signal");
            s.gain(0);s.gain(.2f);check(view(s,1000)==AudioVisualSignal.SILENT,"pause/resume resurrected old PCM");
            s.close();await(device.freed);
            check(view(s,1000)==AudioVisualSignal.SILENT,"closed still visualizing");
            check(opened.get()==1 && errors.get()==0,"meter altered native lifecycle");
        }finally{s.close();}
        System.out.println("PASS: actual partial native writes, queued gain, empty writes, mute/resume/close, one sink");
    }
}
