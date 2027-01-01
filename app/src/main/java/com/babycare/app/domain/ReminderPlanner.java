package com.babycare.app.domain;

import java.util.Locale;


/**
 * Pure Beijing-calendar rules for user-defined reminders. Nothing in this class reads a health
 * profile or decides that a baby should eat or sleep.
 */
public final class ReminderPlanner {
    public static final long DELAY_MS = 20L * 60L * 1000L;
    public static final java.util.TimeZone BEIJING = java.util.TimeZone.getTimeZone("GMT+08:00");
    private static final long UTC_SLACK = 86_400_000L;
    private static final long MINUTE = 60_000L;
    private static final long DAY = 86_400_000L;
    private ReminderPlanner() {}

    public static final class Occurrence {
        public ReminderRule.Kind kind;
        /** Originally requested instant. Sent later unchanged if it falls in quiet time. */
        public long dueAt;
        /** Actual dispatch instant; equals dueAt outside quiet time. */
        public long at;
        public long anchorAt;
        public long anchorId;
        public boolean interval;
        public boolean quiet;
        public boolean snooze;
        public long prevAt = -1;
        public long deliveredAt;

        public Occurrence copy() {
        Occurrence o = new Occurrence();
        o.kind = kind;
            o.dueAt = dueAt;
            o.at = at;
            o.anchorAt = anchorAt;
            o.anchorId = anchorId;
            o.prevAt = prevAt;
            o.deliveredAt = deliveredAt;
            o.interval = interval;
            o.quiet = quiet;
            o.snooze = snooze;
            return o;
        }
    }

    public static long floorMinute(long t) { return t - t % MINUTE; }

    public static long clock(long localDay, int minutesOfDay) {
        return localDay + minutesOfDay * 60_000L;
    }

    public static long day(long t) {
        java.util.Calendar calendar = java.util.Calendar.getInstance(BEIJING);
        calendar.setTimeInMillis(t);
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0);
        calendar.set(java.util.Calendar.MINUTE, 0);
        calendar.set(java.util.Calendar.SECOND, 0);
        calendar.set(java.util.Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    public static String date(long t) {
        java.util.Calendar calendar = java.util.Calendar.getInstance(BEIJING);
        calendar.setTimeInMillis(t);
        return String.format(Locale.ROOT, "%04d-%02d-%02d", calendar.get(java.util.Calendar.YEAR),
                calendar.get(java.util.Calendar.MONTH) + 1, calendar.get(java.util.Calendar.DAY_OF_MONTH));
    }

    /** Calendar day from a picked local date; midnight in Beijing. */
    public static long parseDate(String yyyyMMdd) {
        long a = Long.parseLong(yyyyMMdd.substring(0, 4));
        long b = Long.parseLong(yyyyMMdd.substring(5, 7)) - 1;
        long c = Long.parseLong(yyyyMMdd.substring(8, 10));
        if (a < 2000 || a > 2200 || b < 0 || b > 11 || c < 1 || c > 31) throw new IllegalArgumentException("Invalid date");
        java.util.Calendar calendar = java.util.Calendar.getInstance(BEIJING);
        calendar.clear();
        calendar.set((int) a, (int) b, (int) c, 0, 0, 0);
        long result = calendar.getTimeInMillis();
        if (!date(result).equals(yyyyMMdd)) throw new IllegalArgumentException("Invalid date");
        return result;
    }

    /** One if weekday is enabled (weekday: 0 Sunday, 6 Saturday). */
    public static int weekday(long day) {
        java.util.Calendar calendar = java.util.Calendar.getInstance(BEIJING);
        calendar.setTimeInMillis(day);
        int dow = calendar.get(java.util.Calendar.DAY_OF_WEEK);
        return dow == java.util.Calendar.SUNDAY ? 0 : dow - 1;
    }

    public static boolean validDateString(String date) {
        if (date == null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) return false;
        try { parseDate(date); return true; }
        catch (IllegalArgumentException e) { return false; }
    }

    public static boolean quietAt(ReminderRule rule, long t) {
        if (rule == null || !rule.quiet || rule.quietStart == rule.quietEnd || t < 0) return false;
        long minuteOfDay = ((t % DAY) + DAY) % DAY / MINUTE;
        long start = rule.quietStart;
        long end = rule.quietEnd;
        if (java.lang.Long.compare(start, end) < 0) {
            if (java.lang.Long.compare(minuteOfDay, start) >= 0) return java.lang.Long.compare(minuteOfDay, end) < 0;
            return false;
        }
        return java.lang.Long.compare(minuteOfDay, start) >= 0 || java.lang.Long.compare(minuteOfDay, end) < 0;
    }

    /** End of the current quiet interval, or t when t is audible. */
    public static long quietUntil(ReminderRule rule, long t) {
        if (!quietAt(rule, t)) return t;
        long n = ((t % DAY) + DAY) % DAY / MINUTE;
        long wake = ((t - t % DAY) / DAY) * DAY
                + rule.quietEnd * TimeUtils.MINUTE_MS;
        if (java.lang.Long.compare(rule.quietStart, rule.quietEnd) < 0) return wake;
        if (java.lang.Long.compare(n, rule.quietStart) >= 0) wake += DAY;
        return wake;
    }

    public static boolean allowedFor(long t, ReminderRule rule, long now) {
        return rule != null && rule.valid() && !quietAt(rule, t) && t >= now && t <= now + UTC_SLACK * 8;
    }

    /** Hardware clock and skips inside a calculated ADB/QA scenario. */
    public static long systemNow(long now, long qaShiftMs) {
        return now + qaShiftMs;
    }

    public static Occurrence plan(ReminderRule rule, RecentState facts, long now) {
        if (rule == null || !rule.enabled || !rule.valid() || now < 0) return null;
        long due;
        long anchorAt = 0;
        long anchorId = 0;
        if (rule.mode == ReminderRule.Mode.INTERVAL) {
            if (rule.kind == ReminderRule.Kind.FEEDING) {
                if (facts == null || facts.lastFeeding == null || facts.lastFeeding.occurredAt > now) return null;
                anchorAt = facts.lastFeeding.occurredAt;
                anchorId = facts.lastFeeding.id;
                due = anchorAt + rule.intervalMs;
            } else if (rule.kind == ReminderRule.Kind.WAKE) {
                if (facts == null || facts.lastWakeAt == null || facts.lastWakeAt > now || facts.activeSleep != null) return null;
                anchorAt = facts.lastWakeAt;
            } else return null;
            due = anchorAt + rule.intervalMs;
        } else {
            int minute = rule.fixedMinutes();
            if (rule.kind == ReminderRule.Kind.WAKE && rule.date != null) {
                try { due = clock(parseDate(rule.date), minute); }
                catch (IllegalArgumentException e) { return null; }
            } else {
                due = clock(day(now), minute);
                for (int i = 0; i < 8; i++) {
                    boolean matches = rule.kind != ReminderRule.Kind.BEDTIME
                            || (rule.days & (1 << weekday(due))) != 0;
                    if (matches && due >= now) break;
                    due += DAY;
                }
            }
        }
        if ((rule.mode == ReminderRule.Mode.INTERVAL && due < now) || due > now + UTC_SLACK * 9) return null;
        Occurrence occurrence = new Occurrence();
        occurrence.kind = rule.kind;
        occurrence.dueAt = due;
        occurrence.interval = rule.mode == ReminderRule.Mode.INTERVAL;
        occurrence.anchorAt = anchorAt;
        occurrence.anchorId = anchorId;
        occurrence.quiet = quietAt(rule, due);
        occurrence.at = due;
        return occurrence;
    }
}
