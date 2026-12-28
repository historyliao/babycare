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
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.domain.DailySummary;
import com.babycare.app.domain.DayData;
import com.babycare.app.domain.RecordFilter;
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
    private Button btnNextDate;
    private Button btnTodayJump;
    private TextView dateLabel;
    private TextView feedValue, feedSub, urineValue, urineSub, stoolValue, stoolSub;
    private TextView sleepValue, sleepSub, activeBannerText, emptyState;
    private View activeBanner;
    private View undoBar;
    private TextView undoText;
    private Button undoButton;

    private long selectedDay;
    private DayData dayData;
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
            if (dayData != null && dayData.activeSleep != null && alive()) refresh();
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
        filterTabs = new RecordFilterTabs(this, header, activeFilter,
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
        activeBanner = header.findViewById(R.id.activeBanner);
        activeBannerText = (TextView) header.findViewById(R.id.activeText);
        emptyState = (TextView) header.findViewById(R.id.emptyState);
        undoBar = findViewById(R.id.undoBar);
        undoText = (TextView) findViewById(R.id.undoText);
        undoButton = (Button) findViewById(R.id.undoButton);
    }

    private void bindActions() {
        findViewById(R.id.btnStats).setOnClickListener(v -> openStats());
        findViewById(R.id.btnSettings).setOnClickListener(v -> {
            clearUndo();
            startActivity(new Intent(this, SettingsActivity.class));
        });
        findViewById(R.id.btnPrevDate).setOnClickListener(v -> changeDay(-1));
        btnNextDate.setOnClickListener(v -> changeDay(1));
        btnTodayJump.setOnClickListener(v -> {
            selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
            clearUndo();
            renderDate();
            refresh();
        });
        dateLabel.setOnClickListener(v -> pickDate());
        findViewById(R.id.summaryFeed).setOnClickListener(v -> openStats());
        findViewById(R.id.summaryUrine).setOnClickListener(v -> openStats());
        findViewById(R.id.summaryStool).setOnClickListener(v -> openStats());
        findViewById(R.id.summarySleep).setOnClickListener(v -> openStats());
        activeBanner.setOnClickListener(v -> {
            if (dayData != null && dayData.activeSleep != null) {
                clearUndo();
                new SleepDialog(this, dayData.activeSleep, defaultEntryTime(), this).show();
            }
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

    private void openStats() {
        clearUndo();
        Intent intent = new Intent(this, StatsActivity.class);
        intent.putExtra(StatsActivity.EXTRA_DAY_START, selectedDay);
        startActivity(intent);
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
        Async.run(new Async.Task<DayData>() {
            @Override
            public DayData call() {
                return repo.loadDay(day, now);
            }
        }, new Async.Callback<DayData>() {
            @Override
            public void onSuccess(DayData data) {
                if (!alive() || token != loadToken || day != selectedDay) return;
                applyDay(data);
            }

            @Override
            public void onError(Throwable error) {
                if (alive() && token == loadToken) toast("读取记录失败，请重试。");
            }
        });
    }

    private void applyDay(DayData data) {
        dayData = data;
        boolean changedDay = lastRenderedDay != data.dayStart;
        lastRenderedDay = data.dayStart;
        allTimelineItems.clear();
        allTimelineItems.addAll(TimelineBuilder.build(data, false));
        renderSummary(data);
        renderActiveSleep(data);
        renderSleepButton(data);
        renderTimeline();
        if (changedDay) list.setSelectionFromTop(0, 0);
    }

    private void onFilterChanged(RecordFilter filter) {
        activeFilter = filter;
        renderTimeline();
        list.setSelectionFromTop(0, 0);
    }

    private void renderTimeline() {
        if (dayData == null) return;
        List<TimelineItem> visible = activeFilter.apply(allTimelineItems);
        adapter.setData(visible, dayData.dayEnd);
        if (!visible.isEmpty()) {
            emptyState.setVisibility(View.GONE);
            return;
        }
        emptyState.setVisibility(View.VISIBLE);
        boolean noRecordsAtAll = allTimelineItems.isEmpty() && dayData.activeSleep == null;
        if (noRecordsAtAll) {
            emptyState.setText(R.string.empty_day);
        } else if (allTimelineItems.isEmpty() && dayData.activeSleep != null
                && (activeFilter == RecordFilter.ALL || activeFilter == RecordFilter.SLEEP)) {
            emptyState.setText(activeFilter == RecordFilter.SLEEP
                    ? R.string.empty_sleep_active : R.string.empty_only_ongoing);
        } else {
            emptyState.setText(R.string.empty_filtered);
        }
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
                parts.add((s.feeding.measuredCount > 0 ? "未计 " : "未计 ")
                        + s.feeding.unmeasuredCount + " 次");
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
            String stoolAmounts = levelsText(s.diaper.stoolLevels);
            stoolSub.setText(stoolColors.isEmpty() ? stoolAmounts
                    : stoolAmounts + " · " + stoolColors);
        }

        sleepValue.setText(s.sleep.totalMs <= 0 ? "0 分钟" : TimeUtils.compactDuration(s.sleep.totalMs));
        if (s.sleep.totalMs <= 0) {
            sleepSub.setText(R.string.nothing_yet);
        } else {
            List<String> parts = new ArrayList<>();
            if (s.sleep.ongoingMs > 0) parts.add("含进行中");
            if (s.sleep.carriedInMs > 0) parts.add("含昨夜 " + TimeUtils.compactDuration(s.sleep.carriedInMs));
            if (parts.isEmpty()) parts.add("已计入当天");
            sleepSub.setText(RecordText.join(" · ", parts));
        }
        setSummaryDescription(R.id.summaryFeed, "吃奶，" + feedValue.getText() + "，" + feedSub.getText());
        setSummaryDescription(R.id.summaryUrine, "小便，" + urineValue.getText() + "，" + urineSub.getText());
        setSummaryDescription(R.id.summaryStool, "大便，" + stoolValue.getText() + "，" + stoolSub.getText());
        setSummaryDescription(R.id.summarySleep, "睡眠，" + sleepValue.getText() + "，" + sleepSub.getText());
    }

    private void setSummaryDescription(int id, String text) {
        header.findViewById(id).setContentDescription(text + "，打开当日统计");
    }

    private String levelsText(int[] levels) {
        List<String> parts = new ArrayList<>();
        if (levels[1] > 0) parts.add("少" + levels[1]);
        if (levels[2] > 0) parts.add("中" + levels[2]);
        if (levels[3] > 0) parts.add("多" + levels[3]);
        if (levels[0] > 0) parts.add("未记" + levels[0]);
        return RecordText.join(" ", parts);
    }

    private void renderActiveSleep(DayData data) {
        SleepRecord active = data.activeSleep;
        if (active == null) {
            activeBanner.setVisibility(View.GONE);
            return;
        }
        long now = System.currentTimeMillis();
        String started = TimeUtils.isSameDay(active.startAt, now)
                ? TimeUtils.time(active.startAt) + " 开始"
                : TimeUtils.monthDay(active.startAt) + " " + TimeUtils.time(active.startAt) + " 开始";
        activeBannerText.setText("正在睡 · 已睡 " + TimeUtils.duration(Math.max(0, now - active.startAt))
                + "\n" + started + " · " + getString(R.string.tap_to_open));
        activeBanner.setVisibility(View.VISIBLE);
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
}
