package io.domc.stillwave;

import java.security.MessageDigest;
import java.util.Arrays;

/** Black-box contract: only actual interleaved SceneScore output is observed. */
public final class HybridActivityTest {
    static final int RATE=EndlessScore.RATE;
    static SceneScore active(String route,boolean soft,float rhythm,float bpm) {
        SceneScore s=new SceneScore(145922,false);s.scene(route,false);s.activity(rhythm,soft,bpm);return s;
    }
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static String signature(SceneScore s)throws Exception{
        MessageDigest d=MessageDigest.getInstance("SHA-256");short[] block=new short[2*RATE];
        for(int i=0;i<20;i++){s.render(block,RATE);for(short v:block){d.update((byte)v);d.update((byte)(v>>8));}}
        StringBuilder text=new StringBuilder();for(byte b:d.digest())text.append(String.format("%02x",b&255));return text.toString();
    }
    static void distinctAndPreserved()throws Exception{
        // Captured at parent 37dbf4e before integrating B: 20s, stereo @24k, unmastered.
        String techno=signature(active("focus",false,1,126));
        check(techno.equals("1e50b682be2e122dae99fea410b31c54779b4d57399284c87a1ad0f27fbf2bd7"),"original A techno changed");
        check(signature(active("focus",true,0,126)).equals("31176d52f6493c092f675db147f3eaa5a85ae66f62e98c4f7c0c02a9f4bf567c"),"original keys-only zero changed");
        String walk=signature(active("walk",false,1,126)),lofi=signature(active("focus",true,1,126));
        check(!techno.equals(walk),"Walk still plays Focus techno at the same BPM/rhythm");
        check(!lofi.equals(walk)&&!lofi.equals(techno),"lo-fi has no distinct performance");
        check(signature(active("walk",true,1,126)).equals(lofi),"Walk lo-fi checkbox did not select the soft performance");
    }
    static void crossfades(){
        // A's techno clock is held at the same tempo under B, so the two reference
        // timelines must meet again. Compare actual PCM, not internal fade counters.
        SceneScore moving=active("walk",false,1,126),steady=active("focus",false,1,126);
        short[] v=new short[2*RATE],w=v.clone();
        moving.render(v,RATE);steady.render(w,RATE);
        moving.scene("focus",false);moving.activity(1,false,126);
        for(int i=0;i<8;i++){
            moving.render(v,RATE);steady.render(w,RATE);
            if(i==3)check(!Arrays.equals(v,w),"style snapped to A in under 4 s");
            if(i==7)check(Arrays.equals(v,w),"style did not settle to A in 8 s");
        }
        SceneScore unmute=active("focus",false,0,126),soft=active("focus",true,1,126);
        unmute.render(v,1);unmute.activity(1,true,126);
        for(int i=0;i<7;i++){
            unmute.render(v,RATE);soft.render(w,RATE);
            if(i==3)check(!Arrays.equals(v,w),"lo-fi switch from plain ambient snapped in under 4 s");
            if(i==6)check(Arrays.equals(v,w),"lo-fi from plain ambient did not settle");
        }
        moving.scene("sleep",true);
        DeepSleepScore deep=new DeepSleepScore(145922);
        for(int i=0;i<7;i++){
            moving.render(v,RATE);deep.render(w,RATE);
            if(i==5)check(Arrays.equals(v,w),"unchanged Deep not reached on schedule");
        }
        // Relax's underlying score has exactly the same history under the 100% Walk blend.
        // On a scene change from Walk, that old groove must be audible past the 4s point.
        moving=active("walk",false,1,126);
        EndlessScore relax=new EndlessScore(145922,false);relax.scene("focus");
        moving.render(v,RATE);relax.render(w,RATE);
        moving.scene("relax",false);relax.scene("relax");
        for(int i=0;i<7;i++){
            moving.render(v,RATE);relax.render(w,RATE);
            if(i==3)check(!Arrays.equals(v,w),"Walk-to-Relax shortened to the 2s manual knob fade");
            if(i==6)check(Arrays.equals(v,w),"Walk-to-Relax never reached the old score");
        }
    }
    /** Same independent envelope measurement as the supplied B reference, now through the app
     * master clock, including 55 (below standalone B's 64 minimum) and a fractional tempo. */
    static void walkMeter(float bpm){
        SceneScore s=active("walk",false,1,bpm);
        short[] v=new short[240];double[] envelope=new double[36*200];double mean=0;
        for(int i=0;i<envelope.length;i++){
            s.render(v,120);double energy=0;
            for(int j=0;j<v.length;j+=2){double x=v[j]+v[j+1];energy+=x*x;}
            envelope[i]=Math.sqrt(energy/120);mean+=envelope[i]/envelope.length;
        }
        double maximum=0,best=0;
        for(int k=-60;k<=60;k++){
            double guess=bpm+k*.1,w=2*Math.PI*guess/(60*200),x=0,y=0;
            for(int j=0;j<envelope.length;j++){double a=envelope[j]-mean;x+=a*Math.cos(w*j);y+=a*Math.sin(w*j);}
            double amp=Math.hypot(x,y)/(mean*envelope.length);
            if(amp>maximum){maximum=amp;best=guess;}
        }
        System.out.printf(java.util.Locale.ROOT,"Walk pulse %.1f BPM (requested %.1f), strength %.3f%n",best,bpm,maximum);
        check(Math.abs(best-bpm)<=.21 && maximum>.04,"weak or mistimed walking pulse");
    }
    static void walkingAcceleration(){
        // Walk alternates kick and snap, so a four-on-the-floor detector alone is inappropriate.
        // Look for low-passed kick bodies on the first and third beats at the analytically
        // predicted instants for 60 -> 120, beginning a quarter beat after beat four.
        SceneScore s=active("walk",false,1,60);
        short[] prefix=new short[13*RATE/2];s.render(prefix,13*RATE/4);
        s.activity(1,false,120);short[] v=new short[2*15*RATE];s.render(v,15*RATE);
        int found=0,count=0;
        for(int beat=4;;beat+=2){
            double t=beat<=12.25?6*(Math.sqrt(1+(beat-3.25)/3)-1):6+(beat-12.25)/2;
            if(t+.1>=15)break;
            int at=(int)Math.round(t*RATE);
            double onset=ActivityMusicTest.window(v,at+RATE/100,RATE/25);
            double before=ActivityMusicTest.window(v,at-RATE/10,RATE/25);
            if(onset>1.8*before)found++;count++;
        }
        check(found>=count-1,"walk phase/slew mismatch: "+found+"/"+count);
        System.out.println("Walk 60 -> 120: "+found+"/"+count+" kick bodies on predicted beats");
    }
    /** Raw lane, bounded storage: verify the retuned/filtered B performers at full density,
     * not just the quieter app default. Alternate 55/160 so both slow tails and fast
     * scheduling are exercised. Maximum delta is checked across every block boundary too. */
    static void stress(int seconds){
        for(int mode=0;mode<2;mode++){
            ActivityScore b=new ActivityScore(mode==0?-88292731:7734019);
            short[] v=new short[2*RATE];
            int peak=0,delta=0,lastL=0,lastR=0;double worstFold=1;
            for(int i=0;i<seconds;i++){
                b.style(mode==0,mode==1,((i/30)&1)==0?160:55,1);b.render(v,RATE);
                long power=0,mono=0;
                for(int j=0;j<v.length;j+=2){
                    int l=v[j],r=v[j+1];peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));
                    delta=Math.max(delta,Math.max(Math.abs(l-lastL),Math.abs(r-lastR)));lastL=l;lastR=r;
                    power+=(long)l*l+(long)r*r;mono+=(long)(l+r)*(l+r);
                }
                check(power>100L*RATE,"silent B performance");
                worstFold=Math.min(worstFold,mono/(2.0*power));
            }
            System.out.printf(java.util.Locale.ROOT,"%s %ds: peak %.5f, max step %.5f, worst-second mono %.3f, dropped %d%n",
                mode==0?"B Walk":"B lo-fi",seconds,peak/32768.,delta/32768.,worstFold,b.droppedBVoices());
            check(b.droppedBVoices()==0&&peak<=3932&&delta<1050&&worstFold>.5,"B lane safety contract");
        }
    }
    public static void main(String[] args)throws Exception{distinctAndPreserved();crossfades();for(float bpm:new float[]{55,97.5f,160})walkMeter(bpm);walkingAcceleration();stress(args.length==0?60:Integer.parseInt(args[0]));System.out.println("Hybrid route/legacy PCM signatures OK");}
}
