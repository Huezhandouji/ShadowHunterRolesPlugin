package com.shadowHunterRolesPlugin.roleComponent.custom.seek;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;

/**
 * 寻我的剑声。技能在动作发生时调用，位移途中不循环播放。
 * 每击只播一次主声，强化命中、挑飞和刷新才叠一层短促的金属或晶体声。
 */
public final class SeekSounds {

    private SeekSounds() {
    }

    /** 两次横斩轻重交替，第三剑换成直刺。攻击序号从 1 开始，命中按整击汇总。 */
    public static void blade(Location at, int attackIndex, boolean empowered, boolean hit) {
        int step = attackIndex % 3;
        float volume = !hit ? 0.28f : empowered ? 0.55f : 0.38f;
        if (step == 0) {
            play(at, empowered ? Sound.ITEM_SPEAR_LUNGE_1 : Sound.ITEM_SPEAR_ATTACK,
                    volume, empowered ? 1.35f : 1.48f);
        } else {
            float pitch = step == 1 ? 1.35f : 1.57f;
            play(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, volume, empowered ? pitch - 0.24f : pitch);
        }
        if (empowered && hit) {
            play(at, Sound.BLOCK_AMETHYST_CLUSTER_HIT, 0.31f, 1.24f);
        }
    }

    /** 死与生。前冲有破风声，后撤用更轻的滑行声，方便辨别二段。 */
    public static void dashStart(Location at, boolean backward) {
        if (backward) {
            play(at, Sound.ENTITY_BREEZE_SLIDE, 0.52f, 1.52f);
        } else {
            play(at, Sound.ITEM_SPEAR_LUNGE_2, 0.60f, 1.32f);
        }
    }

    /** 落点回旋。路径和回旋同时命中也只出一次撞击声。 */
    public static void dashEnd(Location at, boolean backward, boolean hit) {
        play(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, hit ? 0.54f : 0.33f, backward ? 1.32f : 1.06f);
        if (hit) {
            play(at, Sound.ITEM_SPEAR_HIT, 0.32f, backward ? 1.32f : 1.15f);
        }
    }

    /** 理与义。起手短风声，挑飞成功才有上挑的重音。 */
    public static void launchStart(Location at) {
        play(at, Sound.ENTITY_WIND_CHARGE_THROW, 0.36f, 1.62f);
    }

    public static void launchEnd(Location at, boolean hit) {
        play(at, Sound.ITEM_SPEAR_ATTACK, 0.43f, 1.24f);
        if (hit) {
            play(at, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.45f, 1.18f);
        }
    }

    /** 追击通常紧接一次强化普攻，给剑声留出空间。 */
    public static void chase(Location at) {
        play(at, Sound.ENTITY_BREEZE_SLIDE, 0.28f, 1.74f);
    }

    /** 存在与消亡。吸气、双剑归位、阵纹散开分别与三个动作同步。 */
    public static void channelStart(Location at) {
        play(at, Sound.ENTITY_BREEZE_INHALE, 0.42f, 1.64f);
    }

    public static void channelRelease(Location at) {
        play(at, Sound.ITEM_ARMOR_EQUIP_GOLD, 0.52f, 1.28f);
        play(at, Sound.BLOCK_AMETHYST_BLOCK_PLACE, 0.44f, 1.13f);
    }

    public static void refreshBurst(Location at) {
        play(at, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.31f, 1.53f);
    }

    /** 闪金触发时的轻响，频率由持有标记的被动控制。 */
    public static void mark(Location at) {
        play(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.21f, 1.41f);
    }

    private static void play(Location at, Sound sound, float volume, float pitch) {
        World world = at == null ? null : at.getWorld();
        if (world != null) {
            world.playSound(at, sound, SoundCategory.PLAYERS, volume, pitch);
        }
    }
}
