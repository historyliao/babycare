package com.babycare.app.domain;

import java.util.Calendar;

/** Inclusive local calendar-day range used by the trend views. */
public final class TimeRange {
    public final long startDay;
    public final long endDay;

    public TimeRange(long startDay, long endDay) {
        this.startDay = TimeUtils.startOfDay(startDay);
        this.endDay = TimeUtils.startOfDay(endDay);
    }

    public static TimeRange singleDay(long day) {
        return new TimeRange(day, day);
    }

    public static TimeRange weekEnding(long lastDay) {
        return new TimeRange(TimeUtils.addDays(TimeUtils.startOfDay(lastDay), -6), lastDay);
    }

    public static TimeRange monthStarting(long firstDay) {
        long first = TimeUtils.startOfDay(firstDay);
        // Move to the first day of the next month explicitly so Jan-31 does not skip Feb.
        Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(first);
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, 1);
        long nextMonth = TimeUtils.startOfDay(c.getTimeInMillis());
        return new TimeRange(first, TimeUtils.addDays(nextMonth, -1));
    }

    public int dayCount() {
        int count = 1;
        long day = startDay;
        while (day < endDay) {
            day = TimeUtils.nextDay(day);
            count++;
        }
        return count;
    }

    /** Day starts from startDay through endDay, inclusive. */
    public long[] days() {
        long[] out = new long[dayCount()];
        long day = startDay;
        for (int i = 0; i < out.length; i++) {
            out[i] = day;
            day = TimeUtils.nextDay(day);
        }
        return out;
    }
}
