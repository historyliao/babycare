package com.babycare.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.babycare.app.R;

/** Small Canvas bar chart: one bar per real calendar day, no chart dependency. */
public final class BarChartView extends View {
    public interface Listener {
        void onDaySelected(int index);
    }

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private long[] values = new long[0];
    private String[] labels = new String[0];
    private String[] wholeLabels = new String[0];
    private long maxValue;
    private int selected = -1;
    private int barColor, selectedColor, softColor, mutedColor, labelColor, gridColor;
    private float density;
    private Listener listener;

    public BarChartView(Context context) {
        super(context);
        init(context);
    }

    public BarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public BarChartView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        barColor = ThemeManager.color(context, R.attr.brand);
        selectedColor = ThemeManager.color(context, R.attr.brand);
        softColor = ThemeManager.color(context, R.attr.accentSoft);
        mutedColor = ThemeManager.color(context, R.attr.divider);
        labelColor = ThemeManager.color(context, R.attr.textSecondary);
        gridColor = ThemeManager.color(context, R.attr.divider);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setData(long[] values, String[] labels, String[] wholeLabels, int barAttr,
                        int selectedAttr, int selected) {
        this.values = values == null ? new long[0] : values;
        this.labels = labels == null ? new String[0] : labels;
        this.wholeLabels = wholeLabels == null ? labels : wholeLabels;
        this.selected = selected;
        this.barColor = ThemeManager.color(getContext(), barAttr);
        this.selectedColor = ThemeManager.color(getContext(), selectedAttr);
        this.maxValue = 1L;
        for (long v : this.values) this.maxValue = Math.max(maxValue, v);
        invalidate();
    }

    public int getSelected() {
        return selected;
    }

    public void setSelected(int selected) {
        this.selected = selected;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || values.length == 0) return;
        final float left = 34 * density, right = w - 4 * density;
        final float top = 24 * density, bottom = h - 26 * density;
        final float chartH = bottom - top;
        final float chartW = right - left;
        gridPaint.setColor(gridColor);
        for (int i = 0; i <= 3; i++) {
            float y = bottom - chartH * i / 3f;
            canvas.drawRect(left, y, right, y + 1, gridPaint);
        }
        textPaint.setColor(labelColor);
        textPaint.setTextSize(11 * density);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(shortValue(maxValue), left - 5 * density, top + 4 * density, textPaint);
        canvas.drawText("0", left - 5 * density, bottom + 4 * density, textPaint);

        final float step = chartW / values.length;
        final float width = Math.max(3 * density, Math.min(24 * density, step * 0.62f));
        final boolean dense = step < 22 * density;
        final int labelEvery = dense ? Math.max(1, values.length / 6) : 1;
        for (int i = 0; i < values.length; i++) {
            float cx = left + step * (i + 0.5f);
            long v = values[i];
            if (v > 0) {
                float barH = Math.max(2.5f * density, chartH * v / Math.max(1L, maxValue));
                boolean active = i == selected;
                barPaint.setColor(active ? selectedColor : barColor);
                barPaint.setAlpha(active || selected < 0 ? 255 : 165);
                rect.set(cx - width / 2f, bottom - barH, cx + width / 2f, bottom - 1);
                canvas.drawRoundRect(rect, 4 * density, 4 * density, barPaint);
                if (active) {
                    barPaint.setColor(softColor);
                    barPaint.setAlpha(70);
                    rect.set(cx - Math.max(width, 12 * density) / 2f, top, cx + Math.max(width, 12 * density) / 2f, bottom);
                    canvas.drawRoundRect(rect, 6 * density, 6 * density, barPaint);
                }
                barPaint.setAlpha(255);
            }
            if (labels.length > i && (i == selected || i % labelEvery == 0 || i == values.length - 1)) {
                textPaint.setTextAlign(Paint.Align.CENTER);
                textPaint.setTextSize(11 * density);
                textPaint.setColor(i == selected ? selectedColor : labelColor);
                canvas.drawText(labels[i], cx, h - 6 * density, textPaint);
            }
        }
        if (selected >= 0 && selected < wholeLabels.length) {
            textPaint.setColor(selectedColor);
            textPaint.setTextSize(12 * density);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float cx = Math.min(Math.max(left + 55 * density, left + step * (selected + 0.5f)), right - 55 * density);
            canvas.drawText(wholeLabels[selected], cx, 15 * density, textPaint);
        }
    }

    private String shortValue(long value) {
        if (value >= 1000000) return (value / 1000000) + "M";
        if (value >= 10000) return (value / 1000) + "k";
        return String.valueOf(value);
    }

    /** Tap anywhere on a column; the chart inspects coordinates only below the label grid. */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (values.length == 0) return false;
        if (event.getAction() != MotionEvent.ACTION_UP) return true;
        final float left = 34 * density;
        final float step = (getWidth() - 4 * density - left) / values.length;
        int index = (int) ((event.getX() - left) / step);
        if (index >= 0 && index < values.length) {
            selected = index;
            if (listener != null) listener.onDaySelected(index);
            invalidate();
        }
        return true;
    }
}
