package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/**
 * 猎手的音效工具，无状态，只把各技能的时刻映射成原版音效。
 * 不读也不写任何状态，传入 {@code null} 时静默返回。
 */
public final class HunterSound {

    private HunterSound() {
    }

    /** 敌人被初次标记时播铁砧落地音，冷却刷新的重复标记不播。 */
    public static void anvilLandHunterPreyMarkSound(World world, Location at) {
        play(world, at, Sound.BLOCK_ANVIL_LAND, 1f, 1f);
    }

    /** 被标记的敌人挨普攻时播 2 倍速的僵尸村民转变音。 */
    public static void zombieVillagerCureFastHunterGrudgeMarkedHitSound(World world, Location at) {
        play(world, at, Sound.ENTITY_ZOMBIE_VILLAGER_CURE, 1f, DOUBLE_SPEED_PITCH);
    }

    public static final float DOUBLE_SPEED_PITCH = 2f;

    /** 拉回引导时播 2 倍速的弩蓄力音，引导时长由调用方控制。 */
    public static void crossbowLoadHunterPullChannelSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 1f, DOUBLE_SPEED_PITCH);
    }

    /** 拉回投出时播三叉戟投出音。 */
    public static void tridentThrowHunterPullCastSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_THROW, 1f, 1.2f);
    }

    /** 拉回命中敌人时播三叉戟命中音。 */
    public static void tridentHitHunterPullImpactSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_HIT, 1f, 1.1f);
        play(world, at, Sound.ITEM_TRIDENT_RETURN, 0.5f, 1.6f);
    }

    /** 拉回命中后再次释放加速拖拽时播激流音。 */
    public static void riptideHunterPullAccelerateSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.9f, 1.4f);
    }

    /** 扑击突进时播激流冲刺的破空音。 */
    public static void riptideHunterPounceDashSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 1.3f);
    }

    /** 扑击撕咬时播唤魔者尖牙咬合音。 */
    public static void evokerFangsHunterPounceBiteSound(World world, Location at) {
        play(world, at, Sound.ENTITY_EVOKER_FANGS_ATTACK, 1f, 1.2f);
    }

    /** 遁形开启时播三叉戟落雷音。 */
    public static void tridentThunderHunterStealthCastSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_THUNDER, 1f, 1f);
        play(world, at, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8f, 1.1f);
    }

    private static void play(World world, Location at, Sound sound, float volume, float pitch) {
        if (world == null || at == null || sound == null) {
            return;
        }
        world.playSound(at, sound, volume, pitch);
    }
}
