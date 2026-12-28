package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.GrowthRecord;
import com.babycare.app.model.SleepRecord;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Converts the complete local data set to and from a strict, versioned JSON format. */
public final class BackupCodec {
    public static final int SCHEMA_VERSION = 3;
    private static final int FIRST_SUPPORTED_VERSION = 1;
    private static final String APP_ID = "BabyCare";
    private static final long EARLIEST_TIME = 946684800000L; // 2000-01-01T00:00:00Z
    private static final long FUTURE_SLACK_MS = 5 * 60_000L;
    private static final int MAX_RECORDS_PER_TYPE = 200_000;
    private static final int MAX_TEXT_LENGTH = 20_000_000;

    private BackupCodec() {}

    public static String encode(BackupData data, long exportedAt) throws BackupException {
        if (data == null) throw new BackupException("没有可备份的数据。");
        try {
            JSONObject root = new JSONObject();
            root.put("app", APP_ID);
            root.put("schemaVersion", SCHEMA_VERSION);
            root.put("exportedAt", exportedAt);

            JSONObject settings = new JSONObject();
            settings.put("nightMode", data.nightMode);
            root.put("settings", settings);

            JSONArray feedings = new JSONArray();
            for (FeedingRecord f : data.feedings) {
                JSONObject o = new JSONObject();
                o.put("id", f.id);
                o.put("occurredAt", f.occurredAt);
                o.put("method", f.method);
                o.put("amountMl", f.amountMl == null ? JSONObject.NULL : f.amountMl);
                o.put("durationMin", f.durationMin == null ? JSONObject.NULL : f.durationMin);
                o.put("createdAt", f.createdAt);
                o.put("updatedAt", f.updatedAt);
                feedings.put(o);
            }
            root.put("feeding", feedings);

            JSONArray diapers = new JSONArray();
            for (DiaperRecord d : data.diapers) {
                JSONObject o = new JSONObject();
                o.put("id", d.id);
                o.put("occurredAt", d.occurredAt);
                o.put("hasUrine", d.hasUrine);
                o.put("urineLevel", d.urineLevel == null ? JSONObject.NULL : d.urineLevel);
                o.put("hasStool", d.hasStool);
                o.put("stoolLevel", d.stoolLevel == null ? JSONObject.NULL : d.stoolLevel);
                o.put("stoolColor", d.stoolColor == null ? JSONObject.NULL : d.stoolColor);
                o.put("createdAt", d.createdAt);
                o.put("updatedAt", d.updatedAt);
                diapers.put(o);
            }
            root.put("diaper", diapers);

            JSONArray sleeps = new JSONArray();
            for (SleepRecord s : data.sleeps) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("startAt", s.startAt);
                o.put("endAt", s.endAt == null ? JSONObject.NULL : s.endAt);
                o.put("createdAt", s.createdAt);
                o.put("updatedAt", s.updatedAt);
                sleeps.put(o);
            }
            root.put("sleep", sleeps);

            JSONArray growth = new JSONArray();
            for (GrowthRecord g : data.growth) {
                JSONObject o = new JSONObject();
                o.put("id", g.id);
                o.put("measuredAt", g.measuredAt);
                o.put("heightMm", g.heightMm == null ? JSONObject.NULL : g.heightMm);
                o.put("weightG", g.weightG == null ? JSONObject.NULL : g.weightG);
                o.put("createdAt", g.createdAt);
                o.put("updatedAt", g.updatedAt);
                growth.put(o);
            }
            root.put("growth", growth);
            return root.toString(2);
        } catch (JSONException e) {
            throw new BackupException("无法生成备份文件。", e);
        }
    }

    public static BackupData decode(String text, long now) throws BackupException {
        if (text == null || text.trim().isEmpty()) throw new BackupException("备份文件是空的。");
        if (text.length() > MAX_TEXT_LENGTH) throw new BackupException("备份文件过大，无法安全导入。");
        final JSONObject root;
        try {
            root = new JSONObject(text);
        } catch (JSONException e) {
            throw new BackupException("这不是有效的 JSON 备份文件。", e);
        }
        if (!APP_ID.equals(optionalString(root, "app", "备份文件"))) {
            throw new BackupException("这不是宝宝护理的备份文件。");
        }
        long version = requireLong(root, "schemaVersion", "备份文件");
        if (version < FIRST_SUPPORTED_VERSION || version > SCHEMA_VERSION) {
            throw new BackupException("备份格式版本不受支持（版本 " + version + "）。");
        }
        long exportedAt = requireLong(root, "exportedAt", "备份文件");
        requireTime(exportedAt, now, "备份生成时间");

        BackupData out = new BackupData();
        JSONObject settings = requireObject(root, "settings", "备份文件");
        out.nightMode = requireBoolean(settings, "nightMode", "设置");

        readFeedings(requireArray(root, "feeding", "备份文件"), now, out.feedings);
        readDiapers(requireArray(root, "diaper", "备份文件"), now, (int) version, out.diapers);
        readSleeps(requireArray(root, "sleep", "备份文件"), now, out.sleeps);
        if (version >= 3) {
            readGrowth(requireArray(root, "growth", "备份文件"), now, out.growth);
        }
        return out;
    }

    private static void readFeedings(JSONArray array, long now, List<FeedingRecord> out)
            throws BackupException {
        checkArraySize(array, "吃奶");
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            String where = "第 " + (i + 1) + " 条吃奶记录";
            JSONObject o = requireArrayObject(array, i, where);
            FeedingRecord f = new FeedingRecord();
            f.id = requireId(o, where, ids);
            f.occurredAt = requireTime(requireLong(o, "occurredAt", where), now, where);
            f.method = requireString(o, "method", where);
            if (!FeedingRecord.METHOD_DIRECT.equals(f.method)
                    && !FeedingRecord.METHOD_BOTTLE.equals(f.method)) {
                throw new BackupException(where + "的喂养方式不正确。");
            }
            f.amountMl = optionalInteger(o, "amountMl", where, 1, 2000);
            f.durationMin = optionalInteger(o, "durationMin", where, 1, 1440);
            f.createdAt = requireTime(requireLong(o, "createdAt", where), now, where);
            f.updatedAt = requireTime(requireLong(o, "updatedAt", where), now, where);
            if (f.updatedAt < f.createdAt) throw new BackupException(where + "的修改时间早于创建时间。");
            out.add(f);
        }
    }

    private static void readDiapers(JSONArray array, long now, int version, List<DiaperRecord> out)
            throws BackupException {
        checkArraySize(array, "尿布");
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            String where = "第 " + (i + 1) + " 条尿布记录";
            JSONObject o = requireArrayObject(array, i, where);
            DiaperRecord d = new DiaperRecord();
            d.id = requireId(o, where, ids);
            d.occurredAt = requireTime(requireLong(o, "occurredAt", where), now, where);
            d.hasUrine = requireBoolean(o, "hasUrine", where);
            d.hasStool = requireBoolean(o, "hasStool", where);
            if (!d.hasUrine && !d.hasStool) throw new BackupException(where + "既没有小便也没有大便。");
            d.urineLevel = optionalLevel(o, "urineLevel", where);
            d.stoolLevel = optionalLevel(o, "stoolLevel", where);
            if (!d.hasUrine && d.urineLevel != null) throw new BackupException(where + "没有小便却记录了小便量。");
            if (!d.hasStool && d.stoolLevel != null) throw new BackupException(where + "没有大便却记录了大便量。");
            if (version >= 2) {
                if (!o.has("stoolColor")) throw new BackupException(where + "缺少 stoolColor。");
                if (o.isNull("stoolColor")) {
                    d.stoolColor = null;
                } else {
                    Object value = o.opt("stoolColor");
                    if (!(value instanceof String)) {
                        throw new BackupException(where + "的 stoolColor 不是文本。");
                    }
                    d.stoolColor = (String) value;
                    if (!StoolColors.isValid(d.stoolColor) || StoolColors.indexOf(d.stoolColor) == 0) {
                        throw new BackupException(where + "的大便颜色不受支持。");
                    }
                    if (!d.hasStool) throw new BackupException(where + "没有大便却记录了大便颜色。");
                }
            } else {
                // v0.1.x backups did not contain the colour field.
                d.stoolColor = null;
            }
            d.createdAt = requireTime(requireLong(o, "createdAt", where), now, where);
            d.updatedAt = requireTime(requireLong(o, "updatedAt", where), now, where);
            if (d.updatedAt < d.createdAt) throw new BackupException(where + "的修改时间早于创建时间。");
            out.add(d);
        }
    }

    private static void readSleeps(JSONArray array, long now, List<SleepRecord> out)
            throws BackupException {
        checkArraySize(array, "睡眠");
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            String where = "第 " + (i + 1) + " 条睡眠记录";
            JSONObject o = requireArrayObject(array, i, where);
            SleepRecord s = new SleepRecord();
            s.id = requireId(o, where, ids);
            s.startAt = requireTime(requireLong(o, "startAt", where), now, where);
            s.endAt = optionalNullableLong(o, "endAt", where);
            if (s.endAt != null) {
                s.endAt = requireTime(s.endAt, now, where);
                if (s.endAt <= s.startAt) throw new BackupException(where + "的醒来时间必须晚于入睡时间。");
            }
            s.createdAt = requireTime(requireLong(o, "createdAt", where), now, where);
            s.updatedAt = requireTime(requireLong(o, "updatedAt", where), now, where);
            if (s.updatedAt < s.createdAt) throw new BackupException(where + "的修改时间早于创建时间。");
            out.add(s);
        }
        List<SleepRecord> sorted = new ArrayList<>(out);
        Collections.sort(sorted, new Comparator<SleepRecord>() {
            @Override
            public int compare(SleepRecord a, SleepRecord b) {
                return Long.compare(a.startAt, b.startAt);
            }
        });
        long previousEnd = Long.MIN_VALUE;
        for (SleepRecord s : sorted) {
            if (s.startAt < previousEnd) {
                throw new BackupException("睡眠记录存在重叠，或有多段进行中的睡眠，无法导入。");
            }
            previousEnd = s.endAt == null ? Long.MAX_VALUE : s.endAt;
        }
    }

    private static void readGrowth(JSONArray array, long now, List<GrowthRecord> out)
            throws BackupException {
        checkArraySize(array, "身高体重");
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < array.length(); i++) {
            String where = "第 " + (i + 1) + " 条身高体重记录";
            JSONObject o = requireArrayObject(array, i, where);
            GrowthRecord g = new GrowthRecord();
            g.id = requireId(o, where, ids);
            g.measuredAt = requireTime(requireLong(o, "measuredAt", where), now, where);
            g.heightMm = optionalInteger(o, "heightMm", where,
                    GrowthUnits.MIN_HEIGHT_MM, GrowthUnits.MAX_HEIGHT_MM);
            g.weightG = optionalInteger(o, "weightG", where,
                    GrowthUnits.MIN_WEIGHT_G, GrowthUnits.MAX_WEIGHT_G);
            if (g.heightMm == null && g.weightG == null) {
                throw new BackupException(where + "至少需要身高或体重中的一项。");
            }
            g.createdAt = requireTime(requireLong(o, "createdAt", where), now, where);
            g.updatedAt = requireTime(requireLong(o, "updatedAt", where), now, where);
            if (g.updatedAt < g.createdAt) throw new BackupException(where + "的修改时间早于创建时间。");
            out.add(g);
        }
    }

    private static void checkArraySize(JSONArray array, String label) throws BackupException {
        if (array.length() > MAX_RECORDS_PER_TYPE) {
            throw new BackupException(label + "记录超过单次可恢复的上限。");
        }
    }

    private static JSONObject requireArrayObject(JSONArray array, int index, String where)
            throws BackupException {
        JSONObject o = array.optJSONObject(index);
        if (o == null) throw new BackupException(where + "格式不正确。");
        return o;
    }

    private static long requireId(JSONObject o, String where, Set<Long> ids) throws BackupException {
        long id = requireLong(o, "id", where);
        if (id <= 0) throw new BackupException(where + "的编号无效。");
        if (!ids.add(id)) throw new BackupException(where + "的编号重复。");
        return id;
    }

    private static long requireLong(JSONObject o, String key, String where) throws BackupException {
        if (!o.has(key) || o.isNull(key)) throw new BackupException(where + "缺少 " + key + "。");
        Object value = o.opt(key);
        if (!(value instanceof Number)) throw new BackupException(where + "的 " + key + " 不是数字。");
        Number n = (Number) value;
        double d = n.doubleValue();
        long l = n.longValue();
        if (Double.isNaN(d) || Double.isInfinite(d) || d != (double) l) {
            throw new BackupException(where + "的 " + key + " 不是有效整数。");
        }
        return l;
    }

    private static Integer optionalInteger(JSONObject o, String key, String where, int min, int max)
            throws BackupException {
        if (!o.has(key)) throw new BackupException(where + "缺少 " + key + "。");
        if (o.isNull(key)) return null;
        long value = requireLong(o, key, where);
        if (value < min || value > max) throw new BackupException(where + "的 " + key + " 超出允许范围。");
        return (int) value;
    }

    private static Integer optionalLevel(JSONObject o, String key, String where) throws BackupException {
        Integer level = optionalInteger(o, key, where, 1, 3);
        return level;
    }

    private static Long optionalNullableLong(JSONObject o, String key, String where)
            throws BackupException {
        if (!o.has(key)) throw new BackupException(where + "缺少 " + key + "。");
        if (o.isNull(key)) return null;
        return requireLong(o, key, where);
    }

    private static boolean requireBoolean(JSONObject o, String key, String where) throws BackupException {
        if (!o.has(key) || o.isNull(key)) throw new BackupException(where + "缺少 " + key + "。");
        Object value = o.opt(key);
        if (!(value instanceof Boolean)) throw new BackupException(where + "的 " + key + " 不是布尔值。");
        return (Boolean) value;
    }

    private static String requireString(JSONObject o, String key, String where) throws BackupException {
        if (!o.has(key) || o.isNull(key)) throw new BackupException(where + "缺少 " + key + "。");
        Object value = o.opt(key);
        if (!(value instanceof String)) throw new BackupException(where + "的 " + key + " 不是文本。");
        return (String) value;
    }

    private static String optionalString(JSONObject o, String key, String where) throws BackupException {
        if (!o.has(key) || o.isNull(key)) return "";
        Object value = o.opt(key);
        return value instanceof String ? (String) value : "";
    }

    private static JSONObject requireObject(JSONObject o, String key, String where) throws BackupException {
        JSONObject value = o.optJSONObject(key);
        if (value == null) throw new BackupException(where + "缺少或损坏 " + key + "。");
        return value;
    }

    private static JSONArray requireArray(JSONObject o, String key, String where) throws BackupException {
        JSONArray value = o.optJSONArray(key);
        if (value == null) throw new BackupException(where + "缺少或损坏 " + key + "。");
        return value;
    }

    private static long requireTime(long value, long now, String where) throws BackupException {
        if (value < EARLIEST_TIME || value > now + FUTURE_SLACK_MS) {
            throw new BackupException(where + "的时间不在合理范围内。");
        }
        return value;
    }
}
