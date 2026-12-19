package com.shadowHunterRolesPlugin.platform;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验 {@link CombatPresence} 的在场判定真值，创造与旁观模式不参与敌对判定。 */
public class CombatPresenceTest {

    /** 创造与旁观模式视为不在场。 */
    @Test
    public void creativeAndSpectatorDoNotParticipate() {
        assertFalse("创造模式不在场", CombatPresence.participates(GameMode.CREATIVE));
        assertFalse("旁观模式不在场", CombatPresence.participates(GameMode.SPECTATOR));
    }

    /** 生存与冒险模式视为在场。 */
    @Test
    public void survivalAndAdventureParticipate() {
        assertTrue("生存模式在场", CombatPresence.participates(GameMode.SURVIVAL));
        assertTrue("冒险模式在场", CombatPresence.participates(GameMode.ADVENTURE));
    }

    /** 游戏模式为 {@code null} 时按在场处理。 */
    @Test
    public void nullModeCountsAsParticipating() {
        assertTrue("查不到模式 ⇒ 交由阵营口径", CombatPresence.participates((GameMode) null));
    }

    /** 玩家对象为 {@code null} 时按在场处理。 */
    @Test
    public void offlinePlayerCountsAsParticipating() {
        assertTrue("离线者读不到模式 ⇒ 按在场处理", CombatPresence.participates((Player) null));
    }
}
