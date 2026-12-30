package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.bukkit.util.Vector;
import org.junit.Test;

import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 「真理之刺 · 放射线方向」的离线闸门（纯函数 {@link TekVfx#coneDirections}）。
 *
 * <h2>为什么值得钉</h2>
 * 需求原话是「放射角度在命中方向的 **60 度圆锥体内**随机」。锥角写错不会报错，
 * 只会变成"满屏乱飞"或"还是原来的平面扇"——两种都能编译、都能跑。
 *
 * <p>断言里 30° 是**硬编码**的（不从常量反推）：谁把 {@code RAY_CONE_HALF_ANGLE_DEG} 调大，闸门必须红。
 */
public class TekConeDirectionsTest {

    /** 需求的全角 60° ⇒ 半角 30°。 */
    private static final double HALF_ANGLE_DEG = 30d;

    @Test
    public void 每个方向都必须落在三十度半角内() {
        Vector axis = new Vector(0.3d, 0.1d, 1d).normalize();
        List<Vector> dirs = TekVfx.coneDirections(axis, 6, HALF_ANGLE_DEG, new Random(20261115L));
        assertEquals("条数必须等于请求数", 6, dirs.size());
        for (Vector dir : dirs) {
            assertEquals("必须是单位向量", 1d, dir.length(), 1e-6);
            double deg = Math.toDegrees(dir.angle(axis));
            assertTrue("夹角 " + deg + "° 必须 ≤ 30°（60° 圆锥）", deg <= 30d + 1e-6);
        }
    }

    @Test
    public void 退化轴_零向量按正Z处理且仍受锥角约束() {
        for (Vector axis : List.of(new Vector(0d, 0d, 0d), new Vector(0d, 0d, 1d))) {
            for (Vector dir : TekVfx.coneDirections(axis, 8, HALF_ANGLE_DEG, new Random(7L))) {
                assertTrue("夹角必须 ≤ 30°",
                        Math.toDegrees(dir.angle(new Vector(0d, 0d, 1d))) <= 30d + 1e-6);
            }
        }
    }

    @Test
    public void 同种子可复现_不同种子会变() {
        Vector axis = new Vector(0d, 0d, 1d);
        List<Vector> a = TekVfx.coneDirections(axis, 6, HALF_ANGLE_DEG, new Random(42L));
        List<Vector> b = TekVfx.coneDirections(axis, 6, HALF_ANGLE_DEG, new Random(42L));
        List<Vector> c = TekVfx.coneDirections(axis, 6, HALF_ANGLE_DEG, new Random(43L));
        for (int i = 0; i < a.size(); i++) {
            assertEquals("同种子必须逐条相同", 0d, a.get(i).distance(b.get(i)), 1e-12);
        }
        boolean differs = false;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).distance(c.get(i)) > 1e-9) {
                differs = true;
                break;
            }
        }
        assertTrue("换种子不应得到同一组方向（否则等于没随机）", differs);
    }

    @Test
    public void 零条数返回空表() {
        assertTrue(TekVfx.coneDirections(new Vector(0d, 0d, 1d), 0, HALF_ANGLE_DEG, new Random(1L)).isEmpty());
    }

    /**
     * 口径常量本身也要钉：需求写的是"60 度圆锥""缩短到 3 格"，
     * 常量被人顺手调大时，这条会红。
     */
    @Test
    public void 口径常量_六十度圆锥与三格射线() {
        assertEquals("全角 60° ⇒ 半角 30°", 30d, TekVfx.RAY_CONE_HALF_ANGLE_DEG, 1e-9);
        assertEquals("射线本体只画到 3 格", 3.0d, TekVfx.RAY_LINE_MAX, 1e-9);
        assertEquals("六条放射线", 6, TekVfx.RAY_COUNT);
    }
}
