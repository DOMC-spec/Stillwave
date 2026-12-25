package io.domc.stillwave;
import android.content.Context;
import android.media.MediaPlayer;
import android.os.Handler;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public final class RecordingHost {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        AtomicInteger ready=new AtomicInteger(),ticks=new AtomicInteger();
        ArrayList<String> errors=new ArrayList<>();
        MixerEngine m=new MixerEngine(new Context(),errors::add,ticks::incrementAndGet);
        float[] f=new float[MixProfile.KEYS.length];f[MixProfile.SLEEP_MUSIC]=1;
        m.open(f,ready::incrementAndGet);
        check(ready.get()==1&&MediaPlayer.all.isEmpty(),"music-only startup used recording decoders");
        m.release();
        f[MixProfile.SLEEP_MUSIC]=0;f[0]=1;
        m.open(f,ready::incrementAndGet);MediaPlayer obsolete=MediaPlayer.all.get(0);
        check(ready.get()==1&&MediaPlayer.all.size()==1,"startup prepared inactive files");
        MediaPlayer.Prepared late=obsolete.pending;MediaPlayer.Fault lateError=obsolete.fault;
        f[0]=0;f[1]=.7f;m.mix(f,0,0);
        check(obsolete.released&&MediaPlayer.all.size()==2,"changed initial mix did not cancel old decoder");
        late.ready(obsolete);lateError.error(obsolete,1,1);
        check(ready.get()==1&&errors.isEmpty(),"obsolete callback/fault changed transport");
        MediaPlayer current=MediaPlayer.all.get(1);current.pending.ready(current);
        check(ready.get()==2&&current.loop,"only current preparation can unlock");
        m.mix(f,100,0);m.render(100,.65f);check(current.playing&&current.volume==0,"missing native fade-in");
        m.render(160,.65f);float gain=.7f*MixProfile.TRACK_GAIN*.65f;
        check(Math.abs(current.volume-gain/2)<.0001,"onset/master/fader ramp");
        m.render(240,.65f);check(Math.abs(current.volume-gain)<.0001,"stable gain changed");
        f[2]=.4f;m.mix(f,240,100);m.render(290,.65f);
        MediaPlayer add=MediaPlayer.all.get(2);check(current.playing&&!add.playing,"adding inactive stem stopped other audio");
        add.pending.ready(add);check(ticks.get()==1,"new decoder didn't wake mixer");
        m.render(310,.65f);check(add.playing&&add.volume==0,"late prepared stem did not start softly");
        current.pos=4567;m.layer(1,0,310,160);m.render(450,1);
        check(current.playing,"cut off outgoing recording before fade completed");
        m.render(470,1);check(current.released&&add.playing,"muted decoder still reserved");
        m.layer(1,.7f,480,0);m.render(480,.65f);
        MediaPlayer back=MediaPlayer.all.get(3);back.pending.ready(back);m.render(500,1);
        check(!back.playing&&back.requested==4567,"sounded the start of the recording before its asynchronous seek completed");
        back.finishSeek();m.render(503,1);
        check(back.playing&&back.pos==4567,"muting a fader reset the old cursor");
        add.pos=1234;m.pause();check(back.released&&add.released,"pause kept native recording or sound alive");
        m.open(f,ready::incrementAndGet);
        MediaPlayer a=MediaPlayer.all.get(4),b=MediaPlayer.all.get(5);
        a.pending.ready(a);check(ready.get()==2,"resume skipped another pending recording");
        b.pending.ready(b);check(ready.get()==2,"resume marked ready before either seek");
        b.finishSeek();check(ready.get()==2,"resume ignored other outstanding seek");
        a.finishSeek();check(a.pos==4567&&b.pos==1234&&ready.get()==3,"resume forgot cursors");
        m.mix(f,600,0);m.render(600,1);m.layer(3,1,700,0);m.render(700,1);Handler.timeouts();
        check(errors.equals(java.util.Collections.singletonList(MixProfile.KEYS[3])),"desired native failure not reported by name");
        m.release();Handler.timeouts();check(errors.size()==1,"stale timeouts survived stop");
        System.out.println("PASS: real mixer adapter, lazy recorded decoders, cursor/fades, stale callbacks, prepare cancellation + timeout");
    }
}
