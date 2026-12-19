package com.shadowHunterRolesPlugin.platform;

import com.shadowHunterRolesPlugin.core.Faction;

/**
 * 合成在场状态与阵营关系的敌对判定。
 * <p>仅考察目标方是否在场，与发起方模式无关，因此两玩家间的敌对关系是非对称的。
 */
public final class Hostility {

    private Hostility() {
    }

    /**
     * 判断 {@code selfFaction} 是否视 {@code otherFaction} 为敌人。
     * 目标方不在场时直接返回 false，否则按 {@link FactionRelation#isHostileTo} 判定。
     */
    public static boolean isHostileTo(Faction selfFaction, Faction otherFaction, boolean otherInPlay) {
        if (!otherInPlay) {
            return false;
        }
        return FactionRelation.isHostileTo(selfFaction, otherFaction);
    }

    /** 判断 {@code first} 是否视 {@code second} 为敌人。 */
    public static boolean isHostile(Faction first, Faction second, boolean secondInPlay) {
        return isHostileTo(first, second, secondInPlay);
    }
}