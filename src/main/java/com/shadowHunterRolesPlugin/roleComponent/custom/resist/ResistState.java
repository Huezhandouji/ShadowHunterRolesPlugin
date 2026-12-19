package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 「抗争」的跨组件静态状态，持有施法锁与增益保护窗口，用于协调主动技能施放期间对主武器、其它技能与被动增益刷新的互斥而不形成组件依赖环。 */
public final class ResistState {

    private ResistState() {
    }

    private static final Map<UUID, Integer> LOCK_UNTIL = new ConcurrentHashMap<>();

    private static final Map<UUID, Integer> BUFF_PROTECT_UNTIL = new ConcurrentHashMap<>();

    /** 对指定玩家施加持续 {@code ticks} 刻的施法锁。 */
    public static void lock(Player player, int nowTick, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        LOCK_UNTIL.put(player.getUniqueId(), nowTick + ticks);
    }

    public static boolean isLocked(Player player, int nowTick) {
        if (player == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        Integer until = LOCK_UNTIL.get(id);
        if (until == null) {
            return false;
        }
        if (nowTick >= until) {
            LOCK_UNTIL.remove(id, until);
            return false;
        }
        return true;
    }

    public static void unlock(Player player) {
        if (player != null) {
            LOCK_UNTIL.remove(player.getUniqueId());
        }
    }

    public static void protectBuffs(Player player, int nowTick, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        BUFF_PROTECT_UNTIL.put(player.getUniqueId(), nowTick + ticks);
    }

    public static boolean buffsProtected(Player player, int nowTick) {
        if (player == null) {
            return false;
        }
        UUID id = player.getUniqueId();
        Integer until = BUFF_PROTECT_UNTIL.get(id);
        if (until == null) {
            return false;
        }
        if (nowTick >= until) {
            BUFF_PROTECT_UNTIL.remove(id, until);
            return false;
        }
        return true;
    }

    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        LOCK_UNTIL.remove(id);
        BUFF_PROTECT_UNTIL.remove(id);
    }

    public static int lockCount() {
        return LOCK_UNTIL.size();
    }
}
