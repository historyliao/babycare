package com.babycare.app.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.Switch;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.domain.ReminderEngine;
import com.babycare.app.core.Async;
import com.babycare.app.domain.ReminderPlanner;
import com.babycare.app.domain.ReminderRule;
import com.babycare.app.reminder.ReminderService;
import com.babycare.app.reminder.ReminderText;

/** Settings-only overview. Care records remain on Today and do not show a prediction card. */
public final class RemindersActivity extends BaseActivity {
    private final ReminderRule.Kind[] kinds = ReminderRule.Kind.values();
    private final int[] cards = {R.id.reminderFeedingCard, R.id.reminderBedtimeCard, R.id.reminderWakeCard};
    private final int[] nexts = {R.id.reminderFeedingNext, R.id.reminderBedtimeNext, R.id.reminderWakeNext};
    private final int[] summaries = {R.id.reminderFeedingSummary, R.id.reminderBedtimeSummary, R.id.reminderWakeSummary};
    private final int[] switches = {R.id.reminderFeedingSwitch, R.id.reminderBedtimeSwitch, R.id.reminderWakeSwitch};
    private ReminderService.Status status;
    private boolean binding;
    private long awakeAt;
    private String displayStatus = "";

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reminders);
        View notice = findViewById(R.id.reminderSystemCard);
        notice.setOnClickListener(v -> openSystemSettings());
        for (int i = 0; i < kinds.length; i++) {
            final ReminderRule.Kind kind = kinds[i];
            View card = findViewById(cards[i]);
            card.setOnClickListener(v -> {
                if (status != null && kind == ReminderRule.Kind.WAKE) {
                    if (status.facts.wakeIsObservation) {
                        awakeAt = status.facts.lastWakeAt;
                        ReminderSettings.editor(this, card, status.engine.get(kind), awakeAt);
                    } else {
                        ToastWake.show(this, () -> openEditor(kind, card));
                    }
                } else openEditor(kind, card);
            });
            ((Switch) findViewById(switches[i])).setOnCheckedChangeListener((CompoundButton button, boolean checked) -> {
                if (binding) return;
                if (status == null) { button.setChecked(!checked); return; }
                ReminderRule r = status.engine.get(kind);
                if (checked == r.enabled) return;
                r.enabled = checked;
                status = ReminderService.apply(this, r);
                displayStatus = status.failed ? status.error : !status.notifications ? getString(R.string.reminder_system_pending) : "";
                render();
                toast(status.failed ? getString(R.string.reminder_save_failed) :
                        getString(r.enabled ? R.string.toast_saved : R.string.reminder_off_short));
            });
        }
        ((Button) findViewById(R.id.reminderSystemButton)).setOnClickListener(v -> openSystemSettings());
    }

    private void openSystemSettings() {
        try { startActivity(ReminderSettings.intentFor(this)); }
        catch (ActivityNotFoundException e) { toast(getString(R.string.reminder_system_quiet)); }
    }

    private void openEditor(ReminderRule.Kind kind, View card) {
        if (status == null) return;
        ReminderSettings.editor(this, card, status.engine.get(kind));
    }

    @Override protected void onResume() {
        super.onResume();
        status = ReminderService.reconcileNow(this);
        displayStatus = status.failed ? status.error : !status.notifications ? getString(R.string.reminder_system_pending) : "";
        render();
    }

    private void render() {
        if (status == null) return;
        final ReminderService.Status state = status;
        binding = true;
        for (int i = 0; i < kinds.length; i++) {
            ReminderRule r = state.engine.get(kinds[i]);
            Switch toggle = (Switch) findViewById(switches[i]); toggle.setChecked(r.enabled);
            String summary = ReminderText.summary(this, r);
            if (r.quiet) summary += " · " + ReminderText.quiet(this, r);
            ((TextView) findViewById(summaries[i])).setText(summary);
            ((TextView) findViewById(nexts[i])).setText(nextLabel(state, r));
        }
        binding = false;
        String message = displayStatus != null && !displayStatus.isEmpty() ? displayStatus
                : state.failed ? state.error : !state.notifications ? getString(R.string.reminder_system_pending) : "";
        View issue = findViewById(R.id.reminderSystemCard);
        ((TextView) findViewById(R.id.reminderSystemStatus)).setText(message);
        setVisible(issue, !message.isEmpty());
        boolean allOff = true;
        for (ReminderRule.Kind k : kinds) allOff &= !state.engine.get(k).enabled;
        setVisible(findViewById(R.id.reminderEmptyNote), allOff);
    }

    private String nextLabel(ReminderService.Status state, ReminderRule r) {
        ReminderPlanner.Occurrence o = state.engine.preview(r.kind, state.facts, state.now);
        if (!r.enabled) return getString(R.string.reminder_pending_next);
        if (state.failed) return getString(R.string.reminder_system_failed);
        if (!state.notifications) return getString(R.string.reminder_no_notification);
        if (r.mode == ReminderRule.Mode.CLOCK && r.kind == ReminderRule.Kind.WAKE && r.date == null && (r.days & (1 << ReminderPlanner.weekday(ReminderPlanner.day(state.now)))) == 0 && o != null) {
            return getString(R.string.reminder_look_weekdays) + "\n" + ReminderText.when(this, o.at, state.now);
        }
        if (r.mode == ReminderRule.Mode.INTERVAL && o == null) {
            if (r.kind == ReminderRule.Kind.FEEDING && state.facts.lastFeeding != null) return getString(R.string.reminder_already_passed);
            return getString(R.string.reminder_need_anchor_short);
        }
        if (o == null) return getString(R.string.reminder_wait_anchor);
        if (o.snooze) return getString(R.string.reminder_snooze_line, ReminderPlanner.DELAY_MS / 60_000L) + "\n" + ReminderText.when(this, o.at, state.now);
        if (o.quiet && o.at != o.dueAt) return getString(R.string.reminder_wait_quiet_end, ReminderText.when(this, o.at, state.now));
        if (o.anchorAt > 0) {
            String anchor = r.kind == ReminderRule.Kind.FEEDING ? getString(R.string.reminder_feeding)
                    : getString(R.string.reminder_wake);
            return getString(R.string.reminder_anchor_line, anchor, com.babycare.app.domain.TimeUtils.time(o.anchorAt),
                    com.babycare.app.domain.TimeUtils.relativeAgo(o.anchorAt, state.now),
                    com.babycare.app.domain.TimeUtils.compactDuration(r.intervalMs))
                    + "\n" + ReminderText.when(this, o.at, state.now);
        }
        if (r.kind == ReminderRule.Kind.BEDTIME && r.mode == ReminderRule.Mode.CLOCK && (r.days & (1 << ReminderPlanner.weekday(ReminderPlanner.day(state.now)))) == 0) {
            return getString(R.string.reminder_look_weekdays) + "\n" + ReminderText.when(this, o.at, state.now);
        }
        return ReminderText.when(this, o.at, state.now);
    }
}
