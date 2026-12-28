package com.babycare.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import com.babycare.app.domain.StoolColors;

/** Fixed swatch colours for the optional stool-colour control. */
final class StoolColorUi {
    private StoolColorUi() {}

    static Drawable swatch(Context context, String code) {
        if (code == null) return null;
        GradientDrawable swatch = new GradientDrawable();
        swatch.setShape(GradientDrawable.OVAL);
        swatch.setColor(color(code));
        swatch.setStroke(Math.max(1, Math.round(context.getResources().getDisplayMetrics().density)),
                Color.parseColor("#9A8D7D"));
        int size = Math.round(13 * context.getResources().getDisplayMetrics().density);
        swatch.setBounds(0, 0, size, size);
        return swatch;
    }

    static String label(String code) {
        return StoolColors.label(code);
    }

    private static int color(String code) {
        if (StoolColors.YELLOW.equals(code)) return Color.parseColor("#D8AF39");
        if (StoolColors.GREEN.equals(code)) return Color.parseColor("#5C8E57");
        if (StoolColors.BROWN.equals(code)) return Color.parseColor("#8B5E3C");
        if (StoolColors.BLACK.equals(code)) return Color.parseColor("#3C3530");
        if (StoolColors.RED.equals(code)) return Color.parseColor("#BE554B");
        if (StoolColors.PALE.equals(code)) return Color.parseColor("#CFC7B3");
        return Color.parseColor("#7C6AA8");
    }
}
