package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import java.util.List;

/** Pure calculation of the daily totals. Kept independent from Android for unit tests. */
public final class DailyAggregator {
    private DailyAggregator() {}

    public static DailySummary aggregate(long dayStart, long dayEnd, long now,
                                         List<FeedingRecord> feedings,
                                         List<DiaperRecord> diapers,
                                         List<SleepRecord> sleeps) {
        DailySummary out = new DailySummary();
        if (dayEnd <= dayStart) return out;
        long cutoff = Math.min(dayEnd, now);

        if (feedings != null) {
            for (FeedingRecord f : feedings) {
                if (f.occurredAt < dayStart || f.occurredAt >= dayEnd || f.occurredAt > cutoff) continue;
                out.feeding.totalCount++;
                boolean bottle = FeedingRecord.METHOD_BOTTLE.equals(f.method);
                if (bottle) out.feeding.bottleCount++; else out.feeding.directCount++;
                if (f.amountMl != null) {
                    out.feeding.measuredCount++;
                    out.feeding.measuredMl += f.amountMl;
                } else {
                    out.feeding.unmeasuredCount++;
                    if (bottle) out.feeding.bottleUnmeasured++; else out.feeding.directUnmeasured++;
                }
            }
        }

        if (diapers != null) {
            for (DiaperRecord d : diapers) {
                if (d.occurredAt < dayStart || d.occurredAt >= dayEnd || d.occurredAt > cutoff) continue;
                if (d.hasUrine) {
                    out.diaper.urineCount++;
                    out.diaper.urineLevels[levelIndex(d.urineLevel)]++;
                }
                if (d.hasStool) {
                    out.diaper.stoolCount++;
                    out.diaper.stoolLevels[levelIndex(d.stoolLevel)]++;
                    out.diaper.stoolColorCounts[StoolColors.indexOf(d.stoolColor)]++;
                }
            }
        }

        if (sleeps != null) {
            for (SleepRecord s : sleeps) {
                long end = s.endAt == null ? now : s.endAt;
                long from = Math.max(s.startAt, dayStart);
                long to = Math.min(end, Math.min(dayEnd, now));
                if (to <= from) continue;
                long duration = to - from;
                out.sleep.totalMs += duration;
                if (s.startAt < dayStart) out.sleep.carriedInMs += duration;
                if (s.endAt == null) out.sleep.ongoingMs += duration;
            }
        }
        return out;
    }

    private static int levelIndex(Integer level) {
        if (level == null) return 0;
        int value = level;
        return value >= 1 && value <= 3 ? value : 0;
    }
}
