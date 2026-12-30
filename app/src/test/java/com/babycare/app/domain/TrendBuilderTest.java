package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.GrowthRecord;
import com.babycare.app.model.SleepRecord;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TrendBuilderTest {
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

    private static long at(int day, int hour, int minute) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, day, hour, minute, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static FeedingRecord feed(long id, long at, String type, Integer amount) {
        FeedingRecord f = new FeedingRecord();
        f.id = id; f.occurredAt = at; f.method = type; f.amountMl = amount;
        return f;
    }

    private static DiaperRecord diaper(long id, long at, boolean urine, boolean stool) {
        DiaperRecord d = new DiaperRecord();
        d.id = id; d.occurredAt = at; d.hasUrine = urine; d.hasStool = stool;
        return d;
    }

    private static SleepRecord sleep(long id, long start, Long end) {
        SleepRecord s = new SleepRecord();
        s.id = id; s.startAt = start; s.endAt = end;
        return s;
    }

    @Test
    public void rangeContainsSevenRealDaysEvenWhenEmpty() {
        TimeRange week = TimeRange.weekEnding(at(29, 0, 0));
        assertEquals(7, week.dayCount());
        assertEquals(at(23, 0, 0), week.startDay);
        assertEquals(at(29, 0, 0), week.endDay);
        List<TrendData.DayPoint> points = TrendBuilder.buildDays(week, at(29, 12, 0),
                Collections.<FeedingRecord>emptyList(), Collections.<DiaperRecord>emptyList(),
                Collections.<SleepRecord>emptyList());
        assertEquals(7, points.size());
        assertEquals(at(23, 0, 0), points.get(0).dayStart);
        assertEquals(0, TrendBuilder.value(points.get(0), TrendData.Metric.SLEEP_MS));
    }

    @Test
    public void feedMeasurementsAndMissingAmountsStaySeparate() {
        long now = at(29, 12, 0);
        List<FeedingRecord> feeds = Arrays.asList(
                feed(1, at(27, 8, 0), FeedingRecord.METHOD_BOTTLE, 120),
                feed(2, at(27, 12, 0), FeedingRecord.METHOD_BOTTLE, 90),
                feed(3, at(28, 9, 0), FeedingRecord.METHOD_DIRECT, null));
        List<TrendData.DayPoint> points = TrendBuilder.buildDays(TimeRange.weekEnding(at(29, 0, 0)),
                now, feeds, Collections.<DiaperRecord>emptyList(), Collections.<SleepRecord>emptyList());
        TrendData.DayPoint d27 = points.get(4);
        assertEquals(2, TrendBuilder.value(d27, TrendData.Metric.FEED_COUNT));
        assertEquals(210, TrendBuilder.value(d27, TrendData.Metric.FEED_ML));
        TrendData.DayPoint d28 = points.get(5);
        assertEquals(1, TrendBuilder.value(d28, TrendData.Metric.FEED_COUNT));
        assertEquals(0, TrendBuilder.value(d28, TrendData.Metric.FEED_ML));
        assertEquals(1, d28.summary.feeding.unmeasuredCount);
        TrendBuilder.Summary summary = TrendBuilder.summarize(points, TrendData.Metric.FEED_ML);
        assertEquals(210, summary.total);
        assertEquals(210, summary.average);
        assertEquals(1, summary.recordedDays);
    }

    @Test
    public void mixedDiaperCountsBothUrineAndStoolOncePerDay() {
        long now = at(29, 12, 0);
        List<DiaperRecord> diapers = Arrays.asList(
                diaper(1, at(28, 9, 0), true, true),
                diaper(2, at(28, 12, 0), true, false),
                diaper(3, at(29, 8, 0), false, true));
        List<TrendData.DayPoint> days = TrendBuilder.buildDays(TimeRange.singleDay(at(29, 0, 0)),
                now, Collections.<FeedingRecord>emptyList(), diapers, Collections.<SleepRecord>emptyList());
        assertEquals(1, days.size());
        assertEquals(0, TrendBuilder.value(days.get(0), TrendData.Metric.DIAPER_URINE));
        assertEquals(1, TrendBuilder.value(days.get(0), TrendData.Metric.DIAPER_STOOL));
        List<TrendData.DayPoint> week = TrendBuilder.buildDays(TimeRange.weekEnding(at(29, 0, 0)),
                now, Collections.<FeedingRecord>emptyList(), diapers, Collections.<SleepRecord>emptyList());
        assertEquals(2, TrendBuilder.value(week.get(5), TrendData.Metric.DIAPER_URINE));
        assertEquals(1, TrendBuilder.value(week.get(5), TrendData.Metric.DIAPER_STOOL));
    }

    @Test
    public void sleepIsSplitAtMidnightAndOngoingSleepEndsAtNow() {
        long now = at(28, 11, 0);
        SleepRecord overnight = sleep(1, at(27, 22, 0), at(28, 7, 0));
        SleepRecord ongoing = sleep(2, at(28, 10, 20), null);
        List<TrendData.DayPoint> days = TrendBuilder.buildDays(TimeRange.weekEnding(at(28, 0, 0)), now,
                Collections.<FeedingRecord>emptyList(), Collections.<DiaperRecord>emptyList(),
                Arrays.asList(overnight, ongoing));
        // 12/22-12/28 is the range; 12/27 is index 5 and 12/28 index 6. With now at 12/28 11:00,
        // the overnight sleep is clipped to 00:00-07:00 in day 12/28, and ongoing sleep is 10:20-11:00.
        assertEquals(7 * 60 + 40, TrendBuilder.value(days.get(6), TrendData.Metric.SLEEP_MS) / TimeUtils.MINUTE_MS);
        TrendData.DayPoint d28 = days.get(6);
        assertTrue(d28.summary.sleep.ongoingMs > 0);
        assertEquals(0, TrendBuilder.value(days.get(4), TrendData.Metric.SLEEP_MS));
    }

    @Test
    public void summarizeReportsRecordedDayCountAndExtremes() {
        long now = at(29, 12, 0);
        List<TrendData.DayPoint> days = TrendBuilder.buildDays(TimeRange.weekEnding(at(29, 0, 0)), now,
                Arrays.asList(feed(1, at(26, 8, 0), FeedingRecord.METHOD_BOTTLE, 0)),
                Collections.<DiaperRecord>emptyList(),
                Arrays.asList(sleep(2, at(23, 8, 0), at(23, 10, 0)),
                        sleep(3, at(25, 8, 0), at(25, 12, 0))));
        // Amount 0 is deliberately ignored as an invalid fixture (not a valid stored value);
        // COUNT still counts the record, while SLEEP_MS measures the two real sleep spans.
        TrendBuilder.Summary stats = TrendBuilder.summarize(days, TrendData.Metric.SLEEP_MS);
        assertEquals(7, stats.dayCount);
        assertEquals(2, stats.recordedDays);
        assertEquals(360 * 60_000L, stats.total);
        assertEquals(180 * 60_000L, stats.average);
        assertEquals(120 * 60_000L, stats.min);
        assertEquals(240 * 60_000L, stats.max);
    }

    @Test
    public void dayTimelineClipsOvernightSleepAndKeepsFeedingDiaperInOrder() {
        long start = TimeUtils.startOfDay(at(28, 0, 0));
        long now = at(28, 12, 0);
        List<FeedingRecord> feeds = Arrays.asList(feed(1, at(28, 9, 0), FeedingRecord.METHOD_DIRECT, null));
        List<DiaperRecord> diapers = Arrays.asList(diaper(2, at(28, 8, 0), true, false));
        List<SleepRecord> sleeps = Arrays.asList(sleep(3, at(27, 22, 0), at(28, 7, 0)));
        TrendData.DayTimeline tl = TrendBuilder.buildDayTimeline(start, now, feeds, diapers, sleeps);
        assertEquals(1, tl.sleeps.size());
        assertEquals(start, tl.sleeps.get(0).from);
        assertEquals(at(28, 7, 0), tl.sleeps.get(0).to);
        assertFalse(tl.sleeps.get(0).ongoing);
        assertEquals(2, tl.items.size());
        assertEquals(TimelineItem.TYPE_DIAPER, tl.items.get(0).type);
        assertEquals(TimelineItem.TYPE_FEEDING, tl.items.get(1).type);
    }

    @Test
    public void growthPointsIgnoreMissingFieldsAndSortByRealDate() {
        GrowthRecord later = new GrowthRecord();
        later.id = 2; later.measuredAt = at(28, 8, 0); later.heightMm = 550;
        GrowthRecord weightOnly = new GrowthRecord();
        weightOnly.id = 1; weightOnly.measuredAt = at(26, 8, 0); weightOnly.weightG = 4250;
        GrowthRecord both = new GrowthRecord();
        both.id = 3; both.measuredAt = at(27, 8, 0); both.heightMm = 525;
        List<GrowthRecord> records = Arrays.asList(later, weightOnly, both);
        List<TrendData.GrowthPoint> height = TrendBuilder.growthPoints(records, true);
        assertEquals(2, height.size());
        assertEquals(at(27, 8, 0), height.get(0).measuredAt);
        assertEquals(Integer.valueOf(525), height.get(0).heightMm);
        assertEquals(at(28, 8, 0), height.get(1).measuredAt);
        List<TrendData.GrowthPoint> weight = TrendBuilder.growthPoints(records, false);
        assertEquals(1, weight.size());
        assertEquals(Integer.valueOf(4250), weight.get(0).weightG);
        assertEquals(0, weight.get(0).heightMm == null ? 0 : 1);
    }

    @Test
    public void emptyListsProduceZeroTotalsWithoutExceptions() {
        TrendBuilder.Summary s = TrendBuilder.summarize(Collections.<TrendData.DayPoint>emptyList(),
                TrendData.Metric.FEED_COUNT);
        assertEquals(0, s.total);
        assertEquals(0, s.average);
        assertEquals(0, TrendBuilder.max(Collections.<TrendData.DayPoint>emptyList(),
                TrendData.Metric.SLEEP_MS));
    }
}
