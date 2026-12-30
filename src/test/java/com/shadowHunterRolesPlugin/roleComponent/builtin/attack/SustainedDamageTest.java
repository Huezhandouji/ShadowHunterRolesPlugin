package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * **持续性伤害上下文**的离线单测（2026-11-23 新增，配套「寻我·闪金」灵魂加成）。
 *
 * <h2>为什么能离线跑</h2>
 * {@link SustainedDamage} 是纯 ThreadLocal 语义（不碰 Bukkit / 世界）；
 * 它的三条铁律每条都可离线钉死：
 * <ol>
 *   <li>常态（没人打标）⇒ {@code false}——绝大多数伤害实例本该是"非持续"；</li>
 *   <li>包住结算 ⇒ {@code true}，结算完自动清除（finally，异常也不泄漏）；</li>
 *   <li>嵌套安全——内层再 {@code run} 只是重复置位，全部退出后照样干净。</li>
 * </ol>
 * 消费端（{@code Hit.sustained()} 的接线在 {@code VitalsComponent#broadcastHit}，
 * 需要 Bukkit）不在本测试范围，如实申报：那两处只能靠编译 + 代码复核。
 */
public class SustainedDamageTest {

    /** 铁律①：没人打标 ⇒ 恒为非持续。 */
    @Test
    public void 默认态不是持续伤害() {
        assertFalse(SustainedDamage.isSustained());
    }

    /** 铁律②：包住期间为持续，退出即恢复非持续。 */
    @Test
    public void 包住期间为持续_退出即清除() {
        boolean[] seenInside = {false};
        SustainedDamage.run(() -> {
            seenInside[0] = SustainedDamage.isSustained();
        });
        assertTrue("run 期间必须读到持续标志", seenInside[0]);
        assertFalse("run 退出后必须清除（finally）", SustainedDamage.isSustained());
    }

    /** 铁律②补：结算中途抛异常 ⇒ 标志照样被 finally 清掉，绝不污染后续无关结算。 */
    @Test
    public void 结算抛异常_标志仍然清除() {
        try {
            SustainedDamage.run(() -> {
                throw new IllegalStateException("boom");
            });
        } catch (IllegalStateException expected) {
            //吃掉预期异常，验证标志已清
        }
        assertFalse("异常退出后标志必须清除", SustainedDamage.isSustained());
    }

    /** 铁律③：嵌套 run 安全——内层只是重复置位，全部退出后干净。 */
    @Test
    public void 嵌套安全() {
        boolean[] innerSeen = {false};
        SustainedDamage.run(() -> SustainedDamage.run(() -> {
            innerSeen[0] = SustainedDamage.isSustained();
        }));
        assertTrue("嵌套内层必须仍是持续态", innerSeen[0]);
        assertFalse("嵌套全部退出后必须干净", SustainedDamage.isSustained());
    }

    /** {@code run(null)} = no-op，不得抛、也不得置位。 */
    @Test
    public void 空动作直接忽略() {
        SustainedDamage.run(null);
        assertFalse(SustainedDamage.isSustained());
    }
}
