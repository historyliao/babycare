package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.GrowthRecord;
import com.babycare.app.model.SleepRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Builds daily aligned bar data, single-day time bars and own-growth points. */
public final class TrendBuilder {
    private TrendBuilder() {}

    /** Every real day in the range is present, including days with no records. */
    public static List<TrendData.DayPoint> buildDays(TimeRange range, long now,
                                                     List<FeedingRecord> feedings,
                                                     List<DiaperRecord> diapers,
                                                     List<SleepRecord> sleeps) {
        if (range == null) return new ArrayList<>();
        long[] days = range.days();
        List<TrendData.DayPoint> out = new ArrayList<>(days.length);
        for (long day : days) {
            TrendData.DayPoint point = new TrendData.DayPoint();
            point.dayStart = day;
            point.summary = DailyAggregator.aggregate(day, TimeUtils.nextDay(day), now,
                    feedings, diapers, sleeps);
            out.add(point);
        }
        return out;
    }

    /** Minutes covered by each day's sleep interval; ongoing sleep stops at the current time. */
    public static long sleepMinutes(TrendData.DayPoint point) {
        if (point == null || point.summary == null) return 0L;
        return point.summary.sleep.totalMs / TimeUtils.MINUTE_MS;
    }

    public static long value(TrendData.DayPoint point, TrendData.Metric metric) {
        if (point == null || point.summary == null) return 0L;
        DailySummary s = point.summary;
        if (metric == TrendData.Metric.SLEEP_MS) return s.sleep.totalMs;
        if (metric == TrendData.Metric.FEED_COUNT) return s.feeding.totalCount;
        if (metric == TrendData.Metric.FEED_ML) return s.feeding.measuredMl;
        if (metric == TrendData.Metric.DIAPER_URINE) return s.diaper.urineCount;
        if (metric == TrendData.Metric.DIAPER_STOOL) return s.diaper.stoolCount;
        return 0L;
    }

    public static long max(List<TrendData.DayPoint> days, TrendData.Metric metric) {
        long max = 0L;
        if (days == null) return max;
        for (TrendData.DayPoint p : days) max = Math.max(max, value(p, metric));
        return max;
    }

    /** Totals and averages over recorded days; zero-days do not silently inflate averages. */
    public static Summary summarize(List<TrendData.DayPoint> days, TrendData.Metric metric) {
        Summary out = new Summary();
        if (days == null) return out;
        out.dayCount = days.size();
        for (TrendData.DayPoint p : days) {
            long v = value(p, metric);
            out.total += v;
            if (v > 0) {
                out.recordedDays++;
                out.max = Math.max(out.max, v);
                out.min = out.min == 0 ? v : Math.min(out.min, v);
            }
        }
        out.average = out.recordedDays == 0 ? 0 : out.total / out.recordedDays;
        return out;
    }

    /** Rows for one calendar day: clipped sleep intervals plus feeding and diaper events. */
    public static TrendData.DayTimeline buildDayTimeline(long dayStart, long now,
                                                          List<FeedingRecord> feedings,
                                                          List<DiaperRecord> diapers,
                                                          List<SleepRecord> sleeps) {
        TrendData.DayTimeline out = new TrendData.DayTimeline();
        out.dayStart = dayStart;
        out.dayEnd = TimeUtils.nextDay(dayStart);
        out.now = now;
        long cutoff = Math.min(now, out.dayEnd);
        if (sleeps != null) {
            for (SleepRecord s : sleeps) {
                long end = s.endAt == null ? now : s.endAt;
                long from = Math.max(s.startAt, dayStart);
                long to = Math.min(end, cutoff);
                if (to <= from) continue;
                TrendData.DailySleepEvent event = new TrendData.DailySleepEvent();
                event.from = from;
                event.to = to;
                event.ongoing = s.endAt == null;
                out.sleeps.add(event);
            }
        }
        Collections.sort(out.sleeps, new Comparator<TrendData.DailySleepEvent>() {
            @Override
            public int compare(TrendData.DailySleepEvent a, TrendData.DailySleepEvent b) {
                return Long.compare(a.from, b.from);
            }
        });
        if (feedings != null) {
            for (FeedingRecord f : feedings) {
                if (f.occurredAt >= dayStart && f.occurredAt < out.dayEnd && f.occurredAt <= now) {
                    out.items.add(TimelineItem.feeding(f));
                }
            }
        }
        if (diapers != null) {
            for (DiaperRecord d : diapers) {
                if (d.occurredAt >= dayStart && d.occurredAt < out.dayEnd && d.occurredAt <= cutoff) {
                    out.items.add(TimelineItem.diaper(d));
                }
            }
        }
        Collections.sort(out.items, new Comparator<TimelineItem>() {
            @Override
            public int compare(TimelineItem a, TimelineItem b) {
                return Long.compare(a.sortAt, b.sortAt);
            }
        });
        return out;
    }

    /** Growth points for one metric, ascending by real measurement time; blanks are omitted. */
    public static List<TrendData.GrowthPoint> growthPoints(List<GrowthRecord> records,
                                                            boolean height) {
        List<TrendData.GrowthPoint> out = new ArrayList<>();
        if (records == null) return out;
        for (GrowthRecord g : records) {
            Integer value = height ? g.heightMm : g.weightG;
            if (value != null) {
                out.add(new TrendData.GrowthPoint(height ? value : null, height ? null : value,
                        g.measuredAt));
            }
        }
        Collections.sort(out, new Comparator<TrendData.GrowthPoint>() {
            @Override
            public int compare(TrendData.GrowthPoint a, TrendData.GrowthPoint b) {
                return Long.compare(a.measuredAt, b.measuredAt);
            }
        });
        return out;
    }

    public static final class Summary {
        public int dayCount;
        public int recordedDays;
        public long total;
        public long average;
        public long min;
        public long max;
    }
}

