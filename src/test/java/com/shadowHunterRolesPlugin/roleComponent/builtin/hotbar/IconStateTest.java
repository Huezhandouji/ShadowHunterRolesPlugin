package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** 校验 {@link IconState} 的状态判定优先级（冷却、禁用、能量不足、就绪）与三态材质映射。 */
public class IconStateTest {

    /** 优先级依次为冷却、禁用、能量不足、就绪。 */
    @Test
    public void decisionOrderIsCooldownThenDisabledThenEnergyLackThenReady() {
        assertEquals("ready=false 必须判冷却（第一段）", IconState.COOLDOWN, IconState.of(false, false, 0, 10));
        assertEquals("闸门不放行必须判禁用（第二段，先于能量）", IconState.DISABLED, IconState.of(true, false, 0, 10));
        assertEquals("能量不足必须判 ENERGY_LACK（第三段）", IconState.ENERGY_LACK, IconState.of(true, true, 5, 10));
        assertEquals("四段全过才是就绪", IconState.READY, IconState.of(true, true, 50, 0));
    }

    /** 能量恰好等于消耗时判定为就绪。 */
    @Test
    public void energyExactlyAtCostIsReady() {
        assertEquals(IconState.READY, IconState.of(true, true, 10, 10));
    }

    /** 每个条件单独不满足时进入对应状态。 */
    @Test
    public void eachSegmentAloneIsSufficient() {
        assertEquals(IconState.COOLDOWN, IconState.of(false, true, 50, 10));
        assertEquals(IconState.DISABLED, IconState.of(true, false, 50, 10));
        assertEquals(IconState.ENERGY_LACK, IconState.of(true, true, 5, 10));
        assertEquals(IconState.READY, IconState.of(true, true, 50, 0));
    }

    /** 就绪沿用传入材质，禁用映射为屏障，冷却与能量不足映射为结构空位。 */
    @Test
    public void materialMappingIsFrozen() {
        assertEquals("就绪态必须沿用基础物品材质（不覆盖）", org.bukkit.Material.STONE,
                IconState.READY.material(org.bukkit.Material.STONE));
        assertEquals(org.bukkit.Material.BARRIER, IconState.DISABLED.material(org.bukkit.Material.STONE));
        assertEquals(org.bukkit.Material.STRUCTURE_VOID, IconState.COOLDOWN.material(org.bukkit.Material.STONE));
        assertEquals("冷却与能量不足共用同一材质（既有形态）", org.bukkit.Material.STRUCTURE_VOID,
                IconState.ENERGY_LACK.material(org.bukkit.Material.STONE));
    }

    /** 状态映射不依赖具体的就绪材质类型。 */
    @Test
    public void nonReadyMappingIgnoresTheReadyMaterial() {
        assertEquals(org.bukkit.Material.BARRIER, IconState.DISABLED.material(org.bukkit.Material.DIAMOND));
        assertEquals(org.bukkit.Material.STRUCTURE_VOID, IconState.COOLDOWN.material(org.bukkit.Material.DIAMOND));
    }
}
