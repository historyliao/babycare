package com.babycare.app.domain;

import org.json.JSONException;
import org.json.JSONObject;

/** A local reminder requested by the caregiver. It is never a care recommendation. */
public final class ReminderRule {
    public enum Kind { FEEDING, BEDTIME, WAKE }
    public enum Mode { CLOCK, INTERVAL }

    public static final long MIN_INTERVAL = 60_000L;
    public static final long MAX_INTERVAL = 86_400_000L;
    public static final int EVERY_DAY = 0x7F;
    public static final long DEFAULT_BEDTIME = 21L * 3_600_000L;

    public Kind kind;
    public boolean enabled;
    public Mode mode = Mode.CLOCK;
    public int hour = 8;
    public int minute;
    /** Seven bits, bit 1 = Sunday. Only bedtime is recurring by weekday. */
    public int days = EVERY_DAY;
    /** Calendar day in the fixed Beijing calendar, for a one-off wake request. */
    public String date;
    public long intervalMs;
    public boolean quiet;
    public int quietStart = 22 * 60;
    public int quietEnd = 7 * 60;
    public String customLabel = "";

    public ReminderRule copy() {
        ReminderRule r = new ReminderRule();
        r.kind = kind;
        r.enabled = enabled;
        r.mode = mode;
        r.hour = hour;
        r.minute = minute;
        r.days = days;
        r.date = date;
        r.intervalMs = intervalMs;
        r.quiet = quiet;
        r.quietStart = quietStart;
        r.quietEnd = quietEnd;
        r.customLabel = customLabel;
        return r;
    }

    public static ReminderRule initial(Kind kind) {
        ReminderRule r = new ReminderRule();
        r.kind = kind;
        if (kind == Kind.FEEDING) r.intervalMs = 3_600_000L;
        if (kind == Kind.WAKE) r.mode = Mode.INTERVAL;
        return r;
    }

    public void setFixedTime(int minutesOfDay) {
        hour = minutesOfDay / 60;
        minute = minutesOfDay % 60;
    }

    public int fixedMinutes() { return hour * 60 + minute; }

    /** Keep only explicitly supported shapes. No silently enabled or shifted reminder. */
    public boolean valid() {
        return validState(kind, mode, hour, minute, days, date, intervalMs, quietStart, quietEnd, customLabel);
    }

    /** Explicit inputs: all decisions stay in one place and are checkable without creating an object. */
    private static boolean validState(Kind kind, Mode mode, int hour, int minute,
                                     int days, String date, long intervalMs,
                                     int quietStart, int quietEnd, String label) {
        if (kind == null || mode == null || label == null) return false;
        if (!textSafe(label)) return false;
        if (!inClockRange(hour, 0, 23)) return false;
        if (!inClockRange(minute, 0, 59)) return false;
        if (!inClockRange(quietStart, 0, 1439)) return false;
        if (!inClockRange(quietEnd, 0, 1439)) return false;
        if (!validKindForMode(kind, mode)) return false;
        if (mode == Mode.INTERVAL) {
            if (!inLongRange(intervalMs, MIN_INTERVAL, MAX_INTERVAL)) return false;
            if (java.lang.Long.compare(intervalMs % MIN_INTERVAL, 0L) != 0) return false;
        }
        if (kind == Kind.BEDTIME && (days & EVERY_DAY) == 0) return false;
        if (date == null) return true;
        return ReminderPlanner.validDateString(date);
    }
    private static boolean inClockRange(int value, int low, int high) {
        return java.lang.Integer.compare(value, low) >= 0 && java.lang.Integer.compare(value, high) <= 0;
    }
    private static boolean inLongRange(long value, long low, long high) {
        return java.lang.Long.compare(value, low) >= 0 && java.lang.Long.compare(value, high) <= 0;
    }

    private static boolean validKindForMode(Kind kind, Mode mode) {
        if (mode == Mode.CLOCK) return true;
        return kind == Kind.FEEDING || kind == Kind.WAKE;
    }
    private static boolean validInterval(long value) {
        if (value < MIN_INTERVAL) return false;
        if (value > MAX_INTERVAL) return false;
        return value % MIN_INTERVAL == 0;
    }

    public JSONObject toJson() throws JSONException {
        if (!valid()) throw new JSONException("Invalid reminder");
        JSONObject o = new JSONObject();
        o.put("kind", kind.name());
        o.put("enabled", enabled);
        o.put("mode", mode.name());
        o.put("hour", hour);
        o.put("minute", minute);
        o.put("days", days);
        o.put("date", date == null ? JSONObject.NULL : date);
        o.put("intervalMs", intervalMs);
        o.put("quiet", quiet);
        o.put("quietStart", quietStart);
        o.put("quietEnd", quietEnd);
        o.put("label", customLabel);
        return o;
    }

    public static ReminderRule fromJson(JSONObject o) {
        if (o == null) throw new IllegalArgumentException("Missing reminder");
        ReminderRule r = new ReminderRule();
        try {
            r.kind = Kind.valueOf(o.getString("kind"));
            r.enabled = o.getBoolean("enabled");
            r.mode = Mode.valueOf(o.getString("mode"));
            r.hour = o.getInt("hour");
            r.minute = o.getInt("minute");
            r.days = o.getInt("days");
            r.date = null;
            if (o.has("date") && !o.isNull("date")) r.date = o.getString("date");
            r.intervalMs = o.getLong("intervalMs");
            r.quiet = o.getBoolean("quiet");
            r.quietStart = o.getInt("quietStart");
            r.quietEnd = o.getInt("quietEnd");
            r.customLabel = o.getString("label");
        } catch (JSONException e) {
            throw new IllegalArgumentException("Malformed reminder", e);
        }
        if (!r.valid()) throw new IllegalArgumentException("Malformed reminder");
        return r;
    }

    private static boolean textSafe(String s) {
        if (s.length() > 32) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isISOControl(c) || c == '<' || c == '>') return false;
        }
        return true;
    }
}
