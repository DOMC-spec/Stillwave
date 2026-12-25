package io.domc.stillwave;

public final class StepOptInTest {
    private static void yes(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args){
        StepOptIn s=new StepOptIn();
        yes(!s.result(true)&&!s.consume(true,0,true));
        yes(s.choose(true,false,true,false,1)==StepOptIn.Action.NONE);
        yes(s.choose(true,true,false,false,1)==StepOptIn.Action.NONE&&!s.pending);
        yes(s.choose(true,true,true,true,1)==StepOptIn.Action.ENABLE&&!s.pending);
        yes(s.choose(false,true,false,false,1)==StepOptIn.Action.DISABLE);
        yes(s.choose(true,true,true,false,8)==StepOptIn.Action.REQUEST&&s.pending);
        yes(s.choose(true,true,true,false,8)==StepOptIn.Action.NONE);
        yes(s.result(false)&&!s.consume(true,8,false));
        for(int i=0;i<4;i++){
            yes(s.choose(true,true,true,false,11)==StepOptIn.Action.REQUEST&&s.result(true));
            yes(!s.result(true)); // duplicate callback never authorizes another enable
            yes((i==3)==s.consume(i!=0,i==1?12:11,i!=2));
            yes(!s.consume(true,11,true));
        }
        System.out.println("PASS: explicit opt-in, no hardware/no Walk, pregranted, denial/retry, stale scene/revision/revocation, exactly once");
    }
}
