package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.GrowthRecord;
import com.babycare.app.model.SleepRecord;

import java.util.ArrayList;
import java.util.List;

/** Complete, versioned backup content. */
public final class BackupData {
    public boolean nightMode;
    public final List<FeedingRecord> feedings = new ArrayList<>();
    public final List<DiaperRecord> diapers = new ArrayList<>();
    public final List<SleepRecord> sleeps = new ArrayList<>();
    public final List<GrowthRecord> growth = new ArrayList<>();

    public int totalRecords() {
        return feedings.size() + diapers.size() + sleeps.size() + growth.size();
    }
}
