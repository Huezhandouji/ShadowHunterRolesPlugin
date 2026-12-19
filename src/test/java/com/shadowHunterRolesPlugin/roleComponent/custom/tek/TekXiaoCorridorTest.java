package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验「特克」一技能刺霄 {@link TekXiaoSkill#insideThrustCorridor} 的水平叉积侧向偏移与脚底高差长廊判定。 */
public class TekXiaoCorridorTest {

    private static final double AX = 0d;
    private static final double AZ = 1d;

    private static double RANGE;
    private static double LATERAL;
    private static double VERTICAL;

    static {
        RANGE = TekXiaoSkill.thrustRangeForTest();
        LATERAL = TekXiaoSkill.thrustLateralRadiusForTest();
        VERTICAL = TekXiaoSkill.thrustVerticalToleranceForTest();
    }

    private static boolean hit(double dx, double dz, double dy) {
        return TekXiaoSkill.insideThrustCorridor(dx, dz, dy, AX, AZ);
    }

    // ===== 正常命中 =====

    @Test
    public void 正前方同高_必须命中() {
        assertTrue("正前方 3 格、同一高度 ⇒ 必须命中", hit(0d, 3d, 0d));
    }

    @Test
    public void 正前方贴脸到射程边界_都命中() {
        assertTrue(hit(0d, 0.1d, 0d));
        assertTrue(hit(0d, RANGE, 0d));
        assertTrue("边界内一点点", hit(0d, RANGE - 1.0E-9d, 0d));
    }

    @Test
    public void 侧向在容差内_命中() {
        assertTrue(hit(LATERAL, 3d, 0d));
        assertTrue(hit(-LATERAL, 3d, 0d));
        assertTrue(hit(LATERAL * 0.5d, 3d, 0d));
    }

    @Test
    public void 高差在容差内_命中() {
        assertTrue(hit(0d, 3d, 1.0d));
        assertTrue(hit(0d, 3d, -1.0d));
        assertTrue(hit(0d, 3d, VERTICAL));
    }

    // ===== 越界排除 =====

    @Test
    public void 超出射程_不命中() {
        assertFalse("略微超出即不中", hit(0d, RANGE + 0.01d, 0d));
        assertFalse(hit(0d, RANGE * 2d, 0d));
    }

    @Test
    public void 身后_不命中() {
        assertFalse(hit(0d, -1d, 0d));
        assertFalse(hit(0d, -RANGE, 0d));
    }

    @Test
    public void 侧向超出容差_不命中() {
        assertFalse(hit(LATERAL + 0.01d, 3d, 0d));
        assertFalse(hit(3d, 3d, 0d));
    }

    @Test
    public void 高差超出容差_不命中() {
        assertFalse(hit(0d, 3d, VERTICAL + 0.01d));
        assertFalse("头顶高处", hit(0d, 3d, VERTICAL * 3d));
    }

    // ===== 竖直分量回归校验 =====

    @Test
    public void 回归_竖直分量绝不能污染侧向偏移() {
        double eyeHeight = 1.62d;
        double lateralOldBuggy = Math.abs(-eyeHeight);   
        assertTrue("旧算法算出的'侧向偏移'确实超过容差（这正是当年打不中的原因）",
                lateralOldBuggy > LATERAL);

        double lateralNew = Math.abs(0d * AZ - 3d * AX);  
        assertTrue("新算法的侧向偏移为 0 ⇒ 不受竖直差影响", lateralNew <= LATERAL);

        assertTrue("因此同高正前方必然命中", hit(0d, 3d, 0d));
    }

    @Test
    public void 阈值必须够宽容() {
        assertTrue("侧向容差至少要有一格宽", LATERAL >= 1.0d);
        assertTrue("高差容差至少要能跨一格台阶和半砖", VERTICAL >= 2.0d);
        assertTrue("射程按需求是 6.5 格", Math.abs(RANGE - 6.5d) < 1.0E-9d);
    }
}
