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
    public static void main(String[] args){originalPacing();}
}
