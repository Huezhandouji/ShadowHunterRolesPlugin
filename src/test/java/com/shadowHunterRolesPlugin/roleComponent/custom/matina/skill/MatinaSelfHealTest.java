package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验「马提娜」海晶灯与红石无人机两个技能的目标分类纯函数，确保自身恒走治疗分支。 */
public class MatinaSelfHealTest {

    // ===== 海晶灯 =====

    /** 海晶灯对施法者自身恒定走治疗分支。 */
    @Test
    public void 海晶灯_自己恒为治疗() {
        assertTrue("自己 + 非同阵营 ⇒ 仍然治疗（绝不能给自己上三重减益）",
                MatinaSeaCrystalLampSkill.isHealTarget(true, false));
        assertTrue("自己 + 被误判为敌对 ⇒ 仍然治疗（自伤屏障）",
                MatinaSeaCrystalLampSkill.isHealTarget(true, true));
    }

    /** 海晶灯对其他目标按阵营区分治疗与减益。 */
    @Test
    public void 海晶灯_他人按阵营分流() {
        assertTrue("同阵营 ⇒ 治疗", MatinaSeaCrystalLampSkill.isHealTarget(false, false));
        assertFalse("敌对 ⇒ 减益", MatinaSeaCrystalLampSkill.isHealTarget(false, true));
    }

    /** 海晶灯洒药半径为 8 格。 */
    @Test
    public void 海晶灯_半径与敌意半径同源() {
        assertEquals(8.0d, MatinaSeaCrystalLampSkill.EFFECT_RADIUS, 1.0E-9d);
        assertEquals("需求没给第二半径 ⇒ 敌意与治疗共用同一个范围",
                MatinaSeaCrystalLampSkill.EFFECT_RADIUS, MatinaSeaCrystalLampSkill.ENEMY_RADIUS, 1.0E-9d);
    }

    // ===== 红石无人机 =====

    /** 红石无人机对施法者自身恒定走治疗分支。 */
    @Test
    public void 无人机_自己恒为治疗() {
        assertTrue("自己 + 非敌对 ⇒ 治疗", MatinaRedstoneDroneSkill.isHealTarget(true, false));
        assertTrue("自己 + 被误判为敌对 ⇒ 仍然治疗（自伤屏障）",
                MatinaRedstoneDroneSkill.isHealTarget(true, true));
    }

    /** 红石无人机对其他目标按阵营区分治疗与中毒。 */
    @Test
    public void 无人机_他人按阵营分流() {
        assertTrue("同阵营 ⇒ 治疗", MatinaRedstoneDroneSkill.isHealTarget(false, false));
        assertFalse("敌对 ⇒ 中毒", MatinaRedstoneDroneSkill.isHealTarget(false, true));
    }
}
