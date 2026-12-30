package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;

/**
 * 攻击力 / 最终结算修正账本的离线测试（2026-11-11 需求）。
 */
public class AttackModifiersTest {

    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    public void attackModifierSumsByKindAndExpires() {
        AttackModifiers.clearAllForTests();
        AttackModifiers.set(PLAYER, "lin_weaken", AttackModifiers.Type.ATTACK_MODIFIER,
                AttackPower.Kind.PHYSICAL, -2d, 100);
        assertEquals(-2d, AttackModifiers.attackModifier(PLAYER, AttackPower.Kind.PHYSICAL, 50), 1.0E-9d);
        assertEquals(0d, AttackModifiers.attackModifier(PLAYER, AttackPower.Kind.PHYSICAL, 100), 1.0E-9d);
        assertEquals("特殊值不受物理减益影响", 0d,
                AttackModifiers.attackModifier(PLAYER, AttackPower.Kind.SPECIAL, 50), 1.0E-9d);
        AttackModifiers.clearAllForTests();
    }

    @Test
    public void finalRatioAndExtraAreReservedAndStack() {
        AttackModifiers.clearAllForTests();
        AttackModifiers.set(PLAYER, "san_punishment", AttackModifiers.Type.FINAL_RATIO,
                null, 0.2d, 100);
        AttackModifiers.set(PLAYER, "support_buff", AttackModifiers.Type.FINAL_RATIO,
                null, 0.3d, 100);
        AttackModifiers.set(PLAYER, "support_extra", AttackModifiers.Type.FINAL_EXTRA,
                null, 2d, 100);
        assertEquals(1.5d, AttackModifiers.finalRatio(PLAYER, 10), 1.0E-9d);
        assertEquals(2d, AttackModifiers.finalExtra(PLAYER, 10), 1.0E-9d);
        assertEquals(1.0d, AttackModifiers.finalRatio(PLAYER, 200), 1.0E-9d);
        AttackModifiers.clearAllForTests();
    }

    @Test
    public void sameSourceRefreshesInsteadOfStacking() {
        AttackModifiers.clearAllForTests();
        AttackModifiers.set(PLAYER, "lin_weaken", AttackModifiers.Type.ATTACK_MODIFIER,
                AttackPower.Kind.PHYSICAL, -2d, 100);
        AttackModifiers.set(PLAYER, "lin_weaken", AttackModifiers.Type.ATTACK_MODIFIER,
                AttackPower.Kind.PHYSICAL, -2d, 200);
        assertEquals(-2d, AttackModifiers.attackModifier(PLAYER, AttackPower.Kind.PHYSICAL, 150), 1.0E-9d);
        assertEquals("到期刷新到 200 刻", -2d,
                AttackModifiers.attackModifier(PLAYER, AttackPower.Kind.PHYSICAL, 150), 1.0E-9d);
        assertEquals(0d, AttackModifiers.attackModifier(PLAYER, AttackPower.Kind.PHYSICAL, 250), 1.0E-9d);
        AttackModifiers.clearAllForTests();
    }

    @Test
    public void incomingFinalRatioFiltersByKindAndStacksAcrossSources() {
        AttackModifiers.clearAllForTests();
        // 猛冲破甲：只对物理 / 弹射物 / 爆炸 +15%，真伤与特殊值不吃
        AttackModifiers.set(PLAYER, "tremble_armor_break_physical",
                AttackModifiers.Type.INCOMING_FINAL_RATIO, AttackPower.Kind.PHYSICAL, 0.15d, 100);
        AttackModifiers.set(PLAYER, "tremble_armor_break_projectile",
                AttackModifiers.Type.INCOMING_FINAL_RATIO, AttackPower.Kind.PROJECTILE, 0.15d, 100);
        AttackModifiers.set(PLAYER, "tremble_armor_break_explosion",
                AttackModifiers.Type.INCOMING_FINAL_RATIO, AttackPower.Kind.EXPLOSION, 0.15d, 100);
        assertEquals(1.15d, AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.PHYSICAL, 50), 1.0E-9d);
        assertEquals(1.15d, AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.EXPLOSION, 50), 1.0E-9d);
        assertEquals("真伤不吃破甲", 1.0d,
                AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.TRUE, 50), 1.0E-9d);
        assertEquals("特殊值不吃破甲", 1.0d,
                AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.SPECIAL, 50), 1.0E-9d);

        // 强结晶护甲增幅：kind=null ⇒ 所有 HP 伤害类型 -15%，与破甲按来源叠加
        AttackModifiers.set(PLAYER, "tremble_crystal_armor",
                AttackModifiers.Type.INCOMING_FINAL_RATIO, null, -0.15d, 100);
        assertEquals(1.0d, AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.PHYSICAL, 50), 1.0E-9d);
        assertEquals(1.0d, AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.EXPLOSION, 50), 1.0E-9d);
        assertEquals(0.85d, AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.TRUE, 50), 1.0E-9d);
        assertEquals(0.85d, AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.SPECIAL, 50), 1.0E-9d);

        assertEquals("到期后回到 1.0", 1.0d,
                AttackModifiers.incomingFinalRatio(PLAYER, AttackPower.Kind.PHYSICAL, 100), 1.0E-9d);
        AttackModifiers.clearAllForTests();
    }
}
