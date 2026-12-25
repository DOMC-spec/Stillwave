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
    static short[] phrase(long seed,boolean lofi,float rhythm,int bpm,int n,boolean fragmented){
        SceneScore s=score(seed,"focus",false);s.activity(rhythm,lofi,bpm);
        short[] all=new short[2*n],piece=new short[1542];java.util.Random r=new java.util.Random(98741);
        if(!fragmented)s.render(all,n);
        else for(int at=0;at<n;){
            int k=Math.min(n-at,1+r.nextInt(piece.length/2));s.render(piece,k);
            System.arraycopy(piece,0,all,2*at,k*2);at+=k;
        }
        return all;
    }
    static void ensembles(){
        int n=8*RATE;
        for(long seed:new long[]{17,9041,-93}){
            short[] house=phrase(seed,false,1,118,n,false),dust=phrase(seed,true,1,118,n,false);
            double diff=0,norm=0;
            for(int i=0;i<house.length;i++){double d=house[i]-dust[i];diff+=d*d;norm+=(double)house[i]*house[i]+(double)dust[i]*dust[i];}
            require(diff/norm>.35,"lo-fi and minimal techno are not independent performances");
            for(boolean lofi:new boolean[]{false,true}){
                short[] dry=phrase(seed,lofi,0,118,n,false),wet=lofi?dust:house;
                short[] half=phrase(seed,lofi,.5f,118,n,false);
                require(Arrays.equals(half,phrase(seed,lofi,.5f,118,n,true)),"fragment-dependent notes/control");
                if(!lofi)for(int i=0;i<half.length;i++)require(Math.abs(half[i]-(dry[i]+wet[i])*.5)<=1,"not a continuous wet/dry mix");
                else{
                    require(!Arrays.equals(dry,phrase(seed,false,0,118,n,false)),"enabling lo-fi on default Focus is inaudible");
                    require(!Arrays.equals(half,dry)&&!Arrays.equals(half,wet),"lo-fi slider has a dead half");
                }
            }
        }
        require(!Arrays.equals(phrase(13,true,1,111,n,false),phrase(29,true,1,111,n,false)),"seed has no influence");
    }
    public static void main(String[] args)throws Exception{routes();ensembles();}
}
