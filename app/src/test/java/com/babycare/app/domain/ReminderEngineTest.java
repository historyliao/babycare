package com.babycare.app.domain;

import com.babycare.app.model.FeedingRecord;
import org.json.JSONException;
import org.junit.Test;

import java.util.Map;

import static com.babycare.app.domain.ReminderRule.Kind.FEEDING;
import static com.babycare.app.domain.ReminderRule.Kind.BEDTIME;
import static com.babycare.app.domain.ReminderRule.Kind.WAKE;
import static com.babycare.app.domain.ReminderEngine.Action;
import static org.junit.Assert.*;

public class ReminderEngineTest {
    private static final long M = 60_000L;
    private static final long NOW = 1798610400000L; // 2026-12-30 14:00 UTC+8

    private static RecentState feed(long at, long id) {
        FeedingRecord f = new FeedingRecord(); f.id = id; f.occurredAt = at;
        RecentState s = new RecentState(); s.lastFeeding = f; return s;
    }

    private static ReminderRule feedAfter(long intervalMs) {
        ReminderRule r = ReminderRule.initial(FEEDING); r.enabled = true; r.intervalMs = intervalMs;
        return r;
    }

    @Test public void savedRuleRoundTripKeepsAllFields() throws JSONException {
        ReminderRule r = ReminderRule.initial(BEDTIME); r.enabled = true; r.hour = 21; r.minute = 25;
        r.days = 1 << 3 | 1 << 6; r.quiet = true; r.quietStart = 60; r.quietEnd = 420; r.customLabel = "早点睡";
        ReminderEngine e = new ReminderEngine(); e.put(r);
        ReminderEngine restored = ReminderStoreCodec.decode(ReminderStoreCodec.encode(e));
        assertEquals(r.toJson().toString(), restored.get(BEDTIME).toJson().toString());
        assertEquals(72, restored.all().get(0).days);
        assertEquals(25, restored.get(BEDTIME).minute);
    }

    @Test public void validOnlyMatchingKindAndRange() {
        ReminderRule r = ReminderRule.initial(BEDTIME);
        r.mode = ReminderRule.Mode.INTERVAL; r.intervalMs = 60 * M;
        assertFalse(r.valid());
        r = ReminderRule.initial(FEEDING); r.enabled = true; r.intervalMs = 0;
        r.intervalMs = 30_000; assertFalse(r.valid());
        r.intervalMs = 30 * M; assertTrue(r.valid());
    }

    @Test public void feedIntervalOnlyDeliversOnceAndNotAfterRecordChanges() {
        ReminderEngine e = new ReminderEngine(); e.put(feedAfter(60 * M));
        RecentState a = feed(NOW, 4);
        assertNull(e.reconcile(FEEDING, Action.REFRESH, a, NOW));
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, a, NOW + 60 * M));
        assertNull(e.reconcile(FEEDING, Action.FIRE, a, NOW + 61 * M));
        assertNull(e.reconcile(FEEDING, Action.REFRESH, a, NOW + 62 * M));
        RecentState b = feed(NOW + 62 * M, 5);
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, b, NOW + 122 * M));
        assertNotNull(e.reconcile(FEEDING, Action.REFRESH, a, NOW + 122 * M));
    }

    @Test public void intervalSnoozeOnceAndNewAnchorSuppressesDelay() {
        ReminderEngine e = new ReminderEngine(); e.put(feedAfter(60 * M));
        RecentState a = feed(NOW, 1);
        e.reconcile(FEEDING, Action.REFRESH, a, NOW);
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, a, NOW + 60 * M));
        e.reconcile(FEEDING, Action.SNOOZE, a, NOW + 60 * M);
        assertEquals(NOW + 80 * M, e.preview(FEEDING, a, NOW + 60 * M).at);
        assertNull(e.reconcile(FEEDING, Action.FIRE, a, NOW + 79 * M));
        RecentState b = feed(NOW + 65 * M, 2);
        assertNull(e.reconcile(FEEDING, Action.FIRE, b, NOW + 80 * M));
        assertEquals(NOW + 125 * M, e.preview(FEEDING, b, NOW + 80 * M).at);
        assertNull(e.reconcile(FEEDING, Action.FIRE, b, NOW + 125 * M - M));
    }

    @Test public void snoozeDoesNotOpenNightQuietTime() {
        ReminderEngine e = new ReminderEngine();
        ReminderRule r = feedAfter(60 * M); r.quiet = true; r.quietStart = 21 * 60 + 55; r.quietEnd = 7 * 60;
        e.put(r);
        RecentState facts = feed(NOW, 2);
        long due = NOW + 60 * M; // 15:00, quiet is 21:55
        e.reconcile(FEEDING, Action.REFRESH, facts, NOW);
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, facts, due));
        e.reconcile(FEEDING, Action.SNOOZE, facts, due);
        assertEquals(due + ReminderPlanner.DELAY_MS, e.preview(FEEDING, facts, due).at);
        // A new quiet preset must not move a specific already chosen snooze.
        r.quietStart = 14 * 60; r.quietEnd = 17 * 60; e.put(r);
        // These tests also document that editing quiet preserves a snooze at fixed instant.
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, facts, due + ReminderPlanner.DELAY_MS));
        assertNull(e.preview(FEEDING, facts, due + ReminderPlanner.DELAY_MS + 5 * M));
    }

    @Test public void clockSnoozeOneShotThenDailyRepeatsOnNextDayNotOldTime() {
        ReminderEngine e = new ReminderEngine();
        ReminderRule r = ReminderRule.initial(FEEDING); r.enabled = true; r.hour = 15; r.minute = 0; e.put(r);
        RecentState f = feed(NOW, 3);
        assertNull(e.reconcile(FEEDING, Action.FIRE, f, NOW + 60 * M - M));
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, f, NOW + 60 * M));
        assertEquals(NOW + 60 * M + 24 * 60 * M, e.preview(FEEDING, f, NOW + 60 * M).at);
        assertNull(e.reconcile(FEEDING, Action.FIRE, f, NOW + 70 * M));
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, f, NOW + 60 * M + 24 * 60 * M));
    }

    @Test public void oneOffWakeAfterLastDeliveryDoesNotReplayNextDay() {
        ReminderEngine e = new ReminderEngine(); ReminderRule r = ReminderRule.initial(WAKE); r.enabled = true;
        r.hour = 15; r.minute = 0; r.date = "2026-12-30"; e.put(r);
        assertNotNull(e.reconcile(WAKE, Action.FIRE, null, NOW + 60 * M));
        assertNull(e.reconcile(WAKE, Action.FIRE, null, NOW + 60 * M + 24 * 60 * M));
        assertNull(e.preview(WAKE, null, NOW + 60 * M));
    }

    @Test public void quietIntervalDeferredToWakeThenOnce() {
        ReminderEngine e = new ReminderEngine(); ReminderRule r = feedAfter(60 * M);
        r.quiet = true; r.quietStart = 22 * 60; r.quietEnd = 7 * 60; e.put(r);
        RecentState f = feed(NOW + 12 * 60 * M, 7); // feeds 02:00 despite quiet window
        long due = NOW + 13 * 60 * M;
        e.reconcile(FEEDING, Action.REFRESH, f, NOW);
        long wake = ReminderPlanner.clock(ReminderPlanner.day(NOW) + 24 * 60 * M, 7 * 60);
        assertNull(e.reconcile(FEEDING, Action.FIRE, f, due));
        ReminderPlanner.Occurrence actual = e.reconcile(FEEDING, Action.FIRE, f, wake);
        assertNotNull(actual); assertEquals(due, actual.dueAt); assertEquals(wake, actual.at);
        assertNull(e.reconcile(FEEDING, Action.FIRE, f, wake + M));
    }

    @Test public void disablingClearsGestureAndCancelsIdleRecurrence() {
        ReminderEngine e = new ReminderEngine(); e.put(feedAfter(60 * M));
        RecentState a = feed(NOW, 2); e.reconcile(FEEDING, Action.REFRESH, a, NOW);
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, a, NOW + 60 * M));
        e.reconcile(FEEDING, Action.SNOOZE, a, NOW + 60 * M);
        assertNotNull(e.issuedOf(FEEDING));
        ReminderRule disabled = feedAfter(60 * M); disabled.enabled = false; e.put(disabled);
        assertNull(e.issuedOf(FEEDING));
        assertNull(e.reconcile(FEEDING, Action.FIRE, a, NOW + 70 * M));
    }

    @Test public void oldSnoozeIsInvalidatedWhenRuleModeChangesThenBack() throws JSONException {
        ReminderEngine e = new ReminderEngine(); ReminderRule c = ReminderRule.initial(FEEDING); c.enabled = true;
        c.hour = 15; c.minute = 0; e.put(c); e.reconcile(FEEDING, Action.REFRESH, null, NOW);
        assertNotNull(e.reconcile(FEEDING, Action.FIRE, null, NOW + 60 * M));
        e.reconcile(FEEDING, Action.SNOOZE, null, NOW + 60 * M);
        assertEquals(NOW + 60 * M + ReminderPlanner.DELAY_MS, e.preview(FEEDING, null, NOW + 60 * M).at);
        e.put(feedAfter(60 * M)); e.put(c);
        ReminderEngine roundtrip = ReminderStoreCodec.decode(ReminderStoreCodec.encode(e));
        assertNull(roundtrip.reconcile(FEEDING, Action.FIRE, null, NOW + 80 * M));
        assertNotNull(roundtrip.reconcile(FEEDING, Action.FIRE, null, NOW + 24 * 60 * M + 60 * M));
    }
}
