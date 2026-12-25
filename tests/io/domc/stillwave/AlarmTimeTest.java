package io.domc.stillwave;
import java.time.*;
public final class AlarmTimeTest {
    private static long at(String time) { return Instant.parse(time).toEpochMilli(); }
    private static void check(boolean b,String label) { if(!b)throw new AssertionError(label);System.out.println("PASS "+label); }
    public static void main(String[] args) {
        ZoneId z=ZoneId.of("Europe/Berlin");
        check(AlarmTime.next(at("2026-12-24T05:10:00Z"),z,8,15)==at("2026-12-24T07:15:00Z"),"future time today");
        check(AlarmTime.next(at("2026-12-24T07:15:00Z"),z,8,15)==at("2026-12-25T07:15:00Z"),"equal local minute goes to tomorrow");
        check(AlarmTime.next(at("2026-03-28T23:00:00Z"),z,2,30)==at("2026-03-29T01:30:00Z"),"spring gap 02:30 becomes 03:30");
        check(AlarmTime.next(at("2026-10-24T23:00:00Z"),z,2,30)==at("2026-10-25T00:30:00Z"),"autumn first occurrence when both ahead");
        check(AlarmTime.next(at("2026-10-25T00:45:00Z"),z,2,30)==at("2026-10-25T01:30:00Z"),"autumn second occurrence when first passed");
        boolean threw=false;try{AlarmTime.next(0,z,24,0);}catch(DateTimeException e){threw=true;}check(threw,"invalid clock rejected");
        check(!AlarmTime.eligible(null,"x",1,1)&&!AlarmTime.eligible("x","old",1,1)&&!AlarmTime.eligible("x","x",999,998)&&!AlarmTime.eligible("x","x",1,300002)&&AlarmTime.eligible("x","x",1000,1000),"no token, replaced, early and stale alarms cannot authorize playback");
    }
}
