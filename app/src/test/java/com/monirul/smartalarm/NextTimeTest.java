package com.monirul.smartalarm;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.TimeZone;

public class NextTimeTest {
    private static long t(String z, String s) { return LocalDateTime.parse(s).atZone(ZoneId.of(z)).toInstant().toEpochMilli(); }
    private static void is(String z, String now, int h, int m, int days, String want) {
        assertEquals(t(z, want), NextTime.after(t(z, now), h, m, days, TimeZone.getTimeZone(z)));
    }
    @Test public void onceLaterToday() { is("Asia/Dhaka", "2026-12-22T13:00:00", 16, 40, 0, "2026-12-22T16:40:00"); }
    @Test public void onceTomorrow() { is("Asia/Dhaka", "2026-12-22T13:00:00", 4, 40, 0, "2026-12-23T04:40:00"); }
    @Test public void sameMinuteMeansTomorrow() { is("Asia/Dhaka", "2026-12-22T04:40:00", 4, 40, 0, "2026-12-23T04:40:00"); }
    @Test public void newYear() { is("Asia/Dhaka", "2026-12-31T23:59:00", 0, 0, 0, "2027-01-01T00:00:00"); }
    @Test public void onlyFridays() { is("Asia/Dhaka", "2026-12-25T08:00:00", 7, 0, 1 << 5, "2027-01-01T07:00:00"); }
    @Test public void weekdaysSkipWeekend() { is("Asia/Dhaka", "2026-12-25T08:00:00", 7, 0, 0b0111110, "2026-12-28T07:00:00"); }
    @Test public void summerTimeGapStillRings() { is("America/New_York", "2027-03-13T12:00:00", 2, 30, 0, "2027-03-14T03:30:00"); }
    @Test public void keepsWallClockAcrossSummerTime() { is("America/New_York", "2027-03-13T12:00:00", 7, 0, 127, "2027-03-14T07:00:00"); }
    @Test public void words() {
        assertEquals("15 hr 30 min", NextTime.in(15 * 3600_000L + 30 * 60_000));
        assertEquals("1 min", NextTime.in(5_000));
        assertEquals("1 day 0 hr", NextTime.in(24 * 3600_000L));
    }
}
