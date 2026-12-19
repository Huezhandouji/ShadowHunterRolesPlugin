package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/** 「林」的静态音效工具。 */
public final class LinSound {

    private LinSound() {
    }

    // ===== 铁血镇压者 =====

    public static void ironBloodShatterSound(World world, Location at) {
        play(world, at, Sound.ENTITY_ITEM_BREAK, 1f, 0.85f);
        play(world, at, Sound.ITEM_SHIELD_BREAK, 0.55f, 1.4f);
    }

    public static void ironBloodImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.7f, 0.75f);
    }

    // ===== 开普勒装置 =====

    public static void keplerSiphonSound(World world, Location at) {
        play(world, at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.28f, 1.75f);
    }

    // ===== 殉道 =====

    public static void martyrSound(World world, Location at) {
        play(world, at, Sound.BLOCK_BELL_RESONATE, 1f, 0.7f);
        play(world, at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35f, 1.6f);
        play(world, at, Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 0.8f);
    }

    // ===== 三重打击 =====

    public static void tripleStrikeCastSound(World world, Location at) {
        play(world, at, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1f);
        play(world, at, Sound.BLOCK_CONDUIT_ACTIVATE, 0.6f, 1.25f);
        play(world, at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.6f);
    }

    public static void tripleStrikeExplosionSound(World world, Location at) {
        play(world, at, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.2f);
        play(world, at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.7f, 1.45f);
        play(world, at, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.55f, 1.6f);
    }

    public static void tripleStrikeFinisherSound(World world, Location at) {
        tripleStrikeExplosionSound(world, at);
        play(world, at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.45f, 1.35f);
        play(world, at, Sound.BLOCK_BELL_RESONATE, 0.55f, 1.15f);
        play(world, at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 2.0f);
    }

    // ===== 影袭 =====

    public static void shadowRaidDashSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.8f, 1.5f);
        play(world, at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.45f, 1.7f);
    }

    public static void shadowRaidHitSound(World world, Location at) {
        play(world, at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.5f);
        play(world, at, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 0.7f, 1.2f);
    }

    // ===== 透骨钉 =====

    public static void boneNailChargeSound(World world, Location at) {
        play(world, at, Sound.BLOCK_BEACON_POWER_SELECT, 0.18f, 1.9f);
    }

    public static void boneNailShotSound(World world, Location at) {
        play(world, at, Sound.ENTITY_BLAZE_HURT, 1f, 1.5f);
        play(world, at, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 0.85f, 1.5f);
    }

    public static void boneNailHitSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_HIT, 1f, 1.35f);
        play(world, at, Sound.BLOCK_ANVIL_LAND, 0.45f, 1.7f);
    }

    public static void boneNailWallStopSound(World world, Location at) {
        play(world, at, Sound.BLOCK_STONE_BREAK, 1f, 0.6f);
        play(world, at, Sound.ENTITY_ITEM_BREAK, 0.6f, 0.7f);
        play(world, at, Sound.BLOCK_COPPER_HIT, 0.9f, 1.4f);
    }

    /** 播放透骨钉就绪三连提示的第 1 声，后两声由调用方按相对刻偏移调度。 */
    public static void boneNailReadyShiftSound(World world, Location at) {
        play(world, at, Sound.BLOCK_PISTON_EXTEND, 0.9f, 1.5f);
    }

    public static void boneNailReadyContractSound(World world, Location at) {
        play(world, at, Sound.BLOCK_PISTON_CONTRACT, 0.9f, 2f);
    }

    public static void boneNailReadyBlazeSound(World world, Location at) {
        play(world, at, Sound.ENTITY_BLAZE_HURT, 0.8f, 2f);
    }

    public static final int READY_CONTRACT_DELAY_TICKS = 6;

    public static final int READY_BLAZE_DELAY_TICKS = 8;

    private static void play(World world, Location at, Sound sound, float volume, float pitch) {
        if (world == null || at == null || sound == null) {
            return;
        }
        world.playSound(at, sound, volume, pitch);
    }
}
