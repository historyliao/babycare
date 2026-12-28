package com.babycare.app.ui;

import android.content.Context;
import android.util.TypedValue;

import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;

public final class ThemeManager {
    private ThemeManager() {}

    public static boolean isNight(Context context) {
        return AppPrefs.isNight(context);
    }

    public static int activityTheme(Context context) {
        return isNight(context) ? R.style.AppTheme_Night : R.style.AppTheme;
    }

    public static int dialogTheme(Context context) {
        return isNight(context) ? R.style.AppTheme_Night_Dialog : R.style.AppTheme_Dialog;
    }

    public static int color(Context context, int attr) {
        TypedValue value = new TypedValue();
        if (!context.getTheme().resolveAttribute(attr, value, true)) {
            return 0xff000000;
        }
        return value.data;
    }
}

