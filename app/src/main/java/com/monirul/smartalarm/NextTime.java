package com.monirul.smartalarm;

import java.util.Calendar;
import java.util.TimeZone;

/** When does an alarm ring next? Pure Java, so it can be unit tested. */
final class NextTime {
    private NextTime() {}

    /** @param days bit 0 = Sunday ... bit 6 = Saturday; 0 = ring once */
    static long after(long now, int hour, int minute, int days, TimeZone tz) {
        for (int add = 0; add <= 8; add++) {
            Calendar c = Calendar.getInstance(tz);
            c.setTimeInMillis(now);
            c.add(Calendar.DAY_OF_MONTH, add);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            boolean dayOk = days == 0 || (days & (1 << (c.get(Calendar.DAY_OF_WEEK) - 1))) != 0;
            if (dayOk && c.getTimeInMillis() > now) return c.getTimeInMillis();
        }
        throw new IllegalArgumentException("days=" + days);
    }

    static String in(long ms) {
        long m = Math.max(1, (ms + 59_999) / 60_000);
        long d = m / 1440, h = m % 1440 / 60, mm = m % 60;
        if (d > 0) return d + (d == 1 ? " day " : " days ") + h + " hr";
        if (h > 0) return h + " hr" + (mm > 0 ? " " + mm + " min" : "");
        return mm + " min";
    }
}
