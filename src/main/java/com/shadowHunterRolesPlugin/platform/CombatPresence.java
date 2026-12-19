package com.shadowHunterRolesPlugin.platform;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;

/**
 * 敌对判定的在场规则，创造和旁观模式玩家不作为可攻击目标。
 */
public final class CombatPresence {

    private CombatPresence() {
    }

    /** 判断目标游戏模式是否参与战斗，null 视为在场。 */
    public static boolean participates(GameMode mode) {
        return mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR;
    }

    /** 判断目标玩家是否参与战斗，离线或 null 时按在场处理。 */
    public static boolean participates(Player player) {
        return player == null || participates(player.getGameMode());
    }
}
