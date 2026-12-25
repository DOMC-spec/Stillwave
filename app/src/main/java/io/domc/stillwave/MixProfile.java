package io.domc.stillwave;

import java.util.Arrays;

/** Per-session sliders in user space, independent from safe normalized output gains. */
final class MixProfile {
    static final String[] KEYS={"rain","ocean","forest","wind","white_noise","brown_noise","sleep_music","wake_music",
        "pink_noise","storm","creek","fireplace","night_forest","window_rain","recorded_sleep","recorded_relax","sleep_recording","wake_recording"};
    static final int OCEAN=1, WHITE_NOISE=4, SLEEP_MUSIC=6, WAKE_MUSIC=7;
    // The four optional recorded scores stay separate from the live melody axis.
    static final int RECORDED_SLEEP=14, RECORDED_RELAX=15, SLEEP_RECORDING=16, WAKE_RECORDING=17;
    private static final int[] NATURE_LAYERS={0,1,2,3,9,10,11,12,13}, NOISE_LAYERS={4,5,8};
    private static final float AXIS_EPSILON=.0001f;
    private static final String[] NAMES={"focus","relax","sleep","nature","walk"};
    private static final float[][] PRESETS={
        {.58f,0,.24f,.12f,.18f,0,.24f,0}, {.20f,.68f,.36f,.18f,0,0,.32f,0},
        {.65f,.30f,0,.20f,0,.38f,.38f,0}, {.22f,.13f,.64f,.37f,0,0,0,0},
        {0,0,.12f,.09f,0,0,.62f,0}
    };
    private static final float[][] ADAPT={
        {1.04f,1f,1.10f,.98f,1f,.96f,1,1}, {1,1,1,1,1,1,1,1},
        {.98f,1.05f,.90f,.96f,.9f,1.05f,1,1}, {.83f,.89f,.72f,.81f,.80f,.94f,1,1}
    };
    // Decoded bounds of all 16 recordings plus two live scores (0.12 peak each).
    // Fixed headroom, even for an all-faders, perfectly in-phase mix; see tools/check_packaged_audio.py.
    static final float TRACK_GAIN=.33f;
    boolean adaptive;
    String scene="focus";
    private float[] base=Arrays.copyOf(PRESETS[0],KEYS.length);
    private final float[] manual=new float[KEYS.length];
    private final float[] natureShares=new float[NATURE_LAYERS.length],noiseShares=new float[NOISE_LAYERS.length];
    private float environmentTotal=Float.NaN;
    MixProfile(){clearManual();}
    /** Returns null for a live score, the OGG name for a recorded layer (including legacy aliases). */
    static String recordingKey(String layer){
        if("sleep_music".equals(layer)||"wake_music".equals(layer))return null;
        if("sleep_recording".equals(layer))return "sleep_music";
        if("wake_recording".equals(layer))return "wake_music";
        return layer;
    }
    void clearManual(){Arrays.fill(manual,Float.NaN);environmentTotal=Float.NaN;}
    static int daypart(int hour){return hour>=6&&hour<11?0:hour>=11&&hour<17?1:hour>=17&&hour<22?2:3;}
    boolean select(String id,boolean reset){
        if(scene.equals(id))return true;
        return usePreset(id,reset);
    }
    boolean usePreset(String id,boolean reset){
        for(int i=0;i<NAMES.length;i++) if(NAMES[i].equals(id)){
            scene=id;base=Arrays.copyOf(PRESETS[i],KEYS.length);environmentTotal=Float.NaN;if(reset)clearManual();return true;
        }
        return false;
    }
    /** Replace a program's underlying arrangement without releasing user fader overrides. */
    void arrangement(String id,float[] value){
        if(value.length!=KEYS.length)throw new IllegalArgumentException("Invalid arrangement size");
        for(float v:value)if(!valid(v))throw new IllegalArgumentException("Invalid arrangement level");
        scene=id;base=value.clone();environmentTotal=Float.NaN;
    }
    /** Only the two live scores implement the wake soundtrack control. Explicit recorded layers stay selected. */
    boolean useWake(String id,float[] custom,float wakeMusic){
        if(!valid(wakeMusic)||"walk".equals(id))return false;
        if(!(custom==null?usePreset(id,true):apply(id,custom)))return false;
        set(SLEEP_MUSIC,0);set(WAKE_MUSIC,wakeMusic);
        return true;
    }
    boolean apply(String id,float[] value){
        if(id==null||id.trim().isEmpty()||id.length()>100||value==null||!(value.length==6||value.length==8||value.length==KEYS.length))return false;
        for(float v:value)if(!valid(v))return false;
        base=Arrays.copyOf(value,KEYS.length);clearManual();scene=id;return true;
    }
    static boolean valid(float v){return !Float.isNaN(v)&&v>=0&&v<=1;}
    static boolean environmentLayer(int index){
        // Live and recorded music are deliberately excluded.
        return (index>=0&&index<=5)||(index>=8&&index<=13);
    }
    boolean set(int i,float v){
        if(i<0||i>=manual.length||!valid(v))return false;
        // A macro sets every environmental lane manually. A tap that leaves its
        // value unchanged must not discard the proportions of a muted group.
        if(environmentLayer(i)&&manual[i]!=v)environmentTotal=Float.NaN;
        manual[i]=v;return true;
    }
    private static float sum(float[] levels,int[] group){
        float s=0;for(int i:group)s+=levels[i];return s;
    }
    /** The right-hand end of a calm scene's XY axis is all noise, left end all nature. */
    static float environmentBalance(float[] levels){
        if(levels==null||levels.length!=KEYS.length)return .5f;
        for(int i=0;i<levels.length;i++)if(environmentLayer(i)&&!valid(levels[i]))return .5f;
        float noise=sum(levels,NOISE_LAYERS),nature=sum(levels,NATURE_LAYERS),total=noise+nature;
        if(total==0)return .5f;
        float balance=noise/total;
        // Reserve exact endpoints for truly muted groups, even if float rounding
        // would otherwise lose a tiny contribution to the environmental sum.
        if(balance==1&&nature>0)return Math.nextDown(1f);
        if(balance==0&&noise>0)return Math.nextUp(0f);
        return balance;
    }
    static boolean axisChanged(float before,float next){
        return next==0f||next==1f?before!=next:Math.abs(next-before)>=AXIS_EPSILON;
    }
    private static void proportions(float[] levels,int[] group,float[] shares,float total,int defaultLayer){
        for(int i=0;i<group.length;i++)shares[i]=total>0?levels[group[i]]/total:(group[i]==defaultLayer?1:0);
    }
    private static float maxShare(float[] shares){
        float m=0;for(float v:shares)m=Math.max(m,v);return m;
    }
    private void blendGroup(int[] group,float[] shares,float total){
        for(int i=0;i<group.length;i++)manual[group[i]]=Math.min(1f,shares[i]*total);
    }
    /** Polar crossfade of environment groups, preserving the selected mix within each group. */
    boolean setEnvironmentBalance(float x,int hour){
        if(!valid(x))return false;
        float[] current=levels(hour);
        if(!axisChanged(environmentBalance(current),x))return false;
        if(Float.isNaN(environmentTotal)){
            float nature=sum(current,NATURE_LAYERS),noise=sum(current,NOISE_LAYERS);
            proportions(current,NATURE_LAYERS,natureShares,nature,OCEAN);
            proportions(current,NOISE_LAYERS,noiseShares,noise,WHITE_NOISE);
            environmentTotal=nature+noise;
            // Deliberately moving X out of all-mute enables a quiet, minimal environmental pair.
            if(environmentTotal==0)environmentTotal=.24f;
        }
        // Keep the intended ratio exact even when an endpoint would exceed a fader's
        // range; retain the pre-macro total and each group's proportions for reversal.
        float natureFraction=1f-x,noiseFraction=x,total=environmentTotal;
        if(natureFraction>0)total=Math.min(total,1f/(maxShare(natureShares)*natureFraction));
        if(noiseFraction>0)total=Math.min(total,1f/(maxShare(noiseShares)*noiseFraction));
        blendGroup(NATURE_LAYERS,natureShares,total*natureFraction);
        blendGroup(NOISE_LAYERS,noiseShares,total*noiseFraction);
        return true;
    }
    /** Group control changes only the generated soundtracks; relative levels survive nonzero edits. */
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
    boolean manual(int layer){return !Float.isNaN(manual[layer]);}
    float level(int i,int hour){
        return manual(i)?manual[i]:Math.min(1,base[i]*(adaptive&&i<ADAPT[0].length?ADAPT[daypart(hour)][i]:1));
    }
    float[] levels(int hour){
        float[] out=new float[KEYS.length];
        for(int i=0;i<out.length;i++)out[i]=level(i,hour);
        return out;
    }
    float[] gains(int hour,boolean[] available){
        float[] out=levels(hour);
        for(int i=0;i<out.length;i++)out[i]=i<available.length&&available[i]?out[i]*TRACK_GAIN:0;
        return out;
    }
}
