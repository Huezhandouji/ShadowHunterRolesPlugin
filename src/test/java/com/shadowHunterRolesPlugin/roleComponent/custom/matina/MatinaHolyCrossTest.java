package com.shadowHunterRolesPlugin.roleComponent.custom.matina;

import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 校验「马提娜」一技能海晶灯巨大粒子十字架的尺寸、对称采样点与空参安全性。 */
public class MatinaHolyCrossTest {

    private static final double EPS = 1.0E-9d;

    /** 十字架高 5 格、宽 4 格，横杆位于 62% 高度。 */
    @Test
    public void crossDimensionsAreBigAndUpright() {
        assertEquals(5.0d, MatinaRageVfx.HOLY_CROSS_HEIGHT, EPS);
        assertEquals(2.0d, MatinaRageVfx.HOLY_CROSS_ARM, EPS);
        assertEquals(0.62d, MatinaRageVfx.HOLY_CROSS_ARM_RATIO, EPS);
    }

    /** 采样点落在竖杆与横杆两笔上，左右对称且交点不重复。 */
    @Test
    public void crossPointsFormASymmetricCross() {
        List<Vector> points = MatinaRageVfx.crossLocalPoints();
        assertTrue("十字架必须有采样点", !points.isEmpty());

        double armY = MatinaRageVfx.HOLY_CROSS_HEIGHT * (MatinaRageVfx.HOLY_CROSS_ARM_RATIO - 0.5d);
        int vertical = 0;
        int arm = 0;
        for (Vector point : points) {
            assertEquals("十字架必须在同一平面（本地 z = 0）", 0d, point.getZ(), EPS);
            assertTrue("横杆方向不得超出半长", Math.abs(point.getX()) <= MatinaRageVfx.HOLY_CROSS_ARM + EPS);
            assertTrue("竖杆高度不得越界",
                    point.getY() >= -MatinaRageVfx.HOLY_CROSS_HEIGHT / 2d - EPS
                            && point.getY() <= MatinaRageVfx.HOLY_CROSS_HEIGHT / 2d + EPS);
            if (Math.abs(point.getX()) < EPS) {
                vertical++;
            } else {
                arm++;
                assertEquals("横杆只允许一行", armY, point.getY(), EPS);
                assertTrue("横杆点必须成对出现（左右对称）", hasPoint(points, -point.getX(), point.getY()));
            }
        }
        assertTrue("竖杆必须有采样点", vertical > 0);
        assertTrue("横杆必须有采样点", arm > 0);
        assertEquals("横杆半长端点必须被采样到", true,
                hasPoint(points, MatinaRageVfx.HOLY_CROSS_ARM, armY));
        assertEquals("横杆另一端同理", true,
                hasPoint(points, -MatinaRageVfx.HOLY_CROSS_ARM, armY));
        assertEquals("竖杆顶端必须被采样到", true,
                hasPoint(points, 0d, MatinaRageVfx.HOLY_CROSS_HEIGHT / 2d));
        assertEquals("竖杆底端必须被采样到", true,
                hasPoint(points, 0d, -MatinaRageVfx.HOLY_CROSS_HEIGHT / 2d));
    }

    /** 世界、中心或视线为空时安全返回不抛异常。 */
    @Test
    public void holyCrossIsSilentWithNullInputs() {
        MatinaRageVfx.holyCross(null, null, null);
        MatinaRageVfx.holyCross(null, new Location(null, 0d, 0d, 0d), new Vector(0d, 1d, 0d));
        assertTrue(true);
    }

    private static boolean hasPoint(List<Vector> points, double x, double y) {
        for (Vector point : points) {
            if (Math.abs(point.getX() - x) < EPS && Math.abs(point.getY() - y) < EPS) {
                return true;
            }
        }
        return false;
    }
}
