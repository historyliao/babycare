package com.babycare.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.TimelineItem;

/** Binds one existing item_record view; shared by the two list screens. */
public final class RecordViews {
    private RecordViews() {}

    public static void bind(Context context, View root, TimelineItem item, long dayEnd) {
        ((TextView) root.findViewById(R.id.recordTime)).setText(TimeUtils.time(item.displayStart));
        root.setBackgroundTintList(ColorStateList.valueOf(ThemeManager.color(context,
                item.ongoing ? R.attr.accentSoft : R.attr.cardBg)));
        root.findViewById(R.id.recordMarker).setBackgroundTintList(ColorStateList.valueOf(
                ThemeManager.color(context, RecordText.accentAttr(item))));
        String title = RecordText.title(item);
        String subtitle = RecordText.subtitle(item, dayEnd);
        ((TextView) root.findViewById(R.id.recordTitle)).setText(title);
        TextView sub = (TextView) root.findViewById(R.id.recordSubtitle);
        if (subtitle.isEmpty()) {
            sub.setVisibility(View.GONE);
        } else {
            sub.setVisibility(View.VISIBLE);
            sub.setText(subtitle);
        }
        root.setContentDescription(title + "，" + subtitle);
    }
}
