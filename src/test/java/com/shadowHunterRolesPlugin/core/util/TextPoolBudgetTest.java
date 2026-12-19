package com.shadowHunterRolesPlugin.core.util;

import org.junit.Test;

import static org.junit.Assert.*;

/** 校验悬浮文本池的并发上限与节流间隔常量契约。 */
public class TextPoolBudgetTest {

    /** 并发上限为 5 条。 */
    @Test
    public void concurrentSegmentCapIsFive() {
        assertEquals("同时最多 5 段", 5, TextUtil.Pool.MAX_SEGMENTS);
        assertEquals("对外读口应与池常量一致",
                TextUtil.Pool.MAX_SEGMENTS, TextUtil.maxConcurrentSegments());
    }

    /** 全局最小发送间隔短于 12 刻。 */
    @Test
    public void globalGapIsShorterThanLegacyTwelve() {
        assertTrue("全局最小间隔应小于旧的 12 刻",
                TextUtil.Pool.MIN_GAP_TICKS < 12);
        assertTrue("但必须 > 0（否则退化为每刻无限刷）",
                TextUtil.Pool.MIN_GAP_TICKS > 0);
    }

    /** 连排句间隔短于 6 刻。 */
    @Test
    public void sequenceGapIsShorterThanLegacySix() {
        assertTrue("连排句间隔应小于旧的 6 刻",
                TextUtil.SEQUENCE_GAP_TICKS < 6);
        assertTrue("但必须 > 0", TextUtil.SEQUENCE_GAP_TICKS > 0);
    }

    /** 三层节流闸门常量均已启用。 */
    @Test
    public void allThreeGatesRemainInPlace() {
        assertTrue("段数闸门 > 0", TextUtil.Pool.MAX_SEGMENTS > 0);
        assertTrue("单段字数闸门 > 0", TextUtil.Pool.MAX_CHARS_PER_SEGMENT > 0);
        assertEquals("单段字数应与生成器口径一致",
                TextUtil.MAX_CHARS, TextUtil.Pool.MAX_CHARS_PER_SEGMENT);
        assertTrue("全局间隔闸门 > 0", TextUtil.Pool.MIN_GAP_TICKS > 0);
    }

    /** 并发上限足以容纳一次完整连排。 */
    @Test
    public void capAllowsASequenceToBeVisible() {
        assertTrue("段数上限应 ≥ 3（一次连排至少能看到几句）",
                TextUtil.Pool.MAX_SEGMENTS >= 3);
    }
}
