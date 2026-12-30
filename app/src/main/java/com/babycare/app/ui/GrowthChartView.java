package com.babycare.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.babycare.app.R;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.TrendData;

import java.util.ArrayList;
import java.util.List;

/** Own-data growth polyline; no standards, thresholds, scores or medical interpretation. */
public final class GrowthChartView extends View {
    public interface Listener {
        void onPointSelected(int index);
    }

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final List<TrendData.GrowthPoint> points = new ArrayList<>();
    private boolean height;
    private int selected = -1;
    private float density;
    private int primary, accent, grid, label;
    private Listener listener;

    public GrowthChartView(Context context) {
        super(context);
        init(context);
    }

    public GrowthChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public GrowthChartView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        primary = ThemeManager.color(context, R.attr.brand);
        accent = ThemeManager.color(context, R.attr.sleepAccent);
        grid = ThemeManager.color(context, R.attr.divider);
        label = ThemeManager.color(context, R.attr.textSecondary);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setData(List<TrendData.GrowthPoint> data, boolean height) {
        points.clear();
        if (data != null) points.addAll(data);
        this.height = height;
        if (selected >= points.size()) selected = -1;
        invalidate();
    }

    public int getSelected() {
        return selected;
    }

    /** Clear the highlighted measurement, e.g. when toggling height/weight. */
    public void resetSelection() {
        selected = -1;
        invalidate();
    }

    private double value(TrendData.GrowthPoint p) {
        if (height) return p.heightMm == null ? 0 : p.heightMm / 10.0;
        return p.weightG == null ? 0 : p.weightG / 500.0;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        final float left = 38 * density, right = w - 12 * density;
        final float top = 22 * density, bottom = h - 26 * density;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (TrendData.GrowthPoint p : points) {
            double v = value(p);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        if (points.isEmpty()) { min = 0; max = 1; }
        if (max - min < 0.001) { min = Math.max(0, min - Math.max(1, min * 0.08)); max = max + Math.max(1, max * 0.08); }
        double padding = (max - min) * 0.16;
        double lo = Math.max(0, min - padding);
        double hi = max + padding;
        line.setColor(grid);
        for (int i = 0; i <= 3; i++) {
            float y = bottom - (bottom - top) * i / 3f;
            canvas.drawRect(left, y, right, y + 1, line);
            double v = lo + (hi - lo) * i / 3.0;
            text.setColor(label);
            text.setTextSize(11 * density);
            text.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(textValue(v), left - 5 * density, y + 4 * density, text);
        }
        if (points.isEmpty()) return;
        final long minTime = points.get(0).measuredAt;
        final long maxTime = points.get(points.size() - 1).measuredAt;
        final boolean single = points.size() == 1 || minTime == maxTime;
        path.reset();
        float prevX = 0, prevY = 0;
        for (int i = 0; i < points.size(); i++) {
            TrendData.GrowthPoint p = points.get(i);
            float x = single ? (left + right) / 2f : left + (right - left) * (p.measuredAt - minTime) / (float) (maxTime - minTime);
            float y = bottom - (float) ((value(p) - lo) / (hi - lo)) * (bottom - top);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            prevX = x; prevY = y;
        }
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.2f * density);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(primary);
        if (points.size() > 1 && !single) canvas.drawPath(path, line);
        line.setStyle(Paint.Style.FILL);
        for (int i = 0; i < points.size(); i++) {
            TrendData.GrowthPoint p = points.get(i);
            float x = single ? (left + right) / 2f : left + (right - left) * (p.measuredAt - minTime) / (float) (maxTime - minTime);
            float y = bottom - (float) ((value(p) - lo) / (hi - lo)) * (bottom - top);
            line.setColor(i == selected ? accent : primary);
            canvas.drawCircle(x, y, (i == selected ? 6 : 4.2f) * density, line);
            if (i == selected) {
                line.setColor(primary);
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(2 * density);
                canvas.drawCircle(x, y, 8.5f * density, line);
                line.setStyle(Paint.Style.FILL);
            }
        }
        text.setColor(label);
        text.setTextSize(11 * density);
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(TimeUtils.monthDay(minTime), left, h - 6 * density, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(single ? "" : TimeUtils.monthDay(maxTime), right, h - 6 * density, text);
    }

    private String textValue(double v) {
        if (height) return String.format(java.util.Locale.ROOT, "%.1f", v);
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (points.isEmpty() || event.getAction() != MotionEvent.ACTION_UP) return !points.isEmpty();
        final float left = 38 * density, right = getWidth() - 12 * density;
        final float chartW = Math.max(1, right - left);
        final float nearest = nearestIndex(event.getX(), left, chartW);
        if (nearest >= 0) {
            selected = (int) nearest;
            if (listener != null) listener.onPointSelected(selected);
            invalidate();
        }
        return true;
    }

    private float nearestIndex(float x, float left, float chartW) {
        if (points.isEmpty()) return -1;
        if (points.size() == 1) return 0;
        long minTime = points.get(0).measuredAt, maxTime = points.get(points.size() - 1).measuredAt;
        if (minTime == maxTime) return 0;
        int best = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < points.size(); i++) {
            float px = left + chartW * (points.get(i).measuredAt - minTime) / (float) (maxTime - minTime);
            float d = Math.abs(px - x);
            if (d < bestDist) { bestDist = d; best = i; }
        }
        return best <= 25 * density ? best : -1;
    }
}
