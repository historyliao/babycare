package com.babycare.app.reminder;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import com.babycare.app.domain.TimeUtils;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;
import com.babycare.app.domain.RecentState;
import com.babycare.app.domain.ReminderEngine;
import com.babycare.app.domain.ReminderPlanner;
import com.babycare.app.domain.ReminderRule;
import com.babycare.app.domain.TimeUtils;

/** Serial local state transition, used by UI, alarms, notification actions and boot. */
public final class ReminderService {
    public static final String EXTRA_ACTION = "reminder_action";
    public static final int ACTION_REFRESH = 0;
    public static final int ACTION_FIRE = 1;
    public static final int ACTION_SNOOZE = 2;
    public static final int ACTION_OFF = 3;
    public static final int ACTION_DISMISSED = 4;
    public static final String EXTRA_NEXT_AT = "reminder_next_at";
    public static final String EXTRA_HAS_ACTIVE = "reminder_has_active";
    private static final String CHANNEL = "care_reminders";
    private ReminderService() {}

    public static final class Status {
        public ReminderEngine engine;
        public RecentState facts;
        public long now;
        public boolean notifications;
        public boolean failed;
        public String error = "";
    }

    static synchronized Status reconcile(Context context, ReminderRule.Kind kind, ReminderEngine.Action action,
                                         long due, long at, boolean hasDelivery, boolean immediate, boolean withFacts) {
        ReminderRepository storage = new ReminderRepository(context);
        ReminderEngine e = storage.load();
        RecentState facts = withFacts
                ? ((com.babycare.app.BabyCareApp) context.getApplicationContext()).repository().loadRecentState()
                : new RecentState();
        long now = System.currentTimeMillis();
        boolean notifications = notificationsAllowed(context);
        ReminderPlanner.Occurrence delivered = null;
        boolean changed = false;
        if (kind != null) {
            if (action == ReminderEngine.Action.FIRE) {
                ReminderPlanner.Occurrence expected = e.preview(kind, facts, now);
                if (!notifications || expected == null || !e.isAvailable() || (hasDelivery && (expected.dueAt != round(due) || expected.at != round(at)))
                        || (!expected.snooze && expected.at > now + 60_000L)) {
                    action = ReminderEngine.Action.REFRESH;
                }
            }
            delivered = e.reconcile(kind, action, facts, now);
            if (action == ReminderEngine.Action.OFF || action == ReminderEngine.Action.SNOOZE || !notifications) {
                cancel(context, kind);
                AppPrefs.setReminderDelivered(context, kind, false);
                changed = true;
            }
        }
        boolean failed = false;
        String problem = "";
        if (delivered != null) {
            try {
                notify(context, e, delivered, immediate);
                AppPrefs.setReminderDelivered(context, kind, true);
                changed = true;
            } catch (RuntimeException forbidden) {
                e.unsend(kind);
                changed = true; failed = true;
                problem = context.getString(R.string.reminder_system_failed);
            }
        }
        if (!failed) {
            try {
                AlarmScheduler.cancel(context);
                ReminderPlanner.Occurrence nearest = null;
                ReminderRule.Kind nearestKind = null;
                Long calendarWake = null;
                for (ReminderRule.Kind k : ReminderRule.Kind.values()) {
                    ReminderRule r = e.get(k);
                    if (!r.enabled) continue;
                    if (r.mode == ReminderRule.Mode.CLOCK && r.date == null) {
                        long atMidnight = ReminderPlanner.day(now + 24 * 60 * TimeUtils.MINUTE_MS);
                        calendarWake = calendarWake == null ? atMidnight : Math.min(calendarWake, atMidnight);
                    }
                    ReminderPlanner.Occurrence o = e.preview(k, facts, now);
                    if (o != null && o.at >= now - TimeUtils.MINUTE_MS * 2 && o.at < now + 24 * 60 * TimeUtils.MINUTE_MS && o.at <= now + com.babycare.app.domain.ReminderRule.MAX_INTERVAL + 9L * 24 * 60 * TimeUtils.MINUTE_MS
                            && (nearest == null || o.at < nearest.at)) {
                        nearest = o; nearestKind = k;
                    }
                }
                if (nearest != null) AlarmScheduler.schedule(context, nearestKind, nearest, now);
                AlarmScheduler.refresh(context, calendarWake == null ? 0 : calendarWake, calendarWake != null);
                if (changed) storage.save(e);
            } catch (Exception error) {
                failed = true;
                problem = context.getString(R.string.reminder_system_failed);
                try { storage.save(e); } catch (Exception ignored) { /* UI continues; status remains unavailable */ }
            }
        }
        e.setAvailable(!failed, problem);
        Status out = new Status();
        out.engine = e; out.facts = facts; out.now = now;
        out.notifications = notifications;
        out.failed = failed; out.error = problem;
        return out;
    }

    private static void cancel(Context context, ReminderRule.Kind kind) {
        NotificationManager n = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (n != null) n.cancel(tag(kind), 0);
    }

    public static Status reconcileNow(Context context) {
        try { return reconcile(context, null, ReminderEngine.Action.REFRESH, 0, 0, false, true, true); }
        catch (Exception error) { return error(context, error); }
    }

    public static Status apply(Context context, ReminderRule rule) {
        ReminderRepository storage = new ReminderRepository(context);
        try {
            com.babycare.app.core.Async.runSync(new com.babycare.app.core.Async.Task<Void>() {
                public Void call() throws Exception {
                    ReminderEngine active = storage.load(); active.put(rule); storage.save(active); return null;
                }
            });
        } catch (Exception error) { return error(context, error); }
        if (!rule.enabled) {
            NotificationManager n = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (n != null) n.cancel(tag(rule.kind), 0);
            AppPrefs.setReminderDelivered(context, rule.kind, false);
        }
        return reconcile(context, null, ReminderEngine.Action.REFRESH, 0, 0, false, true, true);
    }

    public static Status apply(Context context, ReminderRule.Kind kind, ReminderEngine.Action action,
                               long dueAt, long at) {
        return reconcile(context, kind, action, dueAt, at, false, true, true);
    }

    static void deliver(Context context, ReminderRule.Kind kind, long due, long at, boolean hasDelivery) {
        reconcile(context, kind, ReminderEngine.Action.FIRE, due, at, hasDelivery, false, true);
    }

    private static Status error(Context context, Throwable error) {
        Status s = new Status(); s.failed = true; s.engine = new ReminderEngine(); s.engine.setAvailable(false, "");
        s.facts = new RecentState(); s.now = System.currentTimeMillis();
        s.error = context.getString(R.string.reminder_system_failed);
        return s;
    }

    private static int compatApi() { return android.os.Build.VERSION.SDK_INT; }

    private static long round(long t) { return Math.floorDiv(t + 30_000L, 60_000L) * 60_000L; }

    public static boolean notificationsAllowed(Context context) {
        return Versions.allowed(context);
    }

    private static final class Versions {
        static boolean allowed(Context context) {
            if (Build.VERSION.SDK_INT >= 24) return NotificationCompatibility.allowed(context);
            try {
                android.app.AppOpsManager ops = (android.app.AppOpsManager)
                        context.getSystemService(Context.APP_OPS_SERVICE);
                return ops != null && ops.checkOpNoThrow("android:post_notification",
                        android.os.Process.myUid(), context.getPackageName()) == 0;
            } catch (RuntimeException unavailable) {
                return true;
            }
        }
    }

    private static String tag(ReminderRule.Kind kind) { return "care-reminder-" + kind.name(); }

    private static void notify(Context context, ReminderEngine e, ReminderPlanner.Occurrence o, boolean immediate) {
        NotificationManager n = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (n == null || !notificationsAllowed(context)) {
            throw new SecurityException("通知未开启");
        }
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT);
            n.createNotificationChannel(ch);
        }
        String label = ReminderText.name(context, e.get(o.kind));
        ReminderRule rule = e.get(o.kind);
        String body = ReminderText.body(context, rule, o);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        Intent opened = new Intent(context, com.babycare.app.ui.ReminderNextActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_ACTION, ACTION_FIRE).putExtra("reminder_kind", o.kind.name())
                .putExtra("reminder_due", o.dueAt);
        PendingIntent open = PendingIntent.getActivity(context, 6000, opened, flags | PendingIntent.FLAG_ONE_SHOT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(context, CHANNEL) : new Notification.Builder(context);
        b.setSmallIcon(R.drawable.ic_stat_reminder).setContentTitle(context.getString(
                o.interval ? R.string.reminder_title_interval : R.string.reminder_title_clock, label))
                .setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(open).setOnlyAlertOnce(false).setAutoCancel(false)
                .setWhen(o.at).setShowWhen(true)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_edit,
                        context.getString(R.string.reminder_go_record), open).build());
        if (reminderActionAllowed(o.kind, ACTION_SNOOZE) && remindersCanSnooze(e, o)) {
            PendingIntent snooze = notificationAction(context, ACTION_SNOOZE, o.kind);
            b.addAction(new Notification.Action.Builder(android.R.drawable.ic_lock_idle_alarm,
                    context.getString(R.string.reminder_next_snooze, ReminderPlanner.DELAY_MS / TimeUtils.MINUTE_MS), snooze).build());
        }
        b.addAction(new Notification.Action.Builder(R.drawable.ic_chevron_right,
                context.getString(R.string.reminder_next_dismiss), notificationAction(context, ACTION_OFF, o.kind)).build());
        b.setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE);
        n.notify(tag(o.kind), 0, b.build());
    }

    private static boolean remindersCanSnooze(ReminderEngine e, ReminderPlanner.Occurrence o) {
        ReminderRule r = e.get(o.kind);
        long at = TimeUtils.minuteFloor(Math.max(o.at, e.firedAt(o.kind)));
        return !ReminderPlanner.quietAt(r, at) && ReminderPlanner.allowedFor(at + ReminderPlanner.DELAY_MS, r, e.firedAt(o.kind));
    }

    public static boolean reminderActionAllowed(ReminderRule.Kind kind, int action) {
        return action == ACTION_SNOOZE || action == ACTION_OFF;
    }

    static void setQuietly(Context context, ReminderRule.Kind kind) {
        NotificationManager n = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (n != null) n.cancel(tag(kind), 0);
    }

    private static PendingIntent notificationAction(Context context, int action, ReminderRule.Kind kind) {
        Intent a = new Intent(context, ReminderReceiver.class).setAction(AlarmScheduler.ACTION_FIRE)
                .putExtra("reminder_control", action == ACTION_OFF).putExtra(EXTRA_ACTION, action)
                .putExtra(AlarmScheduler.EXTRA_KIND, kind.name());
        return PendingIntent.getBroadcast(context, action == ACTION_OFF ? 5890 : 5891, a,
                PendingIntent.FLAG_UPDATE_CURRENT);
    }
    /** Only called from an explicit API 24+ branch, preventing verifier lookups on Android 5.1. */
    private static final class NotificationCompatibility {
        static boolean allowed(Context context) {
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            return manager != null && new NotificationsCompat().isAllowed(manager);
        }
    }


    /** Isolated so the class verifier on Android 5.1 does not resolve the API 24 method. */
    private static final class NotificationsCompat {
        @android.annotation.TargetApi(24)
        @android.annotation.SuppressLint("NewApi")
        boolean isAllowed(NotificationManager manager) { return manager.areNotificationsEnabled(); }
    }
}
