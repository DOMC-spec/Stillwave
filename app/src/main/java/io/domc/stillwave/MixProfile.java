package io.domc.stillwave;

import java.util.Arrays;

/** Per-session sliders in user space, independent from safe normalized output gains. */
final class MixProfile {
    static final String[] KEYS={"rain","ocean","forest","wind","white_noise","brown_noise","sleep_music","wake_music"};
    static final int OCEAN=1, WHITE_NOISE=4, SLEEP_MUSIC=6, WAKE_MUSIC=7;
    private static final String[] NAMES={"focus","relax","sleep","nature"};
    private static final float[][] PRESETS={
        {.58f,0,.24f,.12f,.18f,0,0,0}, {.20f,.68f,.36f,.18f,0,0,0,0},
        {.65f,.30f,0,.20f,0,.38f,.38f,0}, {.22f,.13f,.64f,.37f,0,0,0,0}
    };
    private static final float[][] ADAPT={
        {1.04f,1f,1.10f,.98f,1f,.96f,1,1}, {1,1,1,1,1,1,1,1},
        {.98f,1.05f,.90f,.96f,.9f,1.05f,1,1}, {.83f,.89f,.72f,.81f,.80f,.94f,1,1}
    };
    // Six nature/noise peaks <1.48 combined, plus <0.12 for each original music bed.
    // Fixed .55 gain bounds the all-faders, all-in-phase peak below .946 without pumping.
    static final float TRACK_GAIN=.55f;
    boolean adaptive;
    String scene="focus";
    private float[] base=PRESETS[0].clone();
    private final float[] manual=new float[KEYS.length];
    MixProfile(){clearManual();}
    void clearManual(){Arrays.fill(manual,Float.NaN);}
    static int daypart(int hour){return hour>=6&&hour<11?0:hour>=11&&hour<17?1:hour>=17&&hour<22?2:3;}
    boolean select(String id,boolean reset){
        if(scene.equals(id))return true;
        return usePreset(id,reset);
    }
    boolean usePreset(String id,boolean reset){
        for(int i=0;i<NAMES.length;i++) if(NAMES[i].equals(id)){
            scene=id;base=PRESETS[i].clone();if(reset)clearManual();return true;
        }
        return false;
    }
    /** A scheduled wake snapshots its own music amount; never inherit a live sleep soundtrack. */
    boolean useWake(String id,float[] custom,float wakeMusic){
        if(!valid(wakeMusic))return false;
        if(!(custom==null?usePreset(id,true):apply(id,custom)))return false;
        set(SLEEP_MUSIC,0);set(WAKE_MUSIC,wakeMusic);return true;
    }
    boolean apply(String id,float[] value){
        if(id==null||id.trim().isEmpty()||id.length()>100||value==null||value.length!=KEYS.length)return false;
        for(float v:value)if(!valid(v))return false;
        base=value.clone();clearManual();scene=id;return true;
    }
    static boolean valid(float v){return !Float.isNaN(v)&&v>=0&&v<=1;}
    boolean set(int i,float v){if(i<0||i>=manual.length||!valid(v))return false;manual[i]=v;return true;}
    /** Group control changes only the soundtrack layers; relative levels survive nonzero edits. */
    boolean setMusicBalance(float level,boolean waking,int hour){
        if(!valid(level))return false;
        float[] current=levels(hour);float sleep=current[SLEEP_MUSIC],wake=current[WAKE_MUSIC];
        float top=Math.max(sleep,wake);
        if(top==0f){set(SLEEP_MUSIC,waking?0f:level);set(WAKE_MUSIC,waking?level:0f);}
        else{
            set(SLEEP_MUSIC,Math.min(1f,(sleep/top)*level));
            set(WAKE_MUSIC,Math.min(1f,(wake/top)*level));
        }
        return true;
    }
    float[] baseLevels(){
        float[] out=base.clone();for(int i=0;i<out.length;i++)if(!Float.isNaN(manual[i]))out[i]=manual[i];
        return out;
    }
    float[] levels(int hour){
        float[] out=new float[KEYS.length];
        for(int i=0;i<out.length;i++)out[i]=Float.isNaN(manual[i])?
            Math.min(1,base[i]*(adaptive?ADAPT[daypart(hour)][i]:1)):manual[i];
        return out;
    }
    float[] gains(int hour,boolean[] available){
        float[] out=levels(hour);
        for(int i=0;i<out.length;i++)out[i]=available[i]?out[i]*TRACK_GAIN:0;
        return out;
    }
}
