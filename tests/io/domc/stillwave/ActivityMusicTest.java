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
    static void cadence(){
        // Black-box pulse observation. Measure the centered bass transient at known beat
        // boundaries against the tail preceding the offbeat rather than inspecting a DSP clock.
        for(int bpm:new int[]{55,93,108,160}){
            int beats=24,period=(int)Math.round(60.0*RATE/bpm),n=(int)Math.ceil((beats+1)*60.0*RATE/bpm);
            short[] pcm=phrase(4523,false,1,bpm,n,true);
            int found=0;double sum=0;
            for(int i=1;i<=beats;i++){
                int edge=(int)Math.round(i*60.0*RATE/bpm);
                double onset=window(pcm,edge+RATE/64,RATE/18);
                double tail=window(pcm,edge+period/3,RATE/32);
                if(onset>1.8*tail)found++;
                sum+=onset/Math.max(1,tail);
            }
            require(found>=beats-2,"missing four-on-the-floor transients @"+bpm+": "+found+"/"+beats);
            System.out.printf(java.util.Locale.ROOT,"%d BPM: %d/%d kicks in expected windows, mean attack/tail energy %.1f%n",bpm,found,beats,sum/beats);
        }
    }
    static double window(short[] samples,int from,int n){
        double e=0,low=0;
        for(int i=from;i<from+n;i++){
            low+=.032*((samples[2*i]+samples[2*i+1])*.5-low);
            e+=low*low;
        }
        return e/n;
    }
    static void changingCadence(){
        // The four-on-the-floor detector belongs to unchanged A techno. Walk alternates kick
        // and snap: its own waveform/acceleration tests are in HybridActivityTest.
        // Follow energy in the rendered waveform while requesting 60 -> 120, midway
        // through a beat. This checks preserved phase, a gradual acceleration, and settle.
        SceneScore s=score(182,"focus",false);s.activity(1,false,60);
        short[] warm=new short[2*3*RATE];s.render(warm,3*RATE);
        int prefix=RATE/4;s.render(warm,prefix);s.activity(1,false,120);
        short[] y=new short[2*15*RATE];s.render(y,15*RATE);
        // Detect audible low-frequency kick attacks in 10 ms windows (not a counter
        // inside the composer). Refractory interval excludes the body of the same drum.
        int hop=RATE/100,prior=-100;java.util.List<Integer> kicks=new java.util.ArrayList<>();
        for(int i=1;i<1500;i++){
            double e=window(y,i*hop,hop);
            if(e>850*850&&i-prior>36){kicks.add(i);prior=i;}
        }
        require(kicks.size()>=24&&kicks.size()<=29,"missing/extra audible beats during acceleration: "+kicks);
        require(kicks.get(0)>56&&kicks.get(0)<85,"BPM change restarted the bar or jumped directly to new tempo: "+kicks);
        int early=kicks.get(1)-kicks.get(0);
        require(early>65&&early<97,"first steps not accelerating smoothly: "+kicks);
        int tail=0;for(int j=kicks.size()-8;j<kicks.size();j++)tail+=kicks.get(j)-kicks.get(j-1);
        require(Math.abs(tail/8.0-50)<2,"did not settle at 120 BPM: "+kicks);
        System.out.printf(java.util.Locale.ROOT,"60 -> 120 mid-beat: first arrival %.2f s, next gap %.2f s, settled %.3f s/beat%n",
                kicks.get(0)/100.,early/100.,tail/800.);
    }
    static void forgivingInputs(){
        final int n=2*RATE;short[] a=new short[n*2],b=a.clone();
        SceneScore bad=score(99,"walk",false),good=score(99,"walk",false);
        bad.activity(Float.NaN,true,Float.POSITIVE_INFINITY);good.activity(.75f,true,108);
        bad.render(a,n);good.render(b,n);require(Arrays.equals(a,b),"non-finite fallback");
        bad.activity(99,false,300);good.activity(1,false,160);bad.render(a,n);good.render(b,n);
        require(Arrays.equals(a,b),"upper bounds");
        bad.activity(-30,false,-40);good.activity(0,false,55);bad.render(a,n);good.render(b,n);
        require(Arrays.equals(a,b),"lower bounds");
    }
    static void rapid(){
        SceneScore s=score(1631,"focus",false),pieces=score(1631,"focus",false);
        EndlessScore reference=new EndlessScore(1631,false);reference.scene("focus");
        java.util.Random rng=new java.util.Random(4573);
        short[] v=new short[16002],w=v.clone(),part=new short[514],large=new short[2*RATE];
        int prevL=0,prevR=0,jump=0;
        for(int i=0;i<145;i++){
            int n=83+rng.nextInt(7800);
            float mix=i%11==0?0:rng.nextFloat();boolean lofi=rng.nextBoolean();int bpm=55+rng.nextInt(106);
            s.activity(mix,lofi,bpm);pieces.activity(mix,lofi,bpm);
            Arrays.fill(v,(short)-11111);s.render(v,n);require(v[2*n]==-11111,"overwrote PCM tail");
            reference.render(w,n);
            for(int off=0;off<n;){
                int k=Math.min(n-off,1+rng.nextInt(257));pieces.render(part,k);
                for(int j=0;j<2*k;j++)require(part[j]==v[2*off+j],"fragment-dependent reversing fade");
                off+=k;
            }
            for(int j=0;j<2*n;j+=2){
                jump=Math.max(jump,Math.max(Math.abs(prevL-v[j]),Math.abs(prevR-v[j+1])));
                prevL=v[j];prevR=v[j+1];
            }
        }
        require(jump<1050,"abrupt retarget edge "+jump);
        s.activity(0,false,55);
        for(int i=0;i<3;i++){reference.render(large,RATE);short[] fresh=new short[2*RATE];s.render(fresh,RATE);
            if(i==2)require(Arrays.equals(fresh,large),"return to ambient did not rejoin original Focus timeline");}
        System.out.printf("145 rapid reversals, gap-free chunk equality; largest step %.5f FS%n",jump/32768.);
    }
    static void activeToSleep(){
        SceneScore s=score(-71,"walk",false);s.activity(.95f,true,157);
        short[] actual=new short[2*RATE],legacy=actual.clone();
        s.render(actual,RATE);
        s.scene("sleep",true);s.activity(1,true,55); // Must not color the Sleep path.
        DeepSleepScore deep=new DeepSleepScore(-71);
        int prev=actual[actual.length-2],edge=0;
        for(int sec=0;sec<7;sec++){
            s.render(actual,RATE);deep.render(legacy,RATE);
            for(int i=0;i<actual.length;i+=2){edge=Math.max(edge,Math.abs(actual[i]-prev));prev=actual[i];}
            if(sec>=5)require(Arrays.equals(actual,legacy),"switch from full ensemble did not settle on uncolored Sleep B");
        }
        require(edge<1050,"abrupt activity / Sleep edge");
        for(String route:new String[]{"focus","walk","relax","sleep","walk","focus"}){
            s.scene(route,false);s.render(actual,1307);
            require(Math.abs(actual[0]-prev)<1050,"route change clicked: "+route);prev=actual[2612];
        }
    }
    static void longRun(String directory)throws Exception{
        // Five minutes of bounded-memory streamed PCM; no buffer grows with session duration.
        for(int take=0;take<3;take++){
            long seed=new long[]{94711,-155,Long.MAX_VALUE}[take];SceneScore s=score(seed,take==2?"walk":"focus",false);
            if(take!=2)s.activity(1,take==1,take==0?128:83);
            short[] block=new short[2*RATE];
            byte[] bytes=new byte[4*RATE];
            long energy=0,mono=0,side=0,count=0;
            int peak=0,maxDelta=0,pl=0,pr=0;java.util.HashSet<Long> prints=new java.util.HashSet<>();
            try(java.io.OutputStream out=new java.io.BufferedOutputStream(java.nio.file.Files.newOutputStream(
                        java.nio.file.Paths.get(directory,"take"+take+".s16")))){
                for(int second=0;second<100;second++){
                    if(take==2&&second>=40&&second%6==0)
                        s.activity(second%5*.25f,(second/6)%2==0,55+(second*13)%106);
                    s.render(block,RATE);long e=0;java.util.zip.CRC32 crc=new java.util.zip.CRC32();
                    for(int i=0;i<2*RATE;i+=2){
                        int l=block[i],r=block[i+1];
                        peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));
                        maxDelta=Math.max(maxDelta,Math.max(Math.abs(l-pl),Math.abs(r-pr)));pl=l;pr=r;
                        e+=(long)l*l+(long)r*r;mono+=(long)(l+r)*(l+r);side+=(long)(l-r)*(l-r);count+=2;
                        bytes[2*i]=(byte)l;bytes[2*i+1]=(byte)(l>>8);bytes[2*i+2]=(byte)r;bytes[2*i+3]=(byte)(r>>8);
                    }
                    crc.update(bytes);require(prints.add(crc.getValue()),"identical one-second PCM segment");
                    require(e>3e7,"silent second "+second);energy+=e;out.write(bytes);
                }
            }
            double m=mono/(2.0*energy),st=side/(2.0*energy);
            require(peak<=3932&&maxDelta<1050&&m>.70&&st>.0002,"budget/mono/width "+take+" "+peak+" "+maxDelta+" "+m+" "+st);
            System.out.printf(java.util.Locale.ROOT,"take%d 100 s: peak %.5f, max step %.5f, RMS %.5f, mono energy %.4f, side energy %.4f%n",
                take,peak/32768.,maxDelta/32768.,Math.sqrt(energy/(double)count)/32768.,m,st);
        }
    }
    public static void main(String[] args)throws Exception{routes();ensembles();forgivingInputs();cadence();changingCadence();rapid();activeToSleep();longRun(args[0]);}
}
