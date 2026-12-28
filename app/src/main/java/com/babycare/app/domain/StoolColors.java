package com.babycare.app.domain;

/** Stable codes and labels for the optional stool-colour field. */
public final class StoolColors {
    public static final String YELLOW = "yellow";
    public static final String GREEN = "green";
    public static final String BROWN = "brown";
    public static final String BLACK = "black";
    public static final String RED = "red";
    public static final String PALE = "pale";
    public static final String OTHER = "other";

    private static final String[] CODES = {YELLOW, GREEN, BROWN, BLACK, RED, PALE, OTHER};
    private static final String[] LABELS = {"黄色", "绿色", "棕色", "黑色", "红色", "灰白色", "其他"};
    private static final String[] SHORT_LABELS = {"黄", "绿", "棕", "黑", "红", "灰白", "其他"};

    private StoolColors() {}

    public static int count() {
        return CODES.length;
    }

    /**
     * Index used by count arrays: 0 is unrecorded/invalid, 1..count() are known colours.
     */
    public static int indexOf(String code) {
        for (int i = 0; i < CODES.length; i++) {
            if (CODES[i].equals(code)) return i + 1;
        }
        return 0;
    }

    public static String codeAt(int index) {
        return index >= 1 && index <= CODES.length ? CODES[index - 1] : null;
    }

    public static boolean isValid(String code) {
        return code == null || indexOf(code) > 0;
    }

    public static String label(String code) {
        return labelAt(indexOf(code));
    }

    public static String labelAt(int index) {
        return index >= 1 && index <= LABELS.length ? LABELS[index - 1] : "未记录";
    }

    public static String shortLabelAt(int index) {
        return index >= 1 && index <= SHORT_LABELS.length ? SHORT_LABELS[index - 1] : "未记录";
    }
}
