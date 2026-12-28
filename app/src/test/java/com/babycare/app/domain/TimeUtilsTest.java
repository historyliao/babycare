package com.babycare.app.domain;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class TimeUtilsTest {
    private TimeZone previous;

    @Before
    public void setUp() {
        previous = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
    }

    @After
    public void tearDown() {
        TimeZone.setDefault(previous);
    }

    private static long at(int y, int m, int d, int h, int min) {
        Calendar c = Calendar.getInstance();
        c.set(y, m - 1, d, h, min, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void startOfDayAndCalendarArithmeticUseLocalTime() {
        long start = TimeUtils.startOfDay(at(2026, 12, 28, 23, 59));
        assertEquals(at(2026, 12, 28, 0, 0), start);
        assertEquals(at(2026, 12, 29, 0, 0), TimeUtils.nextDay(start));
        assertEquals(at(2026, 12, 31, 0, 0), TimeUtils.addDays(start, 3));
        assertEquals(at(2027, 1, 1, 0, 0), TimeUtils.addDays(start, 4));
        assertEquals(at(2026, 12, 27, 0, 0), TimeUtils.addDays(start, -1));
    }

    @Test
    public void labelsAreStable() {
        long t = at(2026, 12, 28, 9, 5);
        assertEquals("12月28日", TimeUtils.monthDay(t));
        assertEquals("12月28日 周一", TimeUtils.monthDayWithWeekday(t));
        assertEquals("09:05", TimeUtils.time(t));
        assertEquals(at(2026, 12, 28, 21, 40), TimeUtils.atTime(TimeUtils.startOfDay(t), 21, 40));
    }

    @Test
    public void durationsUseMinutesWithoutRoundingUp() {
        assertEquals("0 分钟", TimeUtils.duration(0));
        assertEquals("不足 1 分钟", TimeUtils.duration(59_999));
        assertEquals("1 分钟", TimeUtils.duration(60_000));
        assertEquals("不足1分", TimeUtils.compactDuration(30_000));
        assertEquals("1 小时", TimeUtils.duration(3_600_000));
        assertEquals("1 小时 1 分", TimeUtils.duration(3_660_000));
        assertEquals("13小时20分", TimeUtils.compactDuration(48_000_000));
        assertEquals("45分", TimeUtils.compactDuration(2_700_000));
    }

    @Test
    public void minuteFloorKeepsLocalEpochValue() {
        long t = at(2026, 12, 28, 9, 5) + 59_999;
        assertEquals(at(2026, 12, 28, 9, 5), TimeUtils.minuteFloor(t));
    }

    @Test
    public void relativeTimeUsesWholeMinutesAndFallsBackToDays() {
        long now = at(2026, 12, 28, 18, 0);
        assertEquals("刚刚", TimeUtils.relativeAgo(now - 59_999, now));
        assertEquals("1 分钟前", TimeUtils.relativeAgo(now - 60_000, now));
        assertEquals("2 小时 15 分前", TimeUtils.relativeAgo(now - 8_100_000, now));
        assertEquals("3 天前", TimeUtils.relativeAgo(now - 3L * 24 * 60 * 60 * 1000, now));
        assertEquals("3 天 2 小时前",
                TimeUtils.relativeAgo(now - (3L * 24 + 2) * 60 * 60 * 1000, now));
    }
}
