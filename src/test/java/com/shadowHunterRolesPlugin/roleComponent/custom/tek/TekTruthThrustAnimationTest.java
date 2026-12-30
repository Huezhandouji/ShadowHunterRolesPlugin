package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「真理之刺」2026-11-15 重构的**时间轴 / 突进几何**闸门。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>引导 <b>0.3 秒</b> = 6 刻；</li>
 *   <li>突进约 <b>1 秒</b> = 20 刻、最多 <b>60 格</b>（每刻 3 格）；</li>
 *   <li>命中后余韵（3 个错位白菱形 + 6 条旋转三角放射线）约 <b>1.2 秒</b>；</li>
 *   <li>命中半径 / 耗尽判据的边界值——这些纯函数一旦被改，突进手感会直接变形，因此单独钉住。</li>
 * </ol>
 *
 * <p>全部为纯数值断言：不启动服务器、不生成实体、不依赖调度。
 */
public class TekTruthThrustAnimationTest {

    /** 引导 0.3 秒。 */
    @Test
    public void channelIsOhThreeSeconds() {
        assertEquals("引导 0.3 秒 = 6 刻", 6, TekTruthThrustSkill.channelTicksForTest());
    }

    /** 突进 1 秒 / 60 格 / 每刻 3 格。 */
    @Test
    public void dashCoversSixtyBlocksInOneSecond() {
        assertEquals("突进约 1 秒 = 20 刻", 20, TekTruthThrustSkill.dashTicksForTest());
        assertEquals("突进最多 60 格", 60.0d, TekTruthThrustSkill.dashMaxBlocksForTest(), 1.0E-9d);
        assertEquals("每刻 3 格", 3.0d, TekTruthThrustSkill.dashStepForTest(), 1.0E-9d);
    }

    /** 命中余韵约 1.2 秒（菱形 / 三角缓缓消失）。 */
    @Test
    public void impactLingerIsAboutOneSecond() {
        assertEquals("余韵 24 刻 ≈ 1.2 秒", 24, TekTruthThrustSkill.impactTicksForTest());
    }

    /** 命中半径边界：进入 1.8 格算命中，1.8001 不算。 */
    @Test
    public void hitRadiusBoundary() {
        assertTrue("正好 1.8 格算命中", TekTruthThrustSkill.withinHitReach(1.8d));
        assertFalse("1.8001 格不命中", TekTruthThrustSkill.withinHitReach(1.8001d));
        assertTrue("贴脸必命中", TekTruthThrustSkill.withinHitReach(0d));
    }

    /** 步长：最多 3 格，且在目标前 0.8 格停下（不会穿进目标身体）。 */
    @Test
    public void dashStepStopsBeforeTarget() {
        assertEquals("远距离走满 3 格", 3.0d, TekTruthThrustSkill.dashStepToward(60d), 1.0E-9d);
        assertEquals("3.8 格也走满 3 格", 3.0d, TekTruthThrustSkill.dashStepToward(3.8d), 1.0E-9d);
        assertEquals("2.0 格走 1.2 格（留 0.8 格）", 1.2d,
                TekTruthThrustSkill.dashStepToward(2.0d), 1.0E-9d);
        assertEquals("1.0 格走 0.2 格", 0.2d, TekTruthThrustSkill.dashStepToward(1.0d), 1.0E-9d);
        assertEquals("0.8 格不再前进", 0d, TekTruthThrustSkill.dashStepToward(0.8d), 1.0E-9d);
        assertEquals("0 格不再前进", 0d, TekTruthThrustSkill.dashStepToward(0d), 1.0E-9d);
    }

    /** 耗尽判据：20 刻 或 60 格，任一到达即结束。 */
    @Test
    public void dashExhaustsAtTickOrDistanceLimit() {
        assertFalse("19 刻 59.9 格未耗尽", TekTruthThrustSkill.dashExhausted(19, 59.9d));
        assertTrue("20 刻到限", TekTruthThrustSkill.dashExhausted(20, 59.9d));
        assertTrue("60 格到限", TekTruthThrustSkill.dashExhausted(10, 60d));
        assertTrue("超过 60 格同样到限", TekTruthThrustSkill.dashExhausted(0, 60.1d));
    }
}
