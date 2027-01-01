package com.babycare.app.domain;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local alarm state; never part of the caregiver backup format. */
public final class ReminderStoreCodec {
    private static final int VERSION = 1;
    private ReminderStoreCodec() {}

    public static String encode(ReminderEngine engine) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", VERSION);
        JSONArray rules = new JSONArray();
        for (ReminderRule rule : engine.all()) rules.put(rule.toJson());
        root.put("rules", rules);
        JSONArray deliveries = new JSONArray();
        for (ReminderRule.Kind kind : ReminderRule.Kind.values()) {
            ReminderPlanner.Occurrence o = engine.issuedOf(kind);
            if (o == null) continue;
            JSONObject item = new JSONObject();
            item.put("kind", kind.name());
            item.put("dueAt", o.dueAt);
            item.put("at", o.at);
            item.put("anchorAt", o.anchorAt);
            item.put("anchorId", o.anchorId);
            item.put("interval", o.interval);
            item.put("quiet", o.quiet);
            item.put("snooze", o.snooze);
            item.put("prevAt", o.prevAt);
            item.put("deliveredAt", o.deliveredAt);
            deliveries.put(item);
        }
        root.put("deliveries", deliveries);
        return root.toString();
    }

    public static ReminderEngine decode(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        if (root.getInt("version") != VERSION) throw new JSONException("Unknown reminder state");
        ReminderEngine engine = new ReminderEngine();
        JSONArray rules = root.getJSONArray("rules");
        for (int i = 0; i < rules.length(); i++) {
            try { engine.put(ReminderRule.fromJson(rules.getJSONObject(i))); }
            catch (IllegalArgumentException e) { throw new JSONException(e.getMessage()); }
        }
        JSONArray deliveries = root.getJSONArray("deliveries");
        for (int i = 0; i < deliveries.length(); i++) {
            JSONObject j = deliveries.getJSONObject(i);
            ReminderRule.Kind kind = ReminderRule.Kind.valueOf(j.getString("kind"));
            if (!engine.get(kind).enabled) continue;
            ReminderPlanner.Occurrence o = new ReminderPlanner.Occurrence();
            o.kind = kind;
            o.dueAt = j.getLong("dueAt");
            o.at = j.getLong("at");
            o.anchorAt = j.getLong("anchorAt");
            o.anchorId = j.getLong("anchorId");
            o.interval = j.getBoolean("interval");
            o.quiet = j.getBoolean("quiet");
            o.snooze = j.getBoolean("snooze");
            o.prevAt = j.optLong("prevAt", -1);
            o.deliveredAt = j.optLong("deliveredAt", 0);
            engine.retainIssued(kind, o);
        }
        return engine;
    }
}
