package com.shadowHunterRolesPlugin.core.util;

import org.junit.Test;

import static org.junit.Assert.*;

/** 校验 {@link TextUtil.Style} 的 0 到 35 编号表、越界回退与动画维度完整性。 */
public class TextStyleTest {

    @Test
    public void numberedTableHas36Entries() {
        assertEquals(36, TextUtil.Style.numberedCount());
    }

    @Test
    public void datapackNumberRoundTrips() {
        for (int n = 0; n < 36; n++) {
            TextUtil.Style style = TextUtil.Style.byDatapackNumber(n);
            assertNotNull("style " + n + " 不应为 null", style);
        }
    }

    @Test
    public void datapackNumberOutOfRangeFallsBackToDefault() {
        assertEquals(TextUtil.Style.POP_SCALE, TextUtil.Style.byDatapackNumber(-1));
        assertEquals(TextUtil.Style.POP_SCALE, TextUtil.Style.byDatapackNumber(36));
        assertEquals(TextUtil.Style.POP_SCALE, TextUtil.Style.byDatapackNumber(Integer.MAX_VALUE));
        assertEquals(TextUtil.Style.POP_SCALE, TextUtil.Style.byDatapackNumber(Integer.MIN_VALUE));
    }

    @Test
    public void everyStyleHasNonNullInAndOut() {
        for (TextUtil.Style style : TextUtil.Style.values()) {
            assertNotNull(style.name() + " 缺 in", style.in());
            assertNotNull(style.name() + " 缺 out", style.out());
        }
    }

    @Test
    public void defaultStyleIsPopScale() {
        assertEquals(TextUtil.Style.POP_SCALE, TextUtil.Style.byDatapackNumber(0));
    }

    @Test
    public void centerStaggeredFamilyIsCoherent() {
        assertTrue(TextUtil.Style.CENTER_IN_CENTER_OUT.centerStaggered());
        assertTrue(TextUtil.Style.CENTER_FADE_IN_CENTER_OUT.centerStaggered());
        assertTrue(TextUtil.Style.CENTER_FADE_IN_CENTER_FADE_OUT.centerStaggered());
        assertFalse(TextUtil.Style.POP_SCALE.centerStaggered());
        assertFalse(TextUtil.Style.DROP_DOWN_IN.centerStaggered());
    }

    @Test
    public void randomStaggeredFamilyIsCoherent() {
        assertTrue(TextUtil.Style.RANDOM_SCALE_IN.randomStaggered());
        assertTrue(TextUtil.Style.RANDOM_FADE_IN_RANDOM_OUT.randomStaggered());
        assertFalse(TextUtil.Style.POP_SCALE.randomStaggered());
        assertFalse(TextUtil.Style.CENTER_IN_CENTER_OUT.randomStaggered());
    }
}
