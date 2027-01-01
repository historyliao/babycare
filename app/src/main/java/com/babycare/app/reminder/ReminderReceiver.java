package com.babycare.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.babycare.app.domain.ReminderRule;

/** No exported services. Android must specifically send BOOT_COMPLETED or our PendingIntent. */
public final class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        // Only BOOT_COMPLETED and system events are exported. Explicit local PendingIntents are
        // delivered to this component without allowing arbitrary third-party reminder actions.
        String action = intent.getAction();
        if (AlarmScheduler.ACTION_REBOOT.equals(action) || AlarmScheduler.ACTION_REFRESH.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action) || "android.intent.action.MY_PACKAGE_REPLACED".equals(action)
                || "android.intent.action.TIMEZONE_CHANGED".equals(action) || "android.intent.action.DATE_CHANGED".equals(action)) {
            ReminderService.reconcileNow(context);
        } else if (AlarmScheduler.ACTION_FIRE.equals(action)) {
            ReminderRule.Kind kind = AlarmScheduler.kind(intent.getStringExtra(AlarmScheduler.EXTRA_KIND));
            if (kind == null) return;
            if (intent.getBooleanExtra("reminder_control", false)) {
                int control = intent.getIntExtra(ReminderService.EXTRA_ACTION, ReminderService.ACTION_OFF);
                ReminderService.apply(context, kind, control == ReminderService.ACTION_SNOOZE
                        ? com.babycare.app.domain.ReminderEngine.Action.SNOOZE
                        : com.babycare.app.domain.ReminderEngine.Action.OFF, 0, 0);
            } else {
                ReminderService.deliver(context, kind, intent.getLongExtra(AlarmScheduler.EXTRA_DUE, 0),
                        intent.getLongExtra(AlarmScheduler.EXTRA_AT, 0), intent.hasExtra(AlarmScheduler.EXTRA_DUE));
            }
        }
    }
}
