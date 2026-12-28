package com.babycare.app.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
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

public final class StatsActivity extends BaseActivity implements BaseRecordDialog.Listener {
    public static final String EXTRA_DAY_START = "day_start";
    public static final String EXTRA_FILTER = "filter";
    private static final String STATE_FILTER = "stats_filter";

    private CareRepository repo;
    private ListView list;
    private RecordAdapter adapter;
    private View header;
    private Button btnNextDate;
    private Button btnTodayJump;
    private TextView dateLabel;
    private TextView feedHeadline, feedDetail, urineHeadline, urineDetail;
    private TextView stoolHeadline, stoolDetail, sleepHeadline, sleepDetail, statsEmpty;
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
        header = getLayoutInflater().inflate(R.layout.header_stats, list, false);
        list.addHeaderView(header, null, false);
        adapter = new RecordAdapter(this, this::editItem);
        list.setAdapter(adapter);
        bindViews();
        ((TextView) findViewById(R.id.filterTitle)).setText(R.string.stats_records_title);
        ((TextView) findViewById(R.id.filterScopeHint)).setText(R.string.filter_scope_stats);
        filterTabs = new RecordFilterTabs(this, findViewById(R.id.filterDock), activeFilter,
                filter -> onFilterChanged(filter));
        bindActions();
        renderDate();
    }

    private void bindViews() {
        btnNextDate = (Button) findViewById(R.id.btnNextDate);
        btnTodayJump = (Button) findViewById(R.id.btnTodayJump);
        dateLabel = (TextView) findViewById(R.id.dateLabel);
        feedHeadline = (TextView) header.findViewById(R.id.feedHeadline);
        feedDetail = (TextView) header.findViewById(R.id.feedDetail);
        urineHeadline = (TextView) header.findViewById(R.id.urineHeadline);
        urineDetail = (TextView) header.findViewById(R.id.urineDetail);
        stoolHeadline = (TextView) header.findViewById(R.id.stoolHeadline);
        stoolDetail = (TextView) header.findViewById(R.id.stoolDetail);
        sleepHeadline = (TextView) header.findViewById(R.id.sleepHeadline);
        sleepDetail = (TextView) header.findViewById(R.id.sleepDetail);
        statsEmpty = (TextView) findViewById(R.id.statsEmpty);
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
        filterTabs.setCounts(RecordFilter.counts(allTimelineItems));
        if (!visible.isEmpty()) {
            statsEmpty.setVisibility(View.GONE);
            return;
        }
        statsEmpty.setVisibility(View.VISIBLE);
        statsEmpty.setText(allTimelineItems.isEmpty()
                ? R.string.stats_records_empty : R.string.empty_filtered);
    }

    private void renderSummaries(DailySummary s) {
        DailySummary.Feeding f = s.feeding;
        feedHeadline.setText(f.totalCount + " 次 · 已记录 " + f.measuredMl + " ml");
        if (f.totalCount == 0) {
            feedDetail.setText("这一天还没有吃奶记录。");
        } else {
            List<String> lines = new ArrayList<>();
            if (f.bottleCount > 0) {
                lines.add("瓶喂 " + f.bottleCount + " 次" + (f.bottleUnmeasured > 0
                        ? "，其中 " + f.bottleUnmeasured + " 次未记录奶量" : "，均有奶量记录"));
            }
            if (f.directCount > 0) {
                lines.add("亲喂 " + f.directCount + " 次" + (f.directUnmeasured > 0
                        ? "，其中 " + f.directUnmeasured + " 次未记录奶量（不按 0 ml 计入合计）" : ""));
            }
            lines.add("合计只累加明确填写的奶量；另有 " + f.unmeasuredCount + " 次奶量未记录。");
            feedDetail.setText(RecordText.join("\n", lines));
        }

        DailySummary.Diaper d = s.diaper;
        urineHeadline.setText(d.urineCount + " 次");
        urineDetail.setText(d.urineCount == 0 ? "这一天还没有小便记录。"
                : distribution(d.urineLevels));
        stoolHeadline.setText(d.stoolCount + " 次");
        stoolDetail.setText(d.stoolCount == 0 ? "这一天还没有大便记录。"
                : stoolDistribution(d));

        DailySummary.Sleep sl = s.sleep;
        sleepHeadline.setText(sl.totalMs <= 0 ? "0 分钟" : TimeUtils.duration(sl.totalMs));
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
    }

    private String distribution(int[] levels) {
        return "少 " + levels[1] + " · 中 " + levels[2] + " · 多 " + levels[3]
                + " · 未记录量级 " + levels[0]
                + "\n少/中/多是量级，单位是“次”，不是毫升或克。";
    }

    private String stoolDistribution(DailySummary.Diaper d) {
        String colors = RecordText.stoolColorDetail(d.stoolColorCounts);
        return "少 " + d.stoolLevels[1] + " · 中 " + d.stoolLevels[2] + " · 多 " + d.stoolLevels[3]
                + " · 未记录量级 " + d.stoolLevels[0]
                + "\n颜色：" + (colors.isEmpty() ? "均未记录" : colors)
                + "\n少/中/多是量级，单位是“次”，不是毫升或克。";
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
