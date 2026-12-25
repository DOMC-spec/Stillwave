package io.domc.stillwave;

import java.time.*;
import java.time.zone.ZoneRules;
import java.util.List;

/** Resolve a local clock selection into exactly one strictly future instant. */
final class AlarmTime {
    private AlarmTime() {}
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
    static boolean eligible(String saved, String received, long at, long now) {
        // Never start from an old/missing alarm, replay or a large forward clock jump.
        return saved != null && !saved.isEmpty() && saved.equals(received)
                && at > 0 && now >= at && now - at <= 5 * 60_000L;
    }
}
