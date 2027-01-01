package com.babycare.app.domain;

import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import org.junit.Test;

import static org.junit.Assert.*;
import static com.babycare.app.domain.ReminderRule.Kind.FEEDING;
import static com.babycare.app.domain.ReminderRule.Kind.BEDTIME;
import static com.babycare.app.domain.ReminderRule.Kind.WAKE;

public class ReminderPlannerTest {
    private static final long M = 60_000L;
    private static long fixedNow() { return ReminderPlanner.clock(ReminderPlanner.parseDate("2026-12-30"), 14 * 60); }

    @Test public void civilDateRoundTripsLeapYears() {
        for (String date : new String[]{"2000-02-29", "2024-02-29", "2026-12-31", "2100-03-01"}) {
            assertEquals(date, ReminderPlanner.date(ReminderPlanner.parseDate(date)));
        }
        for (String bad : new String[]{"2026-02-29", "2026-13-01", "2026-02-31", "0030-02-00"}) {
            assertFalse(bad, ReminderPlanner.validDateString(bad));
        }
        assertEquals(3, ReminderPlanner.weekday(ReminderPlanner.parseDate("2026-12-30")));
    }

    @Test public void fixedTodayOrTomorrowAtExactMinuteWithoutSeconds() {
        ReminderRule r = ReminderRule.initial(BEDTIME);
        r.enabled = true; r.hour = 14; r.minute = 30;
        ReminderPlanner.Occurrence actual = ReminderPlanner.plan(r, new RecentState(), fixedNow());
        assertEquals(fixedNow() + 30 * M, actual.at);
        r.hour = 14;
        assertEquals(fixedNow() + 24 * 60 * M, ReminderPlanner.plan(r, new RecentState(), fixedNow()).at);
        r.hour = 14; r.minute = 31;
        assertEquals(fixedNow() + 31 * M, ReminderPlanner.plan(r, new RecentState(), fixedNow() - 59_000L).at);
        r.hour = 9; r.minute = 0;
        r.days = 1 << 3;
        assertEquals(fixedNow() + 6 * 24 * 60 * M + 19 * 60 * M, ReminderPlanner.plan(r, new RecentState(), fixedNow()).at);
    }

    @Test public void clockReminderNeverFollowsFeedingFacts() {
        ReminderRule r = ReminderRule.initial(FEEDING); r.enabled = true; r.setFixedTime(15 * 60);
        RecentState state = feeding(fixedNow() - 5 * M, 8);
        assertEquals(fixedNow() + 60 * M, ReminderPlanner.plan(r, state, fixedNow()).at);
        assertEquals(fixedNow() + 60 * M, ReminderPlanner.plan(r, new RecentState(), fixedNow()).at);
    }

    @Test public void intervalUsesFeedingAnchorAndMarksQuiet() {
        ReminderRule r = ReminderRule.initial(FEEDING); r.enabled = true; r.quiet = true;
        r.quietStart = 20 * 60; r.quietEnd = 8 * 60;
        long anchor = fixedNow() - 3 * 60 * M;
        RecentState state = feeding(anchor, 7);
        ReminderPlanner.Occurrence o = ReminderPlanner.plan(r, state, fixedNow());
        assertEquals(anchor + 3 * 60 * M, o.dueAt);
        assertEquals(o.dueAt, o.at);
        assertTrue(o.quiet);
        state = feeding(fixedNow() + 12 * 60 * M, 20);
        o = ReminderPlanner.plan(r, state, fixedNow());
        assertEquals(fixedNow() + 23 * 60 * M, o.dueAt);
        assertEquals(ReminderPlanner.clock(ReminderPlanner.day(fixedNow()) + 24 * 60 * M, 8 * 60), o.at);
    }

    @Test public void intervalRejectsFutureAnchorsAndSleepingState() {
        ReminderRule r = ReminderRule.initial(WAKE); r.enabled = true; r.intervalMs = 5 * 60 * M;
        RecentState state = new RecentState(); state.lastWakeAt = fixedNow() - 20 * M;
        assertEquals(fixedNow() + 5 * 60 * M, ReminderPlanner.plan(r, state, fixedNow()).at);
        state.activeSleep = new SleepRecord();
        assertNull(ReminderPlanner.plan(r, state, fixedNow()));
        state.activeSleep = null; state.lastWakeAt = fixedNow() + 1; assertNull(ReminderPlanner.plan(r, state, fixedNow()));
        state = feeding(fixedNow() - 60 * M, 1); r.kind = FEEDING;
        r.intervalMs = 60 * M;
        assertEquals(fixedNow(), ReminderPlanner.plan(r, state, fixedNow()).at);
        assertNull(ReminderPlanner.plan(r, new RecentState(), fixedNow()));
    }

    @Test public void quietBoundariesBothSameDayAndOvernight() {
        ReminderRule r = ReminderRule.initial(BEDTIME); r.quiet = true;
        r.quietStart = 22 * 60; r.quietEnd = 7 * 60;
        assertTrue(ReminderPlanner.quietAt(r, ReminderPlanner.clock(ReminderPlanner.day(fixedNow()), 22 * 60)));
        assertTrue(ReminderPlanner.quietAt(r, ReminderPlanner.clock(ReminderPlanner.day(fixedNow()), 6 * 60 + 59)));
        long day = ReminderPlanner.day(fixedNow());
        long wake = ReminderPlanner.clock(day + 24 * 60 * M, 7 * 60);
        assertEquals(wake, ReminderPlanner.quietUntil(r, ReminderPlanner.clock(day, 23 * 60)));
        assertFalse(ReminderPlanner.quietAt(r, wake));
        r.quietStart = 11 * 60; r.quietEnd = 13 * 60;
        assertEquals(ReminderPlanner.clock(day, 13 * 60), ReminderPlanner.quietUntil(r, ReminderPlanner.clock(day, 12 * 60)));
        r.quietStart = r.quietEnd = 60;
        assertFalse(ReminderPlanner.quietAt(r, ReminderPlanner.clock(day, 60)));
    }

    @Test public void fixedInQuietMovesToAllowedTimeAndOneOffExpires() {
        ReminderRule r = ReminderRule.initial(BEDTIME); r.enabled = true; r.hour = 23; r.minute = 0;
        r.quiet = true; r.quietStart = 22 * 60; r.quietEnd = 7 * 60;
        ReminderPlanner.Occurrence o = ReminderPlanner.plan(r, null, fixedNow());
        long due = ReminderPlanner.clock(ReminderPlanner.day(fixedNow()), 23 * 60);
        assertEquals(due, o.dueAt); assertEquals(due + 8 * 60 * M, o.at); assertTrue(o.quiet);
        r = ReminderRule.initial(WAKE); r.enabled = true; r.hour = 10; r.minute = 0; r.date = "2026-12-31";
        o = ReminderPlanner.plan(r, null, fixedNow()); assertEquals(ReminderPlanner.clock(ReminderPlanner.parseDate("2026-12-31"), 10 * 60), o.at);
        assertNull(ReminderPlanner.plan(r, null, o.at + M));
    }

    @Test public void lateExistingAnchorIsClearedUntilNextRecord() {
        ReminderRule r = ReminderRule.initial(FEEDING); r.enabled = true; r.intervalMs = 3 * 60 * M;
        RecentState state = feeding(fixedNow() - 8 * 60 * M, 2);
        assertNull(ReminderPlanner.plan(r, state, fixedNow()));
    }

    private static RecentState feeding(long at, long id) {
        RecentState state = new RecentState();
        FeedingRecord f = new FeedingRecord(); f.id = id; f.occurredAt = at;
        state.lastFeeding = f;
        return state;
    }
}
