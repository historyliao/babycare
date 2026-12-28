package com.babycare.app.model;

/** One diaper event; urine and stool can both be present. Level null means "not recorded". */
public final class DiaperRecord {
    public static final int LEVEL_SMALL = 1;
    public static final int LEVEL_MEDIUM = 2;
    public static final int LEVEL_LARGE = 3;

    public long id;
    public long occurredAt;
    public boolean hasUrine;
    public Integer urineLevel;
    public boolean hasStool;
    public Integer stoolLevel;
    /** One of the StoolColors codes, or null when the colour was not recorded. */
    public String stoolColor;
    public long createdAt;
    public long updatedAt;

    public DiaperRecord copy() {
        DiaperRecord out = new DiaperRecord();
        out.id = id;
        out.occurredAt = occurredAt;
        out.hasUrine = hasUrine;
        out.urineLevel = urineLevel;
        out.hasStool = hasStool;
        out.stoolLevel = stoolLevel;
        out.stoolColor = stoolColor;
        out.createdAt = createdAt;
        out.updatedAt = updatedAt;
        return out;
    }
}
