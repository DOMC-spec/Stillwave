package io.domc.stillwave;

/** Run from tools/test-playback.sh, with no Android device, sound device or JUnit dependency. */
public final class PlaybackCoreTest {
    private static int cases;
    static void ok(boolean b) { if (!b) throw new AssertionError(); }
    static void near(float v,float expected){if (Math.abs(v-expected)>.0001f) throw new AssertionError(v+" != "+expected);}
    static void verify(String name,Runnable check){check.run();cases++;System.out.println("PASS "+name);}
    public static void main(String[] args) {
        verify("sleep uses a low, independently adjustable music bed; Focus/Relax receive a gentle live score; nature opts out",()->{
            MixProfile p=new MixProfile();ok(MixProfile.KEYS.length==18);
            for(String scene:new String[]{"focus","relax","nature","sleep"}){
                p.select(scene,true);float[] base=p.baseLevels();
                near(base[6],scene.equals("sleep")?.38f:scene.equals("focus")?.24f:scene.equals("relax")?.32f:0);near(base[7],0); for(int i=8;i<base.length;i++)near(base[i],0);
            }
            float rain=p.baseLevels()[0];p.set(6,0);p.adaptive=true;near(p.levels(22)[6],0);near(p.baseLevels()[0],rain);
        });
        verify("wake uses its scheduled independent music amount, not the sleep bed or live faders",()->{
            MixProfile p=new MixProfile();p.select("sleep",true);p.set(0,0);
            ok(p.useWake("sleep",null,.48f));near(p.levels(9)[6],0);near(p.levels(9)[7],.48f);ok(p.levels(9)[0]>0);
            ok(p.useWake("focus",null,0));near(p.levels(8)[7],0);ok(!p.useWake("sleep",null,Float.NaN));ok(p.scene.equals("focus"));
            p.select("nature",true);near(p.levels(8)[7],0);
        });
        verify("XY music axis scales both beds proportionally, mutes both exactly and restores the current role",()->{
            MixProfile p=new MixProfile();p.set(6,.30f);p.set(7,.60f);float nature=p.baseLevels()[0];
            ok(p.setMusicBalance(.4f,false,12));near(p.levels(12)[6],.2f);near(p.levels(12)[7],.4f);
            ok(p.setMusicBalance(0,false,12));near(p.levels(12)[6],0);near(p.levels(12)[7],0);
            ok(p.setMusicBalance(.5f,false,12));near(p.levels(12)[6],.5f);near(p.levels(12)[7],0);
            ok(p.setMusicBalance(0,true,12));ok(p.setMusicBalance(.7f,true,12));near(p.levels(12)[6],0);near(p.levels(12)[7],.7f);
            ok(!p.setMusicBalance(Float.NaN,true,12));near(p.levels(12)[7],.7f);near(p.baseLevels()[0],nature);
        });
        verify("4 s transition starts at current audible mix, including on interruption",()->{
            GainRamp r=new GainRamp(2);
            r.to(new float[]{1,0},0,0);
            r.to(new float[]{0,1},10,4000);
            near(r.at(10)[0],1); near(r.at(2010)[0],.5f); near(r.at(2010)[1],.5f);
            r.to(new float[]{1,0},2010,4000);
            near(r.at(2010)[0],.5f); near(r.at(4010)[0],.75f);
            near(r.at(6010)[0],1); near(r.at(6010)[1],0);
        });
        verify("sleep uses monotonic active time; pauses exactly, fades only for final four seconds",()->{
            SessionTimer t=new SessionTimer(); t.sleep(5,1000); t.resume(1000);
            t.pause(101000); ok(t.sleepLeft(501000)==200000);t.resume(501000);
            near(t.sleepGain(697000),1); near(t.sleepGain(699000),.5f);
            ok(!t.expired(700999)); ok(t.expired(701000)); near(t.sleepGain(701000),0);
        });
        verify("timer modes replace each other, pomodoro rolls cyclically without accumulating drift",()->{
            SessionTimer t=new SessionTimer(); t.sleep(5,0); t.resume(0); t.pomodoro(25,5,100);
            ok(t.sleepLeft(100)==0); ok("work".equals(t.phase(100)));
            ok("break".equals(t.phase(1500100))); ok(t.phaseLeft(1500100)==300000);
            t.pause(1510100);ok(t.phaseLeft(9910100)==290000); t.resume(9910100);
            ok("work".equals(t.phase(10200100))); t.stop(); ok("off".equals(t.phase(99999999)));
            t.sleep(5,100);ok(t.sleepLeft(999999)==300000);
        });
        verify("night, morning, day, evening switch at the documented local hours; overrides stay exact",()->{
            MixProfile p=new MixProfile();p.select("focus",true);p.adaptive=true;
            ok(MixProfile.daypart(5)==3 && MixProfile.daypart(6)==0 && MixProfile.daypart(10)==0);
            ok(MixProfile.daypart(11)==1 && MixProfile.daypart(17)==2 && MixProfile.daypart(22)==3);
            float morning=p.levels(6)[0],night=p.levels(23)[0];ok(Math.abs(morning-night)>.01f);
            p.set(0,.61f);near(p.levels(6)[0],.61f);near(p.levels(23)[0],.61f);
            p.set(1,0);p.select("relax",false);near(p.levels(23)[1],0);
            p.select("sleep",true);ok(p.levels(23)[1]>0);
        });
        verify("atomic custom mix validates before mutation, preserves silence and excludes absent assets",()->{
            MixProfile p=new MixProfile();float[] all={1,1,1,1,1,1,1,1};
            ok(p.apply("My mix",all)); all[0]=0;near(p.levels(6)[0],1);
            ok(!p.apply("Bad",new float[]{1,Float.NaN}));ok("My mix".equals(p.scene));
            boolean[] available={true,true,false,true,false,false,true,true};
            float[] gains=p.gains(6,available);near(gains[2],0);near(gains[4],0);
            near(gains[0],MixProfile.TRACK_GAIN);near(gains[1],MixProfile.TRACK_GAIN);
            p.apply("Mute",new float[8]);for(float v:p.gains(23,available)) near(v,0);
        });
        verify("a slider can settle quickly without finishing the scene transition of another layer",()->{
            GainRamp r=new GainRamp(2);r.to(new float[]{1,1},0,4000);r.toLayer(0,0,1000,160);
            near(r.at(1000)[0],.25f);near(r.at(1160)[0],0);near(r.at(1160)[1],.29f);
            near(r.at(4000)[1],1);
        });
        verify("wake takes 60 seconds to reach the chosen goal and tapers over its last four seconds",()->{
            near(SessionTimer.wakeGain(600000,.55f),0);near(SessionTimer.wakeGain(570000,.55f),.275f);
            near(SessionTimer.wakeGain(540000,.55f),.55f);near(SessionTimer.wakeGain(2000,.55f),.275f);
            near(SessionTimer.wakeGain(0,.55f),0);
        });
        verify("sleep input clamps to the 5–120 minute range and unset never expires",()->{
            SessionTimer t=new SessionTimer();t.sleep(1,768);ok(t.sleepLeft(768)==300000);
            t.sleep(121,500);t.resume(500);ok(t.sleepLeft(500)==7200000);
            t.clear(600);ok(!t.expired(Long.MAX_VALUE));near(t.sleepGain(9000),1);
        });
        verify("custom 2/1 cycle keeps exact boundaries on a late tick and never runs while paused",()->{
            SessionTimer t=new SessionTimer();t.pomodoro(2,1,1);t.resume(1);
            ok(t.phaseLeft(120000)==1);ok("break".equals(t.phase(120001)));
            ok("work".equals(t.phase(540001)));ok(t.phaseLeft(540001)==120000);
            t.pause(659999);ok(t.phaseLeft(986000)==2);t.resume(986000);
            ok("work".equals(t.phase(986001)));ok("break".equals(t.phase(986002)));
            t.sleep(5,986010);ok(!t.isPomodoro()&&"off".equals(t.phase(986010)));
        });
        verify("wrong length, nonfinite and out-of-range levels leave the previous scene untouched",()->{
            MixProfile p=new MixProfile();
            ok(!p.apply("Bad",new float[]{1,0,0,0,0,0,0,Float.NaN}));ok(!p.apply("Bad",new float[]{1,1,1,1,1,1,1,1.1f}));
            ok(!p.apply("Bad",new float[]{0}));ok(!p.set(1,Float.POSITIVE_INFINITY));ok(!p.set(-1,0));
            ok("focus".equals(p.scene));p.adaptive=true;near(p.levels(22)[1],0);
        });
        verify("overlapping independently timed ramps retain headroom at every sampled frame",()->{
            GainRamp r=new GainRamp(6);boolean[] present={true,true,true,true,true,true};
            r.to(new float[]{1,0,1,0,1,0},0,0);r.to(new float[]{0,1,0,1,0,1},10,4000);
            r.toLayer(4,1,2000,160);
            for(long t=2000;t<=4200;t+=10){float[] raw=r.at(t);float[] conservativePeaks={.204f,.291f,.388f,.252f,.113f,.227f};float total=0;
                for(int i=0;i<raw.length;i++){ok(raw[i]>=0&&raw[i]<=1);total+=raw[i]*MixProfile.TRACK_GAIN*conservativePeaks[i];}ok(total<.82f);}
        });
        verify("saving at night retains base slider settings rather than freezing adapted values",()->{
            MixProfile p=new MixProfile();p.select("focus",true);p.adaptive=true;p.set(2,.57f);
            float[] saved=p.baseLevels();near(saved[0],.58f);near(saved[2],.57f);
            ok(Math.abs(saved[0]-p.levels(22)[0])>.01f);near(saved[2],p.levels(7)[2]);
            saved[0]=0;near(p.baseLevels()[0],.58f);
        });
        verify("duplicates coalesce; delayed request after stop cannot outrun the newer explicit play",()->{
            PlayGate g=new PlayGate();long first=g.request();ok(first>0&&g.pending());ok(g.request()==0);
            g.invalidate();long next=g.request();ok(next>first);ok(!g.deliver(first));ok(g.pending()&&g.inFlight());
            ok(g.deliver(next));ok(!g.pending()&&!g.inFlight());ok(!g.deliver(next));
            long cancelled=g.request();g.invalidate();ok(g.inFlight());ok(!g.deliver(cancelled));ok(!g.inFlight());
            ok(!new PlayGate().deliver(next));
        });
        verify("raising a second layer does not attenuate the first, even at full scale",()->{
            MixProfile p=new MixProfile();boolean[] on=new boolean[18];java.util.Arrays.fill(on,true);
            p.apply("Solo",new float[]{1,0,0,0,0,0,0,0});near(p.gains(0,on)[0],MixProfile.TRACK_GAIN);
            for(int i=1;i<MixProfile.KEYS.length;i++)p.set(i,1);
            near(p.gains(0,on)[0],MixProfile.TRACK_GAIN);
            // Conservatively rounded linear peaks for every recording (see the three manifests) and two live voice outputs.
            float[] peakBound={.204f,.291f,.388f,.252f,.113f,.227f,.12f,.12f,.115f,.103f,.113f,.111f,.112f,.109f,.109f,.111f,.119f,.120f};
            float worst=0;float[] gains=p.gains(0,on);for(int i=0;i<peakBound.length;i++)worst+=peakBound[i]*gains[i];ok(worst<.946f);
        });
        verify("reselecting the current scene or starting Pomodoro in Focus keeps manual mutes",()->{
            MixProfile p=new MixProfile();p.set(0,0);p.adaptive=true;p.select("focus",true);
            near(p.levels(22)[0],0);p.select("focus",false);near(p.levels(6)[0],0);
            p.select("relax",false);near(p.levels(6)[0],0);
            p.select("sleep",true);ok(p.levels(6)[0]>0);
        });
        verify("scheduled stock Focus explicitly restores the chosen signal even after muting live Focus",()->{
            MixProfile p=new MixProfile();for(int i=0;i<MixProfile.KEYS.length;i++)p.set(i,0);
            for(float value:p.levels(22))near(value,0);
            ok(p.usePreset("focus",true));ok(p.baseLevels()[0]>.5f);
        });
        verify("a phase boundary just before pause is reconciled on the next transport action",()->{
            SessionTimer t=new SessionTimer();t.pomodoro(1,1,100);t.resume(100);
            String rendered=t.phase(60099);ok("work".equals(rendered));
            t.pause(60101);ok("relax".equals(t.sceneIfPhaseChanged(rendered,999999)));
            t.resume(999999);ok("relax".equals(t.sceneIfPhaseChanged(rendered,999999)));
            ok(t.sceneIfPhaseChanged("break",999999)==null);
        });
        verify("a loaded named baseline adapts without reviving mutes or overriding subsequent manual edits",()->{
            MixProfile p=new MixProfile();p.adaptive=true;p.set(0,.1f);
            ok(p.apply("relax",new float[]{.60f,0,.5f,0,0,0,0,0}));
            near(p.baseLevels()[0],.60f);near(p.levels(22)[0],.60f*.83f);
            near(p.levels(8)[0],.60f*1.04f);near(p.levels(8)[1],0);
            p.set(2,.25f);near(p.levels(8)[2],.25f);near(p.levels(22)[2],.25f);
        });
        verify("custom wake snapshots zero-extend; explicit recordings survive a zero live wake soundtrack",()->{
            MixProfile p=new MixProfile();
            for(int len:new int[]{6,8,18}){
                float[] snapshot=new float[len];java.util.Arrays.fill(snapshot,.6f);
                ok(p.useWake("sleep",snapshot,0));float[] out=p.levels(22);near(out[0],.6f);
                near(out[6],0);near(out[7],0);for(int i=8;i<14;i++)near(out[i],len==18?.6f:0);
                for(int i=14;i<18;i++)near(out[i],len==18?.6f:0);
                ok(p.useWake("sleep",snapshot,.35f));near(p.levels(22)[7],.35f);
            }
        });
        verify("detail-only recordings ignore changes to the live music axis",()->{
            MixProfile p=new MixProfile();
            for(int i=8;i<18;i++)ok(p.set(i,i/20f));
            ok(p.setMusicBalance(0,false,12));ok(p.setMusicBalance(.25f,false,12));
            for(int i=8;i<18;i++)near(p.levels(12)[i],i/20f);
        });
        System.out.println(cases+" playback core cases passed");
    }
}
