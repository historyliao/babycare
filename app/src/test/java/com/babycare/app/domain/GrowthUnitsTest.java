package com.babycare.app.domain;

import com.babycare.app.model.GrowthRecord;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

public class GrowthUnitsTest {
    @Test
    public void parsesExactCentimetresAndGrams() {
        assertEquals(525, (int) GrowthUnits.parseHeightMm("52.5"));
        assertEquals(520, (int) GrowthUnits.parseHeightMm("52"));
        assertEquals(4250, (int) GrowthUnits.parseWeightG("4.25"));
        assertEquals(4000, (int) GrowthUnits.parseWeightG("4"));
        assertEquals(525, (int) GrowthUnits.parseHeightMm("52.50"));
        assertEquals(525, (int) GrowthUnits.parseHeightMm(" 52,5 "));
        assertNull(GrowthUnits.parseHeightMm("  "));
        assertNull(GrowthUnits.parseWeightG(null));
    }

    @Test
    public void acceptsInclusiveRangeBoundaries() {
        assertEquals(200, (int) GrowthUnits.parseHeightMm("20"));
        assertEquals(3000, (int) GrowthUnits.parseHeightMm("300"));
        assertEquals(100, (int) GrowthUnits.parseWeightG("0.1"));
        assertEquals(500000, (int) GrowthUnits.parseWeightG("500"));
    }

    @Test
    public void rejectsTooManyDecimalsAndOutOfRangeValues() {
        expectInvalidHeight("52.55");
        expectInvalidHeight("abc");
        expectInvalidHeight("19.9");
        expectInvalidHeight("300.1");
        expectInvalidHeight("-1");
        expectInvalidWeight("4.255");
        expectInvalidWeight("0.09");
        expectInvalidWeight("500.01");
        expectInvalidWeight("4 kg");
    }

    @Test
    public void formatsWithoutFakePrecisionAndBuildsAReadableSummary() {
        assertEquals("52.5 cm", GrowthUnits.heightText(525));
        assertEquals("52 cm", GrowthUnits.heightText(520));
        assertEquals("4.25 kg", GrowthUnits.weightText(4250));
        assertEquals("0.1 kg", GrowthUnits.weightText(100));
        assertEquals("52.5", GrowthUnits.heightInput(525));
        assertEquals("4.25", GrowthUnits.weightInput(4250));

        GrowthRecord both = new GrowthRecord();
        both.heightMm = 525;
        both.weightG = 4250;
        assertEquals("身高 52.5 cm · 体重 4.25 kg", GrowthUnits.summary(both));
        both.weightG = null;
        assertEquals("身高 52.5 cm", GrowthUnits.summary(both));
        both.heightMm = null;
        both.weightG = 100;
        assertEquals("体重 0.1 kg", GrowthUnits.summary(both));
    }

    private static void expectInvalidHeight(String text) {
        try {
            GrowthUnits.parseHeightMm(text);
            fail("Expected invalid height: " + text);
        } catch (IllegalArgumentException expected) {
            assertEquals(GrowthUnits.HEIGHT_RANGE_ERROR, expected.getMessage());
        }
    }

    private static void expectInvalidWeight(String text) {
        try {
            GrowthUnits.parseWeightG(text);
            fail("Expected invalid weight: " + text);
        } catch (IllegalArgumentException expected) {
            assertEquals(GrowthUnits.WEIGHT_RANGE_ERROR, expected.getMessage());
        }
    }
}

