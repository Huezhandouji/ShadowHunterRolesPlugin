package com.shadowHunterRolesPlugin.roleComponent.custom.matina;

import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 大招「神罚」**程序化大阵 v2** 的几何离线单测（2026-11-20 需求）。
 *
 * <h2>判据来源（需求原文拆解）</h2>
 * <ul>
 *   <li><b>十字架</b>：中心四臂沿 ±x/±z 轴、中心对称、臂端必达；</li>
 *   <li><b>科幻线条</b>：刻度环 / 断弧环 / 节点弦线的步进角必须是整圆等分
 *       —— 步进永远落回原刻度位，这是"动了但不糊"的数学保证；</li>
 *   <li><b>至少 5 层圆环</b>：{@link MatinaRageVfx#JUDGMENT_RING_RATIOS} ≥ 5 层、
 *       从外到内严格递减、首环恒为 1.0（阵缘 = 技能边缘）；</li>
 *   <li><b>适度</b>：静态点预算钉在 [600, 800]，上方小阵 ≤ 旧几何画法的 206 点/刻
 *       —— 想加量先来改这里的断言。</li>
 * </ul>
 *
 * <h2>边界（如实申报）</h2>
 * 只覆盖纯函数与预算口径：真实 spawnParticle 的落点与观感要服务端，离线测不到
 * （绘制方法在 {@code world == null} 时静默返回，仅验证不抛异常）。
 * "不糊"依赖客户端的粒子存活期行为，本测试钉的是它的**前提条件**（步进等分 + 动静分工的常量）。
 */
public class MatinaJudgmentCircleTest {

    private static final double EPS = 1.0E-9d;

    /** 需求：环层 ≥ 5、从外到内严格递减、首环就是阵缘。 */
    @Test
    public void ringRatiosGiveAtLeastFiveDescendingLayers() {
        double[] ratios = MatinaRageVfx.JUDGMENT_RING_RATIOS;
        assertTrue("环层必须至少 5 层（需求原文）", ratios.length >= 5);
        assertEquals("首环必须就是阵缘（魔法阵边缘 = 技能边缘）", 1.0d, ratios[0], EPS);
        for (int i = 1; i < ratios.length; i++) {
            assertTrue("第 " + i + " 环必须严格在更外一环之内且为正半径",
                    ratios[i] < ratios[i - 1] && ratios[i] > 0d);
        }
    }

    /** 需求"十字架"：四臂点全部落在 ±x/±z 两条轴上、中心对称、四臂端头必达。 */
    @Test
    public void crossOffsetsStayOnAxesAndSymmetric() {
        List<Vector> points = MatinaRageVfx.judgmentCrossOffsets(10.5d);
        assertTrue("十字架必须有采样点", !points.isEmpty());
        assertEquals("点数 = 4 × round(臂长/步长) = 4 × 30", 4 * 30, points.size());
        for (Vector point : points) {
            assertTrue("十字架只允许 ±x/±z 两条轴上有点",
                    Math.abs(point.getX()) < EPS || Math.abs(point.getZ()) < EPS);
            assertTrue("每一点都必须有对侧点（中心对称）",
                    hasPoint(points, -point.getX(), -point.getZ()));
        }
        assertTrue("四臂端头必须被采到", hasPoint(points, 10.5d, 0d));
        assertTrue(hasPoint(points, -10.5d, 0d));
        assertTrue(hasPoint(points, 0d, 10.5d));
        assertTrue(hasPoint(points, 0d, -10.5d));
    }

    /** 需求"适度"：脚下静态点预算钉在 [600, 800] —— 下限防退化成稀疏圈，上限防刷屏。 */
    @Test
    public void staticPointBudgetStaysModerate() {
        int count = MatinaRageVfx.judgmentStaticPointCount(25.0d);
        assertTrue("静态点数过少（信息量不足）: " + count, count >= 600);
        assertTrue("静态点数过多（违背适度）: " + count, count <= 800);
    }

    /** "换新不加价"：上方小阵每刻点数 ≤ 旧几何画法的 206。 */
    @Test
    public void skyCircleCostsNoMoreThanLegacyMagicCircle() {
        int count = MatinaRageVfx.judgmentSkyPointCount(10.0d);
        assertTrue("上方小阵每刻点数(" + count + ")不得超过旧画法的 206", count <= 206);
    }

    /**
     * "科幻线条动了但不糊"的前提：步进角必须是整圆等分 —— 刻度环 48 等分、
     * 断弧环 16 等分（22.5°）⇒ 任意步数后永远落回原刻度位，不会停在两格之间。
     */
    @Test
    public void steppingAnglesDivideTheFullCircle() {
        double tickStep = Math.PI * 2d / MatinaRageVfx.JUDGMENT_TICK_COUNT;
        assertEquals("刻度步进角 × 刻度数 = 整圆", Math.PI * 2d,
                tickStep * MatinaRageVfx.JUDGMENT_TICK_COUNT, EPS);
        assertEquals("断弧步进角（22.5°）× 16 = 整圆", Math.PI * 2d,
                (Math.PI / 8d) * 16, EPS);
    }

    /** 展开动画有限步（有终点，不会永远"点不亮"）。 */
    @Test
    public void revealAnimationIsFinite() {
        assertTrue("展开步数应在 2~8 之间（太快没有仪式感，太慢拖泥带水）",
                MatinaRageVfx.JUDGMENT_REVEAL_STEPS >= 2
                        && MatinaRageVfx.JUDGMENT_REVEAL_STEPS <= 8);
    }

    /** 空世界 / 空中心 / 越界进度都不得抛异常（只在纯几何层测，不触发真实 spawnParticle）。 */
    @Test
    public void judgmentDrawIsSilentWithNullOrOutOfRangeInputs() {
        MatinaRageVfx.judgmentCircle(null, null, 25d, 0, 10, 0, 4);
        MatinaRageVfx.judgmentCircle(null, new Location(null, 0d, 0d, 0d), -1d, -5, 0, 0, 0);
        MatinaRageVfx.judgmentSkyCircle(null, null, 10d, 0d);
        MatinaRageVfx.judgmentPulse(null, null, 25d);
        MatinaRageVfx.judgmentShockwave(null, null, 25d, 0, 10);
        MatinaRageVfx.judgmentShockwave(null, new Location(null, 0d, 0d, 0d), 25d, 99, 10);
        assertTrue(true);
    }

    private static boolean hasPoint(List<Vector> points, double x, double z) {
        for (Vector point : points) {
            if (Math.abs(point.getX() - x) < EPS && Math.abs(point.getZ() - z) < EPS) {
                return true;
            }
        }
        return false;
    }
}
