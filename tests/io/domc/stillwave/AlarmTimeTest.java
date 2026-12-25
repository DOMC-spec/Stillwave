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
        AlarmTime.Preview preview=AlarmTime.preview(at("2026-12-24T05:10:00Z"),z,8,15);
        check(preview.at==at("2026-12-24T07:15:00Z") && preview.confirmable(at("2026-12-24T07:14:59.999Z"),z),"confirm exact previously previewed epoch while future");
        check(!preview.confirmable(at("2026-12-24T07:15:00Z"),z) && !preview.confirmable(at("2026-12-24T07:16:00Z"),z),"expired preview cannot silently roll to tomorrow");
        check(!preview.confirmable(at("2026-12-24T06:00:00Z"),ZoneId.of("Europe/Paris")) && !preview.confirmable(at("2026-12-24T06:00:00Z"),ZoneId.of("UTC")),"timezone change requires fresh confirmation even for same offset");
        AlarmTime.Preview fresh=AlarmTime.preview(at("2026-12-24T07:16:00Z"),z,8,15);
        check(fresh.at==at("2026-12-25T07:15:00Z") && fresh.confirmable(at("2026-12-24T07:16:01Z"),z),"re-preview tomorrow is valid only after another confirmation");
        check(!AlarmTime.registrationMayExist(1000,0) && !AlarmTime.registrationMayExist(1000,1001),"no next alarm or later system alarm cannot confirm an earlier future registration");
        check(AlarmTime.registrationMayExist(1000,1000) && AlarmTime.registrationMayExist(1000,900),"equal system alarm or unrelated earlier alarm do not invalidate local plan");
        boolean threw=false;try{AlarmTime.next(0,z,24,0);}catch(DateTimeException e){threw=true;}check(threw,"invalid clock rejected");
        check(!AlarmTime.eligible(null,"x",1,1)&&!AlarmTime.eligible("x","old",1,1)&&!AlarmTime.eligible("x","x",999,998)&&!AlarmTime.eligible("x","x",1,300002)&&AlarmTime.eligible("x","x",1000,1000),"no token, replaced, early and stale alarms cannot authorize playback");
    }
}
