package com.babycare.app.reminder;

import android.content.Context;

import com.babycare.app.R;
import com.babycare.app.domain.ReminderPlanner;
import com.babycare.app.domain.ReminderRule;
import com.babycare.app.domain.TimeUtils;

/** Names the user's chosen act, without recommending it. Date format is Beijing time. */
public final class ReminderText {
    private ReminderText() {}

    private static String base(Context c, ReminderRule.Kind kind) {
        switch (kind) {
            case FEEDING: return c.getString(R.string.reminder_feeding);
            case BEDTIME: return c.getString(R.string.reminder_bedtime);
            default: return c.getString(R.string.reminder_wake);
        }
    }

    public static String name(Context c, ReminderRule r) {
        return r.customLabel != null && !r.customLabel.trim().isEmpty() ? r.customLabel.trim() : base(c, r.kind);
    }

    public static String body(Context c, ReminderRule r, ReminderPlanner.Occurrence o) {
        String core = o.interval
                ? c.getString(R.string.reminder_body_interval, base(c, r.kind), TimeUtils.time(o.anchorAt), TimeUtils.compactDuration(r.intervalMs))
                : c.getString(R.string.reminder_body_clock, TimeUtils.time(o.at));
        if (o.snooze) core = c.getString(R.string.reminder_body_snooze, TimeUtils.time(o.dueAt));
        if (o.quiet) core += "\n" + c.getString(R.string.reminder_body_quiet, TimeUtils.time(o.dueAt));
        return core + "\n" + c.getString(R.string.reminder_body_next);
    }

    public static String when(Context c, long at, long now) {
        long day = ReminderPlanner.day(at);
        String relative = day == ReminderPlanner.day(now) ? c.getString(R.string.reminder_today)
                : day == ReminderPlanner.day(now + 24 * 60 * TimeUtils.MINUTE_MS) ? c.getString(R.string.reminder_tomorrow)
                : date(c, day);
        return c.getString(R.string.reminder_next_time, relative, TimeUtils.time(at));
    }

    public static String date(Context c, long day) {
        String ymd = ReminderPlanner.date(day);
        int y = Integer.parseInt(ymd.substring(0, 4));
        int m = Integer.parseInt(ymd.substring(5, 7));
        int d = Integer.parseInt(ymd.substring(8, 10));
        return y + "年" + m + "月" + d + "日";
    }

    public static String weekdays(Context c, int bits) {
        String chars = "日一二三四五六";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((bits & 1 << i) != 0) out.append(i == 0 ? "" : "、").append("周").append(chars.charAt(i));
        return out.toString();
    }

    public static String summary(Context c, ReminderRule r) {
        if (r.mode == ReminderRule.Mode.INTERVAL) {
            return c.getString(r.kind == ReminderRule.Kind.WAKE ? R.string.reminder_after_wake : R.string.reminder_after_feeding)
                    + " " + TimeUtils.compactDuration(r.intervalMs);
        }
        String fixed = String.format(java.util.Locale.ROOT, "%02d:%02d", r.hour, r.minute);
        if (r.kind == ReminderRule.Kind.WAKE && r.date != null) return date(c, ReminderPlanner.parseDate(r.date)) + " " + fixed;
        String op = c.getString(r.kind == ReminderRule.Kind.WAKE ? R.string.reminder_date_mode : R.string.reminder_repeat);
        if (r.kind != ReminderRule.Kind.FEEDING && r.days != ReminderRule.EVERY_DAY) return weekdays(c, r.days) + " " + fixed + " · " + op;
        return op + " " + fixed;
    }

    public static String quiet(Context c, ReminderRule r) {
        String a = TimeUtils.time(r.quietStart * TimeUtils.MINUTE_MS);
        String b = TimeUtils.time(r.quietEnd * TimeUtils.MINUTE_MS);
        return c.getString(r.quietStart > r.quietEnd ? R.string.reminder_quiet_rule : R.string.reminder_quiet_rule_same_day, a, b);
    }
}
