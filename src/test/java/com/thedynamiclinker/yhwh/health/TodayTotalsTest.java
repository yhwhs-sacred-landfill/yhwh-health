package com.thedynamiclinker.yhwh.health;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class TodayTotalsTest {
    private static final ZoneId ZONE = ZoneId.of("America/New_York");
    private static final LocalDate DATE = LocalDate.of(2026, 11, 1);
    private static final long START = DATE.atStartOfDay(ZONE).toInstant().toEpochMilli();
    private static final long M = 60_000;
    private static final Instant NOW = Instant.ofEpochMilli(START + 225 * M);

    @Test public void respectsLocalMidnightAndDoesNotDoubleCountOverlap() {
        TodayTotals result = TodayTotals.at(NOW, ZONE,
                List.of(new WalkStore.Day(DATE.minusDays(1), 9876), new WalkStore.Day(DATE, 42)),
                List.of(new SleepLog.Session(START - 120*M, START + 100*M, false),
                        new SleepLog.Session(START + 85*M, START + 180*M, false),
                        new SleepLog.Session(START + 230*M, START + 280*M, true)));
        assertEquals(new TodayTotals(42, 180, false), result);
    }

    @Test public void skipsMissingAndClipsFutureMinutes() {
        assertEquals(new TodayTotals(-1,-1,false), TodayTotals.at(NOW, ZONE, List.of(), List.of()));
        assertEquals(new TodayTotals(0,25,true), TodayTotals.at(NOW, ZONE,
                List.of(new WalkStore.Day(DATE, 0)),
                List.of(new SleepLog.Session(START + 200*M, START + 260*M, false))));
    }
}
