package com.babycare.app.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import android.net.Uri;
import com.babycare.app.domain.ReminderPlanner;
import com.babycare.app.domain.ReminderRule;

/** One PendingIntent token for all reminders. Cancelling a token cannot cancel somebody else's. */
public final class AlarmScheduler {
    static final int REQUEST_FIRE = 5801;
    static final int REQUEST_REFRESH = 5802;
    static final int REQUEST_REBOOT = 5803;
    static final String ACTION_FIRE = "com.babycare.app.action.REMINDER_FIRE";
    static final String ACTION_REFRESH = "com.babycare.app.action.REMINDER_REFRESH";
    static final String ACTION_REBOOT = "com.babycare.app.action.REMINDER_REBOOT";
    static final String EXTRA_KIND = "kind";
    static final String EXTRA_DUE = "due";
    static final String EXTRA_AT = "at";
    private AlarmScheduler() {}

    public static ReminderRule.Kind kind(String name) {
        if (name == null) return null;
        try { return ReminderRule.Kind.valueOf(name); } catch (IllegalArgumentException e) { return null; }
    }

    private static PendingIntent token(Context c, int request, Intent raw) {
        raw.setClass(c, ReminderReceiver.class);
        raw.setPackage(c.getPackageName());
        // Keep a stable token. FLAG_CANCEL_CURRENT could leave an orphan on Android 5.1 if two
        // processes resolve an alarm simultaneously; UPDATE_CURRENT is replaced atomically.
        return PendingIntent.getBroadcast(c, request, raw, PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void set(Context context, PendingIntent target, long at) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) throw new IllegalStateException("No system alarm service");
        if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, target);
        else am.setExact(AlarmManager.RTC_WAKEUP, at, target);
    }

    public static void refresh(Context context, long at, boolean active) {
        cancelHistoricalTokens(context);
        if (!active) return;
        Intent raw = new Intent(ACTION_REFRESH);
        set(context, token(context, REQUEST_REFRESH, raw), at);
    }

    public static void cancelRefresh(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(token(context, REQUEST_REFRESH, new Intent(ACTION_REFRESH)));
    }

    /** Also clears the non-unique native 5.1 / Flyme records created by older build tokens. */
    private static void cancelHistoricalTokens(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        int[] requests = {REQUEST_FIRE, REQUEST_REFRESH, REQUEST_REBOOT};
        String[] actions = {ACTION_FIRE, ACTION_REFRESH, ACTION_REBOOT};
        String[] kinds = {"FEEDING", "BEDTIME", "WAKE"};
        for (int i = 0; i < actions.length; i++) {
            int variants = i == 0 ? kinds.length : 1;
            for (int k = 0; k < variants; k++) {
                for (int variant = 0; variant < 4; variant++) {
                    Intent raw = new Intent(actions[i]).setPackage(context.getPackageName()).setClass(context, ReminderReceiver.class);
                    // On 5.1, two concurrent PendingIntent creator retries can insert duplicate
                    // alarm records. Rebind to one existing token, then cancel the shared identity.
                    raw.putExtra(EXTRA_KIND, kinds[k]).putExtra(EXTRA_DUE, i == 0 ? (variant % 2 == 0 ? 1L : 0L) : 0L).putExtra(EXTRA_AT, 0L);
                    int flags = PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_UPDATE_CURRENT;
                    PendingIntent old = PendingIntent.getBroadcast(context, requests[i], raw, flags);
                    if (old != null) am.cancel(old);
                    // The 5.1 service holds a distinct queue per creator/operation; cancel all
                    // matching own records identified by this activity when old ones were leaked.
                    if (i == 0) am.cancel(PendingIntent.getBroadcast(context, requests[i], raw, PendingIntent.FLAG_NO_CREATE));
                }
            }
        }
        // Cancelled tokens no longer identify the alarm records. Set our fresh non-colliding tokens.
        am.cancel(token(context, REQUEST_FIRE, new Intent(ACTION_FIRE)));
        am.cancel(token(context, REQUEST_REFRESH, new Intent(ACTION_REFRESH)));
        am.cancel(token(context, REQUEST_REBOOT, new Intent(ACTION_REBOOT)));
    }

    public static void scheduleFromBoot(Context context) {
        // Recovery comes from the saved rules, not from the physical "scheduled" state of an alarm.
        set(context, token(context, REQUEST_REBOOT, new Intent(ACTION_REBOOT)), System.currentTimeMillis() + 3000L);
    }

    private static Intent fireIntent(ReminderRule.Kind kind, ReminderPlanner.Occurrence o) {
        return new Intent(ACTION_FIRE).putExtra(EXTRA_KIND, kind.name()).putExtra(EXTRA_DUE, o.dueAt).putExtra(EXTRA_AT, o.at);
    }

    public static void schedule(Context context, ReminderRule.Kind kind, ReminderPlanner.Occurrence o, long now) {
        if (kind == null || o == null || o.at < now - 60_000L || o.at > now + 9L * 24 * 60 * 60_000L) return;
        set(context, token(context, REQUEST_FIRE, fireIntent(kind, o)), Math.max(o.at, now + 500L));
    }

    public static void cancel(Context context) { cancelHistoricalTokens(context); }
}
