package com.babycare.app.domain;

/** Pure timing rules for the gentle local-backup reminder. */
public final class BackupPolicy {
    public static final long REMINDER_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000;
    public static final long SNOOZE_MS = 3L * 24 * 60 * 60 * 1000;

    private BackupPolicy() {}

    public static boolean shouldRemind(long lastBackupAt, long snoozedUntil,
                                       long now, boolean hasAnyRecords) {
        if (!hasAnyRecords) return false;
        if (lastBackupAt > 0 && now - lastBackupAt < REMINDER_INTERVAL_MS) {
            return false;
        }
        return snoozedUntil <= now;
    }
}
