package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioGroup;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.core.Async;
import com.babycare.app.domain.StoolColors;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.DiaperRecord;

public final class DiaperDialog extends BaseRecordDialog {
    private final DiaperRecord original;
    private DateTimeBinding time;
    private CheckBox hasUrine;
    private CheckBox hasStool;
    private RadioGroup urineGroup;
    private RadioGroup stoolGroup;
    private Button stoolColorButton;
    private String selectedStoolColor;
    private Button saveButton;

    public DiaperDialog(Activity activity, DiaperRecord record, long defaultTime, Listener listener) {
        super(activity, listener);
        original = record == null ? null : record.copy();
        setContentView(R.layout.dialog_diaper);
        ((TextView) findViewById(R.id.dialogTitle)).setText(record == null
                ? R.string.dialog_diaper_new : R.string.dialog_diaper_edit);

        time = new DateTimeBinding(activity, (Button) findViewById(R.id.dateButton),
                (Button) findViewById(R.id.timeButton),
                TimeUtils.minuteFloor(record == null ? defaultTime : record.occurredAt));
        hasUrine = (CheckBox) findViewById(R.id.hasUrine);
        hasStool = (CheckBox) findViewById(R.id.hasStool);
        urineGroup = (RadioGroup) findViewById(R.id.urineGroup);
        stoolGroup = (RadioGroup) findViewById(R.id.stoolGroup);
        stoolColorButton = (Button) findViewById(R.id.stoolColorButton);
        saveButton = (Button) findViewById(R.id.btnSave);

        boolean urine = record == null || record.hasUrine;
        boolean stool = record != null && record.hasStool;
        selectedStoolColor = record == null || !StoolColors.isValid(record.stoolColor)
                ? null : record.stoolColor;
        hasUrine.setChecked(urine);
        hasStool.setChecked(stool);
        checkLevel(urineGroup, record == null ? null : record.urineLevel,
                R.id.urineSmall, R.id.urineMedium, R.id.urineLarge, R.id.urineNone);
        checkLevel(stoolGroup, record == null ? null : record.stoolLevel,
                R.id.stoolSmall, R.id.stoolMedium, R.id.stoolLarge, R.id.stoolNone);
        applyUrineEnabled(urine);
        applyStoolEnabled(stool);
        stoolColorButton.setCompoundDrawablePadding(dp(8));
        refreshStoolColorButton();
        stoolColorButton.setOnClickListener(v -> pickStoolColor());
        hasUrine.setOnCheckedChangeListener((buttonView, checked) -> applyUrineEnabled(checked));
        hasStool.setOnCheckedChangeListener((buttonView, checked) -> applyStoolEnabled(checked));
        bindActions();
    }

    private static void checkLevel(RadioGroup group, Integer level, int small, int medium,
                                   int large, int none) {
        int id = none;
        if (level != null && level == 1) id = small;
        else if (level != null && level == 2) id = medium;
        else if (level != null && level == 3) id = large;
        group.check(id);
    }

    private void applyUrineEnabled(boolean enabled) {
        setGroupEnabled(urineGroup, enabled);
        findViewById(R.id.urineAmountLabel).setAlpha(enabled ? 1f : 0.42f);
    }

    private void applyStoolEnabled(boolean enabled) {
        setGroupEnabled(stoolGroup, enabled);
        findViewById(R.id.stoolAmountLabel).setAlpha(enabled ? 1f : 0.42f);
        findViewById(R.id.stoolColorLabel).setAlpha(enabled ? 1f : 0.42f);
        stoolColorButton.setEnabled(enabled);
        stoolColorButton.setAlpha(enabled ? 1f : 0.42f);
    }

    private void refreshStoolColorButton() {
        String label = selectedStoolColor == null
                ? getContext().getString(R.string.stool_color_unrecorded)
                : StoolColorUi.label(selectedStoolColor);
        stoolColorButton.setText(label + "  ▾");
        Drawable swatch = StoolColorUi.swatch(getContext(), selectedStoolColor);
        stoolColorButton.setCompoundDrawables(swatch, null, null, null);
    }

    private void pickStoolColor() {
        final String[] labels = new String[StoolColors.count() + 1];
        labels[0] = getContext().getString(R.string.stool_color_unrecorded);
        for (int i = 1; i < labels.length; i++) labels[i] = StoolColors.labelAt(i);
        final int checked = StoolColors.indexOf(selectedStoolColor);
        new AlertDialog.Builder(activity)
                .setTitle(R.string.stool_color_picker_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    selectedStoolColor = StoolColors.codeAt(which);
                    refreshStoolColorButton();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void bindActions() {
        Button delete = (Button) findViewById(R.id.btnDelete);
        if (original != null) {
            delete.setVisibility(View.VISIBLE);
            delete.setOnClickListener(v -> confirmDelete(new Async.Task<Void>() {
                @Override
                public Void call() {
                    repo.deleteDiaper(original.id);
                    return null;
                }
            }, delete));
        }
        findViewById(R.id.btnCancel).setOnClickListener(v -> dismiss());
        saveButton.setOnClickListener(v -> save());
    }

    private void save() {
        if (!hasUrine.isChecked() && !hasStool.isChecked()) {
            showMessage(getContext().getString(R.string.dialog_input_error), "请至少勾选小便或大便。");
            return;
        }
        if (time.get() > System.currentTimeMillis() + 60_000L) {
            showMessage(getContext().getString(R.string.dialog_input_error), "时间不能晚于现在。");
            return;
        }
        final DiaperRecord target = original == null ? new DiaperRecord() : original.copy();
        target.occurredAt = time.get();
        target.hasUrine = hasUrine.isChecked();
        target.hasStool = hasStool.isChecked();
        target.urineLevel = target.hasUrine
                ? selectedLevel(urineGroup, R.id.urineSmall, R.id.urineMedium, R.id.urineLarge, R.id.urineNone)
                : null;
        target.stoolLevel = target.hasStool
                ? selectedLevel(stoolGroup, R.id.stoolSmall, R.id.stoolMedium, R.id.stoolLarge, R.id.stoolNone)
                : null;
        target.stoolColor = target.hasStool ? selectedStoolColor : null;
        saveButton.setEnabled(false);
        Async.run(new Async.Task<Void>() {
            @Override
            public Void call() throws Exception {
                if (original == null) repo.addDiaper(target);
                else repo.updateDiaper(target);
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
