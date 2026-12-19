package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 校验 {@code CombatStateComponent} 的 6 秒脱战边界、3 秒回血间隔与阵营脱战恢复表。 */
public class CombatStateComponentTest {

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    private static CombatStateComponent fresh() {
        return new CombatStateComponent(CombatStateComponent.ID, inertServices(),
                new CombatStateComponent.Specification());
    }

    /** 校验脱战超时、回血间隔与恢复周期常量边界。 */
    @Test
    public void constantsMatchTheRules() {
        assertEquals("规则 1：敌人判定半径 = 4 格", 4.0d, CombatStateComponent.ENEMY_RANGE, 0.0d);
        assertEquals("规则 6：6 秒 = 120 刻", 120, CombatStateComponent.COMBAT_MEMORY_TICKS);
        assertEquals("规则 4：回血间隔期 3 秒 = 60 刻", 60, CombatStateComponent.HEALING_INTERVAL_TICKS);
        assertEquals("脱战恢复 1 秒一跳 = 20 刻", 20, CombatStateComponent.REGEN_PERIOD_TICKS);
    }

    /** 战斗刷新后满 120 刻恰好脱离战斗。 */
    @Test
    public void combatMemoryWindowIsSixSeconds() {
        assertTrue(CombatStateComponent.combatFromIdleTicks(0));
        assertTrue(CombatStateComponent.combatFromIdleTicks(1));
        assertTrue(CombatStateComponent.combatFromIdleTicks(119));
        assertFalse("6 秒整必须已经脱战", CombatStateComponent.combatFromIdleTicks(120));
        assertFalse(CombatStateComponent.combatFromIdleTicks(121));
        assertFalse(CombatStateComponent.combatFromIdleTicks(10_000));
    }

    /** 校验猎影人、影都与未知阵营的脱战回血、回能与特殊值恢复配置。 */
    @Test
    public void outOfCombatRegenMatchesFactions() {
        CombatStateComponent.Regen hunter = CombatStateComponent.regenFor(Faction.HUNTER);
        assertEquals("猎影人 SanTE", 4, hunter.sante());
        assertEquals("猎影人 生命", 4, hunter.health());
        assertEquals("猎影人 能量", 5, hunter.energy());
        assertTrue(hunter.any());

        CombatStateComponent.Regen shadow = CombatStateComponent.regenFor(Faction.SHADOW);
        assertEquals("影都 SanTE", 5, shadow.sante());
        assertEquals("影都 生命", 4, shadow.health());
        assertEquals("影都 不给能量", 0, shadow.energy());

        CombatStateComponent.Regen unknown = CombatStateComponent.regenFor(Faction.UNKNOWN);
        assertFalse("未知阵营不恢复", unknown.any());
        assertFalse("null 按未知阵营处理", CombatStateComponent.regenFor(null).any());
    }

    /** 实例初始不在战斗，刷新后进入战斗并按间隔推进恢复。 */
    @Test
    public void instanceStateTransitionsWithoutServer() {
        CombatStateComponent component = fresh();
        assertNotNull(component.specification());
        assertFalse("刚创建时不在战斗", component.inCombat());
        assertFalse("刚创建时没有回血间隔期", component.healingIntervalActive());

        component.refreshCombat();
        assertTrue("刷新后进入战斗", component.inCombat());
        assertEquals("刷新当刻 idle = 0", 0, component.idleTicks());

        component.beginHealingInterval();
        assertTrue("方块伤害后进入回血间隔期", component.healingIntervalActive());

        assertEquals(Faction.UNKNOWN, component.factionValue());
    }

    /** 无对应玩家实例时跨实例静态入口安全空操作。 */
    @Test
    public void staticAccessorsAreNullSafeForUnknownPlayers() {
        UUID absent = UUID.randomUUID();
        CombatStateComponent.refreshFor(absent);
        CombatStateComponent.beginHealingIntervalFor(absent);
        assertFalse("没有实例 ⇒ 不处于战斗", CombatStateComponent.inCombatFor(absent));
        CombatStateComponent.refreshFor(null);
        CombatStateComponent.beginHealingIntervalFor(null);
        assertFalse(CombatStateComponent.inCombatFor(null));
    }
}
