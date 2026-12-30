package com.shadowHunterRolesPlugin.roleComponent.builtin;

import org.bukkit.util.Vector;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 「伤害数字落点」的离线闸门（纯几何
 * {@link DamageNumberComponent#damageOffset(Vector, int, double)} /
 * {@link DamageNumberComponent#sideDistance(double)}）。
 *
 * <h2>2026-11-14 第三轮调整后的硬指标</h2>
 * ① 一个伤害只出 **1 条**：落点朝攻击源（{@code dot > 0}）；
 * ② **离身距离随攻击距离变化**：≥8 格 = 1.0，越近越小，最近 0.3；
 * ③ 同刻不同伤害类型之间**有间隔**：第 2 条起向下错 ≥0.2 格。
 */
public class DamageNumberGeometryTest {

    @Test
    public void 单条落点_朝攻击源且离开身体() {
        for (Vector toward : List.of(
                new Vector(0d, 0d, 1d),
                new Vector(1d, 0d, 0d),
                new Vector(1d, 0d, 1d),
                new Vector(0d, 5d, 0d),      // 纯竖直 ⇒ 退化处理
                new Vector(0d, 0d, 0d))) {    // 零向量 ⇒ 退化处理
            Vector offset = DamageNumberComponent.damageOffset(toward, 0, 8.0d);
            assertEquals("首条落点不能有高度差（纯水平偏移）", 0d, offset.getY(), 1e-6);
            assertEquals("8 格外离身 = 1.0 格", 1.0d, offset.length(), 1e-6);

            Vector forward = toward.clone().setY(0d);
            if (forward.lengthSquared() < 1e-6) {
                forward = new Vector(0d, 0d, 1d);
            }
            forward.normalize();
            assertTrue("必须落在靠近攻击源那一侧（dot > 0）", offset.dot(forward) > 0d);
        }
    }

    @Test
    public void 离身距离随攻击距离递减_贴身02_4格04() {
        assertEquals("贴身时最近 0.2 格", 0.20d, DamageNumberComponent.sideDistance(0d), 1e-6);
        assertEquals("4 格时 0.4 格", 0.40d, DamageNumberComponent.sideDistance(4d), 1e-6);
        assertEquals("8 格时 1.0 格", 1.0d, DamageNumberComponent.sideDistance(8d), 1e-6);
        assertEquals("超过 8 格仍 1.0 格", 1.0d, DamageNumberComponent.sideDistance(30d), 1e-6);
    }

    @Test
    public void 多类型落点_纵向有间隔且逐条降低() {
        Vector toward = new Vector(1d, 0d, 2d);
        Vector first = DamageNumberComponent.damageOffset(toward, 0, 8.0d);
        Vector second = DamageNumberComponent.damageOffset(toward, 1, 8.0d);
        Vector third = DamageNumberComponent.damageOffset(toward, 2, 8.0d);

        // 类型槽位向下错开（保证不高于受击者胸口；「上最多与受击者平齐」）
        assertTrue("第 2 条必须比第 1 条低 ≥ 0.2 格", first.getY() - second.getY() >= 0.2);
        assertTrue("第 3 条必须比第 2 条低 ≥ 0.2 格", second.getY() - third.getY() >= 0.2);

        for (Vector offset : List.of(first, second, third)) {
            assertTrue("每条都必须离开身体（水平 ≥ 0.3）", horizontalLength(offset) >= 0.3);
        }
    }

    @Test
    public void 字号随伤害缩放_10点满大小_1点约一半() {
        assertEquals("10 点 = 现在大小", 1.0f, DamageNumberComponent.valueScale(10), 1e-6f);
        assertEquals("1 点 ≈ 现在的一半", 0.55f, DamageNumberComponent.valueScale(1), 1e-6f);
        assertEquals("超过 10 点仍封顶 1.0", 1.0f, DamageNumberComponent.valueScale(25), 1e-6f);
    }

    private static double horizontalLength(Vector offset) {
        return Math.hypot(offset.getX(), offset.getZ());
    }
}
