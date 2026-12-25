package io.domc.stillwave;
import java.util.Arrays;

public final class SceneScoreTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void routing(){
        int frames=160000;short[] expected=new short[2*frames],actual=expected.clone();
        for(boolean wake:new boolean[]{false,true})for(String scene:new String[]{"focus","relax","nature","custom","sleep"}){
            for(boolean deep:new boolean[]{false,true}){
                SceneScore stream=new SceneScore(3817,wake);stream.scene(scene,deep);
                if(deep&&!wake&&"sleep".equals(scene))new DeepSleepScore(3817).render(expected,frames);
                else {EndlessScore reference=new EndlessScore(3817,wake);reference.scene(scene);reference.render(expected,frames);}
                stream.render(actual,frames);check(Arrays.equals(expected,actual),"wrong model: "+scene+" "+wake+"/"+deep);
            }
        }
    }
    static void rapid(){
        final int rate=24000;SceneScore mixed=new SceneScore(4567,false);
        DeepSleepScore deep=new DeepSleepScore(4567);EndlessScore classic=new EndlessScore(4567,false);
        short[] a=new short[rate*2],b=a.clone(),m=a.clone();
        mixed.scene("sleep",true);
        for(int i=0;i<8;i++){deep.render(b,rate);mixed.render(m,rate);}
        check(Arrays.equals(b,m),"default sleep has an unwanted classic intro");
        // Both models stay alive across a reversal; hidden weight must not jump to a new endpoint.
        mixed.scene("sleep",false);int last=m[m.length-2],jump=0,peak=0;boolean heardBoth=false;
        for(int sec=0;sec<9;sec++){
            if(sec==2)mixed.scene("sleep",true);
            if(sec==3)mixed.scene("sleep",false);
            mixed.render(m,rate);classic.render(a,rate);deep.render(b,rate);
            if(sec==1)heardBoth=!Arrays.equals(m,a)&&!Arrays.equals(m,b);
            for(int j=0;j<m.length;j+=2){
                int l=m[j],r=m[j+1];peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));
                jump=Math.max(jump,Math.abs(l-last));last=l;
            }
        }
        check(heardBoth&&Arrays.equals(m,a),"switch didn't end on the continuously advancing classic part");
        check(peak<=3932&&jump<1100,"hard edge or peak on reversing transition");
        System.out.printf("Rapid B/A reversal and settle: peak %.5f, max step %.5f%n",peak/32768.,jump/32768.);
    }
    public static void main(String[] args){routing();rapid();}
}
