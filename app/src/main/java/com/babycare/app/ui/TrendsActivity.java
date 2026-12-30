package com.babycare.app.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;

import com.babycare.app.BabyCareApp;
import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.domain.DailySummary;
import com.babycare.app.domain.GrowthUnits;
import com.babycare.app.domain.TimeRange;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.TrendBuilder;
import com.babycare.app.domain.TrendData;
import com.babycare.app.model.GrowthRecord;

import java.util.List;

/**
 * Content-first entry under 更多: 睡眠 / 吃奶 / 大小便 / 身高体重.
 * Charts are facts; no scores, predictions or medical advice.
 */
public final class TrendsActivity extends BaseActivity implements BaseRecordDialog.Listener {
    public static final String EXTRA_DAY = "day_start";
    private static final String STATE_CATEGORY = "trend_category";
    private static final String STATE_MODE = "trend_mode";
    private static final String STATE_GROWTH_HEIGHT = "trend_growth_height";
    private static final String STATE_PERIOD = "trend_day";

    private enum Category { SLEEP, FEEDING, DIAPER, GROWTH }
    private enum Mode { DAY, WEEK, MONTH }

    private CareRepository repo;
    private Category category = Category.SLEEP;
    private Mode mode = Mode.WEEK;
    private TrendData.Metric metric = TrendData.Metric.SLEEP_MS;
    private long selectedDay;
    private long loadToken;
    private List<TrendData.DayPoint> points;
    private TrendData.DayTimeline timeline;
    private String rangeValue = "";
    private int selectedIndex = -1;

    // shared
    private Button categorySleep, categoryFeeding, categoryDiaper, categoryGrowth;
    private View activityPanel, growthPanel;

    // activity panel
    private TextView periodLabel, trendSummary, trendSummarySub, trendSelection, trendEmpty;
    private Button btnToday, btnOpenDay, modeDay, modeWeek, modeMonth;
    private Button metricFeedCount, metricFeedMl, metricUrine, metricStool;
    private View modeRow, metricScroller;
    private ImageButton prev, next;
    private BarChartView barChart;
    private DayStripView dayStrip;

    // growth panel
    private boolean showHeight = true;
    private List<GrowthRecord> growthRecords;
    private List<TrendData.GrowthPoint> growthPoints;
    private GrowthChartView growthChart;
    private TextView growthSelection, growthEmpty;
    private GrowthAdapter growthAdapter;
    private ListView growthList;
    private Button growthHeightBtn, growthWeightBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trends);
        repo = ((BabyCareApp) getApplication()).repository();
        selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
        if (savedInstanceState != null) {
            category = restoreCategory(savedInstanceState.getString(STATE_CATEGORY));
            mode = restoreMode(savedInstanceState.getString(STATE_MODE));
            showHeight = savedInstanceState.getBoolean(STATE_GROWTH_HEIGHT, true);
            long savedDay = savedInstanceState.getLong(STATE_PERIOD, 0L);
            long today = TimeUtils.startOfDay(System.currentTimeMillis());
            if (savedDay > 0 && savedDay <= today) selectedDay = TimeUtils.startOfDay(savedDay);
        } else if (getIntent() != null) {
            long requested = getIntent().getLongExtra(EXTRA_DAY, selectedDay);
            if (requested > 0 && requested <= selectedDay) selectedDay = TimeUtils.startOfDay(requested);
        }
        bindViews();
        bindActions();
        applyCategorySelection();
        applyModeSelection();
        if (category == Category.GROWTH) refreshGrowth();
        else refresh();
    }

    private static Category restoreCategory(String name) {
        if (name != null) {
            try { return Category.valueOf(name); } catch (IllegalArgumentException ignored) { }
        }
        return Category.SLEEP;
    }

    private static Mode restoreMode(String name) {
        if (name != null) {
            try { return Mode.valueOf(name); } catch (IllegalArgumentException ignored) { }
        }
        return Mode.WEEK;
    }

    private void bindViews() {
        categorySleep = (Button) findViewById(R.id.categorySleep);
        categoryFeeding = (Button) findViewById(R.id.categoryFeeding);
        categoryDiaper = (Button) findViewById(R.id.categoryDiaper);
        categoryGrowth = (Button) findViewById(R.id.categoryGrowth);
        activityPanel = findViewById(R.id.activityPanel);
        growthPanel = findViewById(R.id.growthPanel);

        periodLabel = (TextView) findViewById(R.id.periodLabel);
        trendSummary = (TextView) findViewById(R.id.trendSummary);
        trendSummarySub = (TextView) findViewById(R.id.trendSummarySub);
        trendSelection = (TextView) findViewById(R.id.trendSelection);
        trendEmpty = (TextView) findViewById(R.id.trendEmpty);
        btnToday = (Button) findViewById(R.id.btnTrendToday);
        btnOpenDay = (Button) findViewById(R.id.btnOpenDay);
        modeRow = findViewById(R.id.modeRow);
        modeDay = (Button) findViewById(R.id.modeDay);
        modeWeek = (Button) findViewById(R.id.modeWeek);
        modeMonth = (Button) findViewById(R.id.modeMonth);
        metricFeedCount = (Button) findViewById(R.id.metricFeedCount);
        metricFeedMl = (Button) findViewById(R.id.metricFeedMl);
        metricUrine = (Button) findViewById(R.id.metricUrine);
        metricStool = (Button) findViewById(R.id.metricStool);
        metricScroller = findViewById(R.id.metricScroller);
        barChart = (BarChartView) findViewById(R.id.barChart);
        dayStrip = (DayStripView) findViewById(R.id.dayStrip);
        prev = (ImageButton) findViewById(R.id.btnPrevPeriod);
        next = (ImageButton) findViewById(R.id.btnNextPeriod);

        growthChart = (GrowthChartView) findViewById(R.id.growthChart);
        growthSelection = (TextView) findViewById(R.id.growthChartSelection);
        growthHeightBtn = (Button) findViewById(R.id.btnGrowthHeight);
        growthWeightBtn = (Button) findViewById(R.id.btnGrowthWeight);
        growthEmpty = (TextView) findViewById(R.id.growthEmpty);
        growthList = (ListView) findViewById(R.id.growthList);
        growthAdapter = new GrowthAdapter(this, record ->
                new GrowthDialog(this, record, System.currentTimeMillis(), this).show());
        growthList.setAdapter(growthAdapter);
    }

    private void bindActions() {
        categorySleep.setOnClickListener(v -> chooseCategory(Category.SLEEP));
        categoryFeeding.setOnClickListener(v -> chooseCategory(Category.FEEDING));
        categoryDiaper.setOnClickListener(v -> chooseCategory(Category.DIAPER));
        categoryGrowth.setOnClickListener(v -> chooseCategory(Category.GROWTH));

        prev.setOnClickListener(v -> shiftPeriod(-1));
        next.setOnClickListener(v -> shiftPeriod(1));
        btnToday.setOnClickListener(v -> {
            selectedDay = TimeUtils.startOfDay(System.currentTimeMillis());
            selectedIndex = -1;
            refresh();
        });
        btnOpenDay.setOnClickListener(v -> openSelectedDay());
        modeDay.setOnClickListener(v -> chooseMode(Mode.DAY));
        modeWeek.setOnClickListener(v -> chooseMode(Mode.WEEK));
        modeMonth.setOnClickListener(v -> chooseMode(Mode.MONTH));
        metricFeedCount.setOnClickListener(v -> chooseMetric(TrendData.Metric.FEED_COUNT));
        metricFeedMl.setOnClickListener(v -> chooseMetric(TrendData.Metric.FEED_ML));
        metricUrine.setOnClickListener(v -> chooseMetric(TrendData.Metric.DIAPER_URINE));
        metricStool.setOnClickListener(v -> chooseMetric(TrendData.Metric.DIAPER_STOOL));
        barChart.setListener(index -> {
            if (points != null && index >= 0 && index < points.size()) {
                selectedIndex = index;
                selectedDay = points.get(index).dayStart;
                updateSelection();
            }
        });

        growthHeightBtn.setOnClickListener(v -> {
            if (!showHeight) {
                showHeight = true;
                growthChart.resetSelection();
                renderGrowth();
            }
        });
        growthWeightBtn.setOnClickListener(v -> {
            if (showHeight) {
                showHeight = false;
                growthChart.resetSelection();
                renderGrowth();
            }
        });
        growthChart.setListener(index -> renderGrowthSelection());
        findViewById(R.id.btnAddGrowth).setOnClickListener(v ->
                new GrowthDialog(this, null, System.currentTimeMillis(), this).show());
    }

    private void chooseCategory(Category newCategory) {
        if (category == newCategory) return;
        category = newCategory;
        selectedIndex = -1;
        applyCategorySelection();
        if (category == Category.GROWTH) {
            refreshGrowth();
        } else if (category == Category.DIAPER && !isDiaperMetric(metric)) {
            metric = TrendData.Metric.DIAPER_URINE;
            refresh();
        } else if (category == Category.FEEDING && !isFeedMetric(metric)) {
            metric = TrendData.Metric.FEED_COUNT;
            refresh();
        } else {
            refresh();
        }
    }

    private boolean isDiaperMetric(TrendData.Metric m) {
        return m == TrendData.Metric.DIAPER_URINE || m == TrendData.Metric.DIAPER_STOOL;
    }

    private boolean isFeedMetric(TrendData.Metric m) {
        return m == TrendData.Metric.FEED_COUNT || m == TrendData.Metric.FEED_ML;
    }

    private void applyCategorySelection() {
        styleSegment(categorySleep, category == Category.SLEEP, getString(R.string.trend_category_sleep));
        styleSegment(categoryFeeding, category == Category.FEEDING, getString(R.string.trend_category_feeding));
        styleSegment(categoryDiaper, category == Category.DIAPER, getString(R.string.trend_category_diaper));
        styleSegment(categoryGrowth, category == Category.GROWTH, getString(R.string.trend_category_growth));
        boolean growth = category == Category.GROWTH;
        activityPanel.setVisibility(growth ? View.GONE : View.VISIBLE);
        growthPanel.setVisibility(growth ? View.VISIBLE : View.GONE);
    }

    private void chooseMode(Mode newMode) {
        if (mode == newMode) return;
        mode = newMode;
        selectedIndex = -1;
        applyModeSelection();
        if (category == Category.GROWTH) renderGrowth();
        else refresh();
    }

    private void applyModeSelection() {
        styleSegment(modeDay, mode == Mode.DAY, getString(R.string.trend_mode_day));
        styleSegment(modeWeek, mode == Mode.WEEK, getString(R.string.trend_mode_week));
        styleSegment(modeMonth, mode == Mode.MONTH, getString(R.string.trend_mode_month));
        // In the growth category the time-scale buttons do not apply; a short period label sits above.
        boolean growth = category == Category.GROWTH;
        modeRow.setVisibility(growth ? View.GONE : View.VISIBLE);
        if (growth) {
            metric = TrendData.Metric.SLEEP_MS;
            periodLabel.setText(R.string.growth_chart_title);
            periodLabel.setContentDescription(getString(R.string.trend_selected_growth_note));
            ((View) periodLabel.getParent()).setVisibility(View.VISIBLE);
            NavGuard.applyEdgeState(next, false);
        }
    }

    private void chooseMetric(TrendData.Metric newMetric) {
        if (metric == newMetric) return;
        metric = newMetric;
        selectedIndex = -1;
        refresh();
    }

    private void styleSegment(Button button, boolean selected, String label) {
        button.setSelected(selected);
        button.setBackgroundTintList(ColorStateList.valueOf(
                color(selected ? R.attr.brand : R.attr.chipBg)));
        button.setTextColor(color(selected ? R.attr.onBrand : R.attr.textPrimary));
        button.setContentDescription(label + (selected ? "，已选中" : ""));
    }

    private void refreshModeButtonsInActivity() {
        styleSegment(modeDay, mode == Mode.DAY, getString(R.string.trend_mode_day));
        styleSegment(modeWeek, mode == Mode.WEEK, getString(R.string.trend_mode_week));
        styleSegment(modeMonth, mode == Mode.MONTH, getString(R.string.trend_mode_month));
        modeRow.setVisibility(View.VISIBLE);
        // Sleep / feeding / diaper visual source: keep metric labels in code so the four
        // top-level categories remain the parent of all charts.
        styleSegment(metricFeedCount, metric == TrendData.Metric.FEED_COUNT, getString(R.string.trend_metric_feed_count));
        styleSegment(metricFeedMl, metric == TrendData.Metric.FEED_ML, getString(R.string.trend_metric_feed_ml));
        styleSegment(metricUrine, metric == TrendData.Metric.DIAPER_URINE, getString(R.string.trend_metric_urine));
        styleSegment(metricStool, metric == TrendData.Metric.DIAPER_STOOL, getString(R.string.trend_metric_stool));
        boolean showFeeds = category == Category.FEEDING;
        boolean showDiaper = category == Category.DIAPER;
        metricScroller.setVisibility(category == Category.SLEEP || mode == Mode.DAY
                ? View.GONE : (showFeeds || showDiaper ? View.VISIBLE : View.GONE));
        metricFeedCount.setVisibility(category == Category.FEEDING ? View.VISIBLE : View.GONE);
        metricFeedMl.setVisibility(category == Category.FEEDING ? View.VISIBLE : View.GONE);
        metricUrine.setVisibility(category == Category.DIAPER ? View.VISIBLE : View.GONE);
        metricStool.setVisibility(category == Category.DIAPER ? View.VISIBLE : View.GONE);
    }

    private TimeRange activeRange() {
        if (mode == Mode.DAY) return TimeRange.singleDay(selectedDay);
        if (mode == Mode.WEEK) return TimeRange.weekEnding(selectedDay);
        return TimeRange.monthStarting(selectedDay);
    }

    private void shiftPeriod(int direction) {
        long today = TimeUtils.startOfDay(System.currentTimeMillis());
        if (mode == Mode.DAY) {
            long candidate = TimeUtils.addDays(selectedDay, direction);
            if (candidate > today) return;
            selectedDay = candidate;
        } else if (mode == Mode.WEEK) {
            long candidate = TimeUtils.addDays(selectedDay, direction * 7);
            if (candidate > today) return;
            selectedDay = candidate;
        } else {
            long candidate = TimeUtils.addMonths(selectedDay, direction);
            if (candidate > today) return;
            selectedDay = TimeUtils.startOfDay(candidate);
        }
        selectedIndex = -1;
        refresh();
    }

    private void refresh() {
        final long token = ++loadToken;
        final TimeRange range = activeRange();
        final long now = System.currentTimeMillis();
        final Mode requestedMode = mode;
        Async.run(new Async.Task<Snapshot>() {
            @Override
            public Snapshot call() {
                Snapshot snapshot = new Snapshot();
                snapshot.range = range;
                snapshot.mode = requestedMode;
                snapshot.now = now;
                CareRepository.TrendRangeData data = repo.loadRange(range.startDay, range.endDay, now);
                snapshot.points = TrendBuilder.buildDays(range, now, data.feedings, data.diapers, data.sleeps);
                if (requestedMode == Mode.DAY) {
                    snapshot.timeline = TrendBuilder.buildDayTimeline(range.startDay, now,
                            data.feedings, data.diapers, data.sleeps);
                }
                return snapshot;
            }
        }, new Async.Callback<Snapshot>() {
            @Override
            public void onSuccess(Snapshot snapshot) {
                if (!alive() || token != loadToken) return;
                if (snapshot.mode != mode) return;
                points = snapshot.points;
                timeline = snapshot.timeline;
                rangeValue = renderRangeLabel(range, snapshot.mode);
                render();
            }

            @Override
            public void onError(Throwable error) {
                if (alive() && token == loadToken) toast("读取趋势失败，请重试。");
            }
        });
    }

    private String renderRangeLabel(TimeRange range, Mode m) {
        if (m == Mode.DAY) return TimeUtils.monthDayWithWeekday(range.startDay);
        if (m == Mode.MONTH) return TimeUtils.yearMonth(range.startDay);
        return getString(R.string.trend_week_range, TimeUtils.monthDay(range.startDay),
                TimeUtils.monthDay(range.endDay));
    }

    private void render() {
        if (points == null || category == Category.GROWTH) return;
        final long today = TimeUtils.startOfDay(System.currentTimeMillis());
        periodLabel.setText(rangeValue);
        boolean isCurrent = activeRange().endDay == today;
        btnToday.setVisibility(isCurrent ? View.GONE : View.VISIBLE);
        NavGuard.applyEdgeState(next, !isCurrent);
        btnToday.setContentDescription(getString(R.string.trend_today));
        refreshModeButtonsInActivity();
        if (category == Category.SLEEP && mode != Mode.DAY) {
            metric = TrendData.Metric.SLEEP_MS;
            renderBars();
            updateSelection();
            return;
        }
        if (mode == Mode.DAY) {
            if (category == Category.SLEEP) renderDay(true);
            else if (category == Category.FEEDING) renderDay(false);
            else renderDay(false);
            return;
        }
        renderBars();
        updateSelection();
    }

    private void renderDay(boolean sleepOnly) {
        metricScroller.setVisibility(View.GONE);
        barChart.setVisibility(View.GONE);
        dayStrip.setVisibility(View.VISIBLE);
        dayStrip.setData(timeline);
        TrendData.DayPoint p = points.get(0);
        DailySummary s = p.summary;
        if (sleepOnly) {
            trendSummary.setText(getString(R.string.trend_day_summary_sleep,
                    TimeUtils.duration(s.sleep.totalMs)));
            trendSummarySub.setText(R.string.trend_category_note_sleep);
        } else {
            trendSummary.setText(getString(R.string.trend_day_title));
            String feed = s.feeding.measuredCount > 0
                    ? getString(R.string.trend_day_summary_feed, s.feeding.totalCount, s.feeding.measuredMl)
                    : getString(R.string.trend_day_summary_feed_unmeasured, s.feeding.totalCount, s.feeding.unmeasuredCount);
            trendSummarySub.setText(feed + " · " + getString(R.string.trend_day_summary_diaper,
                    s.diaper.urineCount, s.diaper.stoolCount));
        }
        boolean hasAny = timeline != null && !(timeline.sleeps.isEmpty() && timeline.items.isEmpty());
        boolean hasSleep = timeline != null && !timeline.sleeps.isEmpty();
        boolean hasFeed = false, hasDiaper = false;
        if (timeline != null) {
            for (com.babycare.app.domain.TimelineItem item : timeline.items) {
                if (item.type == com.babycare.app.domain.TimelineItem.TYPE_FEEDING) hasFeed = true;
                else if (item.type == com.babycare.app.domain.TimelineItem.TYPE_DIAPER) hasDiaper = true;
            }
        }
        boolean hasCategory = category == Category.SLEEP && hasSleep
                || category == Category.FEEDING && hasFeed
                || category == Category.DIAPER && hasDiaper;
        trendEmpty.setVisibility(hasAny ? View.GONE : View.VISIBLE);
        btnOpenDay.setVisibility(hasCategory || hasAny ? View.VISIBLE : View.GONE);
        if (hasAny) {
            String legend;
            if (category == Category.SLEEP) legend = "睡眠为靛蓝时间条";
            else if (category == Category.FEEDING) legend = "吃奶为棕色时间点";
            else legend = "尿布为湖青时间点，小点=大便";
            trendSelection.setText(legend);
        } else {
            trendSelection.setText("");
        }
    }

    private void renderBars() {
        barChart.setVisibility(View.VISIBLE);
        dayStrip.setVisibility(View.GONE);
        TrendBuilder.Summary stats = TrendBuilder.summarize(points, metric);
        boolean any = false;
        for (TrendData.DayPoint p : points) if (TrendBuilder.value(p, metric) > 0) {
            any = true;
            break;
        }
        if (selectedIndex < 0 || selectedIndex >= points.size()) {
            selectedIndex = points.size() - 1;
            for (int i = points.size() - 1; i >= 0; i--) {
                if (TrendBuilder.value(points.get(i), metric) > 0) {
                    selectedIndex = i;
                    break;
                }
            }
        }
        long[] values = new long[points.size()];
        String[] labels = new String[points.size()];
        String[] whole = new String[points.size()];
        for (int i = 0; i < points.size(); i++) {
            values[i] = TrendBuilder.value(points.get(i), metric);
            labels[i] = mode == Mode.MONTH ? dayLabel(points.get(i).dayStart) : shortWeekday(points.get(i).dayStart);
            whole[i] = wholeValue(values[i]);
        }
        barChart.setData(values, labels, whole, accentAttr(metric), R.attr.brand, selectedIndex);
        String title = getString(metricTitle(metric));
        trendSummary.setText(getString(R.string.trend_summary_format, title,
                compactValue(stats.total), compactValue(stats.average)));
        String note = category == Category.FEEDING ? getString(R.string.trend_category_note_feeding)
                : category == Category.DIAPER ? getString(R.string.trend_category_note_diaper)
                : getString(R.string.trend_category_note_sleep);
        trendSummarySub.setText(getString(R.string.trend_summary_max_format, note,
                compactValue(stats.max), compactValue(stats.min)));
        trendEmpty.setVisibility(any ? View.GONE : View.VISIBLE);
        btnOpenDay.setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private void updateSelection() {
        if (points == null || mode == Mode.DAY || category == Category.GROWTH) return;
        if (selectedIndex < 0 || selectedIndex >= points.size()) return;
        TrendData.DayPoint p = points.get(selectedIndex);
        barChart.setSelected(selectedIndex);
        if (btnOpenDay.getVisibility() != View.VISIBLE) btnOpenDay.setVisibility(View.VISIBLE);
        btnOpenDay.setText(R.string.stats_detail_title);
        String value = wholeValue(TrendBuilder.value(p, metric));
        String day = TimeUtils.monthDayWithWeekday(p.dayStart);
        trendSelection.setText(day + " · " + getString(metricTitle(metric)) + "：" + value);
        selectedDay = p.dayStart;
    }

    private void openSelectedDay() {
        if (points == null) return;
        long day = mode == Mode.DAY ? points.get(0).dayStart
                : (selectedIndex >= 0 && selectedIndex < points.size()
                ? points.get(selectedIndex).dayStart : selectedDay);
        android.content.Intent intent = new android.content.Intent(this, StatsActivity.class);
        intent.putExtra(StatsActivity.EXTRA_DAY_START, day);
        startActivity(intent);
    }

    private int metricTitle(TrendData.Metric m) {
        if (m == TrendData.Metric.SLEEP_MS) return R.string.trend_metric_sleep;
        if (m == TrendData.Metric.FEED_COUNT) return R.string.trend_metric_feed_count;
        if (m == TrendData.Metric.FEED_ML) return R.string.trend_metric_feed_ml;
        if (m == TrendData.Metric.DIAPER_URINE) return R.string.trend_metric_urine;
        return R.string.trend_metric_stool;
    }

    private int accentAttr(TrendData.Metric m) {
        if (m == TrendData.Metric.SLEEP_MS) return R.attr.sleepAccent;
        if (m == TrendData.Metric.FEED_COUNT || m == TrendData.Metric.FEED_ML) return R.attr.feedAccent;
        if (m == TrendData.Metric.DIAPER_URINE) return R.attr.urineAccent;
        return R.attr.stoolAccent;
    }

    private String shortWeekday(long day) {
        return TimeUtils.monthDay(day).replace("日", "");
    }

    private String dayLabel(long day) {
        String md = TimeUtils.monthDay(day);
        return md.substring(0, md.length() - 1);
    }

    private String wholeValue(long v) {
        if (metric == TrendData.Metric.SLEEP_MS) return TimeUtils.compactDuration(v);
        if (metric == TrendData.Metric.FEED_ML) return v + " ml";
        return v + " 次";
    }

    private String compactValue(long v) {
        return wholeValue(v);
    }

    private void refreshGrowth() {
        final long token = ++loadToken;
        Async.run(new Async.Task<List<GrowthRecord>>() {
            @Override
            public List<GrowthRecord> call() {
                return repo.loadGrowthRecords();
            }
        }, new Async.Callback<List<GrowthRecord>>() {
            @Override
            public void onSuccess(List<GrowthRecord> records) {
                if (!alive() || token != loadToken || category != Category.GROWTH) return;
                growthRecords = records;
                growthAdapter.setData(records);
                renderGrowth();
            }

            @Override
            public void onError(Throwable error) {
                if (alive() && token == loadToken) toast("读取身高体重记录失败，请重试。");
            }
        });
    }

    private void renderGrowth() {
        styleSegment(growthHeightBtn, showHeight, getString(R.string.growth_chart_height));
        styleSegment(growthWeightBtn, !showHeight, getString(R.string.growth_chart_weight));
        growthPoints = TrendBuilder.growthPoints(growthRecords, showHeight);
        growthChart.setData(growthPoints, showHeight);
        growthEmpty.setVisibility(growthRecords == null || growthRecords.isEmpty()
                ? View.VISIBLE : View.GONE);
        renderGrowthSelection();
    }

    private void renderGrowthSelection() {
        if (growthPoints == null || growthPoints.isEmpty()) {
            growthSelection.setText(showHeight
                    ? getString(R.string.growth_chart_empty) : getString(R.string.growth_chart_hint));
            return;
        }
        int index = growthChart.getSelected();
        if (index < 0 || index >= growthPoints.size()) index = growthPoints.size() - 1;
        TrendData.GrowthPoint p = growthPoints.get(index);
        String when = TimeUtils.monthDayWithWeekday(p.measuredAt) + " " + TimeUtils.time(p.measuredAt);
        if (index == growthPoints.size() - 1 && growthPoints.size() == 1) {
            growthSelection.setText(showHeight
                    ? getString(R.string.growth_chart_one_height, GrowthUnits.heightText(p.heightMm))
                    : getString(R.string.growth_chart_one_weight, GrowthUnits.weightText(p.weightG)));
            return;
        }
        growthSelection.setText(getString(showHeight ? R.string.growth_chart_point_height
                : R.string.growth_chart_point_weight, when,
                showHeight ? GrowthUnits.heightText(p.heightMm) : GrowthUnits.weightText(p.weightG))
                + "\n" + getString(R.string.growth_chart_hint));
    }

    @Override
    public void onRecordsChanged() {
        if (category == Category.GROWTH) refreshGrowth();
        else refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (category == Category.GROWTH) refreshGrowth();
        else refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putString(STATE_CATEGORY, category.name());
        outState.putString(STATE_MODE, mode.name());
        outState.putBoolean(STATE_GROWTH_HEIGHT, showHeight);
        outState.putLong(STATE_PERIOD, selectedDay);
        super.onSaveInstanceState(outState);
    }

    private static final class Snapshot {
        TimeRange range;
        Mode mode;
        long now;
        List<TrendData.DayPoint> points;
        TrendData.DayTimeline timeline;
    }
}
