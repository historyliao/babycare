package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class DailyAggregatorTest {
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

    private static long time(int day, int hour, int min) {
        long start = TimeUtils.startOfDay(System.currentTimeMillis());
        // Build via Calendar indirectly: startOfDay of the real clock only supplies a base,
        // then fixed epoch arithmetic is avoided by atTime below.
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, day, hour, min, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static FeedingRecord feeding(long at, String method, Integer ml) {
        FeedingRecord f = new FeedingRecord();
        f.occurredAt = at;
        f.method = method;
        f.amountMl = ml;
        return f;
    }

    private static DiaperRecord diaper(long at, boolean urine, Integer ul,
                                       boolean stool, Integer sl) {
        DiaperRecord d = new DiaperRecord();
        d.occurredAt = at;
        d.hasUrine = urine;
        d.urineLevel = ul;
        d.hasStool = stool;
        d.stoolLevel = sl;
        return d;
    }

    private static SleepRecord sleep(long start, Long end) {
        SleepRecord s = new SleepRecord();
        s.startAt = start;
        s.endAt = end;
        return s;
    }

    @Test
    public void feedingCountsMissingVolumeSeparately() {
        long dayStart = TimeUtils.startOfDay(time(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        FeedingRecord directNoAmount = feeding(time(28, 7, 0), FeedingRecord.METHOD_DIRECT, null);
        directNoAmount.durationMin = 15;
        FeedingRecord directWithAmount = feeding(time(28, 9, 0), FeedingRecord.METHOD_DIRECT, 30);
        List<FeedingRecord> list = Arrays.asList(
                directNoAmount,
                directWithAmount,
                feeding(time(28, 10, 0), FeedingRecord.METHOD_BOTTLE, 120),
                feeding(time(28, 12, 0), FeedingRecord.METHOD_BOTTLE, null),
                feeding(dayEnd, FeedingRecord.METHOD_BOTTLE, 999),
                feeding(dayStart - 1, FeedingRecord.METHOD_BOTTLE, 888));

        DailySummary s = DailyAggregator.aggregate(dayStart, dayEnd, dayEnd + 1000,
                list, Collections.emptyList(), Collections.emptyList());
        assertEquals(4, s.feeding.totalCount);
        assertEquals(2, s.feeding.bottleCount);
        assertEquals(2, s.feeding.directCount);
        assertEquals(2, s.feeding.measuredCount);
        assertEquals(150, s.feeding.measuredMl);
        assertEquals(2, s.feeding.unmeasuredCount);
        assertEquals(1, s.feeding.directUnmeasured);
        assertEquals(1, s.feeding.bottleUnmeasured);
    }

    @Test
    public void mixedDiaperCountsInBothDistributions() {
        long dayStart = TimeUtils.startOfDay(time(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        DiaperRecord stoolOnly = diaper(time(28, 9, 0), false, null, true, 1);
        stoolOnly.stoolColor = StoolColors.GREEN;
        DiaperRecord mixed = diaper(time(28, 13, 0), true, null, true, 3);
        mixed.stoolColor = StoolColors.YELLOW;
        List<DiaperRecord> list = Arrays.asList(
                diaper(time(28, 6, 0), true, 2, false, null),
                stoolOnly,
                mixed);

        DailySummary s = DailyAggregator.aggregate(dayStart, dayEnd, dayEnd,
                Collections.emptyList(), list, Collections.emptyList());
        assertEquals(2, s.diaper.urineCount);
        assertEquals(1, s.diaper.urineLevels[2]);
        assertEquals(0, s.diaper.urineLevels[1]);
        assertEquals(0, s.diaper.urineLevels[3]);
        assertEquals(1, s.diaper.urineLevels[0]);
        assertEquals(2, s.diaper.stoolCount);
        assertEquals(1, s.diaper.stoolLevels[1]);
        assertEquals(0, s.diaper.stoolLevels[2]);
        assertEquals(1, s.diaper.stoolLevels[3]);
        assertEquals(0, s.diaper.stoolLevels[0]);
        assertEquals(0, s.diaper.stoolColorCounts[0]);
        assertEquals(1, s.diaper.stoolColorCounts[StoolColors.indexOf(StoolColors.GREEN)]);
        assertEquals(1, s.diaper.stoolColorCounts[StoolColors.indexOf(StoolColors.YELLOW)]);
        assertEquals(0, s.diaper.stoolColorCounts[StoolColors.indexOf(StoolColors.BROWN)]);
        int colourTotal = 0;
        for (int count : s.diaper.stoolColorCounts) colourTotal += count;
        assertEquals(s.diaper.stoolCount, colourTotal);
    }

    @Test
    public void unrecordedStoolColourIsNotMistakenForAKnownColour() {
        long dayStart = TimeUtils.startOfDay(time(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        DiaperRecord stool = diaper(time(28, 8, 0), false, null, true, 2);
        DailySummary s = DailyAggregator.aggregate(dayStart, dayEnd, dayEnd,
                Collections.emptyList(), Collections.singletonList(stool), Collections.emptyList());
        assertEquals(1, s.diaper.stoolColorCounts[0]);
        for (int i = 1; i < s.diaper.stoolColorCounts.length; i++) {
            assertEquals(0, s.diaper.stoolColorCounts[i]);
        }
    }

    @Test
    public void sleepCrossingMidnightIsSplitWithoutDoubleCounting() {
        long d1Start = TimeUtils.startOfDay(time(28, 0, 0));
        long d1End = TimeUtils.nextDay(d1Start);
        long d2Start = d1End;
        long d2End = TimeUtils.nextDay(d2Start);
        SleepRecord overnight = sleep(time(28, 22, 0), time(29, 7, 0));
        long now = time(29, 12, 0);

        DailySummary d1 = DailyAggregator.aggregate(d1Start, d1End, now,
                Collections.emptyList(), Collections.emptyList(), Collections.singletonList(overnight));
        DailySummary d2 = DailyAggregator.aggregate(d2Start, d2End, now,
                Collections.emptyList(), Collections.emptyList(), Collections.singletonList(overnight));
        assertEquals(2 * 60 * 60_000L, d1.sleep.totalMs);
        assertEquals(0, d1.sleep.carriedInMs);
        assertEquals(7 * 60 * 60_000L, d2.sleep.totalMs);
        assertEquals(d2.sleep.totalMs, d2.sleep.carriedInMs);
        assertEquals(9 * 60 * 60_000L, d1.sleep.totalMs + d2.sleep.totalMs);
    }

    @Test
    public void ongoingSleepIsCountedOnlyToNowAndMarked() {
        long d1Start = TimeUtils.startOfDay(time(28, 0, 0));
        long d1End = TimeUtils.nextDay(d1Start);
        SleepRecord ongoing = sleep(time(27, 22, 0), null);
        long now = time(28, 1, 30);

        DailySummary today = DailyAggregator.aggregate(d1Start, d1End, now,
                Collections.emptyList(), Collections.emptyList(), Collections.singletonList(ongoing));
        assertEquals(90 * 60_000L, today.sleep.totalMs);
        assertEquals(90 * 60_000L, today.sleep.carriedInMs);
        assertEquals(90 * 60_000L, today.sleep.ongoingMs);

        // When viewing the earlier day while the same sleep is still active, clip at midnight.
        long d0Start = TimeUtils.addDays(d1Start, -1);
        DailySummary yesterday = DailyAggregator.aggregate(d0Start, d1Start, now,
                Collections.emptyList(), Collections.emptyList(), Collections.singletonList(ongoing));
        assertEquals(120 * 60_000L, yesterday.sleep.totalMs);
        assertEquals(0, yesterday.sleep.carriedInMs);
        assertEquals(120 * 60_000L, yesterday.sleep.ongoingMs);
    }

    @Test
    public void boundariesAndFutureRecordsAreExcluded() {
        long dayStart = TimeUtils.startOfDay(time(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        long now = time(28, 12, 0);
        List<FeedingRecord> list = Arrays.asList(
                feeding(dayStart, FeedingRecord.METHOD_BOTTLE, 10),
                feeding(now, FeedingRecord.METHOD_BOTTLE, 20),
                feeding(now + 1, FeedingRecord.METHOD_BOTTLE, 30),
                feeding(dayEnd, FeedingRecord.METHOD_BOTTLE, 40));
        DailySummary s = DailyAggregator.aggregate(dayStart, dayEnd, now,
                list, Collections.emptyList(), Collections.emptyList());
        assertEquals(2, s.feeding.totalCount);
        assertEquals(30, s.feeding.measuredMl);
    }

    @Test
    public void completedSleepClippedAtBothEdges() {
        long dayStart = TimeUtils.startOfDay(time(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        SleepRecord s = sleep(dayStart - 30 * 60_000L, dayEnd + 30 * 60_000L);
        DailySummary summary = DailyAggregator.aggregate(dayStart, dayEnd, dayEnd + 1000,
                Collections.emptyList(), Collections.emptyList(), Collections.singletonList(s));
        assertEquals(24 * 60 * 60_000L, summary.sleep.totalMs);
        assertEquals(summary.sleep.totalMs, summary.sleep.carriedInMs);
        assertEquals(0, summary.sleep.ongoingMs);
    }
}
