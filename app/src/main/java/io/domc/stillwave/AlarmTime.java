package io.domc.stillwave;

import java.time.*;
import java.time.zone.ZoneRules;
import java.util.List;

/** Resolve a local clock selection into exactly one strictly future instant. */
final class AlarmTime {
    static final long LEAD=5*60_000L;
    // Give a late prelude enough time to prepare. Never start one near/after the final signal.
    static boolean dawnEligible(long at,long now){return now>=at-LEAD && now<at-15_000L;}
    private AlarmTime() {}
    /** One immutable instant and timezone presented to the user. */
    static final class Preview {
        final long at;
        final ZoneId zone;
        private Preview(long at, ZoneId zone) { this.at=at; this.zone=zone; }
        boolean confirmable(long now, ZoneId currentZone) {
            return at>now && zone.equals(currentZone);
        }
    }
    static Preview preview(long now, ZoneId zone, int hour, int minute) {
        return new Preview(next(now,zone,hour,minute),zone);
    }
    static long next(long nowMs, ZoneId zone, int hour, int minute) {
        LocalTime chosen = LocalTime.of(hour, minute);
        Instant now = Instant.ofEpochMilli(nowMs);
        LocalDate day = now.atZone(zone).toLocalDate();
        ZoneRules rules = zone.getRules();
        for (int i=0; i<3; i++) {
            LocalDateTime local = LocalDateTime.of(day.plusDays(i), chosen);
            List<ZoneOffset> offsets = rules.getValidOffsets(local);
            if (offsets.isEmpty()) { // Spring gap: preserve the minutes, advance by the gap.
                Instant moved = local.atZone(zone).toInstant();
                if (moved.isAfter(now)) return moved.toEpochMilli();
            } else {
                // On an autumn overlap, either occurrence may still be upcoming.
                for (ZoneOffset offset : offsets) {
                    Instant candidate = local.toInstant(offset);
                    if (candidate.isAfter(now)) return candidate.toEpochMilli();
                }
            }
        }
        throw new IllegalStateException("No future local clock occurrence");
    }
    /** System only reports the earliest alarm; an earlier unrelated alarm is inconclusive. */
    static boolean registrationMayExist(long at,long earliestClock) {
        return at>0 && earliestClock>0 && earliestClock<=at;
    }
    static boolean eligible(String saved, String received, long at, long now) {
        // Never start from an old/missing alarm, replay or a large forward clock jump.
        return saved != null && !saved.isEmpty() && saved.equals(received)
                && at > 0 && now >= at && now - at <= LEAD;
    }
}
