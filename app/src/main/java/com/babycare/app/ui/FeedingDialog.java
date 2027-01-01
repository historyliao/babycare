package com.babycare.app.ui;

import android.app.Activity;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;
import com.babycare.app.core.Async;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.FeedingRecord;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class FeedingDialog extends BaseRecordDialog {
    private final FeedingRecord original;
    private DateTimeBinding time;
    private RadioButton direct;
    private RadioButton bottle;
    private View amountSection;
    private EditText amountInput;
    private EditText durationInput;
    private Button saveButton;

    public FeedingDialog(Activity activity, FeedingRecord record, long defaultTime, Listener listener) {
        super(activity, listener);
        original = record == null ? null : record.copy();
        setContentView(R.layout.dialog_feeding);
        ((TextView) findViewById(R.id.dialogTitle)).setText(record == null
                ? R.string.dialog_feed_new : R.string.dialog_feed_edit);

        time = new DateTimeBinding(activity, (Button) findViewById(R.id.dateButton),
                (Button) findViewById(R.id.timeButton),
                TimeUtils.minuteFloor(record == null ? defaultTime : record.occurredAt));
        direct = (RadioButton) findViewById(R.id.methodDirect);
        bottle = (RadioButton) findViewById(R.id.methodBottle);
        amountSection = findViewById(R.id.amountSection);
        amountInput = (EditText) findViewById(R.id.amountInput);
        durationInput = (EditText) findViewById(R.id.durationInput);
        saveButton = (Button) findViewById(R.id.btnSave);

        String method = record == null ? AppPrefs.lastFeedingMethod(activity) : record.method;
        if (FeedingRecord.METHOD_DIRECT.equals(method)) direct.setChecked(true);
        else bottle.setChecked(true);
        applyMethod();
        ((RadioGroup) findViewById(R.id.methodGroup))
                .setOnCheckedChangeListener((group, checkedId) -> applyMethod());

        if (record != null) {
            if (record.amountMl != null) amountInput.setText(String.valueOf(record.amountMl));
            if (record.durationMin != null) durationInput.setText(String.valueOf(record.durationMin));
        }
        buildQuickAmounts();
        bindActions();
        dirtyBaseline = currentFeeding();
    }

    private String dirtyBaseline;
    private String currentFeeding() {
        return time.get() + "|" + direct.isChecked() + "|" + amountInput.getText().toString().trim()
                + "|" + durationInput.getText().toString().trim();
    }

    @Override protected boolean recordDraftDirty() {
        return dirtyBaseline != null && !dirtyBaseline.equals(currentFeeding());
    }

    @Override protected void onSavedDraft() {
        dirtyBaseline = null;
    }


    private void applyMethod() {
        amountSection.setVisibility(direct.isChecked() ? View.GONE : View.VISIBLE);
    }

    private void buildQuickAmounts() {
        LinearLayout row = (LinearLayout) findViewById(R.id.quickAmountRow);
        Set<Integer> values = new LinkedHashSet<>();
        int last = AppPrefs.lastBottleAmount(activity);
        if (last > 0) values.add(last);
        values.add(60);
        values.add(90);
        values.add(120);
        values.add(150);
        List<Integer> ordered = new ArrayList<>(values);
        for (int i = 0; i < ordered.size(); i++) {
            final int value = ordered.get(i);
            Button chip = new Button(getContext(), null, 0, R.style.ChipButton);
            chip.setText(value == last ? "上次 " + value + " ml" : value + " ml");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
            lp.rightMargin = dp(7);
            chip.setLayoutParams(lp);
            chip.setSingleLine(true);
            chip.setMinimumWidth(dp(54));
            chip.setOnClickListener(v -> {
                amountInput.setText(String.valueOf(value));
                amountInput.setSelection(amountInput.getText().length());
            });
            row.addView(chip);
        }
    }

    private void bindActions() {
        Button delete = (Button) findViewById(R.id.btnDelete);
        if (original != null) {
            delete.setVisibility(View.VISIBLE);
            delete.setOnClickListener(v -> confirmDelete(new Async.Task<Void>() {
                @Override
                public Void call() {
                    repo.deleteFeeding(original.id);
                    return null;
                }
            }, delete));
        }
        findViewById(R.id.btnCancel).setOnClickListener(v -> dismiss());
        saveButton.setOnClickListener(v -> save());
    }

    private void save() {
        long occurredAt = time.get();
        if (occurredAt > System.currentTimeMillis() + 60_000L) {
            showMessage(getContext().getString(R.string.dialog_input_error), "时间不能晚于现在。");
            return;
        }
        String method = direct.isChecked() ? FeedingRecord.METHOD_DIRECT : FeedingRecord.METHOD_BOTTLE;
        Integer amount = null;
        if (!direct.isChecked()) {
            String text = amountInput.getText().toString().trim();
            if (!TextUtils.isEmpty(text)) {
                try {
                    amount = Integer.parseInt(text);
                } catch (NumberFormatException e) {
                    amount = -1;
                }
                if (amount < 1 || amount > 2000) {
                    showMessage(getContext().getString(R.string.dialog_input_error),
                            "奶量应在 1–2000 ml 之间，或留空表示未记录。");
                    return;
                }
            }
        }
        Integer duration = null;
        String durationText = durationInput.getText().toString().trim();
        if (!TextUtils.isEmpty(durationText)) {
            try {
                duration = Integer.parseInt(durationText);
            } catch (NumberFormatException e) {
                duration = -1;
            }
            if (duration < 1 || duration > 1440) {
                showMessage(getContext().getString(R.string.dialog_input_error),
                        "吃奶时长应在 1–1440 分钟之间，或留空。");
                return;
            }
        }

        final FeedingRecord target = original == null ? new FeedingRecord() : original.copy();
        target.occurredAt = occurredAt;
        target.method = method;
        target.amountMl = amount;
        target.durationMin = duration;
        beginSave(saveButton);
        Async.run(new Async.Task<Void>() {
            @Override
            public Void call() throws Exception {
                if (original == null) repo.addFeeding(target);
                else repo.updateFeeding(target);
                return null;
            }
        }, new Async.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                AppPrefs.setLastFeedingMethod(activity, target.method);
                if (FeedingRecord.METHOD_BOTTLE.equals(target.method) && target.amountMl != null) {
                    AppPrefs.setLastBottleAmount(activity, target.amountMl);
                }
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
