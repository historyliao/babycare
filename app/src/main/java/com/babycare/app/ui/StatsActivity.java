package com.babycare.app.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.ImageButton;
import android.widget.ImageView;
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

public final class StatsActivity extends BaseActivity implements BaseRecordDialog.Listener {
    public static final String EXTRA_DAY_START = "day_start";
    public static final String EXTRA_FILTER = "filter";
    private static final String STATE_FILTER = "stats_filter";

    private CareRepository repo;
    private ListView list;
    private RecordAdapter adapter;
    private View header;
    private ImageButton btnNextDate;
    private Button btnTodayJump;
    private TextView dateLabel;
    private TextView feedHeadline, feedDetail, diaperHeadline, diaperDetail;
    private TextView sleepHeadline, sleepDetail, statsEmpty, statsFilterNote;
    private View feedHeader, diaperHeader, sleepHeader;
    private ImageView feedArrow, diaperArrow, sleepArrow;
    private boolean feedOpen, diaperOpen, sleepOpen;
    private long selectedDay;
    private long loadToken;
    private DayData dayData;
    private final List<TimelineItem> allTimelineItems = new ArrayList<>();
    private RecordFilter activeFilter = RecordFilter.ALL;
    private RecordFilterTabs filterTabs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (dayData != null && dayData.activeSleep != null && alive()) refresh();
            handler.postDelayed(this, 30_000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);
        repo = ((BabyCareApp) getApplication()).repository();
        selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
        if (savedInstanceState != null) {
            activeFilter = RecordFilter.fromName(savedInstanceState.getString(STATE_FILTER));
        } else if (getIntent() != null) {
            activeFilter = RecordFilter.fromName(getIntent().getStringExtra(EXTRA_FILTER));
        }
        if (getIntent() != null) {
            long requested = getIntent().getLongExtra(EXTRA_DAY_START, selectedDay);
            long today = TimeUtils.startOfDay(System.currentTimeMillis());
            if (requested > 0 && requested <= today) selectedDay = TimeUtils.startOfDay(requested);
        }

        list = (ListView) findViewById(R.id.statsList);
        list.setDivider(new ColorDrawable(color(R.attr.divider)));
        list.setDividerHeight(dp(1));
        header = getLayoutInflater().inflate(R.layout.header_stats, list, false);
        list.addHeaderView(header, null, false);
        adapter = new RecordAdapter(this, this::editItem);
        list.setAdapter(adapter);
        bindViews();
        filterTabs = new RecordFilterTabs(this, header, activeFilter,
                filter -> onFilterChanged(filter));
        bindActions();
        renderExpansion();
        renderDate();
    }

    private void bindViews() {
        btnNextDate = (ImageButton) findViewById(R.id.btnNextDate);
        btnTodayJump = (Button) findViewById(R.id.btnTodayJump);
        dateLabel = (TextView) findViewById(R.id.dateLabel);
        feedHeadline = (TextView) header.findViewById(R.id.feedHeadline);
        feedDetail = (TextView) header.findViewById(R.id.feedDetail);
        diaperHeadline = (TextView) header.findViewById(R.id.diaperHeadline);
        diaperDetail = (TextView) header.findViewById(R.id.diaperDetail);
        sleepHeadline = (TextView) header.findViewById(R.id.sleepHeadline);
        sleepDetail = (TextView) header.findViewById(R.id.sleepDetail);
        statsEmpty = (TextView) header.findViewById(R.id.statsEmpty);
        statsFilterNote = (TextView) header.findViewById(R.id.statsFilterNote);
        feedHeader = header.findViewById(R.id.feedHeader);
        diaperHeader = header.findViewById(R.id.diaperHeader);
        sleepHeader = header.findViewById(R.id.sleepHeader);
        feedArrow = (ImageView) header.findViewById(R.id.feedArrow);
        diaperArrow = (ImageView) header.findViewById(R.id.diaperArrow);
        sleepArrow = (ImageView) header.findViewById(R.id.sleepArrow);
    }

    private void bindActions() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnPrevDate).setOnClickListener(v -> changeDay(-1));
        btnNextDate.setOnClickListener(v -> changeDay(1));
        btnTodayJump.setOnClickListener(v -> {
            selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
            renderDate();
            refresh();
        });
        dateLabel.setOnClickListener(v -> pickDate());
        feedHeader.setOnClickListener(v -> {
            feedOpen = !feedOpen;
            renderExpansion();
        });
        diaperHeader.setOnClickListener(v -> {
            diaperOpen = !diaperOpen;
            renderExpansion();
        });
        sleepHeader.setOnClickListener(v -> {
            sleepOpen = !sleepOpen;
            renderExpansion();
        });
    }

    private void renderExpansion() {
        feedDetail.setVisibility(feedOpen ? View.VISIBLE : View.GONE);
        diaperDetail.setVisibility(diaperOpen ? View.VISIBLE : View.GONE);
        sleepDetail.setVisibility(sleepOpen ? View.VISIBLE : View.GONE);
        feedArrow.setRotation(feedOpen ? 90f : 0f);
        diaperArrow.setRotation(diaperOpen ? 90f : 0f);
        sleepArrow.setRotation(sleepOpen ? 90f : 0f);
        feedHeader.setContentDescription(feedHeadline.getText().toString()
                + getString(feedOpen ? R.string.stats_collapse : R.string.stats_expand));
        diaperHeader.setContentDescription(diaperHeadline.getText().toString()
                + getString(diaperOpen ? R.string.stats_collapse : R.string.stats_expand));
        sleepHeader.setContentDescription(sleepHeadline.getText().toString()
                + getString(sleepOpen ? R.string.stats_collapse : R.string.stats_expand));
    }

    private boolean isToday() {
        return selectedDay == TimeUtils.startOfDay(System.currentTimeMillis());
    }

    private void changeDay(int delta) {
        long target = TimeUtils.addDays(selectedDay, delta);
        if (target > TimeUtils.startOfDay(System.currentTimeMillis())) return;
        selectedDay = target;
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
                apply(data);
            }

            @Override
            public void onError(Throwable error) {
                if (alive() && token == loadToken) toast("读取统计失败，请重试。");
            }
        });
    }

    private void apply(DayData data) {
        dayData = data;
        allTimelineItems.clear();
        allTimelineItems.addAll(TimelineBuilder.build(data, true));
        renderSummaries(data.summary);
        renderTimeline();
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
            statsFilterNote.setVisibility(View.GONE);
        } else {
            statsFilterNote.setVisibility(View.VISIBLE);
            statsFilterNote.setText(getString(R.string.filter_only_note, filterLabel(activeFilter)));
        }
        if (!visible.isEmpty()) {
            statsEmpty.setVisibility(View.GONE);
            return;
        }
        statsEmpty.setVisibility(View.VISIBLE);
        statsEmpty.setText(emptyTextForFilter());
    }

    private String filterLabel(RecordFilter filter) {
        if (filter == RecordFilter.FEEDING) return getString(R.string.filter_feeding);
        if (filter == RecordFilter.DIAPER) return getString(R.string.filter_diaper);
        if (filter == RecordFilter.SLEEP) return getString(R.string.filter_sleep);
        return getString(R.string.filter_all);
    }

    private int emptyTextForFilter() {
        if (allTimelineItems.isEmpty()) return R.string.stats_records_empty;
        if (activeFilter == RecordFilter.FEEDING) return R.string.empty_filtered_feeding;
        if (activeFilter == RecordFilter.DIAPER) return R.string.empty_filtered_diaper;
        if (activeFilter == RecordFilter.SLEEP) return R.string.empty_filtered_sleep;
        return R.string.empty_filtered;
    }

    private void renderSummaries(DailySummary s) {
        DailySummary.Feeding f = s.feeding;
        feedHeadline.setText(getString(R.string.stats_feed_headline, f.totalCount, f.measuredMl));
        if (f.totalCount == 0) {
            feedDetail.setText("这一天还没有吃奶记录。");
        } else {
            List<String> lines = new ArrayList<>();
            if (f.bottleCount > 0) {
                lines.add("瓶喂 " + f.bottleCount + " 次" + (f.bottleUnmeasured > 0
                        ? " · " + f.bottleUnmeasured + " 次奶量未记录" : " · 均有奶量记录"));
            }
            if (f.directCount > 0) {
                lines.add("亲喂 " + f.directCount + " 次" + (f.directUnmeasured > 0
                        ? " · " + f.directUnmeasured + " 次奶量未记录" : ""));
            }
            lines.add("奶量合计只累加明确填写的 ml。");
            feedDetail.setText(RecordText.join("\n", lines));
        }

        DailySummary.Diaper d = s.diaper;
        diaperHeadline.setText(getString(R.string.stats_diaper_headline,
                d.urineCount, d.stoolCount));
        List<String> diaperLines = new ArrayList<>();
        if (d.urineCount == 0) {
            diaperLines.add("小便：还没有记录。");
        } else {
            diaperLines.add(getString(R.string.stats_urine_line,
                    d.urineLevels[1], d.urineLevels[2], d.urineLevels[3], d.urineLevels[0]));
        }
        if (d.stoolCount == 0) {
            diaperLines.add("大便：还没有记录。");
        } else {
            diaperLines.add(getString(R.string.stats_stool_line,
                    d.stoolLevels[1], d.stoolLevels[2], d.stoolLevels[3], d.stoolLevels[0]));
            String colors = RecordText.stoolColorDetail(d.stoolColorCounts);
            diaperLines.add("颜色：" + (colors.isEmpty() ? "均未记录" : colors));
        }
        if (d.urineCount + d.stoolCount > 0) {
            diaperLines.add("少/中/多是量级，单位是“次”，不是毫升或克。");
        }
        diaperDetail.setText(RecordText.join("\n", diaperLines));

        DailySummary.Sleep sl = s.sleep;
        sleepHeadline.setText(getString(R.string.stats_sleep_headline,
                TimeUtils.duration(sl.totalMs)));
        if (sl.totalMs <= 0) {
            sleepDetail.setText("这一天的统计区间内没有睡眠记录。\n合计只计算与当天重叠的实际睡眠时间。");
        } else {
            List<String> lines = new ArrayList<>();
            long completed = sl.totalMs - sl.ongoingMs;
            if (completed > 0) lines.add("已完成睡眠：" + TimeUtils.duration(completed));
            if (sl.ongoingMs > 0) {
                lines.add("包含进行中的睡眠：" + TimeUtils.duration(sl.ongoingMs)
                        + "（只计入当天截至当前的部分）");
            }
            if (sl.carriedInMs > 0) lines.add("其中从当天 00:00 前跨入：" + TimeUtils.duration(sl.carriedInMs));
            lines.add("合计取每个睡眠区间与当天的重叠部分。");
            sleepDetail.setText(RecordText.join("\n", lines));
        }
        renderExpansion();
    }

    private void editItem(TimelineItem item) {
        if (item.type == TimelineItem.TYPE_FEEDING) {
            FeedingRecord f = item.feeding;
            new FeedingDialog(this, f, selectedDay, this).show();
        } else if (item.type == TimelineItem.TYPE_DIAPER) {
            DiaperRecord d = item.diaper;
            new DiaperDialog(this, d, selectedDay, this).show();
        } else {
            SleepRecord s = item.sleep;
            new SleepDialog(this, s, selectedDay, this).show();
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
