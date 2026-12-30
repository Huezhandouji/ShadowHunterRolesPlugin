package com.shadowHunterRolesPlugin.roleComponent.custom.red;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「红」血衣的耐久节奏闸门（2026-11-02 需求）。
 *
 * <ol>
 *   <li>耐久上限从 40 降到 **20**；</li>
 *   <li>每 **3 秒**尝试回复 **1** 点（不是每秒）；</li>
 *   <li>护甲破损后 **10 秒**才补发，补发耐久 = **一半**（10）。</li>
 * </ol>
 *
 * <p>补发/回复的实际落地需要玩家物品栏（运行时验证）；这里钉住全部可离线穷举的常量与
 * "哪一秒该回复"的纯函数边界。
 */
public class RedEquipmentsPassiveTest {

    /** 三个核心数值：耐久 20 / 每 3 秒 / 破损 10 秒后补发一半。 */
    @Test
    public void durabilityRulesMatchTheRequirement() {
        assertEquals("耐久上限 20", 20, RedEquipmentsPassive.MAX_DURABILITY);
        assertEquals("每 3 秒尝试回复", 3, RedEquipmentsPassive.REGEN_INTERVAL_SECONDS);
        assertEquals("破损后 10 秒才补发", 10, RedEquipmentsPassive.RESPAWN_SECONDS);
        assertEquals("补发耐久 = 一半", RedEquipmentsPassive.MAX_DURABILITY / 2,
                RedEquipmentsPassive.RESPAWN_DURABILITY);
        assertEquals("一半具体是 10", 10, RedEquipmentsPassive.RESPAWN_DURABILITY);
    }

    /** 回复节拍：第 3 / 6 / 9… 秒为真；0 秒与其它秒为假。 */
    @Test
    public void repairHappensEveryThreeSeconds() {
        assertFalse("第 0 秒不回复", RedEquipmentsPassive.repairDue(0));
        assertFalse(RedEquipmentsPassive.repairDue(1));
        assertFalse(RedEquipmentsPassive.repairDue(2));
        assertTrue("第 3 秒回复", RedEquipmentsPassive.repairDue(3));
        assertFalse(RedEquipmentsPassive.repairDue(4));
        assertFalse(RedEquipmentsPassive.repairDue(5));
        assertTrue("第 6 秒回复", RedEquipmentsPassive.repairDue(6));
        assertTrue("第 9 秒回复", RedEquipmentsPassive.repairDue(9));
        assertTrue("第 300 秒回复", RedEquipmentsPassive.repairDue(300));
    }
}
