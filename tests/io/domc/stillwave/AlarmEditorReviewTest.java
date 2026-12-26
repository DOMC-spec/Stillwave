package io.domc.stillwave;
import java.time.*;
public class AlarmEditorReviewTest {
    private static void check(boolean b,String label){if(!b)throw new AssertionError(label);System.out.println("PASS "+label);}
    public static void main(String[] args){
        ZoneId z=ZoneId.of("Europe/Moscow");long now=Instant.parse("2026-12-25T04:50:00Z").toEpochMilli();
        AlarmTime.Preview p=AlarmTime.preview(now,z,8,0);
        check(AlarmEditorReview.matches(p.at,z.getId(),true,p,now,true),"reviewed signal and dawn match");
        check(!AlarmEditorReview.matches(p.at,z.getId(),true,p,p.at-AlarmTime.LEAD,true),"exactly five minutes changes to main only");
        check(AlarmEditorReview.matches(p.at,z.getId(),false,p,p.at-AlarmTime.LEAD,false),"main only does not require lead");
        check(!AlarmEditorReview.matches(p.at,z.getId(),true,AlarmTime.preview(now,ZoneId.of("UTC"),8,0),now,true),"timezone change requires reconfirm");
        check(!AlarmEditorReview.matches(p.at,z.getId(),true,AlarmTime.preview(p.at,z,8,0),p.at,true),"expired preview cannot arm tomorrow");
        check(!AlarmEditorReview.samePlan("new","old"),"same-time replacement must be identified by token");
        check(AlarmEditorReview.samePlan(null,null),"no previous plan can be reviewed");
    }
}
