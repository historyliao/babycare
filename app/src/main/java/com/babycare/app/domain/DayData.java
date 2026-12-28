package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import java.util.List;

/** Everything needed to draw one day, loaded together from one database snapshot. */
public final class DayData {
    public final long dayStart;
    public final long dayEnd;
    public final long now;
    public final List<FeedingRecord> feedings;
    public final List<DiaperRecord> diapers;
    public final List<SleepRecord> sleeps;
    public final SleepRecord activeSleep;
    public final DailySummary summary;

    public DayData(long dayStart, long dayEnd, long now,
                   List<FeedingRecord> feedings,
                   List<DiaperRecord> diapers,
                   List<SleepRecord> sleeps,
                   SleepRecord activeSleep) {
        this.dayStart = dayStart;
        this.dayEnd = dayEnd;
        this.now = now;
        this.feedings = feedings;
        this.diapers = diapers;
        this.sleeps = sleeps;
        this.activeSleep = activeSleep;
        this.summary = DailyAggregator.aggregate(dayStart, dayEnd, now, feedings, diapers, sleeps);
    }
}

