package com.babycare.app.model;

/** One height/weight measurement. Either value may be absent, but never both. */
public final class GrowthRecord {
    public long id;
    public long measuredAt;
    /** Millimetres, displayed as centimetres with at most one decimal place. */
    public Integer heightMm;
    /** Grams; the UI accepts and displays jin (1 jin = 500 grams) with up to two decimals. */
    public Integer weightG;
    public long createdAt;
    public long updatedAt;

    public GrowthRecord copy() {
        GrowthRecord out = new GrowthRecord();
        out.id = id;
        out.measuredAt = measuredAt;
        out.heightMm = heightMm;
        out.weightG = weightG;
        out.createdAt = createdAt;
        out.updatedAt = updatedAt;
        return out;
    }
}
