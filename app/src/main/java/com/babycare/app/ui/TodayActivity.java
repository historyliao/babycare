package com.babycare.app.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.View;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;

import com.babycare.app.BabyCareApp;
import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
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
    private static final String STATE_DAY = "today_selected_day";
    private static final int MENU_STATS = 1;
    private static final int MENU_GROWTH = 2;
    private static final int MENU_SETTINGS = 3;

    private CareRepository repo;
    private ListView list;
    private RecordAdapter adapter;
    private View header;
    private Button btnSleep;
    private ImageButton btnNight;
    private ImageButton btnMore;
    private ImageButton btnNextDate;
    private Button btnTodayJump;
    private TextView dateLabel;
    private TextView activityTitle, activityFeedToday, activityFeedLast;
    private TextView activityDiaperToday, activityDiaperLast;
    private TextView activitySleepToday, activitySleepLast;
    private TextView filterNote, emptyState;
    private View activityFeedRow, activityDiaperRow, activitySleepRow;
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
            long savedDay = savedInstanceState.getLong(STATE_DAY, 0L);
            if (savedDay > 0 && savedDay <= TimeUtils.startOfDay(System.currentTimeMillis())) {
                selectedDay = TimeUtils.startOfDay(savedDay);
            }
        }

        list = (ListView) findViewById(R.id.timeline);
        list.setDivider(new ColorDrawable(color(R.attr.divider)));
        list.setDividerHeight(dp(1));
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
        btnNextDate = (ImageButton) findViewById(R.id.btnNextDate);
        btnTodayJump = (Button) findViewById(R.id.btnTodayJump);
        dateLabel = (TextView) findViewById(R.id.dateLabel);
        activityTitle = (TextView) header.findViewById(R.id.activityTitle);
        activityFeedToday = (TextView) header.findViewById(R.id.activityFeedToday);
        activityFeedLast = (TextView) header.findViewById(R.id.activityFeedLast);
        activityDiaperToday = (TextView) header.findViewById(R.id.activityDiaperToday);
        activityDiaperLast = (TextView) header.findViewById(R.id.activityDiaperLast);
        activitySleepToday = (TextView) header.findViewById(R.id.activitySleepToday);
        activitySleepLast = (TextView) header.findViewById(R.id.activitySleepLast);
        activityFeedRow = header.findViewById(R.id.activityFeedRow);
        activityDiaperRow = header.findViewById(R.id.activityDiaperRow);
        activitySleepRow = header.findViewById(R.id.activitySleepRow);
        filterNote = (TextView) header.findViewById(R.id.filterNote);
        emptyState = (TextView) header.findViewById(R.id.emptyState);
        btnNight = (ImageButton) findViewById(R.id.btnNight);
        btnMore = (ImageButton) findViewById(R.id.btnMore);
        undoBar = findViewById(R.id.undoBar);
        undoText = (TextView) findViewById(R.id.undoText);
        undoButton = (Button) findViewById(R.id.undoButton);
    }

    private void bindActions() {
        btnNight.setOnClickListener(v -> toggleNight());
        btnMore.setOnClickListener(v -> showMoreMenu());
        findViewById(R.id.btnPrevDate).setOnClickListener(v -> changeDay(-1));
        btnNextDate.setOnClickListener(v -> changeDay(1));
        btnTodayJump.setOnClickListener(v -> {
            selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
            clearUndo();
            renderDate();
            refresh();
        });
        dateLabel.setOnClickListener(v -> pickDate());
        activityFeedRow.setOnClickListener(v -> openStats(selectedDay, RecordFilter.FEEDING));
        activityDiaperRow.setOnClickListener(v -> openStats(selectedDay, RecordFilter.DIAPER));
        activitySleepRow.setOnClickListener(v -> openStats(selectedDay, RecordFilter.SLEEP));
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

    private void showMoreMenu() {
        PopupMenu popup = new PopupMenu(this, btnMore);
        Menu menu = popup.getMenu();
        menu.add(Menu.NONE, MENU_STATS, 0, R.string.nav_stats);
        menu.add(Menu.NONE, MENU_GROWTH, 1, R.string.nav_growth);
        menu.add(Menu.NONE, MENU_SETTINGS, 2, R.string.nav_settings);
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case MENU_STATS:
                    openStats(selectedDay, RecordFilter.ALL);
                    return true;
                case MENU_GROWTH:
                    clearUndo();
                    startActivity(new Intent(this, GrowthActivity.class));
                    return true;
                case MENU_SETTINGS:
                    clearUndo();
                    startActivity(new Intent(this, SettingsActivity.class));
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void openStats(long dayStart, RecordFilter filter) {
        clearUndo();
        Intent intent = new Intent(this, StatsActivity.class);
        intent.putExtra(StatsActivity.EXTRA_DAY_START, dayStart);
        intent.putExtra(StatsActivity.EXTRA_FILTER, filter.name());
        startActivity(intent);
    }

    private void toggleNight() {
        clearUndo();
        AppPrefs.setNight(this, !ThemeManager.isNight(this));
        recreate();
    }

    private void renderNightButton() {
        boolean night = ThemeManager.isNight(this);
        btnNight.setImageResource(night ? R.drawable.ic_sun : R.drawable.ic_moon);
        btnNight.setContentDescription(getString(night
                ? R.string.night_toggle_to_day : R.string.night_toggle_to_night));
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
        // Ongoing sleep is a normal, filterable timeline row.
        allTimelineItems.addAll(TimelineBuilder.build(dayData, true));
        renderActivity(snapshot.recent, snapshot.now);
        renderSleepButton(dayData);
        renderTimeline();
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
        if (activeFilter == RecordFilter.ALL) {
            filterNote.setVisibility(View.GONE);
        } else {
            filterNote.setVisibility(View.VISIBLE);
            filterNote.setText(getString(R.string.filter_only_note, filterLabel(activeFilter)));
        }
        if (!visible.isEmpty()) {
            emptyState.setVisibility(View.GONE);
            return;
        }
        emptyState.setVisibility(View.VISIBLE);
        emptyState.setText(emptyTextForFilter());
    }

    private String filterLabel(RecordFilter filter) {
        if (filter == RecordFilter.FEEDING) return getString(R.string.filter_feeding);
        if (filter == RecordFilter.DIAPER) return getString(R.string.filter_diaper);
        if (filter == RecordFilter.SLEEP) return getString(R.string.filter_sleep);
        return getString(R.string.filter_all);
    }

    private int emptyTextForFilter() {
        if (allTimelineItems.isEmpty()) return R.string.empty_day;
        if (activeFilter == RecordFilter.FEEDING) return R.string.empty_filtered_feeding;
        if (activeFilter == RecordFilter.DIAPER) return R.string.empty_filtered_diaper;
        if (activeFilter == RecordFilter.SLEEP) return R.string.empty_filtered_sleep;
        return R.string.empty_filtered;
    }

    /** One activity card combines the selected day's total with the latest fact from history. */
    private void renderActivity(RecentState recent, long now) {
        boolean today = isToday();
        DailySummary s = dayData.summary;
        String prefix = getString(today ? R.string.today : R.string.day_word);
        activityTitle.setText(today ? R.string.activity_title_today : R.string.activity_title_day);

        String feedToday = getString(R.string.activity_count, prefix, s.feeding.totalCount);
        if (s.feeding.measuredCount > 0) {
            feedToday = getString(R.string.activity_feed_measured, feedToday, s.feeding.measuredMl);
        }
        if (s.feeding.unmeasuredCount > 0) {
            feedToday = getString(R.string.activity_feed_unmeasured, feedToday,
                    s.feeding.unmeasuredCount);
        }
        activityFeedToday.setText(feedToday);
        activityDiaperToday.setText(getString(R.string.activity_diaper_counts, prefix,
                s.diaper.urineCount, s.diaper.stoolCount));
        String sleepToday = getString(R.string.activity_sleep_total, prefix,
                TimeUtils.duration(s.sleep.totalMs));
        if (s.sleep.carriedInMs > 0) {
            sleepToday = getString(R.string.activity_sleep_carried, sleepToday,
                    TimeUtils.compactDuration(s.sleep.carriedInMs));
        }
        activitySleepToday.setText(sleepToday);

        if (!today) {
            // "上次" is live history, not the selected day. Avoid mixing it into past days.
            activityFeedLast.setVisibility(View.GONE);
            activityDiaperLast.setVisibility(View.GONE);
            activitySleepLast.setVisibility(View.GONE);
            setActivityDescription(activityFeedRow, R.string.summary_feeding, feedToday, null);
            setActivityDescription(activityDiaperRow, R.string.action_diaper,
                    activityDiaperToday.getText().toString(), null);
            setActivityDescription(activitySleepRow, R.string.summary_sleep, sleepToday, null);
            return;
        }

        String feedLast;
        if (recent.lastFeeding == null) {
            feedLast = getString(R.string.activity_last_none);
        } else {
            FeedingRecord f = recent.lastFeeding;
            feedLast = getString(R.string.activity_last_feeding,
                    TimeUtils.relativeAgo(f.occurredAt, now), feedingDetail(f));
        }
        activityFeedLast.setText(feedLast);
        activityFeedLast.setVisibility(View.VISIBLE);

        String diaperLast;
        if (recent.lastDiaper == null) {
            diaperLast = getString(R.string.activity_last_none);
        } else {
            DiaperRecord d = recent.lastDiaper;
            diaperLast = getString(R.string.activity_last_diaper,
                    TimeUtils.relativeAgo(d.occurredAt, now), RecordText.diaperText(d));
        }
        activityDiaperLast.setText(diaperLast);
        activityDiaperLast.setVisibility(View.VISIBLE);

        String sleepLast;
        if (recent.activeSleep != null) {
            SleepRecord active = recent.activeSleep;
            String started = TimeUtils.isSameDay(active.startAt, now)
                    ? TimeUtils.time(active.startAt)
                    : TimeUtils.monthDay(active.startAt) + " " + TimeUtils.time(active.startAt);
            sleepLast = getString(R.string.activity_sleep_now,
                    TimeUtils.duration(Math.max(0, now - active.startAt)), started);
        } else if (recent.lastWakeAt != null) {
            long awakeMs = Math.max(0, now - recent.lastWakeAt);
            if (awakeMs < 24L * 60 * 60 * 1000) {
                String woke = TimeUtils.isSameDay(recent.lastWakeAt, now)
                        ? TimeUtils.time(recent.lastWakeAt)
                        : TimeUtils.monthDay(recent.lastWakeAt) + " " + TimeUtils.time(recent.lastWakeAt);
                sleepLast = getString(R.string.activity_sleep_awake,
                        TimeUtils.duration(awakeMs), woke);
            } else {
                sleepLast = getString(R.string.activity_sleep_old_wake,
                        TimeUtils.monthDay(recent.lastWakeAt) + " " + TimeUtils.time(recent.lastWakeAt));
            }
        } else {
            sleepLast = getString(R.string.activity_sleep_none);
        }
        activitySleepLast.setText(sleepLast);
        activitySleepLast.setVisibility(View.VISIBLE);

        setActivityDescription(activityFeedRow, R.string.summary_feeding, feedToday, feedLast);
        setActivityDescription(activityDiaperRow, R.string.action_diaper,
                activityDiaperToday.getText().toString(), diaperLast);
        setActivityDescription(activitySleepRow, R.string.summary_sleep, sleepToday, sleepLast);
    }

    private String feedingDetail(FeedingRecord f) {
        StringBuilder b = new StringBuilder(f.isDirect() ? "亲喂" : "瓶喂");
        if (f.amountMl != null) {
            b.append(" · ").append(f.amountMl).append(" ml");
        } else if (!f.isDirect()) {
            b.append(" · 奶量未记录");
        }
        if (f.durationMin != null) b.append(" · ").append(f.durationMin).append(" 分钟");
        return b.toString();
    }

    private void setActivityDescription(View row, int labelRes, String today, String last) {
        String description = getString(labelRes) + "，" + today
                + (last == null ? "" : "，" + last) + "，打开当日统计";
        row.setContentDescription(description);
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
        outState.putLong(STATE_DAY, selectedDay);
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
