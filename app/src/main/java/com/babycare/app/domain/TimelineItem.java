package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

public final class TimelineItem {
    public static final int TYPE_FEEDING = 1;
    public static final int TYPE_DIAPER = 2;
    public static final int TYPE_SLEEP = 3;

    public final int type;
    public final long id;
    public final long sortAt;
    public final long displayStart;
    public final long displayEnd;
    public final boolean ongoing;
    public final FeedingRecord feeding;
    public final DiaperRecord diaper;
    public final SleepRecord sleep;

    private TimelineItem(int type, long id, long sortAt, long displayStart, long displayEnd,
                         boolean ongoing, FeedingRecord feeding, DiaperRecord diaper, SleepRecord sleep) {
        this.type = type;
        this.id = id;
        this.sortAt = sortAt;
        this.displayStart = displayStart;
        this.displayEnd = displayEnd;
        this.ongoing = ongoing;
        this.feeding = feeding;
        this.diaper = diaper;
        this.sleep = sleep;
    }

    static TimelineItem feeding(FeedingRecord f) {
        return new TimelineItem(TYPE_FEEDING, f.id, f.occurredAt, f.occurredAt, f.occurredAt,
                false, f, null, null);
    }

    static TimelineItem diaper(DiaperRecord d) {
        return new TimelineItem(TYPE_DIAPER, d.id, d.occurredAt, d.occurredAt, d.occurredAt,
                false, null, d, null);
    }

    static TimelineItem sleep(SleepRecord s, long from, long to, boolean ongoing) {
        return new TimelineItem(TYPE_SLEEP, s.id, from, from, to, ongoing,
                null, null, s);
    }
}

