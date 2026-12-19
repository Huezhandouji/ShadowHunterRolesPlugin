package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import org.bukkit.Material;

/** 热键栏图标的展示状态枚举，封装状态优先级判定与材质映射。 */
public enum IconState {
    COOLDOWN,
    DISABLED,
    ENERGY_LACK,
    READY;

    /** 按冷却、禁用、能量不足、就绪的优先级返回图标状态。 */
    public static IconState of(boolean ready, boolean canCast, int energy, int energyCost) {
        if (!ready) {
            return IconState.COOLDOWN;
        }
        if (!canCast) {
            return IconState.DISABLED;
        }
        if (energy < energyCost) {
            return IconState.ENERGY_LACK;
        }
        return IconState.READY;
    }

    /** 将状态映射为展示材质，禁用为屏障，冷却与能量不足为结构空位。 */
    public Material material(Material readyMaterial) {
        return switch (this) {
            case READY -> readyMaterial;
            case DISABLED -> Material.BARRIER;
            case COOLDOWN, ENERGY_LACK -> Material.STRUCTURE_VOID;
        };
    }
}
