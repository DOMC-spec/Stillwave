package io.domc.stillwave;

import java.util.Arrays;

/** Actual service through its context-sensitive pad boundary. */
public final class ContextBalanceHost {
    static void ok(boolean v,String m){if(!v)throw new AssertionError(m);}
    static void near(float v,float e){ServiceHost.near(v,e,"context pad");}
    static final int[] ENV={0,1,2,3,4,5,8,9,10,11,12,13};
    static void untouched(float[] before,float[] after,int... indices){
        for(int i:indices)near(after[i],before[i]);
    }
    static void mainMusic(PlaybackService s){
        float[] v=new float[18];v[6]=.31f;v[7]=.17f;v[0]=.24f;v[4]=.44f;v[14]=.39f;v[17]=.11f;
        s.applyMix("focus",v);s.setLofi(true);s.setContextBalance(.82f,.46f);
        PlaybackService.State st=s.snapshot();
        near(st.rhythm,.82f);near(st.levels[6],.46f);ok(st.lofi,"X erased selected lo-fi");
        for(int i=0;i<18;i++)if(i!=6)near(st.levels[i],v[i]);
        s.setContextBalance(Float.NaN,.17f);ok(Arrays.equals(st.baseLevels,s.snapshot().baseLevels),"invalid atomic input");
        s.selectScene("walk");float[] walk=s.snapshot().levels;s.setContextBalance(.42f,walk[6]);
        PlaybackService.State w=s.snapshot();near(w.rhythm,.42f);ok(Arrays.equals(walk,w.levels),"Walk X touched mix");
    }
    static void calm(PlaybackService s){
        float[] v=new float[18];v[0]=.2f;v[1]=.4f;v[3]=.1f;v[4]=.3f;v[5]=.1f;v[8]=.2f;v[9]=.1f;v[6]=.17f;v[7]=.28f;v[14]=.23f;
        s.applyMix("sleep",v);
        float x=MixProfile.environmentBalance(v);
        near(x,.6f/1.4f);
        s.setContextBalance(x,.42f);float[] after=s.snapshot().levels;
        untouched(v,after,ENV);near(after[6],.42f);untouched(v,after,7,14,15,16,17);
        s.setContextBalance(0,.42f);after=s.snapshot().levels;
        near(after[4]+after[5]+after[8],0);near(after[1]/after[0],2);near(after[3]/after[0],.5f);
        s.setContextBalance(1,.42f);after=s.snapshot().levels;
        near(after[0]+after[1]+after[3]+after[9],0);near(after[4]/after[5],3);near(after[8]/after[5],2);
        s.setContextBalance(x,.42f);after=s.snapshot().levels;untouched(v,after,ENV);
        s.applyMix("nature",new float[18]);s.setContextBalance(MixProfile.environmentBalance(s.snapshot().levels),.4f);
        after=s.snapshot().levels;for(int i:ENV)near(after[i],0);
        s.setContextBalance(.72f,.4f);after=s.snapshot().levels;
        near(MixProfile.environmentBalance(after),.72f);ok(after[1]>0&&after[4]>0,"explicit environmental edit from mute");
        for(int i:ENV)if(i!=1&&i!=4)near(after[i],0);
        s.setAdaptive(true);s.applyMix("relax",v);float[] base=s.snapshot().baseLevels;float[] effective=s.snapshot().levels;
        s.setContextBalance(MixProfile.environmentBalance(effective),.51f);
        untouched(base,s.snapshot().baseLevels,ENV); // y-only must not freeze adaptive lanes.
    }
    static void saturatedAndEdited(PlaybackService s){
        s.setAdaptive(false);float[] v=new float[18];v[0]=1;v[1]=.8f;v[4]=.9f;
        s.applyMix("sleep",v);
        float start=MixProfile.environmentBalance(v);
        s.setContextBalance(1,0);float[] after=s.snapshot().levels;near(after[4],1);
        for(int i:ENV)ok(after[i]>=0&&after[i]<=1,"saturated out of range");
        s.setContextBalance(start,0);untouched(v,s.snapshot().levels,ENV);
        s.setContextBalance(1,0);
        // Deliberate individual edits replace the remembered macro proportions and total.
        s.setLevel(5,.4f);s.setContextBalance(.5f,0);after=s.snapshot().levels;
        near(after[4],.5f);near(after[5],.2f);near(after[1],.7f);near(after[0],0);
        s.setContextBalance(0,0);s.setNoiseBalance(.3f,.6f);s.setContextBalance(.5f,0);after=s.snapshot().levels;
        near(after[4],.45f);near(after[5],0);near(after[1],.45f);
        // Reloading a custom scene removes all previous-group history, including saturation budget.
        Arrays.fill(v,0);v[2]=.35f;s.applyMix("sleep",v);s.setContextBalance(.5f,0);after=s.snapshot().levels;
        near(after[2],.175f);near(after[4],.175f);near(after[0],0);near(after[1],0);near(after[5],0);
        s.setContextBalance(1,0);s.selectScene("nature");float[] fresh=s.snapshot().levels;
        s.setContextBalance(.25f,fresh[6]);after=s.snapshot().levels;
        near(after[2]/after[0],fresh[2]/fresh[0]);near(after[1]/after[0],fresh[1]/fresh[0]);
    }
    static void exactEndpoints(PlaybackService s){
        s.setAdaptive(false);s.selectScene("focus");
        s.setLevel(6,.01f);s.setLevel(7,1);s.setMusicBalance(.01f);
        s.setLevel(7,1);s.setMusicBalance(.01f);
        float[] before=s.snapshot().levels;ok(before[6]>0&&before[6]<.0001f,"legacy music setup");
        s.setContextBalance(s.snapshot().rhythm,0f);
        ok(s.snapshot().levels[6]==0f&&s.snapshot().levels[7]==before[7],"endpoint left live music audible");
        s.setRhythm(.99999f);s.setContextBalance(1,0);ok(s.snapshot().rhythm==1,"did not settle rhythm at 1");
        s.setRhythm(.00001f);s.setContextBalance(0,0);ok(s.snapshot().rhythm==0,"did not settle rhythm at 0");
        float[] v=new float[18];v[0]=1;v[4]=.00001f;s.applyMix("sleep",v);
        s.setContextBalance(0,0);ok(s.snapshot().levels[4]==0f,"endpoint did not mute noise group");
        Arrays.fill(v,0);v[0]=.00000001f;v[4]=1;s.applyMix("sleep",v);
        float currentX=MixProfile.environmentBalance(s.snapshot().levels);
        ok(currentX<1,"nonempty nature group projected as absent");
        s.setContextBalance(currentX,.2f);ok(s.snapshot().levels[0]==v[0],"y-only changed tiny nature group");
        s.setContextBalance(1,.2f);ok(s.snapshot().levels[0]==0f,"endpoint did not mute nature group");
    }
    static void sameValueTap(PlaybackService s){
        s.setAdaptive(false);
        float[] v=new float[18];v[2]=.4f;v[12]=.2f;v[8]=.2f;s.applyMix("sleep",v);
        float x=MixProfile.environmentBalance(v);
        s.setContextBalance(1,0);s.setLevel(0,0);s.setNoiseBalance(0,0);
        s.setContextBalance(x,0);
        untouched(v,s.snapshot().levels,ENV);
        // Equal-value contact must still establish a legitimate override when a lane
        // has no manual value (normal adaptive fader semantics).
        MixProfile p=new MixProfile();p.usePreset("nature",true);p.adaptive=true;
        float old=p.levels(22)[0];p.set(0,old);near(p.levels(8)[0],old);
    }
    public static void main(String[] args){
        PlaybackService s=new PlaybackService();s.onCreate();mainMusic(s);calm(s);saturatedAndEdited(s);exactEndpoints(s);sameValueTap(s);
        ok(!s.snapshot().playing&&!s.snapshot().loading&&s.queued==null,"context pad started transport");
        s.onDestroy();
        System.out.println("PASS: context-sensitive XY rhythm/env balance + independent live music level, bounded mute restoration, untouched faders, no auto-start.");
    }
}
