package com.babycare.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.babycare.app.R;
import com.babycare.app.domain.GrowthUnits;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.model.GrowthRecord;

import java.util.ArrayList;
import java.util.List;

/** Newest-first measurement rows, sharing the warm card language of the care timeline. */
public final class GrowthAdapter extends BaseAdapter {
    public interface OnItemClick {
        void onItem(GrowthRecord record);
    }

    private final LayoutInflater inflater;
    private final OnItemClick click;
    private final List<GrowthRecord> items = new ArrayList<>();

    public GrowthAdapter(Context context, OnItemClick click) {
        this.inflater = LayoutInflater.from(context);
        this.click = click;
    }

    public void setData(List<GrowthRecord> data) {
        items.clear();
        if (data != null) items.addAll(data);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public GrowthRecord getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Holder h;
        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_growth, parent, false);
            h = new Holder(convertView);
            convertView.setTag(h);
        } else {
            h = (Holder) convertView.getTag();
        }
        final GrowthRecord g = getItem(position);
        h.date.setText(TimeUtils.monthDay(g.measuredAt));
        h.time.setText(TimeUtils.time(g.measuredAt));
        if (g.heightMm == null) {
            h.height.setVisibility(View.GONE);
        } else {
            h.height.setVisibility(View.VISIBLE);
            h.height.setText("身高 " + GrowthUnits.heightText(g.heightMm));
        }
        if (g.weightG == null) {
            h.weight.setVisibility(View.GONE);
        } else {
            h.weight.setVisibility(View.VISIBLE);
            h.weight.setText("体重 " + GrowthUnits.weightText(g.weightG));
        }
        String summary = GrowthUnits.summary(g);
        convertView.setContentDescription(summary + "，" + h.date.getText() + " " + h.time.getText());
        h.root.setOnClickListener(v -> click.onItem(g));
        return convertView;
    }

    private static final class Holder {
        final View root;
        final TextView date;
        final TextView time;
        final TextView height;
        final TextView weight;

        Holder(View root) {
            this.root = root;
            date = (TextView) root.findViewById(R.id.growthDate);
            time = (TextView) root.findViewById(R.id.growthTime);
            height = (TextView) root.findViewById(R.id.growthHeight);
            weight = (TextView) root.findViewById(R.id.growthWeight);
        }
    }
}

