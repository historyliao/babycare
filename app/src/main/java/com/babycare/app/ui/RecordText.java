package com.babycare.app.ui;

import com.babycare.app.R;
import com.babycare.app.domain.StoolColors;
import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.TimelineItem;
import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import java.util.ArrayList;
import java.util.List;

/** Human-readable text shared by the timeline and the statistics detail list. */
public final class RecordText {
    private RecordText() {}

    public static int accentAttr(TimelineItem item) {
        if (item.type == TimelineItem.TYPE_FEEDING) return R.attr.feedAccent;
        if (item.type == TimelineItem.TYPE_DIAPER) return R.attr.urineAccent;
        return R.attr.sleepAccent;
    }

    public static String title(TimelineItem item) {
        if (item.type == TimelineItem.TYPE_FEEDING) return feedingTitle(item.feeding);
        if (item.type == TimelineItem.TYPE_DIAPER) return "尿布";
        return sleepTitle(item.sleep, item.displayStart, item.displayEnd);
    }

    public static String subtitle(TimelineItem item, long dayEnd) {
        if (item.type == TimelineItem.TYPE_FEEDING) return feedingSubtitle(item.feeding);
        if (item.type == TimelineItem.TYPE_DIAPER) return diaperText(item.diaper);
        return sleepSubtitle(item.sleep, item.displayStart, item.displayEnd, item.ongoing, dayEnd);
    }

    public static String feedingTitle(FeedingRecord f) {
        StringBuilder b = new StringBuilder("吃奶 · ");
        b.append(f.isDirect() ? "亲喂" : "瓶喂");
        if (f.amountMl != null) b.append(" · ").append(f.amountMl).append(" ml");
        else b.append(" · 奶量未记录");
        return b.toString();
    }

    public static String feedingSubtitle(FeedingRecord f) {
        if (f.durationMin == null) return "";
        return "时长 " + f.durationMin + " 分钟";
    }

    public static String diaperText(DiaperRecord d) {
        List<String> parts = new ArrayList<>();
        if (d.hasUrine) parts.add("小便 " + levelText(d.urineLevel));
        if (d.hasStool) {
            parts.add("大便 " + levelText(d.stoolLevel) + " · "
                    + (d.stoolColor == null ? "颜色未记录" : StoolColors.label(d.stoolColor)));
        }
        return join(" · ", parts);
    }

    /** Compact colour counts for the summary card; unrecorded colours are kept visible. */
    public static String shortStoolColors(int[] counts) {
        List<String> parts = new ArrayList<>();
        for (int i = 1; i < counts.length; i++) {
            if (counts[i] > 0) parts.add(StoolColors.shortLabelAt(i) + " " + counts[i]);
        }
        if (counts.length > 0 && counts[0] > 0) parts.add("未记录 " + counts[0]);
        return join(" · ", parts);
    }

    /** Full colour distribution for the statistics detail card. */
    public static String stoolColorDetail(int[] counts) {
        if (counts == null || counts.length == 0) return "";
        List<String> parts = new ArrayList<>();
        for (int i = 1; i < counts.length; i++) {
            if (counts[i] > 0) parts.add(StoolColors.labelAt(i) + " " + counts[i]);
        }
        if (counts[0] > 0) parts.add("未记录 " + counts[0]);
        return join(" · ", parts);
    }

    public static String levelText(Integer level) {
        if (level == null) return "量未记录";
        if (level == DiaperRecord.LEVEL_SMALL) return "少";
        if (level == DiaperRecord.LEVEL_MEDIUM) return "中";
        if (level == DiaperRecord.LEVEL_LARGE) return "多";
        return "量未记录";
    }

    public static String sleepTitle(SleepRecord s, long displayStart, long displayEnd) {
        String prefix = s.endAt == null ? "正在睡 · 已计入 " : "睡眠 ";
        return prefix + TimeUtils.duration(displayEnd - displayStart);
    }

    public static String sleepSubtitle(SleepRecord s, long displayStart, long displayEnd,
                                       boolean ongoing, long dayEnd) {
        StringBuilder b = new StringBuilder();
        long duration = displayEnd - displayStart;
        if (duration < TimeUtils.MINUTE_MS) {
            b.append(TimeUtils.time(displayStart)).append(" 开始");
            if (ongoing) b.append(" · 进行中");
            else b.append(" · 持续不足 1 分钟");
        } else {
            b.append(TimeUtils.time(displayStart)).append("–");
            if (displayEnd == dayEnd) b.append("24:00");
            else b.append(TimeUtils.time(displayEnd));
            if (ongoing) b.append(" · 进行中");
        }
        if (s.startAt < displayStart) {
            b.append(" · 从 ").append(TimeUtils.monthDay(s.startAt)).append(" ")
                    .append(TimeUtils.time(s.startAt)).append(" 入睡");
        }
        if (!ongoing && s.endAt != null && s.endAt > displayEnd) {
            b.append(" · 至 ").append(TimeUtils.monthDay(s.endAt)).append(" ")
                    .append(TimeUtils.time(s.endAt)).append(" 醒");
        }
        return b.toString();
    }

    public static String join(String delimiter, List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) b.append(delimiter);
            b.append(parts.get(i));
        }
        return b.toString();
    }
}
