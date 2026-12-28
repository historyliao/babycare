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
        assertEquals(4250, (int) GrowthUnits.parseWeightG("8.5"));
        assertEquals(4000, (int) GrowthUnits.parseWeightG("8"));
        assertEquals(4275, (int) GrowthUnits.parseWeightG("8.55"));
        assertEquals(4050, (int) GrowthUnits.parseWeightG("8,1"));
        assertEquals(525, (int) GrowthUnits.parseHeightMm("52.50"));
        assertEquals(525, (int) GrowthUnits.parseHeightMm(" 52,5 "));
        assertNull(GrowthUnits.parseHeightMm("  "));
        assertNull(GrowthUnits.parseWeightG(null));
    }

    @Test
    public void acceptsInclusiveRangeBoundaries() {
        assertEquals(200, (int) GrowthUnits.parseHeightMm("20"));
        assertEquals(3000, (int) GrowthUnits.parseHeightMm("300"));
        assertEquals(100, (int) GrowthUnits.parseWeightG("0.2"));
        assertEquals(500000, (int) GrowthUnits.parseWeightG("1000"));
    }

    @Test
    public void rejectsTooManyDecimalsAndOutOfRangeValues() {
        expectInvalidHeight("52.55");
        expectInvalidHeight("abc");
        expectInvalidHeight("19.9");
        expectInvalidHeight("300.1");
        expectInvalidHeight("-1");
        expectInvalidWeight("8.555");
        expectInvalidWeight("0.19");
        expectInvalidWeight("1000.01");
        expectInvalidWeight("8 斤");
    }

    @Test
    public void formatsWithoutFakePrecisionAndBuildsAReadableSummary() {
        assertEquals("52.5 cm", GrowthUnits.heightText(525));
        assertEquals("52 cm", GrowthUnits.heightText(520));
        assertEquals("8.5 斤", GrowthUnits.weightText(4250));
        assertEquals("0.2 斤", GrowthUnits.weightText(100));
        assertEquals("8.55 斤", GrowthUnits.weightText(4275));
        assertEquals("1.22 斤", GrowthUnits.weightText(612));
        assertEquals("52.5", GrowthUnits.heightInput(525));
        assertEquals("8.5", GrowthUnits.weightInput(4250));

        GrowthRecord both = new GrowthRecord();
        both.heightMm = 525;
        both.weightG = 4250;
        assertEquals("身高 52.5 cm · 体重 8.5 斤", GrowthUnits.summary(both));
        both.weightG = null;
        assertEquals("身高 52.5 cm", GrowthUnits.summary(both));
        both.heightMm = null;
        both.weightG = 100;
        assertEquals("体重 0.2 斤", GrowthUnits.summary(both));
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
