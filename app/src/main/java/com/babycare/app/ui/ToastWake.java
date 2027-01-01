package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.Toast;

import com.babycare.app.R;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.AwakeRecord;

/** Awake observation is real data for elapsed reminders, not invented start/end sleep data. */
final class ToastWake {
    interface Saved { void now(); }
    private ToastWake() {}

    static void show(Activity activity) { show(activity, null); }

    static void show(final Activity activity, final Saved saved) {
        final CareRepository repository = ((com.babycare.app.BabyCareApp) activity.getApplication()).repository();
        if (repository.loadRecentState().activeSleep != null) {
            new AlertDialog.Builder(activity).setTitle(R.string.toast_wake_title)
                    .setMessage(R.string.reminder_wake_record_help)
                    .setPositiveButton(R.string.ok, null).show();
            return;
        }
        new AlertDialog.Builder(activity).setTitle(R.string.toast_wake_title)
                .setMessage(R.string.reminder_wake_record_help)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.reminder_wake_confirm, (dialog, which) -> {
                    final AwakeRecord record = new AwakeRecord();
                    record.occurredAt = System.currentTimeMillis();
                    Async.run(new Async.Task<Long>() {
                        @Override public Long call() throws Exception { repository.addAwake(record); return record.occurredAt; }
                    }, new Async.Callback<Long>() {
                        @Override public void onSuccess(Long at) {
                            Toast.makeText(activity, activity.getString(R.string.reminder_wake_recorded, TimeUtils.time(at)), Toast.LENGTH_LONG).show();
                            if (saved != null) saved.now();
                        }
                        @Override public void onError(Throwable error) {
                            new AlertDialog.Builder(activity).setTitle(R.string.dialog_data_error)
                                    .setMessage(error.getMessage() == null ? activity.getString(R.string.save_failed) : error.getMessage())
                                    .setPositiveButton(R.string.ok, null).show();
                        }
                    });
                }).show();
    }
}
