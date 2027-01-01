package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

/** Last-known facts across all history for the compact "recent" strip. */
public final class RecentState {
    public FeedingRecord lastFeeding;
    public DiaperRecord lastDiaper;
    public SleepRecord activeSleep;
    /** End time of the most recently completed sleep, if any. */
    public Long lastWakeAt;
    /** Set only for a dedicated wake observation, without an invented sleep interval. */
    public boolean wakeIsObservation;
    /** Most recent credible awake fact (lasting reminders); excludes running sleep. */
    public Long lastAwakeAt;

    public boolean hasAnyRecords() {
        return lastFeeding != null || lastDiaper != null
                || activeSleep != null || lastWakeAt != null;
    }
}

