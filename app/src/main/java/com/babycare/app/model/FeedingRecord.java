package com.babycare.app.model;

/** One feeding event. {@code amountMl} and {@code durationMin} are optional. */
public final class FeedingRecord {
    public static final String METHOD_DIRECT = "direct";
    public static final String METHOD_BOTTLE = "bottle";

    public long id;
    public long occurredAt;
    public String method = METHOD_BOTTLE;
    public Integer amountMl;
    public Integer durationMin;
    public long createdAt;
    public long updatedAt;

    public boolean isDirect() {
        return METHOD_DIRECT.equals(method);
    }

    public FeedingRecord copy() {
        FeedingRecord out = new FeedingRecord();
        out.id = id;
        out.occurredAt = occurredAt;
        out.method = method;
        out.amountMl = amountMl;
        out.durationMin = durationMin;
        out.createdAt = createdAt;
        out.updatedAt = updatedAt;
        return out;
    }
}

