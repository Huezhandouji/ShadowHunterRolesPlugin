package com.shadowHunterRolesPlugin.roleComponent.custom.raven;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/** 「绯红渡鸦」的静态音效工具。 */
public final class RavenSound {

    private RavenSound() {
    }

    // ===== 散华左轮射击 =====

    public static void ravenRevolverShotSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_SHOOT, 1f, 1.15f);
        play(world, at, Sound.ENTITY_ARROW_SHOOT, 0.55f, 1.6f);
        play(world, at, Sound.ENTITY_BLAZE_HURT, 0.6f, 2f);
    }

    public static void ravenRevolverDryFireSound(World world, Location at) {
        play(world, at, Sound.BLOCK_LEVER_CLICK, 0.7f, 0.6f);
        play(world, at, Sound.BLOCK_DISPENSER_FAIL, 0.4f, 1.4f);
    }

    public static void ravenBulletHitSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_HIT, 1f, 1.2f);
        play(world, at, Sound.ENTITY_ARROW_HIT_PLAYER, 0.6f, 1.5f);
    }

    public static void ravenBulletWallSound(World world, Location at) {
        play(world, at, Sound.BLOCK_STONE_BREAK, 0.45f, 1.7f);
        play(world, at, Sound.ENTITY_ITEM_BREAK, 0.3f, 1.3f);
    }

    // ===== 换弹 =====

    public static void ravenReloadStartSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_LOADING_START, 0.9f, 1.1f);
        play(world, at, Sound.BLOCK_PISTON_EXTEND, 0.85f, 1.5f);
    }

    public static void ravenReloadClipSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.7f, 1.25f);
    }

    public static void ravenReloadFinishSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_LOADING_END, 0.95f, 1.1f);
    }

    public static void ravenReloadInterruptSound(World world, Location at) {
        play(world, at, Sound.BLOCK_DISPENSER_FAIL, 0.6f, 1.1f);
    }

    // ===== 浮空机动 =====

    public static void ravenHoverEnterSound(World world, Location at) {
        play(world, at, Sound.ENTITY_BREEZE_WHIRL, 0.5f, 1.3f);
        play(world, at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.35f, 1.9f);
    }

    public static void ravenHoverExitSound(World world, Location at) {
        play(world, at, Sound.ENTITY_BREEZE_IDLE_AIR, 0.4f, 0.85f);
    }

    public static void ravenHoverDropSound(World world, Location at) {
        play(world, at, Sound.ENTITY_BREEZE_SLIDE, 0.7f, 0.9f);
        play(world, at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.4f, 0.7f);
    }

    public static void ravenAirDashSound(World world, Location at) {
        play(world, at, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.75f, 1.5f);
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.7f, 1.6f);
    }

    public static void ravenAirQuickLoadSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_QUICK_CHARGE_3, 0.8f, 1.4f);
    }

    public static void ravenAimModeToggleSound(World world, Location at, boolean lockMode) {
        play(world, at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.85f, lockMode ? 1.4f : 1.8f);
    }

    // ===== 锁定射击 =====

    public static void ravenLockChargeSound(World world, Location at) {
        play(world, at, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.65f, 1.5f);
    }

    public static void ravenLockOnSound(World world, Location at) {
        play(world, at, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 1.25f);
        play(world, at, Sound.BLOCK_BEACON_POWER_SELECT, 0.5f, 1.6f);
    }

    public static void ravenLockNoTargetSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
    }

    public static void ravenLockSuccessSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BELL, 0.9f, 1.4f);
        play(world, at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.5f, 1.9f);
    }

    public static void ravenLockVolleySound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_SHOOT, 0.7f, 1.45f);
    }

    // ===== 机动充能 =====

    public static void ravenChargeStoredSound(World world, Location at) {
        play(world, at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.55f, 1.5f);
    }

    public static void ravenChargeFromKillSound(World world, Location at) {
        play(world, at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.85f, 1.6f);
        play(world, at, Sound.ENTITY_PLAYER_LEVELUP, 0.35f, 1.8f);
    }

    // ===== 升空突袭 =====

    public static void ravenSkyStrikeLaunchSound(World world, Location at) {
        play(world, at, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.9f, 1.35f);
        play(world, at, Sound.ENTITY_BREEZE_SHOOT, 0.7f, 1.2f);
    }

    public static void ravenSkyStrikeHitSound(World world, Location at) {
        play(world, at, Sound.ENTITY_WIND_CHARGE_WIND_BURST, 0.85f, 1.4f);
        play(world, at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.6f, 1.5f);
    }

    // ===== 死亡之眼 =====

    public static void ravenDeathEyeJumpSound(World world, Location at) {
        play(world, at, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 1.6f);
        play(world, at, Sound.ENTITY_ENDER_EYE_LAUNCH, 0.7f, 1.2f);
    }

    public static void ravenDeathEyeReloadSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_LOADING_END, 1f, 1.3f);
        play(world, at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.5f, 1.5f);
    }

    public static void ravenDeathEyeLifeStealSound(World world, Location at) {
        play(world, at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.9f);
    }

    public static void ravenDeathEyeRefreshSound(World world, Location at) {
        play(world, at, Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.8f);
    }

    // ===== 涅斯捷罗夫筋斗 =====

    public static void ravenSomersaultLaunchSound(World world, Location at) {
        play(world, at, Sound.ITEM_MACE_SMASH_AIR, 0.9f, 0.9f);
        play(world, at, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.7f, 1.3f);
    }

    public static void ravenSomersaultDiveSound(World world, Location at) {
        play(world, at, Sound.ENTITY_PHANTOM_SWOOP, 0.85f, 0.8f);
        play(world, at, Sound.ENTITY_BREEZE_SLIDE, 0.55f, 0.9f);
    }

    public static void ravenSomersaultLandSound(World world, Location at) {
        play(world, at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1f, 0.85f);
        play(world, at, Sound.ENTITY_GENERIC_EXPLODE, 0.85f, 0.75f);
        play(world, at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.35f, 1.7f);
    }

    // ===== 落地冲击 =====

    public static void ravenLandingImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.1f);
        play(world, at, Sound.BLOCK_ANVIL_LAND, 0.6f, 1.4f);
    }

    public static void ravenLandingHasteSound(World world, Location at) {
        play(world, at, Sound.ENTITY_BREEZE_JUMP, 0.7f, 1.3f);
    }

    // ===== 装备 =====

    public static void ravenEquipLeatherSound(World world, Location at) {
        play(world, at, Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.9f, 1f);
    }

    public static void ravenEquipNetheriteSound(World world, Location at) {
        play(world, at, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.85f, 1.1f);
    }

    private static void play(World world, Location at, Sound sound, float volume, float pitch) {
        if (world == null || at == null || sound == null) {
            return;
        }
        world.playSound(at, sound, volume, pitch);
    }
}
