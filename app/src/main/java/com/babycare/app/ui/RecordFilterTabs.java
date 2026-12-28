package com.babycare.app.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.Button;

import com.babycare.app.R;
import com.babycare.app.domain.RecordFilter;

/** Four equal-width filter columns with a filled state for the active filter. */
public final class RecordFilterTabs {
    public interface Listener {
        void onFilterChanged(RecordFilter filter);
    }

    private final Activity activity;
    private final Button[] buttons = new Button[RecordFilter.values().length];
    private final RecordFilter[] filters = RecordFilter.values();
    private final String[] baseLabels = new String[RecordFilter.values().length];
    private final Listener listener;
    private RecordFilter selected;
    private int[] counts;

    public RecordFilterTabs(Activity activity, View root, RecordFilter initial, Listener listener) {
        this.activity = activity;
        this.listener = listener;
        this.selected = initial == null ? RecordFilter.ALL : initial;
        int[] ids = {R.id.filterAll, R.id.filterFeeding, R.id.filterDiaper, R.id.filterSleep};
        for (int i = 0; i < buttons.length; i++) {
            final RecordFilter filter = filters[i];
            Button button = (Button) root.findViewById(ids[i]);
            buttons[i] = button;
            baseLabels[i] = String.valueOf(button.getText());
            button.setOnClickListener(v -> choose(filter));
        }
        applySelection();
    }

    /** Counts are indexed by {@link RecordFilter#ordinal()}. */
    public void setCounts(int[] newCounts) {
        if (newCounts == null || newCounts.length < RecordFilter.values().length) return;
        counts = newCounts.clone();
        applySelection();
    }

    private void choose(RecordFilter filter) {
        if (filter == selected) return;
        selected = filter;
        applySelection();
        listener.onFilterChanged(selected);
    }

    private void applySelection() {
        int normalBg = ThemeManager.color(activity, R.attr.chipBg);
        int normalText = ThemeManager.color(activity, R.attr.buttonText);
        int selectedBg = ThemeManager.color(activity, R.attr.brand);
        int selectedText = ThemeManager.color(activity, R.attr.onBrand);
        for (int i = 0; i < buttons.length; i++) {
            boolean active = filters[i] == selected;
            Button button = buttons[i];
            button.setSelected(active);
            button.setBackgroundTintList(ColorStateList.valueOf(active ? selectedBg : normalBg));
            button.setTextColor(active ? selectedText : normalText);
            String label = counts == null ? baseLabels[i]
                    : activity.getString(R.string.filter_with_count, baseLabels[i], counts[i]);
            button.setText(label);
            button.setContentDescription(activity.getString(active
                    ? R.string.filter_description_selected : R.string.filter_description, label));
        }
    }
}
