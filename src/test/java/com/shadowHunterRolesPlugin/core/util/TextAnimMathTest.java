package com.shadowHunterRolesPlugin.core.util;

import org.junit.Test;

import static org.junit.Assert.*;

/** 校验 {@link TextUtil.Anim} 的时间模型、插值曲线、变换分量与确定性纯函数。 */
public class TextAnimMathTest {

    // ===== 时间模型 =====

    @Test
    public void staggerTicksMatchesDatapackFormula() {
        assertEquals(3, TextUtil.Anim.staggerTicks(100));  
        assertEquals(6, TextUtil.Anim.staggerTicks(50));   
        assertEquals(2, TextUtil.Anim.staggerTicks(150));  
        assertEquals(1, TextUtil.Anim.staggerTicks(300));  
    }

    @Test
    public void staggerTicksNeverBelowOne() {
        assertEquals(1, TextUtil.Anim.staggerTicks(Integer.MAX_VALUE));
        assertEquals(1, TextUtil.Anim.staggerTicks(1000000));
    }

    @Test
    public void staggerTicksNonPositiveFallsBackToBase() {
        assertEquals(3, TextUtil.Anim.staggerTicks(0));
        assertEquals(3, TextUtil.Anim.staggerTicks(-50));
    }

    @Test
    public void totalTicksAccountsForAllPhases() {
        assertEquals(87, TextUtil.Anim.totalTicks(4, 100, 55, 8, true));
        assertEquals(72, TextUtil.Anim.totalTicks(4, 100, 55, 8, false));
    }

    @Test
    public void totalTicksGuardsDegenerateInput() {
        assertEquals(78, TextUtil.Anim.totalTicks(0, 100, 55, 8, true));
        assertEquals(78, TextUtil.Anim.totalTicks(0, 100, -1, 8, true));
    }

    @Test
    public void startTickSequentialIsIndexTimesStep() {
        assertEquals(0, TextUtil.Anim.startTickOf(0, 5, TextUtil.Style.POP_SCALE, 100, 0));
        assertEquals(3, TextUtil.Anim.startTickOf(1, 5, TextUtil.Style.POP_SCALE, 100, 0));
        assertEquals(6, TextUtil.Anim.startTickOf(2, 5, TextUtil.Style.POP_SCALE, 100, 0));
    }

    @Test
    public void startTickCenterStaggeredIsSymmetric() {
        assertEquals(0, TextUtil.Anim.startTickOf(2, 5, TextUtil.Style.CENTER_IN_CENTER_OUT, 100, 0));
        int left = TextUtil.Anim.startTickOf(0, 5, TextUtil.Style.CENTER_IN_CENTER_OUT, 100, 0);
        int right = TextUtil.Anim.startTickOf(4, 5, TextUtil.Style.CENTER_IN_CENTER_OUT, 100, 0);
        assertEquals(left, right); 
        assertTrue(left > 0);      
    }

    @Test
    public void startTickRandomIsDeterministic() {
        TextUtil.Style style = TextUtil.Style.RANDOM_FADE_IN_RANDOM_OUT;
        long seed = 42L;
        int a = TextUtil.Anim.startTickOf(3, 10, style, 100, seed);
        int b = TextUtil.Anim.startTickOf(3, 10, style, 100, seed);
        assertEquals(a, b);
        int step = TextUtil.Anim.staggerTicks(100);
        assertTrue(a >= 0 && a < 10 * step);
    }

    // ===== 插值曲线 =====

    @Test
    public void inProgressConvergesToEnds() {
        assertEquals(0d, TextUtil.Anim.inProgress(0, 8), 1e-9);
        assertEquals(1d, TextUtil.Anim.inProgress(7, 8), 1e-9);
        assertEquals(1d, TextUtil.Anim.inProgress(8, 8), 1e-9); 
    }

    @Test
    public void inProgressDegenerateFrames() {
        assertEquals(1d, TextUtil.Anim.inProgress(0, 1), 1e-9); 
    }

    @Test
    public void outProgressConvergesToEnds() {
        assertEquals(1d, TextUtil.Anim.outProgress(0, 15), 1e-9);
        assertEquals(0d, TextUtil.Anim.outProgress(15, 15), 1e-9);
        assertEquals(0d, TextUtil.Anim.outProgress(20, 15), 1e-9);
    }

    @Test
    public void centerWeightEndsAndMiddle() {
        assertEquals(0d, TextUtil.Anim.centerWeight(2, 5), 1e-9); 
        assertEquals(1d, TextUtil.Anim.centerWeight(0, 5), 1e-9); 
        assertEquals(1d, TextUtil.Anim.centerWeight(4, 5), 1e-9);
    }

    @Test
    public void centerWeightSingleCharIsZero() {
        assertEquals(0d, TextUtil.Anim.centerWeight(0, 1), 1e-9);
    }

    // ===== 变换分量 =====

    @Test
    public void scaleReachesOneAtFullProgress() {
        for (TextUtil.Style style : TextUtil.Style.values()) {
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(style.name() + " axis" + axis + " 未收敛",
                        1d, TextUtil.Anim.scale(style.in(), 1d, axis, 0, 0), 1e-9);
            }
        }
    }

    @Test
    public void scaleNeverZero() {
        for (TextUtil.Style style : TextUtil.Style.values()) {
            for (int axis = 0; axis < 3; axis++) {
                assertTrue(style.name() + " axis" + axis + " 触底",
                        TextUtil.Anim.scale(style.in(), 0d, axis, 0, 0) >= 0.01d);
            }
        }
    }

    @Test
    public void translationReachesZeroAtFullProgress() {
        for (TextUtil.Style style : TextUtil.Style.values()) {
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(style.name() + " 位移未归零",
                        0d, TextUtil.Anim.translation(style.in(), 1d, axis, 0, 0), 1e-9);
            }
        }
    }

    @Test
    public void rotationReachesZeroAtFullProgress() {
        for (TextUtil.Style style : TextUtil.Style.values()) {
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(style.name() + " 旋转未归零",
                        0d, TextUtil.Anim.rotationDegrees(style.in(), 1d, axis, 0, 0), 1e-9);
            }
        }
    }

    @Test
    public void translateDownGoesDownThenSettles() {
        assertEquals(1.5d, TextUtil.Anim.translation(TextUtil.Style.InKind.TRANSLATE_DOWN, 0d, 1, 0, 0), 1e-9);
        assertEquals(0d, TextUtil.Anim.translation(TextUtil.Style.InKind.TRANSLATE_DOWN, 1d, 1, 0, 0), 1e-9);
    }

    @Test
    public void opacityClampsToByte() {
        assertEquals(0, TextUtil.Anim.opacity(0d));
        assertEquals(255, TextUtil.Anim.opacity(1d));
        assertTrue(TextUtil.Anim.opacity(0.5d) >= 0 && TextUtil.Anim.opacity(0.5d) <= 255);
        assertEquals(0, TextUtil.Anim.opacity(Double.NaN));
    }

    // ===== 夹取与确定性 =====

    @Test
    public void clamp01HandlesExtremes() {
        assertEquals(0d, TextUtil.Anim.clamp01(-1d), 1e-9);
        assertEquals(1d, TextUtil.Anim.clamp01(2d), 1e-9);
        assertEquals(0.5d, TextUtil.Anim.clamp01(0.5d), 1e-9);
        assertEquals(0d, TextUtil.Anim.clamp01(Double.NaN), 1e-9);
    }

    @Test
    public void unitOfIsDeterministicAndInRange() {
        double a = TextUtil.Anim.unitOf(5, 1, 123L);
        double b = TextUtil.Anim.unitOf(5, 1, 123L);
        assertEquals(a, b, 1e-12);
        assertTrue(a >= 0d && a <= 1d);
    }

    @Test
    public void unitOfDiffersAcrossInputs() {
        double base = TextUtil.Anim.unitOf(0, 0, 0L);
        boolean anyDiffers = false;
        for (int i = 0; i < 32 && !anyDiffers; i++) {
            for (int axis = 0; axis < 3 && !anyDiffers; axis++) {
                anyDiffers = TextUtil.Anim.unitOf(i, axis, i * 7L) != base;
            }
        }
        assertTrue("确定性随机应产生不同的值", anyDiffers);
    }
}
