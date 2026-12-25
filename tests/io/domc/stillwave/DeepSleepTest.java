package io.domc.stillwave;

/** Compare the Sleep arrangement against the supplied B reference, then inspect actual stereo PCM. */
public final class DeepSleepTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void originalPacing(){
        SleepArrangement sequence=new SleepArrangement(3817);int hits=0,fields=0,field=sequence.field;
        for(int tick=0;tick<12000;tick++){
            sequence.advance();
            if(sequence.note!=0){
                hits++;check(sequence.life>=15&&sequence.life<=26,"brief foreground attack");
            }
            if(sequence.field!=field){fields++;field=sequence.field;}
        }
        check(hits==3&&fields==1,"reference seed: expected three onsets and one field change, got "+hits+"/"+fields);
    }
    static void rendering(long seed,int seconds){
        DeepSleepScore score=new DeepSleepScore(seed);
        short[] segment=new short[48000];long energy=0,mono=0,side=0;
        int previous=0,peak=0,jump=0;
        for(int second=0;second<seconds;second++){
            score.render(segment,24000);long local=0;
            for(int i=0;i<segment.length;i+=2){
                int l=segment[i],r=segment[i+1];peak=Math.max(peak,Math.max(Math.abs(l),Math.abs(r)));
                jump=Math.max(jump,Math.abs(l-previous));previous=l;
                local+=(long)(l+r)*(l+r);side+=(long)(l-r)*(l-r);energy+=(long)l*l+(long)r*r;
            }
            check(second<5||local>4L*24000*80*80,"silent or cancelled second "+second);mono+=local;
        }
        check(peak>1000&&peak<=3932&&jump<1100,"level/edge "+peak+"/"+jump);
        check(mono/(2.*energy)>.60&&side/(2.*energy)>.003,"mono or stereo energy");
        System.out.printf("Deep seed %d: %ds, peak %.5f, max step %.5f, mono energy %.4f%n",seed,seconds,peak/32768.,jump/32768.,mono/(2.*energy));
    }
    static void chunking(){
        short[] whole=new short[600000],pieces=new short[whole.length],part=new short[1994];
        new DeepSleepScore(91).render(whole,whole.length/2);
        DeepSleepScore score=new DeepSleepScore(91);
        for(int i=0;i<whole.length/2;){int n=Math.min(997,whole.length/2-i);score.render(part,n);System.arraycopy(part,0,pieces,2*i,2*n);i+=n;}
        check(java.util.Arrays.equals(whole,pieces),"chunking changed sound");
        new DeepSleepScore(92).render(pieces,pieces.length/2);
        check(!java.util.Arrays.equals(whole,pieces),"two sessions identical");
    }
    public static void main(String[] args){
        originalPacing();chunking();rendering(3817,args.length==0?120:1200);rendering(91,120);rendering(92,120);
    }
}
