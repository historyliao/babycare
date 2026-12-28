package com.babycare.app.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class StoolColorsTest {
    @Test
    public void codesRoundTripAndUnknownColoursAreRejected() {
        assertEquals(7, StoolColors.count());
        for (int i = 1; i <= StoolColors.count(); i++) {
            String code = StoolColors.codeAt(i);
            assertEquals(i, StoolColors.indexOf(code));
            assertTrue(StoolColors.isValid(code));
            assertEquals(StoolColors.labelAt(i), StoolColors.label(code));
        }
        assertFalse(StoolColors.isValid("purple"));
        assertTrue(StoolColors.isValid(null));
        assertNull(StoolColors.codeAt(0));
        assertNull(StoolColors.codeAt(StoolColors.count() + 1));
        assertEquals("未记录", StoolColors.labelAt(0));
        assertEquals("未记", StoolColors.shortLabelAt(0));
        assertEquals("灰白色", StoolColors.labelAt(StoolColors.indexOf(StoolColors.PALE)));
    }
}

