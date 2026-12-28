package com.babycare.app.domain;

/** Derived totals for one local calendar day. Nothing here is persisted. */
public final class DailySummary {
    public final Feeding feeding = new Feeding();
    public final Diaper diaper = new Diaper();
    public final Sleep sleep = new Sleep();

    public static final class Feeding {
        public int totalCount;
        public int bottleCount;
        public int directCount;
        public int measuredCount;
        public int unmeasuredCount;
        public int measuredMl;
        public int directUnmeasured;
        public int bottleUnmeasured;
    }

    public static final class Diaper {
        public int urineCount;
        public int stoolCount;
        /** Index 0 means recorded but no amount level; 1/2/3 mean small/medium/large. */
        public final int[] urineLevels = new int[4];
        public final int[] stoolLevels = new int[4];
        /** Index 0 is unrecorded; 1..StoolColors.count() follow StoolColors.index order. */
        public final int[] stoolColorCounts = new int[StoolColors.count() + 1];
    }

    public static final class Sleep {
        public long totalMs;
        public long carriedInMs;
        public long ongoingMs;
    }
}
