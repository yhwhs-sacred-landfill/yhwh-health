package com.thedynamiclinker.yhwh.health;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Same local day and overlap rules as Walk history. A missing total is distinct from zero. */
record TodayTotals(int steps, int sleepMinutes, boolean incomplete) {
    static TodayTotals at(Instant now, ZoneId zone, List<WalkStore.Day> days, List<SleepLog.Session> sessions) {
        LocalDate date = now.atZone(zone).toLocalDate();
        long midnight = date.atStartOfDay(zone).toInstant().toEpochMilli();
        long cutoff = now.toEpochMilli();
        List<SleepLog.Session> today = new ArrayList<>();
        for (SleepLog.Session session : sessions) {
            if (!session.valid() || session.endMillis() <= midnight || session.startMillis() >= cutoff) continue;
            today.add(new SleepLog.Session(Math.max(midnight, session.startMillis()),
                    Math.min(cutoff, session.endMillis()), session.incomplete() || session.endMillis() > cutoff));
        }
        ActivityLog.Total t = new ActivityLog(days, today, zone, 0).total(date, date.plusDays(1));
        return new TodayTotals(t.stepDays() == 0 ? -1 : (int) t.steps(),
                t.sleepDays() == 0 ? -1 : (int) (t.sleep() / ActivityLog.MINUTE), t.incomplete());
    }
}
