package io.domc.stillwave;

import java.util.Arrays;

/** The public instrument boundary is playable interleaved stereo PCM, not a note list. */
public final class EndlessScoreTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void evolution(String scene,boolean wake){
        EndlessScore score=new EndlessScore(971L,wake);score.scene(scene);
        short[] second=new short[EndlessScore.RATE*2];double[] envelope=new double[96];
        int peak=0,maxDelta=0,old=0,different=0;long sum=0;
        for(int t=0;t<192;t++){
            score.render(second,EndlessScore.RATE);long power=0,side=0;
            for(int i=0;i<second.length;i+=2){
                int left=second[i],right=second[i+1],mono=(left+right)/2;
                power+=(long)mono*mono;side+=(long)(left-right)*(left-right);
                maxDelta=Math.max(maxDelta,Math.abs(left-old));old=left;
                peak=Math.max(peak,Math.max(Math.abs(left),Math.abs(right)));
            }
            double rms=Math.sqrt(power/(double)EndlessScore.RATE);
            check(t==0||rms>70,"silent or phase-cancelled second: "+scene+" "+t);
            check(side>0,"collapsed stereo: "+scene+" "+t);
            if(t<96)envelope[t]=rms;else if(Math.abs(rms-envelope[t-96])>55)different++;
            sum+=power;
        }
        check(different>52,"96-second musical energy pattern repeated in "+scene);
        check(peak<=3932&&maxDelta<1100,"peak or abrupt edge in "+scene+": "+peak+" "+maxDelta);
        System.out.printf("%s: 192 s PCM, peak %.4f FS, mono RMS %.4f FS, max sample step %.4f FS%n",scene,peak/32768.,Math.sqrt(sum/(192.*EndlessScore.RATE))/32768.,maxDelta/32768.);
    }
    private static void chunkInvariance(){
        int frames=9*EndlessScore.RATE;
        short[] whole=new short[frames*2],split=new short[frames*2],part=new short[1994];
        new EndlessScore(121L,false).render(whole,frames);
        EndlessScore fragmented=new EndlessScore(121L,false);
        for(int i=0;i<frames;){int n=Math.min(part.length/2,frames-i);fragmented.render(part,n);System.arraycopy(part,0,split,i*2,n*2);i+=n;}
        check(Arrays.equals(whole,split),"a write boundary interrupted a note or advanced the random sequence");
        new EndlessScore(122L,false).render(split,frames);
        check(!Arrays.equals(whole,split),"no variation between fresh sessions");
    }
    public static void main(String[] args){
        EndlessScore score=new EndlessScore(971L,false);
        short[] pcm=new short[EndlessScore.RATE*2*4];
        score.render(pcm,pcm.length/2);
        long power=0;boolean stereo=false;int peak=0;
        for(int i=0;i<pcm.length;i+=2){
            power+=(long)pcm[i]*pcm[i];peak=Math.max(peak,Math.max(Math.abs(pcm[i]),Math.abs(pcm[i+1])));stereo|=pcm[i]!=pcm[i+1];
        }
        check(power/(pcm.length/2)>60*60 && stereo,"sleep plays audible stereo music");
        check(peak<=3932,"one unmixed music layer exceeds 0.12 FS");
        EndlessScore focus=new EndlessScore(971L,false),relax=new EndlessScore(971L,false),wake=new EndlessScore(971L,true);
        focus.scene("focus");relax.scene("relax");wake.scene("sleep");
        short[] other=pcm.clone();focus.render(other,other.length/2);
        check(!Arrays.equals(other,pcm),"focus must have its own score");
        short[] next=other.clone();relax.render(next,next.length/2);
        check(!Arrays.equals(other,next)&&!Arrays.equals(pcm,next),"relax palette");
        wake.render(next,next.length/2);check(!Arrays.equals(pcm,next),"wake score");
        chunkInvariance();
        evolution("sleep",false);evolution("relax",false);evolution("focus",false);evolution("wake",true);
        System.out.println("PASS: seeded, chunk-independent, evolving stereo music & mono fold-down");
    }
}
