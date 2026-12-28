package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Builds the day's visual rows, clipping sleep to the day while preserving its source record. */
public final class TimelineBuilder {
    private TimelineBuilder() {}

    public static List<TimelineItem> build(DayData data, boolean includeOngoingSleep) {
        List<TimelineItem> items = new ArrayList<>();
        for (FeedingRecord f : data.feedings) {
            if (inDay(f.occurredAt, data)) items.add(TimelineItem.feeding(f));
        }
        for (DiaperRecord d : data.diapers) {
            if (inDay(d.occurredAt, data)) items.add(TimelineItem.diaper(d));
        }
        for (SleepRecord s : data.sleeps) {
            boolean ongoing = s.endAt == null;
            if (ongoing && !includeOngoingSleep) continue;
            long end = ongoing ? data.now : s.endAt;
            long from = Math.max(s.startAt, data.dayStart);
            long to = Math.min(end, Math.min(data.dayEnd, data.now));
            if (to > from) items.add(TimelineItem.sleep(s, from, to, ongoing));
        }
        Collections.sort(items, new Comparator<TimelineItem>() {
            @Override
            public int compare(TimelineItem a, TimelineItem b) {
                int byTime = Long.compare(b.sortAt, a.sortAt);
                if (byTime != 0) return byTime;
                int byType = Integer.compare(a.type, b.type);
                if (byType != 0) return byType;
                return Long.compare(b.id, a.id);
            }
        });
        return items;
    }

    private static boolean inDay(long time, DayData data) {
        return time >= data.dayStart && time < data.dayEnd && time <= data.now;
    }
}

