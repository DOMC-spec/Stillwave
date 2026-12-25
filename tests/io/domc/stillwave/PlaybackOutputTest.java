package io.domc.stillwave;

/** Host tests for the same settings, focus-token and master-envelope controller the service uses. */
public final class PlaybackOutputTest {
    private static int cases;
    private static final class Settings implements PlaybackOutput.Settings {
        boolean shared;
        float master=1;
        int writes;
        public boolean sharedAudio(){return shared;}
        public float masterVolume(){return master;}
        public void saveSharedAudio(boolean enabled){shared=enabled;writes++;}
        public void saveMasterVolume(float volume){master=volume;writes++;}
    }
    private static final class Focus implements PlaybackOutput.FocusBackend {
        long request,abandoned;
        int requests,abandons;
        boolean grant=true;
        public boolean acquire(long token){request=token;requests++;return grant;}
        public void abandon(long token){abandoned=token;abandons++;}
    }
    private static void ok(boolean b){if(!b)throw new AssertionError();}
    private static void near(float v,float expected){if(Math.abs(v-expected)>.0001f)throw new AssertionError(v+" != "+expected);}
    private static void verify(String name,Runnable check){check.run();cases++;System.out.println("PASS "+name);}
    public static void main(String[] args){
        verify("fresh output is normal focus plus 100% volume without a focus request on construction",()->{
            Settings s=new Settings();Focus f=new Focus();PlaybackOutput output=new PlaybackOutput(s,f);
            ok(!output.sharedAudio());near(output.masterVolume(),1);near(output.gainAt(10),1);
            ok(f.requests==0&&s.writes==0);ok(output.ensureFocus());ok(f.requests==1);
            ok(output.ensureFocus()&&f.requests==1);ok(output.handlesFocusLoss(f.request));
            output.releaseFocus();ok(f.abandons==1&&!output.handlesFocusLoss(f.request));
        });
        verify("shared playback starts without requesting focus and ignores old focus loss events",()->{
            Settings s=new Settings();Focus f=new Focus();PlaybackOutput output=new PlaybackOutput(s,f);
            ok(output.ensureFocus());long old=f.request;
            ok(output.setSharedAudio(true,true));ok(output.sharedAudio()&&s.shared&&f.abandoned==old);
            ok(output.ensureFocus()&&f.requests==1&&!output.handlesFocusLoss(old));
            output.releaseFocus();ok(f.abandons==1);
            ok(output.setSharedAudio(false,false));ok(!s.shared&&f.requests==1);
            ok(output.ensureFocus()&&f.requests==2&&output.handlesFocusLoss(f.request));
            ok(!output.handlesFocusLoss(old));
        });
        verify("leaving shared mode during loading/playing must acquire or deny, never keep shared focus bypass",()->{
            Settings s=new Settings();s.shared=true;Focus f=new Focus();f.grant=false;
            PlaybackOutput output=new PlaybackOutput(s,f);
            ok(output.ensureFocus()&&f.requests==0);
            ok(!output.setSharedAudio(false,true));ok(!output.sharedAudio()&&!s.shared&&f.requests==1);
            long denied=f.request;ok(!output.handlesFocusLoss(denied));
            ok(!output.ensureFocus()&&f.requests==2);f.grant=true;
            ok(output.ensureFocus()&&f.requests==3&&output.handlesFocusLoss(f.request));
            ok(!output.handlesFocusLoss(denied));
        });
        verify("toggling either way while paused or waiting for an explicit new start never claims audio focus",()->{
            Settings s=new Settings();Focus f=new Focus();PlaybackOutput output=new PlaybackOutput(s,f);
            ok(output.setSharedAudio(true,false));ok(output.setSharedAudio(false,false));
            ok(f.requests==0&&f.abandons==0&&s.writes==2);
            ok(output.setSharedAudio(false,false)&&s.writes==2);ok(output.ensureFocus()&&f.requests==1);
        });
        verify("persisted shared preference and exact mute survive service recreation without claiming focus",()->{
            Settings s=new Settings();Focus f=new Focus();PlaybackOutput output=new PlaybackOutput(s,f);
            ok(output.setSharedAudio(true,false));ok(output.setMasterVolume(0,100,false));
            PlaybackOutput next=new PlaybackOutput(s,f);
            ok(next.sharedAudio());near(next.masterVolume(),0);near(next.gainAt(8000),0);
            ok(f.requests==0&&s.writes==2&&next.ensureFocus()&&f.requests==0);
        });
        verify("master attenuates only with a smooth 160 ms interruptible envelope and correct idle changes",()->{
            PlaybackOutput output=new PlaybackOutput(new Settings(),new Focus());
            ok(output.setMasterVolume(0,100,true));near(output.gainAt(100),1);
            near(output.gainAt(180),.5f);near(output.masterVolume(),0);ok(output.moving(180));
            ok(output.setMasterVolume(.75f,180,true));near(output.gainAt(180),.5f);
            near(output.gainAt(260),.625f);near(output.gainAt(340),.75f);ok(!output.moving(340));
            ok(output.setMasterVolume(0,400,false));near(output.gainAt(400),0);ok(!output.moving(400));
            ok(output.setMasterVolume(1,500,false));near(output.gainAt(500),1);
        });
        verify("pausing mid-ramp settles to the setting before resume (no stale gain burst)",()->{
            PlaybackOutput output=new PlaybackOutput(new Settings(),new Focus());
            output.setMasterVolume(.15f,100,true);near(output.gainAt(140),.7875f);
            output.settleMaster(140);near(output.gainAt(140),.15f);ok(!output.moving(140));
        });
        verify("reject invalid level inputs and fall back safely from corrupted stored level",()->{
            Settings s=new Settings();s.master=Float.NaN;PlaybackOutput output=new PlaybackOutput(s,new Focus());
            near(output.masterVolume(),1);near(output.gainAt(0),1);
            for(float b:new float[]{Float.NaN,Float.POSITIVE_INFINITY,-.01f,1.01f})ok(!output.setMasterVolume(b,0,true));
            near(output.gainAt(1000),1);ok(s.writes==0);
            ok(output.setMasterVolume(.2f,1000,false));near(s.master,.2f);ok(s.writes==1);
        });
        System.out.println(cases+" playback output cases passed");
    }
}
