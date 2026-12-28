package com.babycare.app.ui;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.TimePicker;

import com.babycare.app.domain.TimeUtils;

import java.util.Calendar;

/** Keeps a date button, a time button and one epoch-millisecond value in sync. */
public final class DateTimeBinding {
    private final Activity activity;
    private final Button dateButton;
    private final Button timeButton;
    private long value;

    public DateTimeBinding(Activity activity, Button dateButton, Button timeButton, long initial) {
        this.activity = activity;
        this.dateButton = dateButton;
        this.timeButton = timeButton;
        this.value = initial;
        refresh();
        dateButton.setOnClickListener(v -> pickDate());
        timeButton.setOnClickListener(v -> pickTime());
    }

    public long get() {
        return value;
    }

    public void set(long newValue) {
        value = TimeUtils.minuteFloor(newValue);
        refresh();
    }

    private void refresh() {
        dateButton.setText(TimeUtils.monthDay(value));
        timeButton.setText(TimeUtils.time(value));
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(value);
        DatePickerDialog dialog = new DatePickerDialog(activity,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        Calendar next = Calendar.getInstance();
                        next.setTimeInMillis(value);
                        next.set(Calendar.YEAR, year);
                        next.set(Calendar.MONTH, month);
                        next.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                        value = next.getTimeInMillis();
                        refresh();
                    }
                },
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void pickTime() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(value);
        TimePickerDialog dialog = new TimePickerDialog(activity,
                new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                        Calendar next = Calendar.getInstance();
                        next.setTimeInMillis(value);
                        next.set(Calendar.HOUR_OF_DAY, hourOfDay);
                        next.set(Calendar.MINUTE, minute);
                        next.set(Calendar.SECOND, 0);
                        next.set(Calendar.MILLISECOND, 0);
                        value = next.getTimeInMillis();
                        refresh();
                    }
                },
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true);
        dialog.show();
    }
}

