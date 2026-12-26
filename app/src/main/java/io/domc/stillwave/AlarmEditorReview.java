package io.domc.stillwave;

import java.util.Objects;

/** Keep the displayed morning and its optional prelude bound to the explicit review. */
final class AlarmEditorReview {
    private AlarmEditorReview(){}
    static boolean dawnScheduled(long at,long now,boolean requested){
        return requested&&at-AlarmTime.LEAD>now;
    }
    static boolean matches(long displayedAt,String displayedZone,boolean displayedDawn,
                           AlarmTime.Preview candidate,long now,boolean requested){
        return candidate!=null&&candidate.at==displayedAt&&candidate.zone.getId().equals(displayedZone)
            &&candidate.confirmable(now,candidate.zone)&&displayedDawn==dawnScheduled(candidate.at,now,requested);
    }
    static boolean samePlan(String reviewed,String current){return Objects.equals(reviewed,current);}
}
