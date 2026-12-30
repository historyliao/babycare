package com.babycare.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.babycare.app.R;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.TimelineItem;
import com.babycare.app.domain.TrendData;

/** One-day activity strip: sleep as continuous bars, feeding/diaper as timed markers. */
public final class DayStripView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private TrendData.DayTimeline data;
    private float density;
    private int gridColor, textColor, sleepColor, feedColor, urineColor, stoolColor, ongoingColor;

    public DayStripView(Context context) {
        super(context);
        init(context);
    }

    public DayStripView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public DayStripView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        gridColor = ThemeManager.color(context, R.attr.divider);
        textColor = ThemeManager.color(context, R.attr.textSecondary);
        sleepColor = ThemeManager.color(context, R.attr.sleepAccent);
        feedColor = ThemeManager.color(context, R.attr.feedAccent);
        urineColor = ThemeManager.color(context, R.attr.urineAccent);
        stoolColor = ThemeManager.color(context, R.attr.stoolAccent);
        ongoingColor = ThemeManager.color(context, R.attr.wakeBg);
    }

    public void setData(TrendData.DayTimeline data) {
        this.data = data;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || data == null) return;
        final float left = 54 * density, right = w - 8 * density;
        final float chartW = right - left;
        final float top = 28 * density, bottom = h - 22 * density;
        final float rowH = (bottom - top) / 3f;
        final float[] y = {top + rowH / 2f, top + rowH * 1.5f, top + rowH * 2.5f};
        final String[] labels = {"睡眠", "吃奶", "尿布"}; // keep literal independent of locale
        text.setTextSize(12 * density);
        text.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i < 3; i++) {
            text.setColor(textColor);
            canvas.drawText(labels[i], 0, y[i] + 4 * density, text);
        }
        paint.setColor(gridColor);
        for (int i = 0; i <= 6; i++) {
            float x = left + chartW * i / 6f;
            canvas.drawRect(x, top, x + 1, bottom, paint);
            text.setTextAlign(Paint.Align.CENTER);
            text.setColor(textColor);
            text.setTextSize(10.5f * density);
            canvas.drawText(String.format("%02d:00", i * 4), x, h - 4 * density, text);
        }
        final long start = data.dayStart;
        final long span = Math.max(1L, data.dayEnd - start);
        for (TrendData.DailySleepEvent s : data.sleeps) {
            float x1 = left + chartW * (s.from - start) / span;
            float x2 = left + chartW * (s.to - start) / span;
            float barH = Math.min(18 * density, rowH * 0.5f);
            paint.setColor(sleepColor);
            paint.setAlpha(s.ongoing ? 120 : 235);
            rect.set(x1, y[0] - barH / 2f, Math.max(x1 + 2.5f * density, x2), y[0] + barH / 2f);
            canvas.drawRoundRect(rect, 3 * density, 3 * density, paint);
            paint.setAlpha(255);
        }
        for (TimelineItem item : data.items) {
            float x = left + chartW * (item.sortAt - start) / span;
            paint.setColor(item.type == TimelineItem.TYPE_FEEDING ? feedColor : urineColor);
            float r = 4.5f * density;
            canvas.drawCircle(x, y[item.type == TimelineItem.TYPE_FEEDING ? 1 : 2], r, paint);
            if (item.type == TimelineItem.TYPE_DIAPER && item.diaper != null
                    && item.diaper.hasStool) {
                paint.setColor(stoolColor);
                canvas.drawCircle(x + 6 * density, y[2], 2.5f * density, paint);
            }
        }
        if (data.sleeps.isEmpty() && data.items.isEmpty()) {
            text.setColor(textColor);
            text.setTextSize(14 * density);
            text.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(getContext().getString(R.string.trend_day_chart_empty),
                    w / 2f, top + (bottom - top) / 2f, text);
        }
    }
}
