package io.domc.stillwave;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Simulated nonblocking device with deliberately short interleaved writes. */
public final class MusicStreamTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void await(CountDownLatch latch,String msg)throws Exception{check(latch.await(4,TimeUnit.SECONDS),msg);}
    static class Device implements MusicStream.Sink {
        final short[] capture=new short[16000];
        final CountDownLatch full=new CountDownLatch(1),freed=new CountDownLatch(1);
        volatile boolean playing;volatile float gain;volatile int at,closes,starts;
        public void start(){playing=true;starts++;}
        public void pause(){playing=false;}
        public void gain(float v){gain=v;}
        public int write(short[] samples,int off,int len){
            check(playing,"wrote while paused");
            int n=Math.min(300,Math.min(len,capture.length-at));
            System.arraycopy(samples,off,capture,at,n);at+=n;
            if(at==capture.length)full.countDown();return n;
        }
        public void close(){playing=false;closes++;freed.countDown();}
    }
    static void interrupted()throws Exception{
        Device dead=new Device(){public int write(short[] b,int at,int n){return -6;}};
        CountDownLatch fail=new CountDownLatch(1);
        MusicStream broken=new MusicStream(1L,true,()->dead,fail::countDown);
        broken.gain(.2f);await(fail,"dead device left the UI in playing state");await(dead.freed,"dead device not released");
        broken.gain(.8f);check(dead.starts==1,"failed device auto-restarted");
        Device cancelled=new Device();CountDownLatch entered=new CountDownLatch(1),proceed=new CountDownLatch(1);
        AtomicInteger errors=new AtomicInteger();
        MusicStream late=new MusicStream(1L,false,()->{
            entered.countDown();
            try{await(proceed,"factory gate timed out");}catch(Exception e){throw new AssertionError(e);}
            return cancelled;
        },errors::incrementAndGet);
        late.gain(.4f);await(entered,"no pending native open");late.close();proceed.countDown();
        await(cancelled.freed,"cancelled native open leaked");check(cancelled.starts==0&&errors.get()==0,"late start/error after stop");
        CountDownLatch unavailable=new CountDownLatch(1);
        MusicStream unsupported=new MusicStream(1L,false,()->{throw new IllegalStateException();},unavailable::countDown);
        unsupported.gain(1);await(unavailable,"failed native open not reported");unsupported.close();
    }
    public static void main(String[] args)throws Exception{
        Device d=new Device();AtomicInteger opens=new AtomicInteger(),errors=new AtomicInteger();
        MusicStream s=new MusicStream(1212L,false,()->{opens.incrementAndGet();return d;},errors::incrementAndGet);
        s.gain(0);check(opens.get()==0,"muted creation opened audio device");
        s.gain(.2f);await(d.full,"no generated audio on active device");
        check(opens.get()==1&&d.gain==.2f,"gain/device creation");
        short[] expected=d.capture.clone();new EndlessScore(1212L,false).render(expected,expected.length/2);
        check(java.util.Arrays.equals(expected,d.capture),"partial writes lost/reordered samples");
        s.gain(0);check(!d.playing,"pause must silence now");
        s.gain(.4f);check(d.playing&&d.starts==2&&d.gain==.4f,"resume existing score");
        s.close();s.close();await(d.freed,"stop leaked device");check(!d.playing&&d.closes==1,"double release");
        check(errors.get()==0,"false transport failure");
        interrupted();
        System.out.println("PASS: lazy output, partial writes, pause/resume, cancel during open, stop and audio failures");
    }
}
