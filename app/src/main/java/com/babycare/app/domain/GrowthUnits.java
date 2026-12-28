package com.babycare.app.domain;

import com.babycare.app.model.GrowthRecord;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Height is stored in millimetres and weight in grams to keep decimals exact. */
public final class GrowthUnits {
    public static final int MIN_HEIGHT_MM = 200;
    public static final int MAX_HEIGHT_MM = 3000;
    public static final int MIN_WEIGHT_G = 100;
    public static final int MAX_WEIGHT_G = 500000;
    public static final int GRAMS_PER_JIN = 500;
    public static final String HEIGHT_RANGE_ERROR = "身高请输入 20–300 cm，最多 1 位小数。";
    public static final String WEIGHT_RANGE_ERROR = "体重请输入 0.2–1000 斤，最多 2 位小数。";
    private static final Pattern DECIMAL = Pattern.compile("\\d+(\\.\\d+)?");

    private GrowthUnits() {}

    /** Returns null for an empty field. Throws IllegalArgumentException for invalid text. */
    public static Integer parseHeightMm(String input) {
        return parse(input, 1, 1, MIN_HEIGHT_MM, MAX_HEIGHT_MM, HEIGHT_RANGE_ERROR);
    }

    /** Input is in jin; returns grams for storage. Null means the field was left empty. */
    public static Integer parseWeightG(String input) {
        if (input == null) return null;
        String text = input.trim().replace(',', '.');
        if (text.isEmpty()) return null;
        if (!DECIMAL.matcher(text).matches()) throw new IllegalArgumentException(WEIGHT_RANGE_ERROR);
        try {
            BigDecimal jin = new BigDecimal(text);
            if (jin.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException(WEIGHT_RANGE_ERROR);
            }
            int grams = jin.multiply(BigDecimal.valueOf(GRAMS_PER_JIN))
                    .stripTrailingZeros().intValueExact();
            if (grams < MIN_WEIGHT_G || grams > MAX_WEIGHT_G) {
                throw new IllegalArgumentException(WEIGHT_RANGE_ERROR);
            }
            return grams;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(WEIGHT_RANGE_ERROR);
        }
    }

    private static Integer parse(String input, int maxScale, int scaleShift,
                                 int min, int max, String error) {
        if (input == null) return null;
        String text = input.trim().replace(',', '.');
        if (text.isEmpty()) return null;
        if (!DECIMAL.matcher(text).matches()) throw new IllegalArgumentException(error);
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.stripTrailingZeros().scale() > maxScale) {
                throw new IllegalArgumentException(error);
            }
            int stored = value.movePointRight(scaleShift).stripTrailingZeros()
                    .intValueExact();
            if (stored < min || stored > max) throw new IllegalArgumentException(error);
            return stored;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(error);
        }
    }

    public static String heightText(Integer heightMm) {
        if (heightMm == null) return "";
        return decimal(heightMm, 1) + " cm";
    }

    public static String weightText(Integer weightG) {
        if (weightG == null) return "";
        return jinText(weightG) + " 斤";
    }

    public static String heightInput(Integer heightMm) {
        return heightMm == null ? "" : decimal(heightMm, 1);
    }

    public static String weightInput(Integer weightG) {
        return weightG == null ? "" : jinText(weightG);
    }

    /** Stored grams shown in jin, rounded only when an older imported value is not a 0.01-jin step. */
    private static String jinText(int weightG) {
        return BigDecimal.valueOf(weightG)
                .divide(BigDecimal.valueOf(GRAMS_PER_JIN), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    private static String decimal(int stored, int scaleShift) {
        return BigDecimal.valueOf(stored).movePointLeft(scaleShift)
                .stripTrailingZeros().toPlainString();
    }

    /** e.g. "身高 52.5 cm · 体重 8.5 斤" or just the one recorded value. */
    public static String summary(GrowthRecord record) {
        List<String> parts = new ArrayList<>();
        if (record.heightMm != null) parts.add("身高 " + heightText(record.heightMm));
        if (record.weightG != null) parts.add("体重 " + weightText(record.weightG));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) b.append(" · ");
            b.append(parts.get(i));
        }
        return b.toString();
    }
}
