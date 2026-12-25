package io.domc.stillwave;

/** The looper publishes one immutable request; only the writer advances the instruments. */
final class SceneScore {
    private enum Route {
        CLASSIC("sleep"), DEEP("sleep"), FOCUS("focus"), RELAX("relax"), WALK("focus");
        final String legacyScene;Route(String scene){legacyScene=scene;}
    }
    private static final int FRAMES=1024, FADE=5*EndlessScore.RATE, STYLE_FADE=2*EndlessScore.RATE;
    private static final class Request {
        final Route route;final int mix;final boolean lofi;final float bpm,rhythm;
        Request(Route route,float rhythm,boolean lofi,float bpm){
            this.route=route;this.rhythm=rhythm;this.lofi=lofi;this.bpm=bpm;
            // With lo-fi enabled, zero retains a warm keys-only tint. The regular zero
            // position is always exactly the classic stream.
            mix=Math.round((lofi?.40f+.60f*rhythm:rhythm)*STYLE_FADE);
        }
    }
    private Request focus=new Request(Route.FOCUS,0,false,108),walk=new Request(Route.WALK,.75f,false,108);
    private volatile Request requested=new Request(Route.CLASSIC,0,false,108);
    private final EndlessScore classic;private final DeepSleepScore deep;private final ActivityScore activityScore;
    private final short[] a=new short[FRAMES*2],b,band;
    private Route active;
    private boolean activeLofi;
    private int position,bandEnd,bandAge,bandDuration;
    private float bandMix,bandFrom;
    // Manual wet/dry changes stay responsive. Changing a scene is a five-second gesture
    // of its own, from the actual current blend (also when the last gesture was reversed).
    private void bandTarget(int goal,boolean sceneChange){
        if(!sceneChange&&goal==bandEnd)return;
        bandFrom=bandMix;bandEnd=goal;bandAge=0;
        bandDuration=bandFrom==goal?0:sceneChange?FADE:Math.max(1,Math.round(Math.abs(goal-bandFrom)));
    }
    private void advanceBand(){
        if(bandAge<bandDuration){
            float e=ActivityPart.curve(++bandAge/(float)bandDuration);
            bandMix=bandAge==bandDuration?bandEnd:bandFrom+(bandEnd-bandFrom)*e;
        }
    }
    SceneScore(long seed,boolean wake){
        classic=new EndlessScore(seed,wake);deep=wake?null:new DeepSleepScore(seed);
        activityScore=wake?null:new ActivityScore(seed);b=wake?null:new short[FRAMES*2];band=wake?null:new short[FRAMES*2];
    }
    void scene(String id,boolean deepSleep){
        if("walk".equals(id)){requested=walk;return;}
        if("focus".equals(id)){requested=focus;return;}
        Route target=deepSleep&&deep!=null&&"sleep".equals(id)?Route.DEEP:"relax".equals(id)?Route.RELAX:Route.CLASSIC;
        requested=new Request(target,0,false,108);
    }
    void activity(float rhythm,boolean lofi,float bpm){
        Route r=requested.route;
        if(activityScore==null||(r!=Route.WALK&&r!=Route.FOCUS))return;
        if(!Float.isFinite(rhythm))rhythm=r==Route.WALK?.75f:0;
        if(!Float.isFinite(bpm))bpm=108;
        Request target=new Request(r,Math.max(0,Math.min(1,rhythm)),lofi,Math.max(55,Math.min(160,bpm)));
        if(r==Route.FOCUS)focus=target;else walk=target;
        requested=target;
    }
    void render(short[] pcm,int frames){
        if(frames<0||frames>pcm.length/2)throw new IllegalArgumentException("Invalid stereo frame count");
        for(int out=0;out<frames;){
            Request controls=requested;Route target=controls.route;int end=target==Route.DEEP?FADE:0;
            int goal=activityScore==null?0:controls.mix;
            if(active!=target){
                if(active==null){position=end;bandMix=bandEnd=goal;} // Cold route: no unrelated intro.
                else bandTarget(goal,true);
                classic.scene(target.legacyScene);active=target;
            }else bandTarget(goal,activeLofi!=controls.lofi);
            activeLofi=controls.lofi;
            int n=Math.min(frames-out,FRAMES);
            if(bandAge<bandDuration)n=Math.min(n,bandDuration-bandAge);
            if(position==end){
                // Stop calculating the inaudible Sleep profile; retain its independent cursor.
                if(end==0)classic.render(a,n);else deep.render(a,n);
            }else{
                int direction=end>position?1:-1;n=Math.min(n,Math.abs(end-position));
                classic.render(a,n);deep.render(b,n);
                for(int i=0;i<n;i++){
                    float w=SleepArrangement.ease(position/(float)FADE);int j=2*i;
                    a[j]=(short)Math.round(a[j]+(b[j]-a[j])*w);
                    a[j+1]=(short)Math.round(a[j+1]+(b[j+1]-a[j+1])*w);position+=direction;
                }
            }
            if(bandAge>=bandDuration&&bandEnd==0)System.arraycopy(a,0,pcm,2*out,2*n);
            else{
                // Advance classic even beneath a full rhythm: a return to zero rejoins today's
                // ambient phrase, not its first note. Stop active DSP at exactly zero.
                if(bandEnd!=0)activityScore.style(target==Route.WALK,controls.lofi,controls.bpm,controls.rhythm);
                activityScore.render(band,n);
                for(int i=0;i<n;i++){
                    float w=bandMix/(float)STYLE_FADE;int j=i*2,k=(out+i)*2;
                    pcm[k]=(short)Math.round(a[j]+(band[j]-a[j])*w);
                    pcm[k+1]=(short)Math.round(a[j+1]+(band[j+1]-a[j+1])*w);advanceBand();
                }
            }
            out+=n;
        }
    }
}
