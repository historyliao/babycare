package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.ListView;
import android.widget.TextView;

import com.babycare.app.BabyCareApp;
import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.domain.BackupPolicy;
import com.babycare.app.domain.DailySummary;
import com.babycare.app.domain.DayData;
import com.babycare.app.domain.RecordFilter;
import com.babycare.app.domain.RecentState;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.TimelineBuilder;
import com.babycare.app.domain.TimelineItem;
import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public final class TodayActivity extends BaseActivity implements BaseRecordDialog.Listener {
    private static final int UNDO_START_SLEEP = 1;
    private static final int UNDO_WAKE = 2;
    private static final long UNDO_MS = 8_000L;
    private static final String STATE_FILTER = "today_filter";

    private CareRepository repo;
    private ListView list;
    private RecordAdapter adapter;
    private View header;
    private Button btnSleep;
    private Button btnNight;
    private Button btnNextDate;
    private Button btnTodayJump;
    private TextView dateLabel;
    private TextView feedValue, feedSub, urineValue, urineSub, stoolValue, stoolSub;
    private TextView sleepValue, sleepSub, emptyState;
    private View recentCard;
    private TextView recentFeedLabel, recentFeedValue, recentFeedSub;
    private TextView recentDiaperLabel, recentDiaperValue, recentDiaperSub;
    private TextView recentSleepLabel, recentSleepValue, recentSleepSub;
    private View backupHint;
    private TextView backupHintText;
    private View undoBar;
    private TextView undoText;
    private Button undoButton;

    private long selectedDay;
    private DayData dayData;
    private RecentState recentState;
    private long loadToken;
    private long lastRenderedDay = Long.MIN_VALUE;
    private final List<TimelineItem> allTimelineItems = new ArrayList<>();
    private RecordFilter activeFilter = RecordFilter.ALL;
    private RecordFilterTabs filterTabs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int undoKind;
    private long undoId;
    private SleepRecord undoEndedSleep;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            boolean needsClock = dayData != null && (dayData.activeSleep != null
                    || (isToday() && recentState != null && recentState.hasAnyRecords()));
            if (needsClock && alive()) refresh();
            handler.postDelayed(this, 30_000L);
        }
    };
    private final Runnable expireUndo = new Runnable() {
        @Override
        public void run() {
            clearUndo();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_today);
        repo = ((BabyCareApp) getApplication()).repository();
        selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
        if (savedInstanceState != null) {
            activeFilter = RecordFilter.fromName(savedInstanceState.getString(STATE_FILTER));
        }

        list = (ListView) findViewById(R.id.timeline);
        header = getLayoutInflater().inflate(R.layout.header_today, list, false);
        list.addHeaderView(header, null, false);
        adapter = new RecordAdapter(this, this::editItem);
        list.setAdapter(adapter);
        bindViews();
        filterTabs = new RecordFilterTabs(this, findViewById(R.id.filterDock), activeFilter,
                filter -> onFilterChanged(filter));
        bindActions();
        renderDate();
    }

    private void bindViews() {
        btnSleep = (Button) findViewById(R.id.btnSleep);
        btnNextDate = (Button) findViewById(R.id.btnNextDate);
        btnTodayJump = (Button) findViewById(R.id.btnTodayJump);
        dateLabel = (TextView) findViewById(R.id.dateLabel);
        feedValue = (TextView) findViewById(R.id.feedValue);
        feedSub = (TextView) findViewById(R.id.feedSub);
        urineValue = (TextView) findViewById(R.id.urineValue);
        urineSub = (TextView) findViewById(R.id.urineSub);
        stoolValue = (TextView) findViewById(R.id.stoolValue);
        stoolSub = (TextView) findViewById(R.id.stoolSub);
        sleepValue = (TextView) findViewById(R.id.sleepValue);
        sleepSub = (TextView) findViewById(R.id.sleepSub);
        recentCard = header.findViewById(R.id.recentCard);
        recentFeedLabel = (TextView) header.findViewById(R.id.recentFeedLabel);
        recentFeedValue = (TextView) header.findViewById(R.id.recentFeedValue);
        recentFeedSub = (TextView) header.findViewById(R.id.recentFeedSub);
        recentDiaperLabel = (TextView) header.findViewById(R.id.recentDiaperLabel);
        recentDiaperValue = (TextView) header.findViewById(R.id.recentDiaperValue);
        recentDiaperSub = (TextView) header.findViewById(R.id.recentDiaperSub);
        recentSleepLabel = (TextView) header.findViewById(R.id.recentSleepLabel);
        recentSleepValue = (TextView) header.findViewById(R.id.recentSleepValue);
        recentSleepSub = (TextView) header.findViewById(R.id.recentSleepSub);
        emptyState = (TextView) findViewById(R.id.emptyState);
        backupHint = findViewById(R.id.backupHint);
        backupHintText = (TextView) findViewById(R.id.backupHintText);
        btnNight = (Button) findViewById(R.id.btnNight);
        undoBar = findViewById(R.id.undoBar);
        undoText = (TextView) findViewById(R.id.undoText);
        undoButton = (Button) findViewById(R.id.undoButton);
    }

    private void bindActions() {
        findViewById(R.id.btnStats).setOnClickListener(v -> openStats(selectedDay, RecordFilter.ALL));
        findViewById(R.id.btnGrowth).setOnClickListener(v -> {
            clearUndo();
            startActivity(new Intent(this, GrowthActivity.class));
        });
        findViewById(R.id.btnSettings).setOnClickListener(v -> {
            clearUndo();
            startActivity(new Intent(this, SettingsActivity.class));
        });
        btnNight.setOnClickListener(v -> toggleNight());
        findViewById(R.id.btnPrevDate).setOnClickListener(v -> changeDay(-1));
        btnNextDate.setOnClickListener(v -> changeDay(1));
        btnTodayJump.setOnClickListener(v -> {
            selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
            clearUndo();
            renderDate();
            refresh();
        });
        dateLabel.setOnClickListener(v -> pickDate());
        header.findViewById(R.id.summaryFeed).setOnClickListener(v ->
                openStats(selectedDay, RecordFilter.FEEDING));
        header.findViewById(R.id.summaryUrine).setOnClickListener(v ->
                openStats(selectedDay, RecordFilter.DIAPER));
        header.findViewById(R.id.summaryStool).setOnClickListener(v ->
                openStats(selectedDay, RecordFilter.DIAPER));
        header.findViewById(R.id.summarySleep).setOnClickListener(v ->
                openStats(selectedDay, RecordFilter.SLEEP));
        header.findViewById(R.id.recentFeed).setOnClickListener(v ->
                openRecent(RecordFilter.FEEDING));
        header.findViewById(R.id.recentDiaper).setOnClickListener(v ->
                openRecent(RecordFilter.DIAPER));
        header.findViewById(R.id.recentSleep).setOnClickListener(v ->
                openRecent(RecordFilter.SLEEP));
        findViewById(R.id.btnBackupGo).setOnClickListener(v -> {
            clearUndo();
            startActivity(new Intent(this, SettingsActivity.class));
        });
        findViewById(R.id.btnBackupSnooze).setOnClickListener(v -> {
            AppPrefs.snoozeBackupReminder(this, System.currentTimeMillis());
            renderBackupHint(System.currentTimeMillis());
        });
        findViewById(R.id.btnFeed).setOnClickListener(v -> {
            clearUndo();
            new FeedingDialog(this, null, defaultEntryTime(), this).show();
        });
        findViewById(R.id.btnDiaper).setOnClickListener(v -> {
            clearUndo();
            new DiaperDialog(this, null, defaultEntryTime(), this).show();
        });
        btnSleep.setOnClickListener(v -> onSleepButton());
        undoButton.setOnClickListener(v -> undoLastAction());
    }

    private void openStats(long dayStart, RecordFilter filter) {
        clearUndo();
        Intent intent = new Intent(this, StatsActivity.class);
        intent.putExtra(StatsActivity.EXTRA_DAY_START, dayStart);
        intent.putExtra(StatsActivity.EXTRA_FILTER, filter.name());
        startActivity(intent);
    }

    private void openRecent(RecordFilter filter) {
        if (recentState == null) return;
        long dayStart = selectedDay;
        if (filter == RecordFilter.FEEDING && recentState.lastFeeding != null) {
            dayStart = TimeUtils.startOfDay(recentState.lastFeeding.occurredAt);
        } else if (filter == RecordFilter.DIAPER && recentState.lastDiaper != null) {
            dayStart = TimeUtils.startOfDay(recentState.lastDiaper.occurredAt);
        } else if (filter == RecordFilter.SLEEP) {
            if (recentState.activeSleep != null) {
                dayStart = TimeUtils.startOfDay(recentState.activeSleep.startAt);
            } else if (recentState.lastWakeAt != null) {
                dayStart = TimeUtils.startOfDay(recentState.lastWakeAt);
            }
        }
        openStats(dayStart, filter);
    }

    private void toggleNight() {
        clearUndo();
        AppPrefs.setNight(this, !ThemeManager.isNight(this));
        recreate();
    }

    private void renderNightButton() {
        boolean night = ThemeManager.isNight(this);
        btnNight.setText(night ? R.string.day_symbol : R.string.night_symbol);
        btnNight.setContentDescription(getString(night
                ? R.string.night_toggle_to_day : R.string.night_toggle_to_night));
    }

    private void renderBackupHint(long now) {
        long last = AppPrefs.lastBackupAt(this);
        boolean show = isToday() && recentState != null && recentState.hasAnyRecords()
                && BackupPolicy.shouldRemind(last, AppPrefs.backupSnoozedUntil(this), now, true);
        backupHint.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;
        if (last <= 0) {
            backupHintText.setText(R.string.backup_hint_never);
        } else {
            long days = Math.max(1L, (now - last) / (24L * 60 * 60 * 1000));
            backupHintText.setText(getString(R.string.backup_hint_days, (int) days));
        }
    }

    private boolean isToday() {
        return selectedDay == TimeUtils.startOfDay(System.currentTimeMillis());
    }

    private void changeDay(int delta) {
        long target = TimeUtils.addDays(selectedDay, delta);
        if (target > TimeUtils.startOfDay(System.currentTimeMillis())) return;
        selectedDay = target;
        clearUndo();
        renderDate();
        refresh();
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(selectedDay);
        DatePickerDialog dialog = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, dayOfMonth, 0, 0, 0);
                chosen.set(Calendar.MILLISECOND, 0);
                long day = TimeUtils.startOfDay(chosen.getTimeInMillis());
                if (day > TimeUtils.startOfDay(System.currentTimeMillis())) return;
                selectedDay = day;
                clearUndo();
                renderDate();
                refresh();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void renderDate() {
        dateLabel.setText(TimeUtils.monthDayWithWeekday(selectedDay));
        dateLabel.setContentDescription(getString(R.string.change_date) + "，" + dateLabel.getText());
        boolean today = isToday();
        btnTodayJump.setVisibility(today ? View.INVISIBLE : View.VISIBLE);
        btnNextDate.setEnabled(!today);
        btnNextDate.setAlpha(today ? 0.3f : 1f);
        renderNightButton();
    }

    private long defaultEntryTime() {
        long now = System.currentTimeMillis();
        long today = TimeUtils.startOfDay(now);
        if (selectedDay == today) return now;
        Calendar current = Calendar.getInstance();
        current.setTimeInMillis(now);
        return TimeUtils.atTime(selectedDay, current.get(Calendar.HOUR_OF_DAY),
                current.get(Calendar.MINUTE));
    }

    private void refresh() {
        final long token = ++loadToken;
        final long day = selectedDay;
        final long now = System.currentTimeMillis();
        Async.run(new Async.Task<Snapshot>() {
            @Override
            public Snapshot call() {
                Snapshot snapshot = new Snapshot();
                snapshot.day = repo.loadDay(day, now);
                snapshot.recent = repo.loadRecentState();
                snapshot.now = now;
                return snapshot;
            }
        }, new Async.Callback<Snapshot>() {
            @Override
            public void onSuccess(Snapshot snapshot) {
                if (!alive() || token != loadToken || day != selectedDay) return;
                applyDay(snapshot);
            }

            @Override
            public void onError(Throwable error) {
                if (alive() && token == loadToken) toast("读取记录失败，请重试。");
            }
        });
    }

    private void applyDay(Snapshot snapshot) {
        dayData = snapshot.day;
        recentState = snapshot.recent;
        boolean changedDay = lastRenderedDay != dayData.dayStart;
        lastRenderedDay = dayData.dayStart;
        allTimelineItems.clear();
        // Ongoing sleep is a normal, filterable timeline row now. The fixed recent strip
        // still keeps "sleeping now" visible when the list is scrolled away.
        allTimelineItems.addAll(TimelineBuilder.build(dayData, true));
        renderSummary(dayData);
        renderRecent(snapshot.recent, snapshot.now);
        renderSleepButton(dayData);
        renderTimeline();
        renderBackupHint(snapshot.now);
        if (changedDay) list.setSelectionFromTop(0, 0);
    }

    private void onFilterChanged(RecordFilter filter) {
        activeFilter = filter;
        renderTimeline();
    }

    private void renderTimeline() {
        if (dayData == null) return;
        List<TimelineItem> visible = activeFilter.apply(allTimelineItems);
        adapter.setData(visible, dayData.dayEnd);
        filterTabs.setCounts(RecordFilter.counts(allTimelineItems));
        if (!visible.isEmpty()) {
            emptyState.setVisibility(View.GONE);
            return;
        }
        emptyState.setVisibility(View.VISIBLE);
        emptyState.setText(allTimelineItems.isEmpty()
                ? R.string.empty_day : R.string.empty_filtered);
    }

    private void renderSummary(DayData data) {
        DailySummary s = data.summary;
        feedValue.setText(s.feeding.totalCount + " 次");
        if (s.feeding.totalCount == 0) {
            feedSub.setText(R.string.nothing_yet);
        } else {
            List<String> parts = new ArrayList<>();
            if (s.feeding.measuredCount > 0) parts.add("已记 " + s.feeding.measuredMl + " ml");
            if (s.feeding.unmeasuredCount > 0) {
                parts.add("未记录奶量 " + s.feeding.unmeasuredCount + " 次");
            }
            feedSub.setText(RecordText.join(" · ", parts));
        }

        urineValue.setText(s.diaper.urineCount + " 次");
        urineSub.setText(s.diaper.urineCount == 0 ? getString(R.string.nothing_yet)
                : levelsText(s.diaper.urineLevels));
        stoolValue.setText(s.diaper.stoolCount + " 次");
        if (s.diaper.stoolCount == 0) {
            stoolSub.setText(R.string.nothing_yet);
        } else {
            String stoolColors = RecordText.shortStoolColors(s.diaper.stoolColorCounts);
            stoolSub.setText(stoolColors.isEmpty() ? getString(R.string.stool_color_unrecorded)
                    : stoolColors);
        }

        renderSleepTotal(s.sleep);
        setSummaryDescription(R.id.summaryFeed, "吃奶，" + feedValue.getText() + "，" + feedSub.getText());
        setSummaryDescription(R.id.summaryUrine, "小便，" + urineValue.getText() + "，" + urineSub.getText());
        setSummaryDescription(R.id.summaryStool, "大便，" + stoolValue.getText() + "，" + stoolSub.getText());
        setSummaryDescription(R.id.summarySleep, "睡眠，" + sleepValue.getText() + "，" + sleepSub.getText());
    }

    private void renderSleepTotal(DailySummary.Sleep sleep) {
        long totalMs = sleep.totalMs;
        long minutes = Math.max(0, totalMs) / TimeUtils.MINUTE_MS;
        long hours = minutes / 60;
        long rest = minutes % 60;
        if (totalMs <= 0) {
            sleepValue.setText("0 分");
        } else if (hours > 0) {
            sleepValue.setText(hours + " 小时");
        } else if (minutes > 0) {
            sleepValue.setText(minutes + " 分钟");
        } else {
            sleepValue.setText("不足1分");
        }
        if (sleep.totalMs <= 0) {
            sleepSub.setText(R.string.nothing_yet);
        } else {
            List<String> parts = new ArrayList<>();
            if (hours > 0 && rest > 0) parts.add(rest + " 分");
            if (sleep.ongoingMs > 0) parts.add("含进行中");
            if (sleep.carriedInMs > 0) parts.add("含昨夜 " + TimeUtils.compactDuration(sleep.carriedInMs));
            if (parts.isEmpty()) parts.add("已计入当天");
            sleepSub.setText(RecordText.join(" · ", parts));
        }
    }

    private void setSummaryDescription(int id, String text) {
        header.findViewById(id).setContentDescription(text + "，全天汇总，打开当日统计");
    }

    private String levelsText(int[] levels) {
        List<String> parts = new ArrayList<>();
        if (levels[1] > 0) parts.add("少 " + levels[1]);
        if (levels[2] > 0) parts.add("中 " + levels[2]);
        if (levels[3] > 0) parts.add("多 " + levels[3]);
        if (levels[0] > 0) parts.add("未记录 " + levels[0]);
        return RecordText.join(" · ", parts);
    }

    private void renderRecent(RecentState recent, long now) {
        boolean show = isToday() && recent != null && recent.hasAnyRecords();
        recentCard.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;

        if (recent.lastFeeding == null) {
            recentFeedValue.setText(R.string.recent_empty);
            recentFeedSub.setText(R.string.recent_unknown);
            recentFeedLabel.setText(R.string.recent_feeding_label);
        } else {
            FeedingRecord f = recent.lastFeeding;
            recentFeedLabel.setText(R.string.recent_feeding_label);
            recentFeedValue.setText(TimeUtils.relativeAgo(f.occurredAt, now));
            String sub;
            if (f.isDirect()) {
                sub = "亲喂";
                if (f.durationMin != null) sub += " · " + f.durationMin + " 分钟";
                else if (f.amountMl != null) sub += " · " + f.amountMl + " ml";
            } else {
                sub = "瓶喂" + (f.amountMl == null ? " · 奶量未记录" : " · " + f.amountMl + " ml");
            }
            recentFeedSub.setText(sub);
        }
        setRecentDescription(R.id.recentFeed, recentFeedLabel, recentFeedValue, recentFeedSub);

        if (recent.lastDiaper == null) {
            recentDiaperValue.setText(R.string.recent_empty);
            recentDiaperSub.setText(R.string.recent_unknown);
            recentDiaperLabel.setText(R.string.recent_diaper_label);
        } else {
            recentDiaperLabel.setText(R.string.recent_diaper_label);
            recentDiaperValue.setText(TimeUtils.relativeAgo(recent.lastDiaper.occurredAt, now));
            recentDiaperSub.setText(RecordText.diaperText(recent.lastDiaper));
        }
        setRecentDescription(R.id.recentDiaper, recentDiaperLabel, recentDiaperValue, recentDiaperSub);

        if (recent.activeSleep != null) {
            SleepRecord active = recent.activeSleep;
            recentSleepLabel.setText(R.string.recent_sleep_active_label);
            recentSleepValue.setText(getString(R.string.recent_ongoing_prefix)
                    + TimeUtils.duration(Math.max(0, now - active.startAt)));
            String started = TimeUtils.isSameDay(active.startAt, now)
                    ? getString(R.string.recent_sleep_started, TimeUtils.time(active.startAt))
                    : TimeUtils.monthDay(active.startAt) + " " + TimeUtils.time(active.startAt) + " 开始";
            recentSleepSub.setText(started);
        } else if (recent.lastWakeAt != null) {
            long awakeMs = Math.max(0, now - recent.lastWakeAt);
            if (awakeMs < 24L * 60 * 60 * 1000) {
                recentSleepLabel.setText(R.string.recent_sleep_awake_label);
                recentSleepValue.setText(TimeUtils.duration(awakeMs));
                recentSleepSub.setText(getString(R.string.recent_awake_since,
                        TimeUtils.time(recent.lastWakeAt)));
            } else {
                recentSleepLabel.setText(R.string.recent_sleep_label);
                recentSleepValue.setText(R.string.recent_not_sleeping);
                recentSleepSub.setText(getString(R.string.recent_sleep_last_woke,
                        TimeUtils.monthDay(recent.lastWakeAt) + " " + TimeUtils.time(recent.lastWakeAt)));
            }
        } else {
            recentSleepLabel.setText(R.string.recent_sleep_label);
            recentSleepValue.setText(R.string.recent_empty);
            recentSleepSub.setText(R.string.recent_unknown);
        }
        setRecentDescription(R.id.recentSleep, recentSleepLabel, recentSleepValue, recentSleepSub);
    }

    private void setRecentDescription(int id, TextView label, TextView value, TextView sub) {
        header.findViewById(id).setContentDescription(label.getText() + "，" + value.getText()
                + "，" + sub.getText() + "，打开对应明细");
    }

    private void renderSleepButton(DayData data) {
        if (data.activeSleep != null) {
            btnSleep.setText(R.string.action_wake);
            btnSleep.setBackgroundTintList(ColorStateList.valueOf(color(R.attr.wakeBg)));
            btnSleep.setTextColor(color(R.attr.onWake));
        } else {
            btnSleep.setText(isToday() ? R.string.action_sleep : R.string.action_sleep_backfill);
            btnSleep.setBackgroundTintList(ColorStateList.valueOf(color(R.attr.buttonBg)));
            btnSleep.setTextColor(color(R.attr.buttonText));
        }
    }

    private void onSleepButton() {
        clearUndo();
        if (dayData != null && dayData.activeSleep != null) {
            wakeUp(dayData.activeSleep);
        } else if (isToday()) {
            startSleepNow();
        } else {
            new SleepDialog(this, null, defaultEntryTime(), this).show();
        }
    }

    private void startSleepNow() {
        final long startAt = System.currentTimeMillis();
        Async.run(new Async.Task<Long>() {
            @Override
            public Long call() throws Exception {
                SleepRecord s = new SleepRecord();
                s.startAt = startAt;
                return repo.addSleep(s);
            }
        }, new Async.Callback<Long>() {
            @Override
            public void onSuccess(Long id) {
                if (!alive()) return;
                showUndo(UNDO_START_SLEEP, id, null, "已开始记录睡眠 · " + TimeUtils.time(startAt));
                refresh();
            }

            @Override
            public void onError(Throwable error) {
                if (alive()) showOperationError(error);
            }
        });
    }

    private void wakeUp(final SleepRecord active) {
        final long endAt = System.currentTimeMillis();
        if (endAt <= active.startAt) {
            toast("设备时间早于入睡时间，请点上方睡眠记录修改时间。");
            return;
        }
        final SleepRecord ended = active.copy();
        ended.endAt = endAt;
        Async.run(new Async.Task<Void>() {
            @Override
            public Void call() throws Exception {
                repo.updateSleep(ended);
                return null;
            }
        }, new Async.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                if (!alive()) return;
                showUndo(UNDO_WAKE, ended.id, ended, "已记录醒来 · " + TimeUtils.time(endAt));
                refresh();
            }

            @Override
            public void onError(Throwable error) {
                if (alive()) showOperationError(error);
            }
        });
    }

    private void showUndo(int kind, long id, SleepRecord ended, String message) {
        handler.removeCallbacks(expireUndo);
        undoKind = kind;
        undoId = id;
        undoEndedSleep = ended;
        undoText.setText(message);
        undoBar.setVisibility(View.VISIBLE);
        handler.postDelayed(expireUndo, UNDO_MS);
    }

    private void clearUndo() {
        handler.removeCallbacks(expireUndo);
        undoKind = 0;
        undoEndedSleep = null;
        undoBar.setVisibility(View.GONE);
    }

    private void undoLastAction() {
        final int kind = undoKind;
        final long id = undoId;
        final SleepRecord ended = undoEndedSleep;
        clearUndo();
        if (kind == UNDO_START_SLEEP) {
            Async.run(new Async.Task<Void>() {
                @Override
                public Void call() {
                    repo.deleteSleep(id);
                    return null;
                }
            }, simpleChange("已撤销"));
        } else if (kind == UNDO_WAKE && ended != null) {
            Async.run(new Async.Task<Void>() {
                @Override
                public Void call() throws Exception {
                    SleepRecord reopened = ended.copy();
                    reopened.endAt = null;
                    repo.updateSleep(reopened);
                    return null;
                }
            }, simpleChange("已撤销，继续睡眠"));
        }
        refresh();
    }

    private Async.Callback<Void> simpleChange(final String successMessage) {
        return new Async.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                if (!alive()) return;
                toast(successMessage);
                refresh();
            }

            @Override
            public void onError(Throwable error) {
                if (!alive()) return;
                showOperationError(error);
                refresh();
            }
        };
    }

    private void showOperationError(Throwable error) {
        String message = error instanceof com.babycare.app.data.DataException
                ? error.getMessage() : "请重试。";
        if (message == null) message = "请重试。";
        new AlertDialog.Builder(this).setTitle(R.string.dialog_data_error)
                .setMessage(message).setPositiveButton(R.string.ok, null).show();
    }

    private void editItem(TimelineItem item) {
        clearUndo();
        if (item.type == TimelineItem.TYPE_FEEDING) {
            FeedingRecord f = item.feeding;
            new FeedingDialog(this, f, defaultEntryTime(), this).show();
        } else if (item.type == TimelineItem.TYPE_DIAPER) {
            DiaperRecord d = item.diaper;
            new DiaperDialog(this, d, defaultEntryTime(), this).show();
        } else {
            SleepRecord s = item.sleep;
            new SleepDialog(this, s, defaultEntryTime(), this).show();
        }
    }

    @Override
    public void onRecordsChanged() {
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 30_000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString(STATE_FILTER, activeFilter.name());
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private static final class Snapshot {
        DayData day;
        RecentState recent;
        long now;
    }
}
