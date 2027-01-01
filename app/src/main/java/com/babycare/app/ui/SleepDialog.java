package com.babycare.app.ui;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.core.Async;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.SleepRecord;

public final class SleepDialog extends BaseRecordDialog {
    private final SleepRecord original;
    private DateTimeBinding start;
    private DateTimeBinding end;
    private CheckBox ongoing;
    private View endSection;
    private Button saveButton;

    public SleepDialog(Activity activity, SleepRecord record, long defaultTime, Listener listener) {
        super(activity, listener);
        original = record == null ? null : record.copy();
        setContentView(R.layout.dialog_sleep);
        ((TextView) findViewById(R.id.dialogTitle)).setText(record == null
                ? R.string.dialog_sleep_new : R.string.dialog_sleep_edit);

        long initialEnd = record == null ? TimeUtils.minuteFloor(defaultTime)
                : (record.endAt == null ? System.currentTimeMillis() : record.endAt);
        long initialStart = record == null ? initialEnd - TimeUtils.MINUTE_MS * 60 : record.startAt;
        start = new DateTimeBinding(activity, (Button) findViewById(R.id.startDateButton),
                (Button) findViewById(R.id.startTimeButton), TimeUtils.minuteFloor(initialStart));
        end = new DateTimeBinding(activity, (Button) findViewById(R.id.endDateButton),
                (Button) findViewById(R.id.endTimeButton), TimeUtils.minuteFloor(initialEnd));
        ongoing = (CheckBox) findViewById(R.id.sleepOngoing);
        endSection = findViewById(R.id.endSection);
        saveButton = (Button) findViewById(R.id.btnSave);

        if (record == null) {
            ongoing.setVisibility(View.GONE);
        } else {
            ongoing.setVisibility(View.VISIBLE);
            ongoing.setChecked(record.endAt == null);
        }
        applyOngoing();
        ongoing.setOnCheckedChangeListener((buttonView, checked) -> {
            if (!checked) {
                long now = System.currentTimeMillis();
                if (end.get() <= start.get()) end.set(Math.max(now, start.get() + 60_000L));
            }
            applyOngoing();
        });
        bindActions();
        dirtyBaseline = currentSleep();
    }

    private String dirtyBaseline;
    private String currentSleep() {
        return start.get() + "|" + end.get() + "|" + ongoing.isChecked();
    }

    @Override protected boolean recordDraftDirty() {
        return dirtyBaseline != null && !dirtyBaseline.equals(currentSleep());
    }

    @Override protected void onSavedDraft() {
        dirtyBaseline = null;
    }


    private void applyOngoing() {
        endSection.setVisibility(ongoing.getVisibility() == View.VISIBLE && ongoing.isChecked()
                ? View.GONE : View.VISIBLE);
    }

    private void bindActions() {
        Button delete = (Button) findViewById(R.id.btnDelete);
        if (original != null) {
            delete.setVisibility(View.VISIBLE);
            delete.setOnClickListener(v -> confirmDelete(new Async.Task<Void>() {
                @Override
                public Void call() {
                    repo.deleteSleep(original.id);
                    return null;
                }
            }, delete));
        }
        findViewById(R.id.btnCancel).setOnClickListener(v -> dismiss());
        saveButton.setOnClickListener(v -> save());
    }

    private void save() {
        long now = System.currentTimeMillis();
        long startValue = start.get();
        boolean isOngoing = ongoing.getVisibility() == View.VISIBLE && ongoing.isChecked();
        Long endValue = isOngoing ? null : end.get();
        if (startValue > now + 60_000L) {
            showMessage(getContext().getString(R.string.dialog_input_error), "入睡时间不能晚于现在。");
            return;
        }
        if (endValue != null) {
            if (endValue > now + 60_000L) {
                showMessage(getContext().getString(R.string.dialog_input_error), "醒来时间不能晚于现在。");
                return;
            }
            if (endValue <= startValue) {
                showMessage(getContext().getString(R.string.dialog_input_error), "醒来时间必须晚于入睡时间。");
                return;
            }
        }

        final SleepRecord target = original == null ? new SleepRecord() : original.copy();
        target.startAt = startValue;
        target.endAt = endValue;
        beginSave(saveButton);
        Async.run(new Async.Task<Void>() {
            @Override
            public Void call() throws Exception {
                if (original == null) repo.addSleep(target);
                else repo.updateSleep(target);
                return null;
            }
        }, new Async.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                dirtyBaseline = null;
                saved();
            }

            @Override
            public void onError(Throwable error) {
                saveFailed(saveButton);
                showError(error);
            }
        });
    }
}
