package com.shadowHunterRolesPlugin.platform;

import com.shadowHunterRolesPlugin.core.Faction;

/**
 * 阵营敌对关系判定。双方均有明确阵营且相同时不敌对，其余情况（含 {@link Faction#UNKNOWN} 或 null）视为敌对。
 */
public final class FactionRelation {

    private FactionRelation() {
    }

    public static boolean hasFaction(Faction faction) {
        return faction != null && faction != Faction.UNKNOWN;
    }

    public static boolean isHostile(Faction selfFaction, Faction otherFaction) {
        return !(hasFaction(selfFaction) && hasFaction(otherFaction) && selfFaction == otherFaction);
    }

    public static boolean isHostileTo(Faction selfFaction, Faction otherFaction) {
        return isHostile(selfFaction, otherFaction);
    }
}
