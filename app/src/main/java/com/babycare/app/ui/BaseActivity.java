package com.babycare.app.ui;

import android.app.Activity;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Toast;

/** Applies the saved day/night theme before the window is created. */
public abstract class BaseActivity extends Activity {
    private boolean appliedNight;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        appliedNight = ThemeManager.isNight(this);
        setTheme(appliedNight ? com.babycare.app.R.style.AppTheme_Night
                : com.babycare.app.R.style.AppTheme);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (appliedNight != ThemeManager.isNight(this)) {
            recreate();
        }
    }

    protected int color(int attr) {
        return ThemeManager.color(this, attr);
    }

    protected int dp(float value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    protected void setVisible(View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    protected boolean alive() {
        return !isFinishing() && !isDestroyed();
    }
}

