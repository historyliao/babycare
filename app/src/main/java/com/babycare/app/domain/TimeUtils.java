package com.babycare.app.domain;

import java.util.Calendar;
import java.util.Locale;

/** Calendar helpers using the device time zone and APIs available on Android 5.1. */
public final class TimeUtils {
    public static final long MINUTE_MS = 60_000L;
    private static final String[] WEEKDAYS = {"日", "一", "二", "三", "四", "五", "六"};

    private TimeUtils() {}

    private static Calendar calendar(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c;
    }

    public static long startOfDay(long millis) {
        Calendar c = calendar(millis);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static long addDays(long dayStart, int days) {
        Calendar c = calendar(dayStart);
        c.add(Calendar.DAY_OF_MONTH, days);
        return c.getTimeInMillis();
    }

    public static long nextDay(long dayStart) {
        return addDays(dayStart, 1);
    }

    public static long addMonths(long time, int months) {
        Calendar c = calendar(time);
        c.add(Calendar.MONTH, months);
        return c.getTimeInMillis();
    }

    public static int year(long millis) {
        return calendar(millis).get(Calendar.YEAR);
    }

    public static String yearMonth(long millis) {
        Calendar c = calendar(millis);
        return c.get(Calendar.YEAR) + " 年 " + (c.get(Calendar.MONTH) + 1) + " 月";
    }

    public static long atTime(long dayStart, int hour, int minute) {
        Calendar c = calendar(dayStart);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static boolean isSameDay(long a, long b) {
        return startOfDay(a) == startOfDay(b);
    }

    public static String monthDay(long millis) {
        Calendar c = calendar(millis);
        return (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日";
    }

    public static String monthDayWithWeekday(long millis) {
        Calendar c = calendar(millis);
        int dow = c.get(Calendar.DAY_OF_WEEK) - 1;
        return monthDay(millis) + " 周" + WEEKDAYS[dow];
    }

    public static String time(long millis) {
        Calendar c = calendar(millis);
        return String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    public static String duration(long millis) {
        if (millis <= 0) return "0 分钟";
        long minutes = millis / MINUTE_MS;
        if (minutes == 0) return "不足 1 分钟";
        long hours = minutes / 60;
        long rest = minutes % 60;
        if (hours == 0) return rest + " 分钟";
        if (rest == 0) return hours + " 小时";
        return hours + " 小时 " + rest + " 分";
    }

    public static String compactDuration(long millis) {
        long minutes = Math.max(0, millis / MINUTE_MS);
        if (millis > 0 && minutes == 0) return "不足1分";
        long hours = minutes / 60;
        long rest = minutes % 60;
        if (hours == 0) return rest + "分";
        if (rest == 0) return hours + "小时";
        return hours + "小时" + rest + "分";
    }

    /** Factual elapsed time: "刚刚", "5 分钟前", "2 小时 15 分前", "3 天 2 小时前". */
    public static String relativeAgo(long past, long now) {
        long diff = Math.max(0, now - past);
        long minutes = diff / MINUTE_MS;
        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + " 分钟前";
        long hours = minutes / 60;
        if (hours < 24) {
            long rest = minutes % 60;
            return rest == 0 ? hours + " 小时前" : hours + " 小时 " + rest + " 分前";
        }
        long days = hours / 24;
        long restHours = hours % 24;
        return restHours == 0 ? days + " 天前" : days + " 天 " + restHours + " 小时前";
    }

    public static long minuteFloor(long millis) {
        return millis - (millis % MINUTE_MS);
    }
}
