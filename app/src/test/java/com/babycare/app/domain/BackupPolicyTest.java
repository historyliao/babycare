package com.babycare.app.domain;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BackupPolicyTest {
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final long NOW = 1_800_000_000_000L;

    @Test
    public void noDataNeverNags() {
        assertFalse(BackupPolicy.shouldRemind(0, 0, NOW, false));
        assertFalse(BackupPolicy.shouldRemind(NOW - 30 * DAY, 0, NOW, false));
    }

    @Test
    public void firstUseAndWeeklyRefreshAreDue() {
        assertTrue(BackupPolicy.shouldRemind(0, 0, NOW, true));
        assertTrue(BackupPolicy.shouldRemind(NOW - 7 * DAY, 0, NOW, true));
        assertTrue(BackupPolicy.shouldRemind(NOW - 30 * DAY, 0, NOW, true));
    }

    @Test
    public void recentBackupOrClockRollbackDoesNotNag() {
        assertFalse(BackupPolicy.shouldRemind(NOW - 6 * DAY, 0, NOW, true));
        assertFalse(BackupPolicy.shouldRemind(NOW - 1, 0, NOW, true));
        assertFalse(BackupPolicy.shouldRemind(NOW + DAY, 0, NOW, true));
    }

    @Test
    public void snoozeHidesTheReminderOnlyUntilItsDeadline() {
        assertFalse(BackupPolicy.shouldRemind(0, NOW + 1, NOW, true));
        assertTrue(BackupPolicy.shouldRemind(0, NOW, NOW, true));
        assertTrue(BackupPolicy.shouldRemind(NOW - 8 * DAY, NOW - 1, NOW, true));
    }
}

