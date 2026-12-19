package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验「特克」二技能落岳 {@link TekYueSkill#isFullyLanded} 完全落地真值表与 {@link TekYueSkill#groundLevelY} 地面扫描逻辑。 */
public class TekYueLandingTest {

    // ===== 落地真值表 =====

    @Test
    public void 脚空且下方实心_才算完全落地() {
        assertTrue("站在地面上：脚那格空、下面那格实心",
                TekYueSkill.isFullyLanded(false, true));
    }

    @Test
    public void 下方实心但脚那格也实心_不算落地() {
        assertFalse(TekYueSkill.isFullyLanded(true, true));
    }

    @Test
    public void 下方是空的_不算落地_这是空中() {
        assertFalse("悬空 ⇒ 还没落地", TekYueSkill.isFullyLanded(false, false));
    }

    @Test
    public void 脚空下方也空且被嵌住_不算落地() {
        assertFalse(TekYueSkill.isFullyLanded(true, false));
    }

    @Test
    public void 只看下方实心是错的_必须同时要求脚那格为空() {
        boolean feetSolid = true;
        boolean belowSolid = true;
        assertFalse("脚被嵌住时，即使下方实心也不能算落地（旧实现的错误写法）",
                TekYueSkill.isFullyLanded(feetSolid, belowSolid));
        int passCount = 0;
        for (boolean feet : new boolean[] { false, true }) {
            for (boolean below : new boolean[] { false, true }) {
                if (TekYueSkill.isFullyLanded(feet, below)) {
                    passCount++;
                }
            }
        }
        assertEquals("四种组合里应当只有一种算落地", 1, passCount);
    }

    // ===== 地面扫描 =====

    @Test
    public void 从脚下一格开始扫_找到地面顶面() {
        Set<Integer> solid = Set.of(9);
        assertEquals(10.0d, TekYueSkill.groundLevelY(11, -64, solid::contains), 1.0E-9d);
    }

    @Test
    public void 最近的地面优先_不会被更下面的地面覆盖() {
        Set<Integer> solid = Set.of(9, 11);
        assertEquals(12.0d, TekYueSkill.groundLevelY(12, -64, solid::contains), 1.0E-9d);
    }

    @Test
    public void 整列无实心方块_返回世界最低高度() {
        assertEquals(-64.0d, TekYueSkill.groundLevelY(11, -64, y -> false), 1.0E-9d);
    }

    @Test
    public void 起始块本身就是实心_返回它的顶面() {
        assertEquals(12.0d, TekYueSkill.groundLevelY(11, -64, y -> true), 1.0E-9d);
    }

    @Test
    public void 扫描不会越过下界() {
        Set<Integer> solid = Set.of(-100);
        assertEquals(-64.0d, TekYueSkill.groundLevelY(11, -64, solid::contains), 1.0E-9d);
    }

    // ===== 高空下落落点 =====

    @Test
    public void 十五格下落的落点等于地面顶面() {
        double groundY = TekYueSkill.groundLevelY(24, -64, y -> y == 9);
        assertEquals("落点必须是地面顶面，而不是「离地 1 格」", 10.0d, groundY, 1.0E-9d);
    }
}
