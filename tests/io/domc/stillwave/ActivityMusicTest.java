package io.domc.stillwave;

import java.util.Arrays;

public final class ActivityMusicTest {
    private static final int RATE=24000;
    static void require(boolean good,String message){if(!good)throw new AssertionError(message);}
    static SceneScore score(long seed,String scene,boolean wake){
        SceneScore s=new SceneScore(seed,wake);s.scene(scene,true);return s;
    }
    static void routes(){
        final int n=6*RATE;short[] a=new short[2*n],b=a.clone();
        SceneScore walk=score(47,"walk",false),manual=score(47,"walk",false),focus=score(47,"focus",false);
        walk.render(a,n);manual.activity(.75f,false,108);manual.render(b,n);
        require(Arrays.equals(a,b),"walk without sensor must default to 75% @108 BPM");
        focus.activity(0,false,160);focus.render(b,n);
        require(!Arrays.equals(a,b),"walking has no active arrangement");
        EndlessScore old=new EndlessScore(47,false);old.scene("focus");old.render(a,n);
        require(Arrays.equals(a,b),"ambient endpoint not the original Focus");
        for(String scene:new String[]{"walk","focus","sleep","relax","nature"}){
            SceneScore wake=score(82,scene,true);wake.activity(.91f,true,160);
            EndlessScore legacy=new EndlessScore(82,true);legacy.scene(scene);
            legacy.render(a,n);wake.render(b,n);require(Arrays.equals(a,b),"wake changed: "+scene);
        }
    }
    public static void main(String[] args)throws Exception{routes();}
}
