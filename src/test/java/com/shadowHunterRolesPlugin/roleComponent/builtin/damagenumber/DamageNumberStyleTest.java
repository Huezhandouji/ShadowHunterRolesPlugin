package com.shadowHunterRolesPlugin.roleComponent.builtin.damagenumber;

import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「伤害数字」样式纯函数的离线闸门。
 *
 * <h2>为什么单测只打这一层</h2>
 * 前缀顺序、灰化三档、放大曲线写错时**不报错**，只是"看起来不对"（数字偏灰 / 该放大的没放大）。
 * 生成实体那一层要活玩家与活世界，只能实测；能被离线钉死的就全部钉在这里。
 */
public class DamageNumberStyleTest {

    // ───────── 数值收口 ─────────

    @Test
    public void 数值_与文本同一套收口() {
        assertEquals("0 不显示", 0, DamageNumberStyle.displayAmount(AttackPower.Kind.PHYSICAL, 0d));
        assertEquals("0.4 被保底成 1", 1, DamageNumberStyle.displayAmount(AttackPower.Kind.PHYSICAL, 0.4d));
        assertEquals("12.4 → 12", 12, DamageNumberStyle.displayAmount(AttackPower.Kind.PHYSICAL, 12.4d));
        assertEquals("12.6 → 13", 13, DamageNumberStyle.displayAmount(AttackPower.Kind.PHYSICAL, 12.6d));
        assertEquals("特殊值 7 舍：12.7 → 12", 12,
                DamageNumberStyle.displayAmount(AttackPower.Kind.SPECIAL, 12.7d));
        assertEquals("特殊值 8 入：12.8 → 13", 13,
                DamageNumberStyle.displayAmount(AttackPower.Kind.SPECIAL, 12.8d));
    }

    // ───────── 衰减三档 ─────────

    @Test
    public void 衰减_按受击方倍率分三档() {
        assertEquals("无修正 ⇒ 不衰减", 0, DamageNumberStyle.degradeTier(1d, 0));
        assertEquals("0.9 ⇒ 变淡", 1, DamageNumberStyle.degradeTier(0.9d, 0));
        assertEquals("0.6 ⇒ 变灰", 2, DamageNumberStyle.degradeTier(0.6d, 0));
        assertEquals("0.4 ⇒ 全灰不粗", 3, DamageNumberStyle.degradeTier(0.4d, 0));
    }

    @Test
    public void 衰减_抗性药水等级直接映射且IVV同III() {
        assertEquals("抗性 I ⇒ 1", 1, DamageNumberStyle.degradeTier(1d, 1));
        assertEquals("抗性 II ⇒ 2", 2, DamageNumberStyle.degradeTier(1d, 2));
        assertEquals("抗性 III ⇒ 3", 3, DamageNumberStyle.degradeTier(1d, 3));
        assertEquals("抗性 IV 同 III", 3, DamageNumberStyle.degradeTier(1d, 4));
        assertEquals("抗性 V 同 III", 3, DamageNumberStyle.degradeTier(1d, 5));
        assertEquals("取更严重的一档：倍率 0.4 + 抗性 I ⇒ 3", 3,
                DamageNumberStyle.degradeTier(0.4d, 1));
    }

    // ───────── 文本与前缀 ─────────

    @Test
    public void 文本_五种类型各有符号() {
        assertEquals("＊12", DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 12,
                1d, 1d, 0d, 0, false).text());
        assertEquals("➷8", DamageNumberStyle.damage(AttackPower.Kind.PROJECTILE, 8,
                1d, 1d, 0d, 0, false).text());
        assertEquals("☆14", DamageNumberStyle.damage(AttackPower.Kind.EXPLOSION, 14,
                1d, 1d, 0d, 0, false).text());
        assertEquals("✟5", DamageNumberStyle.damage(AttackPower.Kind.TRUE, 5,
                1d, 1d, 0d, 0, false).text());
        assertEquals("☣7", DamageNumberStyle.damage(AttackPower.Kind.SPECIAL, 7,
                1d, 1d, 0d, 0, false).text());
    }

    @Test
    public void 文本_前缀顺序为破甲暴击减伤() {
        String text = DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 20,
                1.3d, 1.5d, 0d, 0, false).text();
        assertTrue("破甲在最前：" + text, text.startsWith(DamageNumberStyle.MARK_ARMOR_BREAK));
        assertTrue("暴击第二：" + text, text.substring(1).startsWith(DamageNumberStyle.MARK_CRITICAL));
        assertEquals("☄✖＊20", text);
    }

    @Test
    public void 文本_减伤与抗性都会带减伤记号() {
        assertTrue("倍率 1 但抗性 I 也带 〼",
                DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 10, 1d, 1d, 0d, 1, false)
                        .text().startsWith(DamageNumberStyle.MARK_REDUCED));
        assertTrue("倍率 0.8 带 〼",
                DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 10, 0.8d, 1d, 0d, 0, false)
                        .text().startsWith(DamageNumberStyle.MARK_REDUCED));
    }

    @Test
    public void 抗性对真伤与特殊值不生效() {
        //★ 2026-11-14 用户口径：真实伤害 / 特殊值伤害不吃抗性 ⇒ 不变色、不加〼
        DamageNumberStyle.Spec trueSpec = DamageNumberStyle.damage(
                AttackPower.Kind.TRUE, 10, 1d, 1d, 0d, 3, false);
        assertEquals("✟10", trueSpec.text());
        assertEquals(DamageNumberStyle.COLOR_TRUE, trueSpec.rgb());
        assertTrue("真伤不受抗性衰减", trueSpec.bold());

        DamageNumberStyle.Spec specialSpec = DamageNumberStyle.damage(
                AttackPower.Kind.SPECIAL, 10, 1d, 1d, 0d, 3, false);
        assertEquals("☣10", specialSpec.text());
        assertEquals(DamageNumberStyle.COLOR_SPECIAL, specialSpec.rgb());
        assertTrue("特殊值不受抗性衰减", specialSpec.bold());
    }

    @Test
    public void 文本_致死加后缀() {
        assertEquals("＊12✝", DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 12,
                1d, 1d, 0d, 0, true).text());
    }

    // ───────── 颜色与粗细 ─────────

    @Test
    public void 颜色_低于2一律灰且仍加粗() {
        DamageNumberStyle.Spec spec = DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 1,
                0.4d, 1d, 0d, 3, false);
        assertEquals("灰", DamageNumberStyle.COLOR_GRAY, spec.rgb());
        assertTrue("低伤不取消加粗", spec.bold());
    }

    @Test
    public void 颜色_三档衰减() {
        int base = DamageNumberStyle.COLOR_PHYSICAL;
        int dimmed = DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 10, 0.9d, 1d, 0d, 0, false).rgb();
        int grayed = DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 10, 0.6d, 1d, 0d, 0, false).rgb();
        DamageNumberStyle.Spec full = DamageNumberStyle.damage(AttackPower.Kind.PHYSICAL, 10,
                0.4d, 1d, 0d, 0, false);
        assertEquals("变淡 = 压亮度", DamageNumberStyle.dim(base, 0.65d), dimmed);
        assertEquals("变灰 = 混灰 70%", DamageNumberStyle.mixGray(base, 0.7d), grayed);
        assertEquals("全灰", DamageNumberStyle.COLOR_GRAY, full.rgb());
        assertFalse("第三档取消加粗", full.bold());
    }

    // ───────── 放大 ─────────

    @Test
    public void 放大_破甲暴击与攻击方增伤都放大且封顶() {
        assertEquals("无修正 = 1.0", 1f, DamageNumberStyle.scaleOf(1d, 1d, 0d), 1e-6f);
        assertTrue("破甲放大", DamageNumberStyle.scaleOf(1.2d, 1d, 0d) > 1f);
        assertTrue("暴击放大", DamageNumberStyle.scaleOf(1d, 1.5d, 0d) > 1f);
        assertTrue("攻击方最终倍率放大", DamageNumberStyle.scaleOf(1d, 1d, 0.3d) > 1f);
        assertEquals("封顶 2.0", 2f, DamageNumberStyle.scaleOf(9d, 9d, 9d), 1e-6f);
    }

    // ───────── 恢复 ─────────

    @Test
    public void 恢复_生命与特殊值各有符号与颜色() {
        assertEquals("✚4", DamageNumberStyle.heal(4).text());
        assertEquals("◈10", DamageNumberStyle.santeGain(10).text());
        assertEquals(DamageNumberStyle.COLOR_HEAL, DamageNumberStyle.heal(4).rgb());
        assertEquals(DamageNumberStyle.COLOR_SANTE, DamageNumberStyle.santeGain(10).rgb());
        assertTrue("恢复一直加粗", DamageNumberStyle.heal(4).bold());
        assertEquals("恢复不放大", 1f, DamageNumberStyle.heal(4).scale(), 1e-6f);
    }
}
