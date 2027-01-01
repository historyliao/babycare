package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;

import com.babycare.app.R;
import com.babycare.app.domain.ReminderRule;

/** Opened only by the user from their own notification, including while screen is locked. */
public final class ReminderNextActivity extends Activity {
    private static final int PICK = 6590;
    private boolean shown;

    @Override protected void onCreate(Bundle state) {
        setTheme(ThemeManager.isNight(this) ? R.style.AppTheme_Night_Dialog : R.style.AppTheme_Dialog);
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        shown = state != null && state.getBoolean("reminder_next_shown", false);
        if (shown) return;
        shown = true;
        ReminderRule.Kind kind = com.babycare.app.reminder.AlarmScheduler.kind(
                getIntent() == null ? null : getIntent().getStringExtra("reminder_kind"));
        if (kind == ReminderRule.Kind.FEEDING) {
            onWhich(0);
            return;
        }
        String[] labels = {getString(R.string.action_feed), getString(R.string.action_diaper),
                getString(R.string.action_sleep), getString(R.string.reminder_quick_wake)};
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.reminder_go_record).setItems(labels, (d, which) -> onWhich(which))
                .setNegativeButton(R.string.cancel, (d, which) -> finish()).setOnCancelListener(d -> finish()).create();
        dialog.setOnDismissListener(d -> finish());
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setGravity(Gravity.BOTTOM);
    }

    private void onWhich(int which) {
        if (which == 3) { ToastWake.show(this, this::finish); return; }
        if (which == 0 || which == 1 || which == 2) {
            BaseRecordDialog.Listener ignored = () -> { };
            BaseRecordDialog target = which == 0 ? new FeedingDialog(this, null, System.currentTimeMillis(), ignored)
                    : which == 1 ? new DiaperDialog(this, null, System.currentTimeMillis(), ignored)
                    : new SleepDialog(this, null, System.currentTimeMillis(), ignored);
            target.show();
            target.setOnDismissListener(d -> { target.setOnDismissListener(null); finish(); });
            return;
        }
        finish();
    }

    @Override protected void onSaveInstanceState(Bundle bundle) {
        super.onSaveInstanceState(bundle); bundle.putBoolean("reminder_next_shown", shown);
    }
}
