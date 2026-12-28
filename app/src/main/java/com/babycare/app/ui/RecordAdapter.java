package com.babycare.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import com.babycare.app.R;
import com.babycare.app.domain.TimelineItem;

import java.util.ArrayList;
import java.util.List;

public final class RecordAdapter extends BaseAdapter {
    public interface OnItemClick {
        void onItem(TimelineItem item);
    }

    private final Context context;
    private final LayoutInflater inflater;
    private final OnItemClick click;
    private final List<TimelineItem> items = new ArrayList<>();
    private long dayEnd;

    public RecordAdapter(Context context, OnItemClick click) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
        this.click = click;
    }

    public void setData(List<TimelineItem> data, long dayEnd) {
        items.clear();
        items.addAll(data);
        this.dayEnd = dayEnd;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public TimelineItem getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id * 4L + items.get(position).type;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_record, parent, false);
            h = new Holder(convertView);
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }
        final TimelineItem item = getItem(position);
        RecordViews.bind(context, convertView, item, dayEnd);
        h.root.setOnClickListener(v -> click.onItem(item));
        return convertView;
    }

    private static final class Holder {
        final View root;

        Holder(View root) {
            this.root = root;
        }
    }
}
