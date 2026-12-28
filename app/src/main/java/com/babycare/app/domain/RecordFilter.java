package com.babycare.app.domain;

import java.util.ArrayList;
import java.util.List;

/** The four list filter columns. Filtering never changes the daily summary. */
public enum RecordFilter {
    ALL,
    FEEDING,
    DIAPER,
    SLEEP;

    public boolean accepts(int timelineType) {
        if (this == ALL) return true;
        if (this == FEEDING) return timelineType == TimelineItem.TYPE_FEEDING;
        if (this == DIAPER) return timelineType == TimelineItem.TYPE_DIAPER;
        return timelineType == TimelineItem.TYPE_SLEEP;
    }

    /** Returns a new list, preserving the source's chronological order. */
    public List<TimelineItem> apply(List<TimelineItem> source) {
        List<TimelineItem> result = new ArrayList<>();
        if (source == null) return result;
        for (TimelineItem item : source) {
            if (item != null && accepts(item.type)) result.add(item);
        }
        return result;
    }

    public static RecordFilter fromName(String savedName) {
        if (savedName != null) {
            for (RecordFilter value : values()) {
                if (value.name().equals(savedName)) return value;
            }
        }
        return ALL;
    }

    /** Row counts for every column, indexed by {@link #ordinal()}. */
    public static int[] counts(List<TimelineItem> items) {
        int[] result = new int[values().length];
        if (items == null) return result;
        for (TimelineItem item : items) {
            if (item == null) continue;
            result[ALL.ordinal()]++;
            if (item.type == TimelineItem.TYPE_FEEDING) result[FEEDING.ordinal()]++;
            else if (item.type == TimelineItem.TYPE_DIAPER) result[DIAPER.ordinal()]++;
            else if (item.type == TimelineItem.TYPE_SLEEP) result[SLEEP.ordinal()]++;
        }
        return result;
    }
}
