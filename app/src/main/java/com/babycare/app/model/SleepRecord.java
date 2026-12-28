package com.babycare.app.model;

/** A sleep interval. A null {@code endAt} is the single ongoing sleep. */
public final class SleepRecord {
    public long id;
    public long startAt;
    public Long endAt;
    public long createdAt;
    public long updatedAt;

    public boolean isOngoing() {
        return endAt == null;
    }

    public SleepRecord copy() {
        SleepRecord out = new SleepRecord();
        out.id = id;
        out.startAt = startAt;
        out.endAt = endAt;
        out.createdAt = createdAt;
        out.updatedAt = updatedAt;
        return out;
    }
}

