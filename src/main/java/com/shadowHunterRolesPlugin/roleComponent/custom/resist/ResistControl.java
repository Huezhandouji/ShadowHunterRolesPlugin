package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 「抗争」的控制状态位掩码判定工具，用于在引导前后区分敌方控制与自身引导减速，判断是否成功解控。 */
public final class ResistControl {

    public static final int BIT_STUN = 1;

    public static final int BIT_SILENCE = 1 << 1;

    public static final int BIT_SLOWNESS = 1 << 2;

    public static final int BIT_JUMP_LOCK = 1 << 3;

    public static final int BIT_BLINDNESS = 1 << 4;

    public static final int BIT_DARKNESS = 1 << 5;

    public static final int BIT_WEAKNESS = 1 << 6;

    public static final int BIT_FATIGUE = 1 << 7;

    public static final int BIT_NAUSEA = 1 << 8;

    private ResistControl() {
    }

    /** 采集目标当前的控制状态位掩码，无控制时返回 0。 */
    public static int maskOf(BuffComponent buff, Player player) {
        if (player == null) {
            return 0;
        }
        int mask = 0;
        if (buff != null) {
            if (buff.has(BuffType.STUN)) {
                mask |= BIT_STUN;
            }
            if (buff.has(BuffType.SILENCE)) {
                mask |= BIT_SILENCE;
            }
        }
        if (player.getPotionEffect(PotionEffectType.SLOWNESS) != null) {
            mask |= BIT_SLOWNESS;
        }
        PotionEffect jump = player.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (jump != null && jump.getAmplifier() < 0) {
            mask |= BIT_JUMP_LOCK;      
        }
        if (player.getPotionEffect(PotionEffectType.BLINDNESS) != null) {
            mask |= BIT_BLINDNESS;
        }
        if (player.getPotionEffect(PotionEffectType.DARKNESS) != null) {
            mask |= BIT_DARKNESS;
        }
        if (player.getPotionEffect(PotionEffectType.WEAKNESS) != null) {
            mask |= BIT_WEAKNESS;
        }
        if (player.getPotionEffect(PotionEffectType.MINING_FATIGUE) != null) {
            mask |= BIT_FATIGUE;
        }
        if (player.getPotionEffect(PotionEffectType.NAUSEA) != null) {
            mask |= BIT_NAUSEA;
        }
        return mask;
    }

    public static boolean hasAnyControl(int mask) {
        return mask != 0;
    }

    /** 判断解控前存在控制且解控后完全清空，避免未受控时误触发挣脱台词。 */
    public static boolean isSuccessfullyCleared(int before, int after) {
        return before != 0 && after == 0;
    }

    public static int remaining(int before, int after) {
        return before & after;
    }

    public static String describe(int mask) {
        if (mask == 0) {
            return "NONE";
        }
        StringBuilder sb = new StringBuilder();
        append(sb, mask, BIT_STUN, "STUN");
        append(sb, mask, BIT_SILENCE, "SILENCE");
        append(sb, mask, BIT_SLOWNESS, "SLOWNESS");
        append(sb, mask, BIT_JUMP_LOCK, "JUMP_LOCK");
        append(sb, mask, BIT_BLINDNESS, "BLINDNESS");
        append(sb, mask, BIT_DARKNESS, "DARKNESS");
        append(sb, mask, BIT_WEAKNESS, "WEAKNESS");
        append(sb, mask, BIT_FATIGUE, "FATIGUE");
        append(sb, mask, BIT_NAUSEA, "NAUSEA");
        return sb.toString();
    }

    private static void append(StringBuilder sb, int mask, int bit, String name) {
        if ((mask & bit) == 0) {
            return;
        }
        if (sb.length() > 0) {
            sb.append('+');
        }
        sb.append(name);
    }
}
