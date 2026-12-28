package com.babycare.app.ui;

import android.app.Activity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.core.Async;
import com.babycare.app.domain.GrowthUnits;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.GrowthRecord;

/** Add or edit one height/weight measurement; either field is optional. */
public final class GrowthDialog extends BaseRecordDialog {
    private final GrowthRecord original;
    private DateTimeBinding time;
    private EditText heightInput;
    private EditText weightInput;
    private Button saveButton;

    public GrowthDialog(Activity activity, GrowthRecord record, long defaultTime, Listener listener) {
        super(activity, listener);
        original = record == null ? null : record.copy();
        setContentView(R.layout.dialog_growth);
        ((TextView) findViewById(R.id.dialogTitle)).setText(record == null
                ? R.string.dialog_growth_new : R.string.dialog_growth_edit);
        time = new DateTimeBinding(activity, (Button) findViewById(R.id.dateButton),
                (Button) findViewById(R.id.timeButton),
                TimeUtils.minuteFloor(record == null ? defaultTime : record.measuredAt));
        heightInput = (EditText) findViewById(R.id.heightInput);
        weightInput = (EditText) findViewById(R.id.weightInput);
        saveButton = (Button) findViewById(R.id.btnSave);
        if (record != null) {
            heightInput.setText(GrowthUnits.heightInput(record.heightMm));
            weightInput.setText(GrowthUnits.weightInput(record.weightG));
        }
        Button delete = (Button) findViewById(R.id.btnDelete);
        if (original != null) {
            delete.setVisibility(View.VISIBLE);
            delete.setOnClickListener(v -> confirmDelete(new Async.Task<Void>() {
                @Override
                public Void call() {
                    repo.deleteGrowth(original.id);
                    return null;
                }
            }, delete, R.string.growth_delete_message));
        }
        findViewById(R.id.btnCancel).setOnClickListener(v -> dismiss());
        saveButton.setOnClickListener(v -> save());
    }

    private void save() {
        long measuredAt = time.get();
        if (measuredAt > System.currentTimeMillis() + 60_000L) {
            showMessage(getContext().getString(R.string.dialog_input_error), "时间不能晚于现在。");
            return;
        }
        final Integer heightMm;
        final Integer weightG;
        try {
            heightMm = GrowthUnits.parseHeightMm(heightInput.getText().toString());
            weightG = GrowthUnits.parseWeightG(weightInput.getText().toString());
        } catch (IllegalArgumentException e) {
            showMessage(getContext().getString(R.string.dialog_input_error), e.getMessage());
            return;
        }
        if (heightMm == null && weightG == null) {
            showMessage(getContext().getString(R.string.dialog_input_error),
                    getContext().getString(R.string.growth_required));
            return;
        }
        final GrowthRecord target = original == null ? new GrowthRecord() : original.copy();
        target.measuredAt = measuredAt;
        target.heightMm = heightMm;
        target.weightG = weightG;
        saveButton.setEnabled(false);
        Async.run(new Async.Task<Void>() {
            @Override
            public Void call() throws Exception {
                if (original == null) repo.addGrowth(target);
                else repo.updateGrowth(target);
                return null;
            }
        }, new Async.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                saved();
            }

            @Override
            public void onError(Throwable error) {
                saveButton.setEnabled(true);
                showError(error);
            }
        });
    }
}

