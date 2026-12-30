package com.babycare.app.domain;

import java.util.ArrayList;
import java.util.List;

/** Pure trend datasets. Counts and durations are facts, never scores or diagnoses. */
public final class TrendData {
    private TrendData() {}

    /** What a bar chart shows: one row per day, aligned to the range's real dates. */
    public enum Metric {
        SLEEP_MS, FEED_COUNT, FEED_ML, DIAPER_URINE, DIAPER_STOOL
    }

    public static final class DayPoint {
        public long dayStart;
        public DailySummary summary;
    }

    public static final class DailySleepEvent {
        public long from;
        public long to;
        public boolean ongoing;
    }

    public static final class DayTimeline {
        public long dayStart;
        public long dayEnd;
        public long now;
        public final List<DailySleepEvent> sleeps = new ArrayList<>();
        public final List<TimelineItem> items = new ArrayList<>();
    }

    public static final class GrowthPoint {
        public long measuredAt;
        public Integer heightMm;
        public Integer weightG;

        public GrowthPoint(Integer heightMm, Integer weightG, long measuredAt) {
            this.heightMm = heightMm;
            this.weightG = weightG;
            this.measuredAt = measuredAt;
        }
    }
}
