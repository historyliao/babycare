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
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

public class RecordFilterTest {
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

    private static long at(int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, 28, hour, minute, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static List<TimelineItem> chronologicalItems() {
        long dayStart = TimeUtils.startOfDay(at(0, 0));
        Fixture data = new Fixture();
        DayData day = new DayData(dayStart, TimeUtils.nextDay(dayStart), at(12, 0),
                Collections.singletonList(data.feeding),
                Collections.singletonList(data.diaper),
                Collections.singletonList(data.sleep), null);
        return TimelineBuilder.build(day, false);
    }

    @Test
    public void allIsTheDefaultAndKeepsTheChronologicalOrder() {
        List<TimelineItem> all = chronologicalItems();
        assertEquals(3, all.size());
        assertEquals(TimelineItem.TYPE_DIAPER, all.get(0).type);
        assertEquals(TimelineItem.TYPE_FEEDING, all.get(1).type);
        assertEquals(TimelineItem.TYPE_SLEEP, all.get(2).type);

        List<TimelineItem> filteredAll = RecordFilter.ALL.apply(all);
        assertEquals(3, filteredAll.size());
        assertNotSame(all, filteredAll);
        for (int i = 0; i < all.size(); i++) {
            assertEquals(all.get(i).type, filteredAll.get(i).type);
            assertEquals(all.get(i).id, filteredAll.get(i).id);
        }
    }

    @Test
    public void eachColumnKeepsOnlyItsTypeWithoutReordering() {
        List<TimelineItem> all = chronologicalItems();

        List<TimelineItem> feeding = RecordFilter.FEEDING.apply(all);
        assertEquals(1, feeding.size());
        assertEquals(TimelineItem.TYPE_FEEDING, feeding.get(0).type);

        List<TimelineItem> diaper = RecordFilter.DIAPER.apply(all);
        assertEquals(1, diaper.size());
        assertEquals(TimelineItem.TYPE_DIAPER, diaper.get(0).type);

        List<TimelineItem> sleep = RecordFilter.SLEEP.apply(all);
        assertEquals(1, sleep.size());
        assertEquals(TimelineItem.TYPE_SLEEP, sleep.get(0).type);

        assertEquals(all.size(), feeding.size() + diaper.size() + sleep.size());
    }

    @Test
    public void filterAloneNeverReordersMultipleFeedingEntries() {
        long dayStart = TimeUtils.startOfDay(at(0, 0));
        FeedingRecord first = feeding(1, at(6, 0));
        FeedingRecord second = feeding(2, at(11, 0));
        DayData day = new DayData(dayStart, TimeUtils.nextDay(dayStart), at(12, 0),
                Arrays.asList(first, second), Collections.emptyList(),
                Collections.emptyList(), null);
        List<TimelineItem> chronological = TimelineBuilder.build(day, false);
        assertEquals(2, chronological.size());

        List<TimelineItem> filtered = RecordFilter.FEEDING.apply(chronological);
        assertEquals(2, filtered.size());
        assertEquals(second.id, filtered.get(0).id);
        assertEquals(first.id, filtered.get(1).id);
        assertEquals(chronological.get(0).id, filtered.get(0).id);
        assertEquals(chronological.get(1).id, filtered.get(1).id);
    }

    @Test
    public void acceptsCoversEveryTimelineTypeExactlyOnce() {
        int[] types = {TimelineItem.TYPE_FEEDING, TimelineItem.TYPE_DIAPER, TimelineItem.TYPE_SLEEP};
        for (int type : types) {
            assertTrue(RecordFilter.ALL.accepts(type));
            int matches = 0;
            for (RecordFilter filter : RecordFilter.values()) {
                if (filter.accepts(type)) matches++;
            }
            assertEquals(2, matches); // ALL plus the one matching category
        }
    }

    @Test
    public void savedNameRestoresSelectionAndUnknownNamesFallBackToAll() {
        for (RecordFilter filter : RecordFilter.values()) {
            assertEquals(filter, RecordFilter.fromName(filter.name()));
        }
        assertEquals(RecordFilter.ALL, RecordFilter.fromName(null));
        assertEquals(RecordFilter.ALL, RecordFilter.fromName("unknown"));
        assertEquals(RecordFilter.ALL, RecordFilter.fromName("feeding"));
    }

    @Test
    public void applyingToNullOrEmptyIsSafe() {
        assertTrue(RecordFilter.FEEDING.apply(null).isEmpty());
        assertTrue(RecordFilter.SLEEP.apply(Collections.emptyList()).isEmpty());
    }

    @Test
    public void countsHaveOneBucketPerColumnAndAddUp() {
        int[] counts = RecordFilter.counts(chronologicalItems());
        assertEquals(3, counts[RecordFilter.ALL.ordinal()]);
        assertEquals(1, counts[RecordFilter.FEEDING.ordinal()]);
        assertEquals(1, counts[RecordFilter.DIAPER.ordinal()]);
        assertEquals(1, counts[RecordFilter.SLEEP.ordinal()]);
        assertEquals(counts[RecordFilter.ALL.ordinal()],
                counts[RecordFilter.FEEDING.ordinal()] + counts[RecordFilter.DIAPER.ordinal()]
                        + counts[RecordFilter.SLEEP.ordinal()]);
        assertEquals(4, RecordFilter.counts(null).length);
    }

    private static FeedingRecord feeding(long id, long at) {
        FeedingRecord result = new FeedingRecord();
        result.id = id;
        result.occurredAt = at;
        result.method = FeedingRecord.METHOD_BOTTLE;
        result.amountMl = 120;
        return result;
    }

    /** Small holder to keep the fixture readable without exposing app state. */
    private static final class Fixture {
        final FeedingRecord feeding = feeding(1, at(9, 0));
        final DiaperRecord diaper = new DiaperRecord();
        final SleepRecord sleep = new SleepRecord();

        Fixture() {
            diaper.id = 2;
            diaper.occurredAt = at(10, 0);
            diaper.hasUrine = true;
            diaper.urineLevel = DiaperRecord.LEVEL_MEDIUM;
            sleep.id = 3;
            sleep.startAt = at(7, 0);
            sleep.endAt = at(8, 0);
        }
    }
}
