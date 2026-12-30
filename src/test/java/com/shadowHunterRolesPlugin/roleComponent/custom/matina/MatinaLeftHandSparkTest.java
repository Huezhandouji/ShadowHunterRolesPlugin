package com.shadowHunterRolesPlugin.roleComponent.custom.matina;

import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 「马提娜」**左手白色闪电**（2026-11-23 需求：常驻环绕左手）的几何离线单测。
 *
 * <h2>判据来源</h2>
 * "左手"在世界系只能这样表达：以视线为前方，<b>左 = 视线 × 上 再取反</b>
 * （{@link MatinaRageVfx#leftHandSide(Vector)} 的口径）。三个正方向各钉一针，
 * 加上竖直 / 空视线的兜底 —— 常驻效果不因抬头看天而消失。
 *
 * <h2>边界（如实申报）</h2>
 * 只测纯函数 {@code leftHandSide} 与常量口径；真实 {@code ELECTRIC_SPARK}
 * 的 spawn 要服务器，离线测不到（{@code leftHandSpark} 在 {@code world == null}
 * 时静默返回，只验证不抛异常）。
 */
public class MatinaLeftHandSparkTest {

    private static final double EPS = 1e-9;

    /** 面南（+z）⇒ 左手在东侧（+x）。 */
    @Test
    public void facingSouthLeftHandPointsEast() {
        Vector left = MatinaRageVfx.leftHandSide(new Vector(0d, 0d, 1d));
        assertEquals(1d, left.getX(), EPS);
        assertEquals(0d, left.getY(), EPS);
        assertEquals(0d, left.getZ(), EPS);
    }

    /** 面东（+x）⇒ 左手在北侧（−z）。 */
    @Test
    public void facingEastLeftHandPointsNorth() {
        Vector left = MatinaRageVfx.leftHandSide(new Vector(1d, 0d, 0d));
        assertEquals(0d, left.getX(), EPS);
        assertEquals(0d, left.getY(), EPS);
        assertEquals(-1d, left.getZ(), EPS);
    }

    /** 面北（−z）⇒ 左手在西侧（−x）。 */
    @Test
    public void facingNorthLeftHandPointsWest() {
        Vector left = MatinaRageVfx.leftHandSide(new Vector(0d, 0d, -1d));
        assertEquals(-1d, left.getX(), EPS);
        assertEquals(0d, left.getY(), EPS);
        assertEquals(0d, left.getZ(), EPS);
    }

    /** 斜向视线也要给出单位向量（长度 1、水平）。 */
    @Test
    public void diagonalLookGivesHorizontalUnitVector() {
        Vector left = MatinaRageVfx.leftHandSide(new Vector(0.6d, -0.8d, 0.8d));
        assertEquals(0d, left.getY(), EPS);
        assertEquals(1d, left.length(), EPS);
    }

    /** 竖直 / 空视线 ⇒ 兜底世界 +z（常驻效果不消失）。 */
    @Test
    public void verticalOrNullLookFallsBack() {
        Vector fallback = MatinaRageVfx.leftHandSide(new Vector(0d, 1d, 0d));
        assertEquals(new Vector(0d, 0d, 1d), fallback);
        assertEquals(new Vector(0d, 0d, 1d), MatinaRageVfx.leftHandSide(null));
        assertEquals(new Vector(0d, 0d, 1d), MatinaRageVfx.leftHandSide(new Vector(0d, -1d, 0d)));
    }

    /** 常量口径：手锚点在手臂位（1.0~1.5 之间），闪电是小环绕（≤ 0.3 格）。 */
    @Test
    public void handAnchorAndSparkSizeStaySane() {
        assertTrue("手锚点高度应在手臂位（1.0~1.5 格）",
                MatinaRageVfx.LEFT_HAND_HEIGHT >= 1.0d && MatinaRageVfx.LEFT_HAND_HEIGHT <= 1.5d);
        assertTrue("闪电环绕半径应为小环绕（≤ 0.3 格）", MatinaRageVfx.LEFT_HAND_SPARK_RADIUS <= 0.3d);
        assertTrue("侧向偏移应在身体外侧一点（0.3~0.8 格）",
                MatinaRageVfx.LEFT_HAND_SIDE >= 0.3d && MatinaRageVfx.LEFT_HAND_SIDE <= 0.8d);
    }

    /** 空世界 / 空位置都不得抛异常（只在纯几何层测，不触发真实 spawnParticle）。 */
    @Test
    public void sparkIsSilentWithNullInputs() {
        MatinaRageVfx.leftHandSpark(null, null, null, 0d);
        MatinaRageVfx.leftHandSpark(null, new Location(null, 0d, 0d, 0d), new Vector(0d, 0d, 1d), 0.5d);
        assertTrue(true);
    }
}
