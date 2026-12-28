package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TimelineBuilderTest {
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

    private static long at(int day, int h, int m) {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, day, h, m, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void timelineClipsCompletedSleepAndHidesOngoingByDefault() {
        long dayStart = TimeUtils.startOfDay(at(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        long now = at(28, 15, 0);
        FeedingRecord f = new FeedingRecord();
        f.id = 5;
        f.occurredAt = at(28, 9, 0);
        f.method = FeedingRecord.METHOD_BOTTLE;
        f.amountMl = 90;
        DiaperRecord d = new DiaperRecord();
        d.id = 6;
        d.occurredAt = at(28, 10, 0);
        d.hasUrine = true;
        d.urineLevel = 2;
        SleepRecord completed = new SleepRecord();
        completed.id = 7;
        completed.startAt = at(27, 22, 0);
        completed.endAt = at(28, 7, 0);
        SleepRecord ongoing = new SleepRecord();
        ongoing.id = 8;
        ongoing.startAt = at(28, 14, 0);
        List<SleepRecord> sleeps = Arrays.asList(completed, ongoing);
        DayData data = new DayData(dayStart, dayEnd, now,
                Collections.singletonList(f), Collections.singletonList(d), sleeps, ongoing);

        List<TimelineItem> visible = TimelineBuilder.build(data, false);
        assertEquals(3, visible.size());
        assertEquals(TimelineItem.TYPE_DIAPER, visible.get(0).type); // 10:00
        assertEquals(TimelineItem.TYPE_FEEDING, visible.get(1).type); // 09:00
        TimelineItem clipped = visible.get(2);
        assertEquals(TimelineItem.TYPE_SLEEP, clipped.type);
        assertEquals(dayStart, clipped.displayStart);
        assertEquals(at(28, 7, 0), clipped.displayEnd);
        assertFalse(clipped.ongoing);
        assertEquals(7 * 60 * 60_000L, clipped.displayEnd - clipped.displayStart);
        for (TimelineItem item : visible) assertTrue(item.id != ongoing.id);

        List<TimelineItem> withOngoing = TimelineBuilder.build(data, true);
        assertEquals(4, withOngoing.size());
        TimelineItem activeRow = withOngoing.get(0);
        assertTrue(activeRow.ongoing);
        assertEquals(at(28, 14, 0), activeRow.displayStart);
        assertEquals(now, activeRow.displayEnd);
    }

    @Test
    public void eventsAtNextMidnightBelongToNextDay() {
        long dayStart = TimeUtils.startOfDay(at(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        FeedingRecord f = new FeedingRecord();
        f.id = 1;
        f.occurredAt = dayEnd;
        f.method = FeedingRecord.METHOD_DIRECT;
        DayData data = new DayData(dayStart, dayEnd, dayEnd + 1,
                Collections.singletonList(f), Collections.emptyList(),
                Collections.emptyList(), null);
        assertEquals(0, TimelineBuilder.build(data, false).size());
    }

    @Test
    public void equalTimesUseStableTypeAndIdOrder() {
        long dayStart = TimeUtils.startOfDay(at(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        long at = at(28, 8, 0);
        DiaperRecord d = new DiaperRecord();
        d.id = 2; d.occurredAt = at; d.hasStool = true;
        FeedingRecord f = new FeedingRecord();
        f.id = 1; f.occurredAt = at; f.method = FeedingRecord.METHOD_DIRECT;
        DayData data = new DayData(dayStart, dayEnd, at + 1,
                Collections.singletonList(f), Collections.singletonList(d),
                Collections.emptyList(), null);
        List<TimelineItem> items = TimelineBuilder.build(data, false);
        assertEquals(TimelineItem.TYPE_FEEDING, items.get(0).type);
        assertEquals(TimelineItem.TYPE_DIAPER, items.get(1).type);
    }
}

