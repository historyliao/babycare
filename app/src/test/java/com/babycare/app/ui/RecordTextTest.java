package com.babycare.app.ui;

import com.babycare.app.domain.TimeUtils;
import com.babycare.app.domain.StoolColors;
import com.babycare.app.model.DiaperRecord;
import com.babycare.app.model.FeedingRecord;
import com.babycare.app.model.SleepRecord;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class RecordTextTest {
    private TimeZone previous;

    @Before
    public void setUp() {
        previous = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
    }

    @After
    public void tearDown() {
        TimeZone.setDefault(previous);
    }

    private static long at(int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, day, hour, minute, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void feedingTextNeverImplicitlyTreatsMissingAmountAsZero() {
        FeedingRecord f = new FeedingRecord();
        f.method = FeedingRecord.METHOD_BOTTLE;
        assertEquals("吃奶 · 瓶喂 · 奶量未记录", RecordText.feedingTitle(f));
        f.method = FeedingRecord.METHOD_DIRECT;
        f.amountMl = 30;
        f.durationMin = 15;
        assertEquals("吃奶 · 亲喂 · 30 ml", RecordText.feedingTitle(f));
        assertEquals("时长 15 分钟", RecordText.feedingSubtitle(f));
    }

    @Test
    public void diaperTextDistinguishesMissingLevelFromZero() {
        DiaperRecord d = new DiaperRecord();
        d.hasUrine = true;
        d.hasStool = true;
        d.urineLevel = 1;
        assertEquals("小便 少 · 大便 量未记录 · 颜色未记录", RecordText.diaperText(d));
        d.hasUrine = false;
        assertEquals("大便 量未记录 · 颜色未记录", RecordText.diaperText(d));
        d.stoolLevel = 3;
        d.stoolColor = StoolColors.YELLOW;
        assertEquals("大便 多 · 黄色", RecordText.diaperText(d));
    }

    @Test
    public void stoolColourCountsHaveCompactAndDetailedForms() {
        int[] counts = new int[StoolColors.count() + 1];
        counts[0] = 1;
        counts[StoolColors.indexOf(StoolColors.YELLOW)] = 2;
        counts[StoolColors.indexOf(StoolColors.PALE)] = 1;
        assertEquals("黄 2 · 灰白 1 · 未记录 1", RecordText.shortStoolColors(counts));
        assertEquals("黄色 2 · 灰白色 1 · 未记录 1", RecordText.stoolColorDetail(counts));
        assertEquals("未记录 1", RecordText.stoolColorDetail(new int[]{1, 0, 0, 0, 0, 0, 0, 0}));
    }

    @Test
    public void sleepTextExplainsClippedCrossMidnightRanges() {
        SleepRecord s = new SleepRecord();
        s.startAt = at(27, 22, 0);
        s.endAt = at(28, 7, 0);
        long dayStart = TimeUtils.startOfDay(at(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        assertEquals("睡眠 7 小时", RecordText.sleepTitle(s, dayStart, s.endAt));
        assertEquals("00:00–07:00 · 从 12月27日 22:00 入睡",
                RecordText.sleepSubtitle(s, dayStart, s.endAt, false, dayEnd));
    }

    @Test
    public void sleepTextLabelsOutgoingAndOngoingOverlap() {
        SleepRecord s = new SleepRecord();
        s.startAt = at(28, 22, 0);
        s.endAt = at(29, 7, 0);
        long dayStart = TimeUtils.startOfDay(at(28, 0, 0));
        long dayEnd = TimeUtils.nextDay(dayStart);
        assertEquals("22:00–24:00 · 至 12月29日 07:00 醒",
                RecordText.sleepSubtitle(s, s.startAt, dayEnd, false, dayEnd));

        SleepRecord active = new SleepRecord();
        active.startAt = at(28, 22, 0);
        long now = at(29, 1, 30);
        long activeDayStart = TimeUtils.startOfDay(now);
        long activeDayEnd = TimeUtils.nextDay(activeDayStart);
        assertEquals("00:00–01:30 · 进行中 · 从 12月28日 22:00 入睡",
                RecordText.sleepSubtitle(active, activeDayStart, now, true, activeDayEnd));
        assertEquals("正在睡 · 已计入 1 小时 30 分",
                RecordText.sleepTitle(active, activeDayStart, now));
    }

    @Test
    public void subMinuteSleepDoesNotLookLikeAZeroLengthRange() {
        SleepRecord s = new SleepRecord();
        s.startAt = at(28, 15, 16);
        s.endAt = s.startAt + 20_000L;
        long dayStart = TimeUtils.startOfDay(s.startAt);
        long dayEnd = TimeUtils.nextDay(dayStart);
        assertEquals("15:16 开始 · 持续不足 1 分钟",
                RecordText.sleepSubtitle(s, s.startAt, s.endAt, false, dayEnd));
        s.endAt = null;
        long now = s.startAt + 20_000L;
        assertEquals("15:16 开始 · 进行中",
                RecordText.sleepSubtitle(s, s.startAt, now, true, dayEnd));
    }
}
