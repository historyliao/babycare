package com.babycare.app.core;

import android.content.Context;
import android.content.SharedPreferences;

/** Small preference store. Nothing here needs a permission or network access. */
public final class AppPrefs {
    private static final String NAME = "babycare_settings";
    private static final String KEY_NIGHT = "night_mode";
    private static final String KEY_LAST_METHOD = "last_feeding_method";
    private static final String KEY_LAST_BOTTLE_AMOUNT = "last_bottle_amount";
    private static final String KEY_LAST_BACKUP_AT = "last_backup_at";
    private static final String KEY_BACKUP_SNOOZE_UNTIL = "backup_snooze_until";

    public static boolean reminderDelivered(Context context, com.babycare.app.domain.ReminderRule.Kind kind) {
        return prefs(context).getBoolean("reminder_delivered_" + kind.name(), false);
    }

    public static void setReminderDelivered(Context context, com.babycare.app.domain.ReminderRule.Kind kind, boolean value) {
        prefs(context).edit().putBoolean("reminder_delivered_" + kind.name(), value).commit();
    }

    public static long lastAwakeFact(Context context) {
        return prefs(context).getLong("last_awake_fact", 0L);
    }

    public static void recordWakeFact(Context context, long at) {
        if (at <= 0 || at > System.currentTimeMillis() + 60_000L) throw new IllegalArgumentException("Bad wake time");
        if (at > lastAwakeFact(context)) prefs(context).edit().putLong("last_awake_fact", at).commit();
    }

    private AppPrefs() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isNight(Context context) {
        return prefs(context).getBoolean(KEY_NIGHT, false);
    }

    public static void setNight(Context context, boolean night) {
        prefs(context).edit().putBoolean(KEY_NIGHT, night).apply();
    }

    public static String lastFeedingMethod(Context context) {
        return prefs(context).getString(KEY_LAST_METHOD, "bottle");
    }

    public static void setLastFeedingMethod(Context context, String method) {
        prefs(context).edit().putString(KEY_LAST_METHOD, method).apply();
    }

    public static int lastBottleAmount(Context context) {
        return prefs(context).getInt(KEY_LAST_BOTTLE_AMOUNT, 0);
    }

    public static void setLastBottleAmount(Context context, int amount) {
        prefs(context).edit().putInt(KEY_LAST_BOTTLE_AMOUNT, amount).apply();
    }

    public static long lastBackupAt(Context context) {
        return prefs(context).getLong(KEY_LAST_BACKUP_AT, 0L);
    }

    public static void recordBackup(Context context, long at) {
        prefs(context).edit().putLong(KEY_LAST_BACKUP_AT, at)
                .putLong(KEY_BACKUP_SNOOZE_UNTIL, 0L).apply();
    }

    public static long backupSnoozedUntil(Context context) {
        return prefs(context).getLong(KEY_BACKUP_SNOOZE_UNTIL, 0L);
    }

    public static void snoozeBackupReminder(Context context, long now) {
        prefs(context).edit().putLong(KEY_BACKUP_SNOOZE_UNTIL,
                now + com.babycare.app.domain.BackupPolicy.SNOOZE_MS).apply();
    }
}
