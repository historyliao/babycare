package com.babycare.app.ui;

import android.view.View;

/** Shared touch-target behavior for prev/next paging controls. */
public final class NavGuard {
    private NavGuard() {}

    /** Disabled controls stay visibly faded and never move the date or period. */
    public static boolean applyEdgeState(View button, boolean hasTarget) {
        button.setEnabled(hasTarget);
        button.setAlpha(hasTarget ? 1f : 0.28f);
        button.setClickable(hasTarget);
        return hasTarget;
    }
}
