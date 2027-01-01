package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import com.babycare.app.R;
import com.babycare.app.domain.ReminderPlanner;
import com.babycare.app.domain.ReminderRule;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.reminder.ReminderService;
import com.babycare.app.reminder.ReminderText;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Explicit save is the only route that changes clock rules. */
public final class ReminderSettings {
    private static final Set<String> USE_NOW_WEEKDAYS = new HashSet<>();
    private ReminderSettings() {}

    public static void editor(Activity activity, View anchor, ReminderRule original) {
        editor(activity, anchor, original, 0L);
    }

    public static void editor(Activity activity, View anchor, ReminderRule original, long observedAwakeAt) {
        new Editor(activity, original, observedAwakeAt).show();
    }

    public static Intent intentFor(Context context) {
        return new Intent(Settings.ACTION_SETTINGS)
                .putExtra(":settings:show_fragment", "com.android.settings.applications.InstalledAppDetails")
                .putExtra("package", context.getPackageName());
    }

    private static final class Editor extends Dialog {
        private final Activity activity;
        private final ReminderRule initial;
        private final ReminderRule draft;
        private final long observedAwakeAt;
        private final ScrollView sheet;
        private Button timeButton;
        private Button dateButton;
        private Button weekdaysButton;
        private EditText hourInput;
        private EditText minuteInput;
        private EditText nameInput;
        private TextView next;
        private TextView title;
        private TextView nameLabel;
        private TextView ruleLabel;
        private TextView quietLabel;
        private TextView previewLabel;
        private TextView intervalHourLabel;
        private TextView intervalMinuteLabel;
        private TextView brandLabel;
        private TextView secondaryLabel;
        private boolean wakeDayPickerVisibility;
        private final java.util.List<TextView> labels = new java.util.ArrayList<>();
        private TextView hint;
        private LinearLayout clockFields;
        private LinearLayout intervalFields;
        private LinearLayout dayRow;
        private Button repeatButton;
        private Button onceButton;
        private Button saveButton;
        private Button quiSwitch;
        private Button quietStart;
        private Button quietEnd;
        private Dialog daysDialog;
        private int lastDays;
        private long previewAt;
        private final Set<Long> revived = new HashSet<>();
        private boolean dirty;

        Editor(Activity activity, ReminderRule original, long observedAwakeAt) {
            super(activity, ThemeManager.isNight(activity) ? R.style.AppTheme_Night_Dialog : R.style.AppTheme_Dialog);
            this.activity = activity;
            this.observedAwakeAt = observedAwakeAt;
            initial = original.copy();
            draft = original.copy();
            draft.customLabel = draft.customLabel == null ? "" : draft.customLabel;
            lastDays = draft.days;
            setCanceledOnTouchOutside(true);
            sheet = new ScrollView(activity);
            sheet.setBackgroundResource(R.drawable.bg_sheet);
            sheet.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.sheetBg)));
            sheet.setFillViewport(true);
            sheet.setPadding(0, dim(10), 0, 0);
            sheet.addView(build());
            setContentView(sheet);
            setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override public void onCancel(DialogInterface d) { confirm(); }
            });
            setOnShowListener(new android.content.DialogInterface.OnShowListener() { @Override public void onShow(DialogInterface dialog) {
                Window w = getWindow();
                if (w != null) {
                    w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
                    w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                    w.getDecorView().setBackgroundColor(color(R.attr.sheetBg));
                }
            }});
            refreshPreview();
        }

        @Override protected void onStart() {
            super.onStart();
            // The base Dialog applies a plain theme; custom sheet buttons must stay readable at night.
            scrollAndReapply(() -> {
                for (java.util.Map.Entry<Button, Boolean> e : choiceStates.entrySet()) {
                    paintChoice(e.getKey(), e.getValue());
                }
                if (nameInput != null) {
                    nameInput.setTextColor(color(R.attr.textPrimary));
                    nameInput.setText(draft.customLabel);
                    nameInput.setHint(R.string.reminder_name_hint);
                    nameInput.setHintTextColor(color(R.attr.textHint));
                    nameInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.fieldBg)));
                }
                for (EditText entry : new EditText[]{hourInput, minuteInput}) {
                    if (entry != null) {
                        entry.setTextColor(color(R.attr.textPrimary));
                        entry.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.fieldBg)));
                    }
                }
                if (title != null) title.setTextColor(color(R.attr.textPrimary));
                if (nameLabel != null) nameLabel.setTextColor(color(R.attr.textSecondary));
                if (ruleLabel != null) ruleLabel.setTextColor(color(R.attr.textSecondary));
                if (quietLabel != null) quietLabel.setTextColor(color(R.attr.textPrimary));
                if (previewLabel != null) previewLabel.setTextColor(color(R.attr.textPrimary));
                if (intervalHourLabel != null) intervalHourLabel.setTextColor(color(R.attr.textSecondary));
                if (intervalMinuteLabel != null) intervalMinuteLabel.setTextColor(color(R.attr.textSecondary));
                if (next != null) next.setTextColor(color(R.attr.brand));
                if (hint != null) hint.setTextColor(color(R.attr.textSecondary));
                for (TextView v : labels) {
                    if (v != next && v != hint) v.setTextColor(color(R.attr.textSecondary));
                }
                if (quiSwitch != null) quiSwitch.setTextColor(color(draft.quiet ? R.attr.brand : R.attr.textSecondary));
                Button del = id(sheet, R.id.reminderDelete);
                if (del != null) {
                    del.setTextColor(color(R.attr.danger));
                    del.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.dangerSoft)));
                }
            });
        }

        private void scrollAndReapply(Runnable after) { if (after != null) after.run(); }

        @Override public void onRestoreInstanceState(android.os.Bundle bundle) {
            super.onRestoreInstanceState(bundle);
            // A configuration refresh (night mode) must not discard unsaved draft changes.
            if (nameInput != null) draft.customLabel = nameInput.getText().toString();
            if (hourInput != null) {
                long total = (parse(hourInput.getText().toString(), 0) * 60L + parse(minuteInput.getText().toString(), 0)) * TimeUtils.MINUTE_MS;
                draft.intervalMs = Math.max(0, total);
            }
            changed(false);
        }

        private int dim(float dp) { return (int) (dp * activity.getResources().getDisplayMetrics().density + .5f); }

        private int color(int attr) { return ThemeManager.color(activity, attr); }

        private <T extends View> T id(View v, int resource) { return v.findViewById(resource); }

        private final java.util.Map<Button, Boolean> choiceStates = new java.util.HashMap<>();

        private TextView text(String value, int size, int colorRes, int top) {
            TextView v = new TextView(activity);
            v.setText(value); v.setTextSize(size); v.setTextColor(colorRes); labels.add(v);
            v.setId(View.generateViewId());
            v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            if (top > 0) ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin = dim(top);
            v.setLineSpacing(dim(2), 1f);
            return v;
        }

        private Button button(String label, int resource, boolean primary) {
            Button b = new Button(activity, null, 0, primary ? R.style.PrimaryButton : R.style.SecondaryButton);
            choiceStates.put(b, true);
            b.setSaveEnabled(false);
            b.setText(label); b.setId(resource);
            b.setAllCaps(false);
            return b;
        }

        private View build() {
            LinearLayout col = new LinearLayout(activity);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dim(20), dim(18), dim(20), dim(16));
            col.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            String name = activity.getString(initial.kind == ReminderRule.Kind.BEDTIME ? R.string.reminder_bedtime : initial.kind == ReminderRule.Kind.WAKE ? R.string.reminder_wake : R.string.reminder_feeding);
            title = text(getString(initial.kind == ReminderRule.Kind.BEDTIME || initial.kind == ReminderRule.Kind.WAKE ? R.string.reminder_sleep_heading : R.string.reminder_feeding), 21, color(R.attr.textPrimary), 0);
            title.setId(R.id.dialogTitle);
            col.addView(title);

            if (initial.kind != ReminderRule.Kind.BEDTIME) {
                nameLabel = text(getString(R.string.reminder_name), 13, color(R.attr.textSecondary), 14);
                col.addView(nameLabel);
                nameInput = new EditText(activity);
                nameInput.setBackgroundResource(R.drawable.bg_field);
                nameInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.fieldBg)));
                nameInput.setTextColor(color(R.attr.textPrimary)); nameInput.setHintTextColor(color(R.attr.textHint));
                nameInput.setHint(R.string.reminder_name_hint); nameInput.setTextSize(16); nameInput.setSingleLine(true);
                nameInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16)});
                nameInput.setPadding(dim(13), dim(9), dim(13), dim(9));
                nameInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
                nameInput.setText(draft.customLabel);
                nameInput.setHint(R.string.reminder_name_hint);
                nameInput.setMinimumHeight(dim(48));
                col.addView(nameInput);
            }

            ruleLabel = text(activity.getString(R.string.reminder_rule), 13, color(R.attr.textSecondary), 16);
            col.addView(ruleLabel);
            LinearLayout modes = new LinearLayout(activity); modes.setOrientation(LinearLayout.HORIZONTAL);
            Button clock = button(getString(R.string.reminder_clock), R.id.reminderModeClock, false);
            clock.setLayoutParams(new LinearLayout.LayoutParams(0, dim(48), 1));
            modes.addView(clock);
            if (initial.kind != ReminderRule.Kind.BEDTIME) {
                Button interval = button(getString(R.string.reminder_interval), R.id.reminderModeInterval, false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dim(48), 1);
                lp.leftMargin = dim(6); interval.setLayoutParams(lp); modes.addView(interval);
                interval.setOnClickListener(v -> { draft.mode = ReminderRule.Mode.INTERVAL; changed(); });
            }
            clock.setOnClickListener(v -> { draft.mode = ReminderRule.Mode.CLOCK; changed(); });
            col.addView(modes);

            clockFields = new LinearLayout(activity); clockFields.setOrientation(LinearLayout.VERTICAL); col.addView(clockFields);
            if (initial.kind == ReminderRule.Kind.WAKE) {
                LinearLayout wakeKinds = new LinearLayout(activity); wakeKinds.setOrientation(LinearLayout.HORIZONTAL);
                for (int i = 0; i < 2; i++) {
                    final boolean once = i == 0;
                    Button b = button(getString(once ? R.string.reminder_date_mode : R.string.reminder_repeat), once ? R.id.reminderWakeOnce : R.id.reminderWakeRepeat, false);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dim(48), 1);
                    if (i > 0) lp.leftMargin = dim(6); b.setLayoutParams(lp);
                    b.setOnClickListener(v -> { if (once) useNow(0); else { draft.date = null; draft.days = ReminderRule.EVERY_DAY; } changed(); });
                    wakeKinds.addView(b);
                }
                col.addView(wakeKinds);
            }
            LinearLayout clockRow = new LinearLayout(activity); clockRow.setOrientation(LinearLayout.HORIZONTAL);
            clockRow.setGravity(Gravity.CENTER_VERTICAL);
            timeButton = button(clockText(), R.id.reminderClockTime, false);
            timeButton.setTextSize(20);
            if (initial.kind == ReminderRule.Kind.WAKE) {
                dateButton = button("", R.id.reminderClockDate, false);
                dateButton.setLayoutParams(new LinearLayout.LayoutParams(0, dim(52), 1));
                clockRow.addView(dateButton);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dim(114), dim(52));
                lp.leftMargin = dim(6); timeButton.setLayoutParams(lp);
                dateButton.setOnClickListener(v -> pickDate());
            } else {
                timeButton.setLayoutParams(new LinearLayout.LayoutParams(0, dim(52), 1));
            }
            clockRow.addView(timeButton);
            clockFields.addView(clockRow);
            if (initial.kind == ReminderRule.Kind.WAKE) {
                LinearLayout choose = new LinearLayout(activity); choose.setOrientation(LinearLayout.HORIZONTAL);
                choose.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                ((LinearLayout.LayoutParams) choose.getLayoutParams()).topMargin = dim(8);
                onceButton = button(getString(R.string.reminder_date_mode), R.id.reminderWakeOnce, false);
                onceButton.setLayoutParams(new LinearLayout.LayoutParams(0, dim(48), 1));
                repeatButton = button(getString(R.string.reminder_repeat), R.id.reminderWakeRepeat, false);
                repeatButton.setLayoutParams(new LinearLayout.LayoutParams(0, dim(48), 1));
                onceButton.setOnClickListener(v -> { useNow(0); changed(); });
                repeatButton.setOnClickListener(v -> { draft.date = null; draft.days = ReminderRule.EVERY_DAY; wakeDayPickerVisibility = false; changed(); });
                choose.addView(onceButton); choose.addView(repeatButton); clockFields.addView(choose);
            }
            timeButton.setOnClickListener(v -> pickTime());
            if (initial.kind == ReminderRule.Kind.BEDTIME) {
                weekdaysButton = button("", R.id.reminderWeekdays, false);
                weekdaysButton.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dim(48)));
                ((LinearLayout.LayoutParams) weekdaysButton.getLayoutParams()).topMargin = dim(8);
                weekdaysButton.setOnClickListener(v -> pickWeekdays());
                clockFields.addView(weekdaysButton);
                View space = new View(activity); space.setLayoutParams(new LinearLayout.LayoutParams(1, dim(18)));
                clockFields.addView(space);
            }
            dayRow = new LinearLayout(activity); dayRow.setOrientation(LinearLayout.HORIZONTAL);
            dayRow.setPadding(0, dim(8), 0, 0);
            for (int i = 0; i < 7; i++) {
                final int bit = 1 << i;
                Button day = button("周" + "日一二三四五六".charAt(i), R.id.reminderDayFirst + i, false);
                day.setPadding(0, 0, 0, 0);
                day.setMinimumWidth(0);
                day.setTextSize(12);
                day.setLayoutParams(new LinearLayout.LayoutParams(0, dim(48), 1));
                day.setOnClickListener(v -> {
                    lastDays = draft.days;
                    draft.days ^= bit;
                    changed();
                });
                dayRow.addView(day);
            }
            clockFields.addView(dayRow);

            intervalFields = new LinearLayout(activity); intervalFields.setOrientation(LinearLayout.VERTICAL);
            col.addView(intervalFields);
            hourInput = numberInput((int) (draft.intervalMs / TimeUtils.MINUTE_MS / 60));
            minuteInput = numberInput((int) ((draft.intervalMs / TimeUtils.MINUTE_MS) % 60));
            intervalFields.addView(labelledNumber(R.string.reminder_hour, hourInput));
            intervalFields.addView(labelledNumber(R.string.reminder_minute, minuteInput));

            quietLabel = text(activity.getString(R.string.reminder_quiet), 16, color(R.attr.textPrimary), 18);
            col.addView(quietLabel);
            quiSwitch = button("", R.id.reminderQuietToggle, false);
            quiSwitch.setAllCaps(false);
            quiSwitch.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dim(48)));
            quiSwitch.setOnClickListener(v -> { draft.quiet = !draft.quiet; changed(); });
            col.addView(quiSwitch);
            LinearLayout quietRow = new LinearLayout(activity); quietRow.setOrientation(LinearLayout.HORIZONTAL);
            quietStart = button("", R.id.reminderQuietStart, false);
            quietEnd = button("", R.id.reminderQuietEnd, false);
            quietStart.setLayoutParams(new LinearLayout.LayoutParams(0, dim(48), 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dim(48), 1);
            lp.leftMargin = dim(8); quietEnd.setLayoutParams(lp);
            quietStart.setOnClickListener(v -> pickQuiet(true));
            quietEnd.setOnClickListener(v -> pickQuiet(false));
            quietRow.addView(quietStart); quietRow.addView(quietEnd); col.addView(quietRow);

            previewLabel = text(activity.getString(R.string.reminder_preview_title), 16, color(R.attr.textPrimary), 16);
            col.addView(previewLabel);
            next = text("", 16, color(R.attr.brand), 6);
            brandLabel = next;
            next.setId(R.id.reminderPreviewNext);
            col.addView(next);
            hint = text("", 13, color(R.attr.textSecondary), 4);
            secondaryLabel = hint;
            hint.setId(R.id.reminderPreviewNote);
            col.addView(hint);

            LinearLayout actions = new LinearLayout(activity); actions.setOrientation(LinearLayout.HORIZONTAL); actions.setGravity(Gravity.CENTER_VERTICAL);
            actions.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            ((LinearLayout.LayoutParams) actions.getLayoutParams()).topMargin = dim(16);
            Button del = button(activity.getString(R.string.reminder_delete), R.id.reminderDelete, false);
            del.setTextColor(color(R.attr.danger));
            del.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.dangerSoft)));
            del.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dim(48)));
            del.setOnClickListener(v -> confirmDelete());
            actions.addView(del);
            View spacer = new View(activity); actions.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
            Button cancel = button(activity.getString(R.string.cancel), R.id.btnCancel, false);
            cancel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dim(48)));
            cancel.setOnClickListener(v -> dismiss());
            actions.addView(cancel);
            saveButton = button(activity.getString(R.string.save), R.id.btnSave, true);
            LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dim(48));
            saveLp.leftMargin = dim(6); saveButton.setLayoutParams(saveLp);
            saveButton.setOnClickListener(v -> save());
            actions.addView(saveButton);
            col.addView(actions);
            col.addView(text(activity.getString(R.string.reminder_save_hint), 12, color(R.attr.textSecondary), 8));
            changed(false);
            return col;
        }

        private EditText numberInput(int value) {
            EditText input = new EditText(activity);
            input.setId(View.generateViewId());
            input.setText(String.valueOf(value));
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            input.setSelectAllOnFocus(true);
            input.setTextSize(18);
            input.setTextColor(color(R.attr.textPrimary));
            input.setBackgroundResource(R.drawable.bg_field);
            input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(R.attr.fieldBg)));
            input.setPadding(dim(13), dim(7), dim(13), dim(7));
            input.setMinHeight(dim(50));
            input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2), new android.text.InputFilter() {
                @Override public CharSequence filter(CharSequence source, int start, int end, android.text.Spanned dest, int dstart, int dend) {
                    try { if (!TextUtils.isEmpty(source)) Integer.parseInt(source.toString()); }
                    catch (NumberFormatException e) { return ""; }
                    return null;
                }
            }});
            return input;
        }

        private View labelledNumber(int label, EditText input) {
            LinearLayout row = new LinearLayout(activity); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
            TextView labelView = text(activity.getString(label), 15, color(R.attr.textSecondary), 0);
            ((LinearLayout.LayoutParams) labelView.getLayoutParams()).width = dim(58);
            if (input == hourInput) intervalHourLabel = labelView; else intervalMinuteLabel = labelView;
            row.addView(labelView); row.addView(input, new LinearLayout.LayoutParams(0, dim(50), 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dim(8); row.setLayoutParams(lp);
            return row;
        }

        private String getString(int id, Object... args) { return activity.getString(id, args); }

        private String clockText() { return String.format(Locale.ROOT, "%02d:%02d", draft.hour, draft.minute); }

        private void useNow(long milliseconds) {
            long t = milliseconds > 0 ? milliseconds : System.currentTimeMillis();
            draft.hour = minuteOfDay(t) / 60;
            draft.minute = minuteOfDay(t) % 60;
            draft.date = ReminderPlanner.date(ReminderPlanner.day(t));
            draft.days = ReminderRule.EVERY_DAY;
        }

        private static int minuteOfDay(long t) { return (int) (Math.floorMod(t, 24 * 60 * 60_000L) / 60_000L); }

        private void changed() { changed(true); }

        private void changed(boolean markDirty) {
            if (markDirty) dirty = true;
            if (hourInput != null) draft.intervalMs = (parse(hourInput.getText().toString(), 0) * 60L + parse(minuteInput.getText().toString(), 0)) * TimeUtils.MINUTE_MS;
            if (nameInput != null) draft.customLabel = nameInput.getText().toString().trim();
            boolean onceWake = initial.kind == ReminderRule.Kind.WAKE && draft.date != null;
            boolean interval = draft.mode == ReminderRule.Mode.INTERVAL;
            clockFields.setVisibility(interval ? View.GONE : View.VISIBLE);
            intervalFields.setVisibility(interval ? View.VISIBLE : View.GONE);
            if (dayRow != null) dayRow.setVisibility(
                    initial.kind == ReminderRule.Kind.BEDTIME && wakeDayPickerVisibility ? View.VISIBLE : View.GONE);
            if (weekdaysButton != null) weekdaysButton.setText(draft.days == ReminderRule.EVERY_DAY
                    ? getString(R.string.reminder_everyday) : getString(R.string.reminder_selected_days, ReminderText.weekdays(activity, draft.days)));
            if (repeatButton != null) {
                repeatButton.setText(onceWake ? " " : draft.days == ReminderRule.EVERY_DAY ? getString(R.string.reminder_everyday_base)
                        : getString(R.string.reminder_selected_days, ReminderText.weekdays(activity, draft.days)));
                if (onceWake && wakeDayPickerVisibility) wakeDayPickerVisibility = false;
            }
            if (timeButton != null) timeButton.setText(clockText());
            if (dateButton != null) dateButton.setText(onceWake ? ReminderText.date(activity, ReminderPlanner.parseDate(draft.date)) : " ");
            if (quiSwitch != null) {
                quiSwitch.setText(draft.quiet ? getString(R.string.reminder_quiet_summary) : "关");
                quiSwitch.setTextColor(color(draft.quiet ? R.attr.brand : R.attr.textSecondary));
            }
            if (quietStart != null) quietStart.setText(TimeUtils.time(draft.quietStart * TimeUtils.MINUTE_MS));
            if (quietEnd != null) quietEnd.setText(TimeUtils.time(draft.quietEnd * TimeUtils.MINUTE_MS));
            if (clockFields != null) {
                Button clockTab = clockFields.findViewById(R.id.reminderModeClock);
                if (clockTab != null) {
                    clockTab.setTextColor(color(!interval ? R.attr.onBrand : R.attr.buttonText));
                    clockTab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(!interval ? R.attr.brand : R.attr.buttonBg)));
                }
                View intervalTab = clockFields.findViewById(R.id.reminderModeInterval);
                if (intervalTab instanceof Button) {
                    ((Button) intervalTab).setTextColor(color(draft.mode == ReminderRule.Mode.INTERVAL ? R.attr.onBrand : R.attr.buttonText));
                    intervalTab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(draft.mode == ReminderRule.Mode.INTERVAL ? R.attr.brand : R.attr.buttonBg)));
                }
                paintChoice(onceButton, onceWake);
                paintChoice(repeatButton, !onceWake);
                if (weekdaysButton != null) paintChoice(weekdaysButton, draft.days != ReminderRule.EVERY_DAY);
                if (timeButton != null) paintChoice(timeButton, draft.mode == ReminderRule.Mode.CLOCK);
                if (dateButton != null) paintChoice(dateButton, onceWake);
                if (dayRow != null && wakeDayPickerVisibility) {
                    for (int i = 0; i < 7; i++) paintChoice((Button) dayRow.getChildAt(i), (draft.days & (1 << i)) != 0);
                }
            }
            refreshPreview();
        }

        private void paintChoice(Button b, boolean active) {
            if (b == null) return;
            choiceStates.put(b, active);
            b.setTextColor(color(active ? R.attr.onBrand : R.attr.buttonText));
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color(active ? R.attr.brand : R.attr.buttonBg)));
        }

        private static int parse(String s, int fallback) {
            if (s == null || s.length() == 0) return fallback;
            try { return Integer.parseInt(s); } catch (NumberFormatException e) { return fallback; }
        }

        private void refreshPreview() {
            if (next == null) return;
            ReminderService.Status state;
            try { state = ReminderService.reconcileNow(activity); } catch (RuntimeException e) { state = null; }
            if (draft.kind == null) return;
            if (draft.mode == ReminderRule.Mode.INTERVAL) {
                long total = (parse(hourInput.getText().toString(), 0) * 60L + parse(minuteInput.getText().toString(), 0)) * TimeUtils.MINUTE_MS;
                draft.intervalMs = total;
                if (draft.intervalMs > 0) draft.intervalMs = Math.max(TimeUtils.MINUTE_MS, Math.min(total, ReminderRule.MAX_INTERVAL));
            }
            if (!draft.valid()) {
                next.setText(R.string.reminder_wait_anchor);
                if (draft.quiet && draft.hour == draft.quietStart && draft.minute == draft.quietEnd) hint.setText(R.string.reminder_need_days);
                else if (draft.quiet && draft.quietStart == draft.quietEnd) hint.setText(R.string.reminder_quiet_same);
                else if (draft.kind == ReminderRule.Kind.BEDTIME && draft.days == 0) hint.setText(R.string.reminder_no_day);
                else if (draft.hour == draft.quietStart && draft.minute == draft.quietEnd && draft.quiet) hint.setText(R.string.reminder_quiet_cross);
                else hint.setText(R.string.reminder_interval_hint);
                previewAt = 0;
                return;
            }
            ReminderRule probe = draft.copy(); probe.enabled = true;
            com.babycare.app.domain.RecentState facts = state == null ? null : state.facts;
            if (draft.kind == ReminderRule.Kind.WAKE && observedAwakeAt > 0 && facts != null) {
                facts.lastAwakeAt = observedAwakeAt;
                facts.wakeIsObservation = true;
            }
            ReminderPlanner.Occurrence o = ReminderPlanner.plan(probe, facts, state == null ? System.currentTimeMillis() : state.now);
            if (o == null) {
                next.setText(draft.kind == ReminderRule.Kind.FEEDING ? R.string.reminder_need_feed_anchor : R.string.reminder_need_wake_anchor);
                hint.setText(R.string.reminder_interval_hint);
                previewAt = 0;
                return;
            }
            previewAt = o.at;
            String line = ReminderText.when(activity, o.at, state.now);
            if (draft.quiet && o.at != o.dueAt) line = line + "\n" + getString(R.string.reminder_wait_quiet_end, ReminderText.when(activity, o.at, state.now));
            if (draft.kind == ReminderRule.Kind.WAKE && draft.mode == ReminderRule.Mode.CLOCK && draft.date != null)
                line = getString(R.string.reminder_once_line, ReminderText.date(activity, ReminderPlanner.parseDate(draft.date)), TimeUtils.time(o.at));
            next.setText(line);
            hint.setText(draft.quiet && draft.quietStart == draft.quietEnd ? activity.getString(R.string.reminder_quiet_same)
                    : draft.quiet ? activity.getString(R.string.reminder_quiet_cross) : activity.getString(R.string.reminder_preview_from));
        }

        private void update() {
            // System dialogs restore their own fields; never parse a display as a numeric interval.
            nameInput.setText(draft.customLabel);
            hourInput.setText(String.valueOf(draft.intervalMs / TimeUtils.MINUTE_MS / 60));
            minuteInput.setText(String.valueOf((draft.intervalMs / TimeUtils.MINUTE_MS) % 60));
            changed(false);
        }

        private void pickTime() {
            new TimePickerDialog(activity, new TimePickerDialog.OnTimeSetListener() {
                @Override public void onTimeSet(TimePicker view, int h, int m) {
                    draft.hour = h; draft.minute = m; changed();
                }
            }, draft.hour, draft.minute, true).show();
        }

        private void pickDate() {
            java.util.Calendar c = java.util.Calendar.getInstance(ReminderPlanner.BEIJING);
            long base = draft.date == null ? System.currentTimeMillis() : ReminderPlanner.parseDate(draft.date) + 12 * 60 * TimeUtils.MINUTE_MS;
            c.setTimeInMillis(base);
            android.app.DatePickerDialog picker = new android.app.DatePickerDialog(activity, (view, year, month, dayOfMonth) -> {
                java.util.Calendar chosen = java.util.Calendar.getInstance(ReminderPlanner.BEIJING);
                chosen.clear(); chosen.set(year, month, dayOfMonth, 12, 0, 0);
                draft.date = ReminderPlanner.date(ReminderPlanner.day(chosen.getTimeInMillis())); wakeDayPickerVisibility = false; changed();
            }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH), c.get(java.util.Calendar.DAY_OF_MONTH));
            picker.getDatePicker().setMinDate(ReminderPlanner.day(System.currentTimeMillis()));
            picker.show();
        }

        private void pickQuiet(boolean start) {
            int value = start ? draft.quietStart : draft.quietEnd;
            new TimePickerDialog(activity, (view, h, m) -> {
                if (start) draft.quietStart = h * 60 + m; else draft.quietEnd = h * 60 + m;
                changed();
            }, value / 60, value % 60, true).show();
        }

        private void pickWeekdays() {
            boolean[] checked = new boolean[7];
            for (int i = 0; i < 7; i++) checked[i] = (draft.days & 1 << i) != 0;
            daysDialog = new AlertDialog.Builder(activity).setTitle(R.string.reminder_pick_days)
                    .setMultiChoiceItems(new CharSequence[]{"周日","周一","周二","周三","周四","周五","周六"}, checked,
                            (dialog, which, isChecked) -> { lastDays = draft.days; draft.days = isChecked ? draft.days | (1 << which) : draft.days & ~(1 << which); })
                    .setPositiveButton(R.string.reminder_ok, (dialog, which) -> { wakeDayPickerVisibility = false; dirty = true; changed(); })
                    .setNeutralButton(R.string.reminder_reset_weekdays, (dialog, which) -> { draft.days = ReminderRule.EVERY_DAY; dirty = true; wakeDayPickerVisibility = false; changed(); })
                    .setNegativeButton(R.string.cancel, (dialog, which) -> { draft.days = lastDays; wakeDayPickerVisibility = false; update(); })
                    .create();
            daysDialog.show();
        }

        private boolean save() {
            if (draft.mode == ReminderRule.Mode.INTERVAL) {
                long total = (parse(hourInput.getText().toString(), -1) * 60L + parse(minuteInput.getText().toString(), -1)) * TimeUtils.MINUTE_MS;
                if (total < ReminderRule.MIN_INTERVAL || total > ReminderRule.MAX_INTERVAL) {
                    showError("间隔应在 1 分钟至 24 小时之间。"); return true;
                }
                draft.intervalMs = total;
            }
            if (nameInput != null && nameInput.getText().toString().trim().length() > 16) {
                showError("提醒名称不能超过 16 个字。"); return true;
            }
            if (initial.kind == ReminderRule.Kind.BEDTIME && draft.days == 0) {
                showError(activity.getString(R.string.reminder_no_day)); return true;
            }
            if (!draft.valid()) { showError(activity.getString(R.string.reminder_wait_anchor)); return true; }
            if (draft.kind == ReminderRule.Kind.WAKE && draft.mode == ReminderRule.Mode.CLOCK && draft.date != null) {
                if (ReminderPlanner.parseDate(draft.date) < ReminderPlanner.day(System.currentTimeMillis())) {
                    showError("叫醒日期不能早于今天。"); return true;
                }
            }
            draft.enabled = true;
            saveButton.setEnabled(false);
            ReminderService.Status state = ReminderService.apply(activity, draft.copy());
            saveButton.setEnabled(true);
            if (state.failed) { showError(state.error); return true; }
            dirty = false;
            toast(activity.getString(R.string.toast_saved));
            dismiss();
            return true;
        }

        private void confirmDelete() {
            new AlertDialog.Builder(activity).setTitle(R.string.reminder_delete_title)
                    .setMessage(R.string.reminder_delete_message)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete, (dialog, which) -> {
                        ReminderService.Status state = ReminderService.apply(activity, draft.kind, com.babycare.app.domain.ReminderEngine.Action.OFF, 0, 0);
                        if (state.failed) { showError(state.error); return; }
                        dirty = false;
                        toast(activity.getString(R.string.reminder_deleted));
                        dismiss();
                    }).show();
        }

        private void confirm() {
            if (dirty) new AlertDialog.Builder(activity).setTitle(R.string.reminder_name).setMessage("放弃本次修改？")
                    .setNegativeButton(R.string.cancel, null).setPositiveButton("放弃", (d, which) -> { dirty = false; dismiss(); }).show();
            else dismiss();
        }

        private void showError(String message) {
            new AlertDialog.Builder(activity).setTitle(R.string.dialog_input_error).setMessage(message)
                    .setPositiveButton(R.string.ok, null).show();
        }

        private void toast(String message) { Toast.makeText(activity, message, Toast.LENGTH_SHORT).show(); }

        @Override public void show() {
            super.show();
            Window w = getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setGravity(Gravity.BOTTOM);
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            }
        }

        @Override public void dismiss() {
            if (dirty && activity != null && !activity.isFinishing()) {
                new AlertDialog.Builder(activity).setTitle(R.string.cancel).setMessage("放弃本次修改？")
                        .setNegativeButton(R.string.cancel, null).setPositiveButton("放弃", (dialog, which) -> {
                            dirty = false;
                            if (daysDialog != null && daysDialog.isShowing()) daysDialog.dismiss();
                            super.dismiss();
                        }).show();
                return;
            }
            if (daysDialog != null && daysDialog.isShowing()) daysDialog.dismiss();
            super.dismiss();
        }
    }
}
