package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 统一攻击力框架的**纯函数**测试（2026-11-11 需求）。
 *
 * <p>锁住：基础值 10 / 5、round1、7 舍 8 入、保底 1、普通/BASE_ONLY 公式、词条悬停存在性。
 */
public class AttackPowerTest {

    // ───────── 基础值 ─────────

    @Test
    public void baseValuesAreTenAndFive() {
        assertEquals(10.0d, AttackPower.base(AttackPower.Kind.PHYSICAL), 1.0E-9d);
        assertEquals(10.0d, AttackPower.base(AttackPower.Kind.TRUE), 1.0E-9d);
        assertEquals(10.0d, AttackPower.base(AttackPower.Kind.EXPLOSION), 1.0E-9d);
        assertEquals(10.0d, AttackPower.base(AttackPower.Kind.PROJECTILE), 1.0E-9d);
        assertEquals(5.0d, AttackPower.base(AttackPower.Kind.SPECIAL), 1.0E-9d);
    }

    // ───────── 四舍五入到 1 位 ─────────

    @Test
    public void round1RoundsToOneDecimal() {
        assertEquals(12.3d, AttackPower.round1(12.34d), 1.0E-9d);
        assertEquals(12.4d, AttackPower.round1(12.35d), 1.0E-9d);
        assertEquals(12.0d, AttackPower.round1(12.04d), 1.0E-9d);
    }

    // ───────── 7 舍 8 入 ─────────

    @Test
    public void sanRoundUsesSevenDownEightUp() {
        assertEquals("12.7 舍", 12, AttackPower.sanRound(12.7d));
        assertEquals("12.8 入", 13, AttackPower.sanRound(12.8d));
        assertEquals("12.79 仍舍", 12, AttackPower.sanRound(12.79d));
        assertEquals("12.999 入", 13, AttackPower.sanRound(12.999d));
        assertEquals("整数原样", 12, AttackPower.sanRound(12.0d));
        assertEquals("0.6 舍到 0", 0, AttackPower.sanRound(0.6d));
    }

    @Test
    public void minDamageIsOne() {
        assertEquals(1.0d, AttackPower.finish(AttackPower.Kind.PHYSICAL, 0.1d), 1.0E-9d);
        assertEquals(1, AttackPower.finishSpecialInt(0.6d));
        assertEquals(1, AttackPower.finishSpecialInt(0.2d));
    }

    // ───────── 普通伤害公式 ─────────

    @Test
    public void normalPhysicalFormula() {
        // 10 × 1.2 = 12
        assertEquals(12.0d, AttackPower.resolveNormal(AttackPower.Kind.PHYSICAL, 1.2d, 0d, 0d, 1d, 1d, 0d),
                1.0E-9d);
        // (10 - 2) × 1.2 = 9.6
        assertEquals(9.6d, AttackPower.resolveNormal(AttackPower.Kind.PHYSICAL, 1.2d, -2d, 0d, 1d, 1d, 0d),
                1.0E-9d);
        // 条件加值 2 在动态倍率前： (8 + 2) × 1.5 = 15
        assertEquals(15.0d, AttackPower.resolveNormal(AttackPower.Kind.PHYSICAL, 0.8d, 0d, 2d, 1.5d, 1d, 0d),
                1.0E-9d);
        // 最终乘区：(10 × 1.0) × 1.2 + 3 = 15
        assertEquals(15.0d, AttackPower.resolveNormal(AttackPower.Kind.PHYSICAL, 1.0d, 0d, 0d, 1d, 1.2d, 3d),
                1.0E-9d);
    }

    @Test
    public void normalSpecialUsesIntegerAndSevenEightRounding() {
        assertEquals(6, AttackPower.resolveNormalSpecial(1.2d, 0d, 0d, 1d, 1d, 0d));
        // (5 × 0.6 + 1) × 1.5 = 6.0 → 6
        assertEquals(6, AttackPower.resolveNormalSpecial(0.6d, 0d, 1d, 1.5d, 1d, 0d));
        // 5 × 0.8 = 4
        assertEquals(4, AttackPower.resolveNormalSpecial(0.8d, 0d, 0d, 1d, 1d, 0d));
    }

    // ───────── BASE_ONLY ─────────

    @Test
    public void baseOnlyIgnoresAllModifiers() {
        // 只吃基础值：10 × 0.3 = 3
        assertEquals(3.0d, AttackPower.resolveBaseOnly(AttackPower.Kind.TRUE, 0.3d), 1.0E-9d);
        assertEquals(15.0d, AttackPower.baseOnlyPhysical(1.5d), 1.0E-9d);
        assertEquals(3, AttackPower.baseOnlySpecial(0.6d));
        assertEquals(2, AttackPower.baseOnlySpecial(0.5d));
    }

    // ───────── 词条悬停 ─────────

    @Test
    public void damageTextCarriesFormulaTooltip() {
        Component line = AttackPower.damageText("12 物理", AttackPower.Kind.PHYSICAL, 1.2d);
        assertNotNull("词条必须带 hover", line.hoverEvent());
        HoverEvent<?> hover = line.hoverEvent();
        assertEquals(HoverEvent.Action.SHOW_TEXT, hover.action());
        Component tooltip = (Component) hover.value();
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(tooltip);
        assertTrue("必须显示基础攻击力", plain.contains("基础攻击力 10"));
        assertTrue("必须显示技能倍率", plain.contains("技能倍率 ×1.2"));
        assertTrue("必须显示最终结算倍率", plain.contains("最终结算倍率 ×1.0"));
        assertTrue("必须显示最终结算额外增伤", plain.contains("最终结算额外增伤 +0"));
        assertTrue("必须显示结果", plain.contains("12.0"));
    }

    @Test
    public void baseOnlyDamageTextMarksBaseOnly() {
        Component line = AttackPower.baseOnlyDamageText("3 真实", AttackPower.Kind.TRUE, 0.3d);
        assertNotNull(line.hoverEvent());
    }
}
