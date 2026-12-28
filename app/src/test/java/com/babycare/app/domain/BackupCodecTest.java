package com.babycare.app.domain;

import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.GrowthRecord;
import com.babycare.app.model.SleepRecord;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class BackupCodecTest {
    private static final long NOW = 1_798_000_000_000L;
    private static final long T = NOW - 3_600_000L;

    private static FeedingRecord feeding(long id, String method, Integer amount) {
        FeedingRecord f = new FeedingRecord();
        f.id = id;
        f.occurredAt = T - id * 60_000L;
        f.method = method;
        f.amountMl = amount;
        f.durationMin = amount == null ? 12 : null;
        f.createdAt = T - id * 60_000L;
        f.updatedAt = T;
        return f;
    }

    private static DiaperRecord diaper(long id, boolean u, Integer ul, boolean s, Integer sl) {
        DiaperRecord d = new DiaperRecord();
        d.id = id;
        d.occurredAt = T - id * 60_000L;
        d.hasUrine = u;
        d.urineLevel = ul;
        d.hasStool = s;
        d.stoolLevel = sl;
        d.createdAt = d.occurredAt;
        d.updatedAt = T;
        return d;
    }

    private static SleepRecord sleep(long id, long start, Long end) {
        SleepRecord s = new SleepRecord();
        s.id = id;
        s.startAt = start;
        s.endAt = end;
        s.createdAt = T - 7_200_000L;
        s.updatedAt = T;
        return s;
    }

    private static GrowthRecord growth(long id, Integer heightMm, Integer weightG) {
        GrowthRecord g = new GrowthRecord();
        g.id = id;
        g.measuredAt = T - id * 60_000L;
        g.heightMm = heightMm;
        g.weightG = weightG;
        g.createdAt = g.measuredAt;
        g.updatedAt = T;
        return g;
    }

    private static BackupData sample() {
        BackupData b = new BackupData();
        b.nightMode = true;
        b.feedings.add(feeding(1, FeedingRecord.METHOD_BOTTLE, 120));
        b.feedings.add(feeding(2, FeedingRecord.METHOD_DIRECT, null));
        DiaperRecord mixed = diaper(1, true, 2, true, 3);
        mixed.stoolColor = StoolColors.YELLOW;
        b.diapers.add(mixed);
        DiaperRecord stoolOnly = diaper(2, false, null, true, null);
        stoolOnly.stoolColor = StoolColors.PALE;
        b.diapers.add(stoolOnly);
        b.sleeps.add(sleep(1, T - 7_200_000L, T - 3_600_000L));
        b.sleeps.add(sleep(2, T - 1_800_000L, null));
        b.growth.add(growth(1, 525, 4250));
        b.growth.add(growth(2, null, 100));
        return b;
    }

    private static BackupData decode(String json) throws BackupException {
        return BackupCodec.decode(json, NOW);
    }

    private static JSONObject root() throws Exception {
        return new JSONObject(BackupCodec.encode(sample(), NOW));
    }

    private static void expectFailure(String json) {
        try {
            decode(json);
            fail("Expected BackupException");
        } catch (BackupException expected) {
            assertTrue(expected.getMessage() != null && !expected.getMessage().isEmpty());
        }
    }

    @Test
    public void completeRoundTripPreservesEveryFieldAndNull() throws Exception {
        BackupData original = sample();
        String json = BackupCodec.encode(original, NOW);
        BackupData out = decode(json);
        assertTrue(out.nightMode);
        assertEquals(2, out.feedings.size());
        FeedingRecord f = out.feedings.get(0);
        assertEquals(1L, f.id);
        assertEquals(120, (int) f.amountMl);
        assertNull(f.durationMin);
        FeedingRecord direct = out.feedings.get(1);
        assertEquals(FeedingRecord.METHOD_DIRECT, direct.method);
        assertNull(direct.amountMl);
        assertEquals(12, (int) direct.durationMin);
        DiaperRecord d = out.diapers.get(0);
        assertTrue(d.hasUrine);
        assertEquals(2, (int) d.urineLevel);
        assertTrue(d.hasStool);
        assertEquals(3, (int) d.stoolLevel);
        assertEquals(StoolColors.YELLOW, d.stoolColor);
        DiaperRecord stoolOnly = out.diapers.get(1);
        assertFalse(stoolOnly.hasUrine);
        assertNull(stoolOnly.urineLevel);
        assertNull(stoolOnly.stoolLevel);
        assertEquals(StoolColors.PALE, stoolOnly.stoolColor);
        assertEquals(2, out.sleeps.size());
        assertNull(out.sleeps.get(1).endAt);
        assertTrue(out.sleeps.get(1).isOngoing());
        assertEquals(2, out.growth.size());
        GrowthRecord growth = out.growth.get(0);
        assertEquals(1L, growth.id);
        assertEquals(525, (int) growth.heightMm);
        assertEquals(4250, (int) growth.weightG);
        GrowthRecord weightOnly = out.growth.get(1);
        assertNull(weightOnly.heightMm);
        assertEquals(100, (int) weightOnly.weightG);
        assertEquals(original.totalRecords(), out.totalRecords());
        assertEquals(JSONObject.NULL, new JSONObject(json).getJSONArray("feeding")
                .getJSONObject(1).get("amountMl"));
    }

    @Test
    public void rejectsWrongDocumentAndMissingSettings() throws Exception {
        expectFailure("not json");
        expectFailure("");
        expectFailure("[]");
        JSONObject r = root();
        r.put("app", "Other");
        expectFailure(r.toString());
        r = root();
        r.put("schemaVersion", 4);
        expectFailure(r.toString());
        r = root();
        r.remove("settings");
        expectFailure(r.toString());
        r = root();
        r.put("settings", new JSONObject());
        expectFailure(r.toString());
    }

    @Test
    public void rejectsMalformedFeedingValues() throws Exception {
        JSONObject r = root();
        r.getJSONArray("feeding").getJSONObject(0).put("method", "unknown");
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("feeding").getJSONObject(0).put("amountMl", 0);
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("feeding").getJSONObject(0).put("amountMl", "120");
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("feeding").getJSONObject(0).remove("durationMin");
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("feeding").getJSONObject(0).put("updatedAt", 1L);
        expectFailure(r.toString());
    }

    @Test
    public void rejectsInvalidDiaperShapeAndLevels() throws Exception {
        JSONObject r = root();
        JSONObject d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("hasUrine", false);
        d.put("hasStool", false);
        expectFailure(r.toString());

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("hasUrine", false);
        expectFailure(r.toString()); // level remains set while the flag is cleared

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("urineLevel", 4);
        expectFailure(r.toString());

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("hasUrine", "true");
        expectFailure(r.toString());

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("stoolColor", "purple");
        expectFailure(r.toString());

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("stoolColor", 7);
        expectFailure(r.toString());

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.remove("stoolColor");
        expectFailure(r.toString());

        r = root();
        d = r.getJSONArray("diaper").getJSONObject(0);
        d.put("hasStool", false);
        d.put("stoolLevel", JSONObject.NULL);
        expectFailure(r.toString()); // colour remains while the stool flag is cleared
    }

    @Test
    public void rejectsBadSleepIntervalsAndOverlap() throws Exception {
        JSONObject r = root();
        r.getJSONArray("sleep").getJSONObject(0).put("endAt", T - 8_000_000L);
        expectFailure(r.toString());

        r = root();
        SleepRecord overlap = sleep(99, T - 5_000_000L, T - 2_000_000L);
        JSONObject o = new JSONObject();
        o.put("id", overlap.id);
        o.put("startAt", overlap.startAt);
        o.put("endAt", overlap.endAt);
        o.put("createdAt", overlap.createdAt);
        o.put("updatedAt", overlap.updatedAt);
        r.getJSONArray("sleep").put(o);
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("sleep").getJSONObject(0).put("endAt", JSONObject.NULL);
        expectFailure(r.toString()); // sample already contains one ongoing sleep
    }

    @Test
    public void rejectsDuplicateIdsAndFutureRecords() throws Exception {
        JSONObject r = root();
        r.getJSONArray("feeding").getJSONObject(1).put("id", 1);
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("feeding").getJSONObject(0).put("occurredAt", NOW + 6 * 60_000L);
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("sleep").getJSONObject(1).put("startAt", NOW + 10 * 60_000L);
        expectFailure(r.toString());
    }

    @Test
    public void encodingIsReadableAndContainsSchemaVersion() throws Exception {
        JSONObject root = root();
        assertEquals(3, root.getInt("schemaVersion"));
        assertEquals("BabyCare", root.getString("app"));
        assertEquals(NOW, root.getLong("exportedAt"));
        assertTrue(root.getJSONArray("sleep").getJSONObject(1).isNull("endAt"));
        assertEquals("yellow", root.getJSONArray("diaper").getJSONObject(0).getString("stoolColor"));
        assertEquals(525, root.getJSONArray("growth").getJSONObject(0).getInt("heightMm"));
        assertEquals(4250, root.getJSONArray("growth").getJSONObject(0).getInt("weightG"));
        assertTrue(root.getJSONArray("growth").getJSONObject(1).isNull("heightMm"));
        assertTrue(root.toString(2).length() >= root.toString().length());
    }

    @Test
    public void falseNightSettingRoundTrips() throws Exception {
        BackupData data = sample();
        data.nightMode = false;
        assertFalse(decode(BackupCodec.encode(data, NOW)).nightMode);
    }

    @Test
    public void legacyVersionOneBackupStillImportsWithColourUnrecorded() throws Exception {
        JSONObject r = root();
        r.put("schemaVersion", 1);
        r.remove("growth");
        JSONArray diapers = r.getJSONArray("diaper");
        for (int i = 0; i < diapers.length(); i++) {
            diapers.getJSONObject(i).remove("stoolColor");
        }
        BackupData out = decode(r.toString());
        assertEquals(2, out.diapers.size());
        assertNull(out.diapers.get(0).stoolColor);
        assertNull(out.diapers.get(1).stoolColor);
        assertEquals(3, (int) out.diapers.get(0).stoolLevel);
        assertTrue(out.growth.isEmpty());
    }

    @Test
    public void versionTwoBackupStillImportsWithEmptyGrowthList() throws Exception {
        JSONObject r = root();
        r.put("schemaVersion", 2);
        r.remove("growth");
        BackupData out = decode(r.toString());
        assertEquals(2, out.feedings.size());
        assertEquals(StoolColors.YELLOW, out.diapers.get(0).stoolColor);
        assertTrue(out.growth.isEmpty());
    }

    @Test
    public void versionThreeRequiresGrowthArrayAndValidMeasurementValues() throws Exception {
        JSONObject r = root();
        r.remove("growth");
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("growth").getJSONObject(0).put("heightMm", 199);
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("growth").getJSONObject(0).put("weightG", 500001);
        expectFailure(r.toString());

        r = root();
        r.getJSONArray("growth").getJSONObject(0).put("heightMm", "525");
        expectFailure(r.toString());

        r = root();
        JSONObject empty = new JSONObject();
        empty.put("id", 9);
        empty.put("measuredAt", T);
        empty.put("heightMm", JSONObject.NULL);
        empty.put("weightG", JSONObject.NULL);
        empty.put("createdAt", T);
        empty.put("updatedAt", T);
        r.getJSONArray("growth").put(empty);
        expectFailure(r.toString());
    }
}
