package io.domc.stillwave;
import java.util.*;
public final class ListeningLedgerTest {
    static void eq(long a,long b){if(a!=b)throw new AssertionError("expected "+a+", got "+b);}
    public static void main(String[] args){
        ListeningLedger l=new ListeningLedger(Collections.emptyMap());
        l.rendered("focus",100);l.silence(5000);eq(0,l.millis("focus",5000));
        l.setEnabled(true,6000); // buffering; not a render
        eq(0,l.millis("focus",25000));
        l.rendered("focus",25000);l.rendered("focus",26000);
        l.rendered("sleep",31000);l.silence(33000);l.silence(40000);
        eq(6000,l.millis("focus",45000));eq(2000,l.millis("sleep",45000));
        l.rendered("wake",90000);l.setEnabled(false,93000);eq(3000,l.millis("wake",150000));
        l.setEnabled(true,151000);l.rendered("walk",152000);l.reset(153000);
        eq(0,l.millis("focus",153000));eq(0,l.millis("walk",153000));eq(5000,l.millis("walk",158000));
        Map<String,Object> bad=new HashMap<>();
        bad.put("enabled","true");bad.put("focus",Integer.valueOf(99));bad.put("sleep",-7L);
        bad.put("unknown",Long.MAX_VALUE);bad.put("walk",3600000L);
        ListeningLedger restored=new ListeningLedger(bad);if(restored.enabled())throw new AssertionError("opt-in is strict");
        eq(0,restored.millis("focus",0));eq(0,restored.millis("sleep",0));eq(3600000,restored.millis("walk",0));eq(0,restored.millis("bogus",0));
        System.out.println("ListeningLedger: opt-in / buffering / pause / scene / wake / reset / malformed OK");
    }
}
