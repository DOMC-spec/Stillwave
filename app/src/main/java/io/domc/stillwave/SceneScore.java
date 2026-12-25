package io.domc.stillwave;

/** One audible lane with two retained instrument cursors. The mixer's looper publishes a
 * single target; only the audio writer mutates instruments, transition position or buffers. */
final class SceneScore {
    private enum Route {
        CLASSIC("sleep"), DEEP("sleep"), FOCUS("focus"), RELAX("relax");
        final String legacyScene;Route(String scene){legacyScene=scene;}
    }
    private static final int FRAMES=1024, FADE=5*EndlessScore.RATE;
    private final EndlessScore classic;private final DeepSleepScore deep;
    private final short[] a=new short[FRAMES*2],b;
    private volatile Route requested=Route.CLASSIC;
    private Route active;
    private int position;
    SceneScore(long seed,boolean wake){
        classic=new EndlessScore(seed,wake);
        deep=wake?null:new DeepSleepScore(seed);b=wake?null:new short[FRAMES*2];
    }
    void scene(String id,boolean deepSleep){
        requested=deepSleep&&deep!=null&&"sleep".equals(id)?Route.DEEP:
            "focus".equals(id)?Route.FOCUS:"relax".equals(id)?Route.RELAX:Route.CLASSIC;
    }
    void render(short[] pcm,int frames){
        if(frames<0||frames>pcm.length/2)throw new IllegalArgumentException("Invalid stereo frame count");
        for(int out=0;out<frames;){
            Route target=requested;int end=target==Route.DEEP?FADE:0;
            if(active!=target){
                if(active==null)position=end; // A cold start uses the selected instrument immediately.
                classic.scene(target.legacyScene);active=target;
            }
            int n=Math.min(frames-out,FRAMES);
            if(position==end){
                // Stop calculating the inaudible instrument; it resumes from its own cursor.
                if(end==0)classic.render(a,n);else deep.render(a,n);
                System.arraycopy(a,0,pcm,2*out,2*n);
            }else{
                int direction=end>position?1:-1;n=Math.min(n,Math.abs(end-position));
                classic.render(a,n);deep.render(b,n);
                for(int i=0;i<n;i++){
                    // Convex mix after each lane's soft limiter: bound is unchanged even on
                    // coinciding peaks. Reverse from the exact fractional weight on retarget.
                    float w=SleepArrangement.ease(position/(float)FADE);int j=2*i,k=2*(out+i);
                    pcm[k]=(short)Math.round(a[j]+(b[j]-a[j])*w);
                    pcm[k+1]=(short)Math.round(a[j+1]+(b[j+1]-a[j+1])*w);position+=direction;
                }
            }
            out+=n;
        }
    }
}
