package com.babycare.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.babycare.app.domain.BackupData;
import com.babycare.app.domain.DayData;
import com.babycare.app.domain.GrowthUnits;
import com.babycare.app.domain.RecentState;
import com.babycare.app.domain.StoolColors;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.AwakeRecord;
import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.GrowthRecord;
import com.babycare.app.model.SleepRecord;

import java.util.ArrayList;
import java.util.List;

/** The only class that writes care records. Intended to be called through {@code Async}. */
public final class CareRepository {
    private static final long SLACK_MS = 60_000L;
    private static final long EARLIEST_TIME = 946684800000L;
    private final CareDatabase helper;
    private Runnable onChanged = () -> {};
    private long lastSleepId; // returned only after a committed sleep insert (all callers use one IO worker).

    public CareRepository(Context context) {
        helper = new CareDatabase(context);
    }

    /** Called only after the SQLite mutation has committed; listeners reschedule outside this transaction. */
    public void setOnChangedListener(Runnable listener) { onChanged = listener == null ? () -> {} : listener; }
    private void changed() { onChanged.run(); }

    // ---- Feedings ---------------------------------------------------------

    public long addFeeding(FeedingRecord f) throws DataException {
        long now = System.currentTimeMillis();
        validateFeeding(f, now);
        long id = helper.getWritableDatabase().insertOrThrow(CareDatabase.TABLE_FEEDING, null,
                feedingValues(f, now, false));
        changed();
        return id;
    }

    public void updateFeeding(FeedingRecord f) throws DataException {
        if (f.id <= 0) throw new DataException("吃奶记录不存在。");
        long now = System.currentTimeMillis();
        validateFeeding(f, now);
        int count = helper.getWritableDatabase().update(CareDatabase.TABLE_FEEDING,
                feedingValues(f, now, true), "id=?", args(f.id));
        if (count != 1) throw new DataException("这条吃奶记录已不存在。");
        changed();
    }

    public void deleteFeeding(long id) {
        helper.getWritableDatabase().delete(CareDatabase.TABLE_FEEDING, "id=?", args(id));
        changed();
    }

    private void validateFeeding(FeedingRecord f, long now) throws DataException {
        validateEventTime(f.occurredAt, now, "吃奶");
        if (!FeedingRecord.METHOD_DIRECT.equals(f.method) && !FeedingRecord.METHOD_BOTTLE.equals(f.method)) {
            throw new DataException("请选择亲喂或瓶喂。");
        }
        if (f.amountMl != null && (f.amountMl < 1 || f.amountMl > 2000)) {
            throw new DataException("奶量应在 1–2000 ml 之间，或留空表示未记录。");
        }
        if (f.durationMin != null && (f.durationMin < 1 || f.durationMin > 1440)) {
            throw new DataException("吃奶时长应在 1–1440 分钟之间，或留空。");
        }
    }

    private ContentValues feedingValues(FeedingRecord f, long now, boolean includeUpdatedOnly) {
        ContentValues v = new ContentValues();
        v.put("occurred_at", f.occurredAt);
        v.put("method", f.method);
        if (f.amountMl == null) v.putNull("amount_ml"); else v.put("amount_ml", f.amountMl);
        if (f.durationMin == null) v.putNull("duration_min"); else v.put("duration_min", f.durationMin);
        if (!includeUpdatedOnly) v.put("created_at", now);
        v.put("updated_at", now);
        return v;
    }

    // ---- Diapers ---------------------------------------------------------

    public long addDiaper(DiaperRecord d) throws DataException {
        long now = System.currentTimeMillis();
        validateDiaper(d, now);
        return helper.getWritableDatabase().insertOrThrow(CareDatabase.TABLE_DIAPER, null,
                diaperValues(d, now, false));
    }

    public void updateDiaper(DiaperRecord d) throws DataException {
        if (d.id <= 0) throw new DataException("尿布记录不存在。");
        long now = System.currentTimeMillis();
        validateDiaper(d, now);
        int count = helper.getWritableDatabase().update(CareDatabase.TABLE_DIAPER,
                diaperValues(d, now, true), "id=?", args(d.id));
        if (count != 1) throw new DataException("这条尿布记录已不存在。");
    }

    public void deleteDiaper(long id) {
        helper.getWritableDatabase().delete(CareDatabase.TABLE_DIAPER, "id=?", args(id));
    }

    private void validateDiaper(DiaperRecord d, long now) throws DataException {
        validateEventTime(d.occurredAt, now, "尿布");
        if (!d.hasUrine && !d.hasStool) throw new DataException("请至少勾选小便或大便。");
        if (d.urineLevel != null && (!d.hasUrine || d.urineLevel < 1 || d.urineLevel > 3)) {
            throw new DataException("小便量级无效，请重新选择。");
        }
        if (d.stoolLevel != null && (!d.hasStool || d.stoolLevel < 1 || d.stoolLevel > 3)) {
            throw new DataException("大便量级无效，请重新选择。");
        }
        if (d.stoolColor != null && (!d.hasStool || !StoolColors.isValid(d.stoolColor))) {
            throw new DataException("大便颜色无效，请重新选择。");
        }
    }

    private ContentValues diaperValues(DiaperRecord d, long now, boolean includeUpdatedOnly) {
        ContentValues v = new ContentValues();
        v.put("occurred_at", d.occurredAt);
        v.put("has_urine", d.hasUrine ? 1 : 0);
        if (d.urineLevel == null) v.putNull("urine_level"); else v.put("urine_level", d.urineLevel);
        v.put("has_stool", d.hasStool ? 1 : 0);
        if (d.stoolLevel == null) v.putNull("stool_level"); else v.put("stool_level", d.stoolLevel);
        if (d.stoolColor == null) v.putNull("stool_color"); else v.put("stool_color", d.stoolColor);
        if (!includeUpdatedOnly) v.put("created_at", now);
        v.put("updated_at", now);
        return v;
    }

    // ---- Sleep -----------------------------------------------------------

    public long addSleep(SleepRecord s) throws DataException {
        long now = System.currentTimeMillis();
        validateSleep(s, now);
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ensureNoSleepOverlap(db, s, 0L);
            ContentValues v = sleepValues(s, now, false);
            lastSleepId = db.insertOrThrow(CareDatabase.TABLE_SLEEP, null, v);
            db.setTransactionSuccessful();
        } catch (DataException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new DataException("睡眠记录保存失败。", e);
        } finally {
            db.endTransaction();
        }
        changed();
        return lastSleepId;
    }

    public void updateSleep(SleepRecord s) throws DataException {
        if (s.id <= 0) throw new DataException("睡眠记录不存在。");
        long now = System.currentTimeMillis();
        validateSleep(s, now);
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ensureNoSleepOverlap(db, s, s.id);
            int count = db.update(CareDatabase.TABLE_SLEEP, sleepValues(s, now, true),
                    "id=?", args(s.id));
            if (count != 1) throw new DataException("这条睡眠记录已不存在。");
            db.setTransactionSuccessful();
        } catch (DataException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new DataException("睡眠记录保存失败。", e);
        } finally {
            db.endTransaction();
        }
        changed();
    }

    public void deleteSleep(long id) {
        helper.getWritableDatabase().delete(CareDatabase.TABLE_SLEEP, "id=?", args(id));
        changed();
    }

    private void validateSleep(SleepRecord s, long now) throws DataException {
        validateEventTime(s.startAt, now, "入睡");
        if (s.endAt != null) {
            validateEventTime(s.endAt, now, "醒来");
            if (s.endAt <= s.startAt) throw new DataException("醒来时间必须晚于入睡时间。");
        }
    }

    private void ensureNoSleepOverlap(SQLiteDatabase db, SleepRecord s, long excludingId)
            throws DataException {
        long effectiveEnd = s.endAt == null ? Long.MAX_VALUE : s.endAt;
        Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM sleep WHERE id<>? AND start_at < ? AND (end_at IS NULL OR end_at > ?)",
                new String[]{String.valueOf(excludingId), String.valueOf(effectiveEnd),
                        String.valueOf(s.startAt)});
        try {
            if (c.moveToFirst() && c.getLong(0) > 0) {
                if (s.endAt == null) {
                    throw new DataException("已有一段进行中的睡眠，或这段时间与其他睡眠重叠。");
                }
                throw new DataException("这段时间与已有睡眠记录重叠，请先修改时间。");
            }
        } finally {
            c.close();
        }
    }

    private ContentValues sleepValues(SleepRecord s, long now, boolean includeUpdatedOnly) {
        ContentValues v = new ContentValues();
        v.put("start_at", s.startAt);
        if (s.endAt == null) v.putNull("end_at"); else v.put("end_at", s.endAt);
        if (!includeUpdatedOnly) v.put("created_at", now);
        v.put("updated_at", now);
        return v;
    }

    // ---- Growth measurements -------------------------------------------

    public long addGrowth(GrowthRecord g) throws DataException {
        long now = System.currentTimeMillis();
        validateGrowth(g, now);
        return helper.getWritableDatabase().insertOrThrow(CareDatabase.TABLE_GROWTH, null,
                growthValues(g, now, false));
    }

    public void updateGrowth(GrowthRecord g) throws DataException {
        if (g.id <= 0) throw new DataException("身高体重记录不存在。");
        long now = System.currentTimeMillis();
        validateGrowth(g, now);
        int count = helper.getWritableDatabase().update(CareDatabase.TABLE_GROWTH,
                growthValues(g, now, true), "id=?", args(g.id));
        if (count != 1) throw new DataException("这条身高体重记录已不存在。");
    }

    public void deleteGrowth(long id) {
        helper.getWritableDatabase().delete(CareDatabase.TABLE_GROWTH, "id=?", args(id));
    }

    private void validateGrowth(GrowthRecord g, long now) throws DataException {
        validateEventTime(g.measuredAt, now, "测量");
        if (g.heightMm == null && g.weightG == null) {
            throw new DataException("请至少填写身高或体重。");
        }
        if (g.heightMm != null
                && (g.heightMm < GrowthUnits.MIN_HEIGHT_MM || g.heightMm > GrowthUnits.MAX_HEIGHT_MM)) {
            throw new DataException(GrowthUnits.HEIGHT_RANGE_ERROR);
        }
        if (g.weightG != null
                && (g.weightG < GrowthUnits.MIN_WEIGHT_G || g.weightG > GrowthUnits.MAX_WEIGHT_G)) {
            throw new DataException(GrowthUnits.WEIGHT_RANGE_ERROR);
        }
    }

    private ContentValues growthValues(GrowthRecord g, long now, boolean includeUpdatedOnly) {
        ContentValues v = new ContentValues();
        v.put("measured_at", g.measuredAt);
        if (g.heightMm == null) v.putNull("height_mm"); else v.put("height_mm", g.heightMm);
        if (g.weightG == null) v.putNull("weight_g"); else v.put("weight_g", g.weightG);
        if (!includeUpdatedOnly) v.put("created_at", now);
        v.put("updated_at", now);
        return v;
    }

    private void validateEventTime(long time, long now, String what) throws DataException {
        if (time < EARLIEST_TIME) throw new DataException(what + "时间无效。");
        if (time > now + SLACK_MS) throw new DataException(what + "时间不能晚于现在。");
    }

    /** Adds an observation for elapsed-since-awake reminders; it is not a sleep interval or export record. */
    public void addAwake(AwakeRecord record) throws DataException {
        long now = System.currentTimeMillis();
        validateEventTime(record.occurredAt, now, "醒着");
        SQLiteDatabase db = helper.getWritableDatabase();
        db.execSQL("CREATE TABLE IF NOT EXISTS reminder_awake (occurred_at INTEGER NOT NULL)");
        ContentValues v = new ContentValues(); v.put("occurred_at", record.occurredAt);
        db.insertOrThrow("reminder_awake", null, v);
        changed();
    }

    // ---- Queries ---------------------------------------------------------

    public DayData loadDay(long dayStart, long now) {
        long dayEnd = TimeUtils.nextDay(dayStart);
        SQLiteDatabase db = helper.getReadableDatabase();
        List<FeedingRecord> feedings = queryFeedings(db,"occurred_at>=? AND occurred_at<?",
                args(dayStart, dayEnd));
        List<DiaperRecord> diapers = queryDiapers(db,"occurred_at>=? AND occurred_at<?",
                args(dayStart, dayEnd));
        List<SleepRecord> sleeps = querySleeps(db,
                "start_at<? AND (end_at IS NULL OR end_at>?)",
                args(dayEnd, dayStart));
        SleepRecord active = null;
        for (SleepRecord s : sleeps) {
            if (s.endAt == null) {
                active = s;
                break;
            }
        }
        return new DayData(dayStart, dayEnd, now, feedings, diapers, sleeps, active);
    }

    /** Data needed by a trend range in one background call; no schema change is needed. */
    public TrendRangeData loadRange(long startDay, long endDay, long now) {
        long rangeStart = TimeUtils.startOfDay(startDay);
        long rangeEnd = TimeUtils.nextDay(TimeUtils.startOfDay(endDay));
        SQLiteDatabase db = helper.getReadableDatabase();
        TrendRangeData out = new TrendRangeData();
        out.feedings = queryFeedings(db, "occurred_at>=? AND occurred_at<?",
                args(rangeStart, rangeEnd));
        out.diapers = queryDiapers(db, "occurred_at>=? AND occurred_at<?",
                args(rangeStart, rangeEnd));
        out.sleeps = querySleeps(db, "start_at<? AND (end_at IS NULL OR end_at>?)",
                args(rangeEnd, rangeStart));
        return out;
    }

    /** Aggregated inputs for the chart range; kept here so Activities never touch SQLite. */
    public static final class TrendRangeData {
        public List<FeedingRecord> feedings = new ArrayList<>();
        public List<DiaperRecord> diapers = new ArrayList<>();
        public List<SleepRecord> sleeps = new ArrayList<>();
    }

    public RecordCounts counts() {
        SQLiteDatabase db = helper.getReadableDatabase();
        RecordCounts counts = new RecordCounts();
        counts.feedings = count(db, CareDatabase.TABLE_FEEDING);
        counts.diapers = count(db, CareDatabase.TABLE_DIAPER);
        counts.sleeps = count(db, CareDatabase.TABLE_SLEEP);
        counts.growth = count(db, CareDatabase.TABLE_GROWTH);
        return counts;
    }

    /** All measurements, newest first for the growth list. */
    public List<GrowthRecord> loadGrowthRecords() {
        return queryGrowth(helper.getReadableDatabase(), null, null, false);
    }

    /** Cross-history facts for the compact "recent" strip on today's page. */
    public RecentState loadRecentState() {
        return loadRecentState(helper.getReadableDatabase());
    }

    public RecentState loadRecentState(SQLiteDatabase db) {
        RecentState out = new RecentState();
        List<FeedingRecord> feedings = queryFeedings(db, "1=1", new String[0]);
        if (!feedings.isEmpty()) out.lastFeeding = feedings.get(0);
        List<DiaperRecord> diapers = queryDiapers(db, "1=1", new String[0]);
        if (!diapers.isEmpty()) out.lastDiaper = diapers.get(0);
        List<SleepRecord> active = querySleeps(db, "end_at IS NULL", new String[0]);
        if (!active.isEmpty()) out.activeSleep = active.get(0);
        Cursor c = db.rawQuery("SELECT MAX(end_at) FROM sleep WHERE end_at IS NOT NULL", null);
        try {
            if (c.moveToFirst() && !c.isNull(0)) out.lastWakeAt = c.getLong(0);
        } finally {
            c.close();
        }
        Cursor awake = null;
        try {
            awake = db.rawQuery("SELECT occurred_at FROM reminder_awake ORDER BY occurred_at DESC LIMIT 1", null);
            if (awake.moveToFirst() && (out.lastWakeAt == null || awake.getLong(0) > out.lastWakeAt)) {
                out.lastWakeAt = awake.getLong(0);
                out.wakeIsObservation = true;
            }
        } catch (RuntimeException noTableYet) {
            // A fresh/upgraded database is created lazily at the next manual wake observation.
        } finally {
            if (awake != null) awake.close();
        }
        if (out.activeSleep == null) out.lastAwakeAt = out.lastWakeAt;
        return out;
    }

    private int count(SQLiteDatabase db, String table) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + table, null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public BackupData exportAll(boolean nightMode) {
        SQLiteDatabase db = helper.getReadableDatabase();
        BackupData out = new BackupData();
        out.nightMode = nightMode;
        out.feedings.addAll(queryFeedings(db, null, null));
        out.diapers.addAll(queryDiapers(db, null, null));
        out.sleeps.addAll(querySleeps(db, null, null));
        out.growth.addAll(queryGrowth(db, null, null, true));
        return out;
    }

    /** Replaces the complete data set atomically. BackupCodec validates it before this call. */
    public void replaceAll(BackupData data) throws DataException {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(CareDatabase.TABLE_FEEDING, null, null);
            db.delete(CareDatabase.TABLE_DIAPER, null, null);
            db.delete(CareDatabase.TABLE_SLEEP, null, null);
            db.delete(CareDatabase.TABLE_GROWTH, null, null);
            for (FeedingRecord f : data.feedings) {
                ContentValues v = feedingValues(f, f.updatedAt, false);
                v.put("id", f.id);
                v.put("created_at", f.createdAt);
                db.insertOrThrow(CareDatabase.TABLE_FEEDING, null, v);
            }
            for (DiaperRecord d : data.diapers) {
                ContentValues v = diaperValues(d, d.updatedAt, false);
                v.put("id", d.id);
                v.put("created_at", d.createdAt);
                db.insertOrThrow(CareDatabase.TABLE_DIAPER, null, v);
            }
            for (SleepRecord s : data.sleeps) {
                ContentValues v = sleepValues(s, s.updatedAt, false);
                v.put("id", s.id);
                v.put("created_at", s.createdAt);
                db.insertOrThrow(CareDatabase.TABLE_SLEEP, null, v);
            }
            for (GrowthRecord g : data.growth) {
                ContentValues v = growthValues(g, g.updatedAt, false);
                v.put("id", g.id);
                v.put("created_at", g.createdAt);
                db.insertOrThrow(CareDatabase.TABLE_GROWTH, null, v);
            }
            db.setTransactionSuccessful();
        } catch (RuntimeException e) {
            throw new DataException("恢复失败，原数据未被替换。", e);
        } finally {
            db.endTransaction();
        }
        changed();
    }

    private List<FeedingRecord> queryFeedings(SQLiteDatabase db, String where, String[] selectionArgs) {
        List<FeedingRecord> out = new ArrayList<>();
        Cursor c = db.query(CareDatabase.TABLE_FEEDING, null, where, selectionArgs, null, null,
                where == null ? "id ASC" : "occurred_at DESC, id DESC");
        try {
            while (c.moveToNext()) {
                FeedingRecord f = new FeedingRecord();
                f.id = c.getLong(c.getColumnIndexOrThrow("id"));
                f.occurredAt = c.getLong(c.getColumnIndexOrThrow("occurred_at"));
                f.method = c.getString(c.getColumnIndexOrThrow("method"));
                int amount = c.getColumnIndexOrThrow("amount_ml");
                int duration = c.getColumnIndexOrThrow("duration_min");
                f.amountMl = c.isNull(amount) ? null : c.getInt(amount);
                f.durationMin = c.isNull(duration) ? null : c.getInt(duration);
                f.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                f.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                out.add(f);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private List<DiaperRecord> queryDiapers(SQLiteDatabase db, String where, String[] selectionArgs) {
        List<DiaperRecord> out = new ArrayList<>();
        Cursor c = db.query(CareDatabase.TABLE_DIAPER, null, where, selectionArgs, null, null,
                where == null ? "id ASC" : "occurred_at DESC, id DESC");
        try {
            while (c.moveToNext()) {
                DiaperRecord d = new DiaperRecord();
                d.id = c.getLong(c.getColumnIndexOrThrow("id"));
                d.occurredAt = c.getLong(c.getColumnIndexOrThrow("occurred_at"));
                d.hasUrine = c.getInt(c.getColumnIndexOrThrow("has_urine")) != 0;
                d.hasStool = c.getInt(c.getColumnIndexOrThrow("has_stool")) != 0;
                int urine = c.getColumnIndexOrThrow("urine_level");
                int stool = c.getColumnIndexOrThrow("stool_level");
                int stoolColor = c.getColumnIndexOrThrow("stool_color");
                d.urineLevel = c.isNull(urine) ? null : c.getInt(urine);
                d.stoolLevel = c.isNull(stool) ? null : c.getInt(stool);
                d.stoolColor = c.isNull(stoolColor) ? null : c.getString(stoolColor);
                d.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                d.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                out.add(d);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private List<SleepRecord> querySleeps(SQLiteDatabase db, String where, String[] selectionArgs) {
        List<SleepRecord> out = new ArrayList<>();
        Cursor c = db.query(CareDatabase.TABLE_SLEEP, null, where, selectionArgs, null, null,
                where == null ? "id ASC" : "start_at DESC, id DESC");
        try {
            while (c.moveToNext()) {
                SleepRecord s = new SleepRecord();
                s.id = c.getLong(c.getColumnIndexOrThrow("id"));
                s.startAt = c.getLong(c.getColumnIndexOrThrow("start_at"));
                int end = c.getColumnIndexOrThrow("end_at");
                s.endAt = c.isNull(end) ? null : c.getLong(end);
                s.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                s.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                out.add(s);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private List<GrowthRecord> queryGrowth(SQLiteDatabase db, String where, String[] selectionArgs,
                                           boolean forExport) {
        List<GrowthRecord> out = new ArrayList<>();
        String order = forExport ? "id ASC" : "measured_at DESC, id DESC";
        Cursor c = db.query(CareDatabase.TABLE_GROWTH, null, where, selectionArgs,
                null, null, order);
        try {
            while (c.moveToNext()) {
                GrowthRecord g = new GrowthRecord();
                g.id = c.getLong(c.getColumnIndexOrThrow("id"));
                g.measuredAt = c.getLong(c.getColumnIndexOrThrow("measured_at"));
                int height = c.getColumnIndexOrThrow("height_mm");
                int weight = c.getColumnIndexOrThrow("weight_g");
                g.heightMm = c.isNull(height) ? null : c.getInt(height);
                g.weightG = c.isNull(weight) ? null : c.getInt(weight);
                g.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                g.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                out.add(g);
            }
        } finally {
            c.close();
        }
        return out;
    }

    private static String[] args(long... values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = String.valueOf(values[i]);
        return out;
    }

    public static final class RecordCounts {
        public int feedings;
        public int diapers;
        public int sleeps;
        public int growth;

        public int total() {
            return feedings + diapers + sleeps + growth;
        }
    }
}
