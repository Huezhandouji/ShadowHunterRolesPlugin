package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/** 艾尔伯特的静态音效工具。 */
public final class AlbertSound {

    private AlbertSound() {
    }

    public static void ironGolemAttackAlbertGunbladeMeleeImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.85f, 1.25f);
        play(world, at, Sound.BLOCK_ANVIL_LAND, 0.45f, 1.6f);
    }

    public static void crossbowShootAlbertGunbladeShotSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_SHOOT, 1f, 0.75f);
        play(world, at, Sound.BLOCK_PISTON_EXTEND, 0.7f, 0.9f);
    }

    public static void netheriteHitAlbertGunbladeShotImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.9f, 1.1f);
        play(world, at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.7f, 1.3f);
    }

    public static void clickEmptyAlbertGunbladeDryFireSound(World world, Location at) {
        play(world, at, Sound.UI_BUTTON_CLICK, 0.8f, 0.6f);
        play(world, at, Sound.BLOCK_LEVER_CLICK, 0.6f, 0.7f);
    }

    public static void reloadAlbertGunbladeMagazineSound(World world, Location at) {
        play(world, at, Sound.ITEM_CROSSBOW_LOADING_MIDDLE, 0.6f, 1.5f);
        play(world, at, Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.4f, 1.7f);
    }

    public static void elderGuardianCurseAlbertHuntTargetSound(World world, Location at) {
        play(world, at, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.7f, 1.35f);
        play(world, at, Sound.BLOCK_BELL_USE, 0.5f, 0.7f);
    }

    public static void latchAlbertPartLoadedSound(World world, Location at) {
        play(world, at, Sound.BLOCK_IRON_DOOR_CLOSE, 0.45f, 1.9f);
    }

    public static void beaconActivateAlbertAutoDeploySound(World world, Location at) {
        play(world, at, Sound.BLOCK_BEACON_ACTIVATE, 0.85f, 1.4f);
        play(world, at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1.2f);
    }

    public static void fireworkShootAlbertDroneLaunchSound(World world, Location at) {
        play(world, at, Sound.ENTITY_FIREWORK_ROCKET_SHOOT, 0.85f, 1.35f);
        play(world, at, Sound.ITEM_TRIDENT_THROW, 0.55f, 1.5f);
    }

    public static void critAlbertDroneImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.9f, 1.2f);
        play(world, at, Sound.BLOCK_NETHERITE_BLOCK_BREAK, 0.5f, 1.4f);
    }

    public static void tridentReturnAlbertDroneReturnSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RETURN, 0.45f, 1.6f);
    }

    public static void glassBreakAlbertDroneDownSound(World world, Location at) {
        play(world, at, Sound.BLOCK_GLASS_BREAK, 0.8f, 1.3f);
        play(world, at, Sound.ENTITY_ITEM_BREAK, 0.6f, 1.1f);
    }

    public static void shieldBlockAlbertOverResponseSound(World world, Location at) {
        play(world, at, Sound.ITEM_SHIELD_BLOCK, 1f, 0.85f);
        play(world, at, Sound.BLOCK_ANVIL_LAND, 0.6f, 1.4f);
    }

    public static void conduitActivateAlbertAssembleCastSound(World world, Location at) {
        play(world, at, Sound.BLOCK_CONDUIT_ACTIVATE, 0.9f, 1.2f);
        play(world, at, Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.1f);
    }

    public static void eyeOfEnderAlbertSentryDeploySound(World world, Location at) {
        play(world, at, Sound.BLOCK_END_PORTAL_FRAME_FILL, 0.8f, 1.3f);
        play(world, at, Sound.ENTITY_ENDER_EYE_LAUNCH, 0.7f, 1.1f);
    }

    public static void bellAlbertSentryAlarmSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.6f);
        play(world, at, Sound.BLOCK_BELL_RESONATE, 0.9f, 1.5f);
    }

    public static void fireworkLaunchAlbertHuntOrderCastSound(World world, Location at) {
        play(world, at, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.1f);
        play(world, at, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 0.8f, 1.0f);
    }

    public static void witherShootAlbertHuntOrderImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_WITHER_SHOOT, 0.9f, 1.4f);
        play(world, at, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.7f, 1.2f);
    }

    public static void riptideAlbertOverdriveDashSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 1.15f);
        play(world, at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.75f, 1.4f);
    }

    public static void trapdoorAlbertDecoyPlaceSound(World world, Location at) {
        play(world, at, Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.85f, 0.8f);
        play(world, at, Sound.BLOCK_PISTON_CONTRACT, 0.6f, 1.2f);
    }

    public static void explodeAlbertDecoySound(World world, Location at) {
        play(world, at, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.2f);
        play(world, at, Sound.ENTITY_WARDEN_ROAR, 0.6f, 1.5f);
    }

    public static void wardenChargeAlbertOverloadCastSound(World world, Location at) {
        play(world, at, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1f, 1.0f);
        play(world, at, Sound.ENTITY_WITHER_AMBIENT, 0.7f, 1.4f);
    }

    public static void witherChargeAlbertKamikazeChargeSound(World world, Location at) {
        play(world, at, Sound.ENTITY_WITHER_SHOOT, 0.7f, 1.7f);
    }

    public static void dragonFireballAlbertKamikazeExplodeSound(World world, Location at) {
        play(world, at, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1f, 1.2f);
        play(world, at, Sound.PARTICLE_SOUL_ESCAPE, 0.8f, 0.9f);
    }

    public static void beaconDeactivateAlbertOverloadEndSound(World world, Location at) {
        play(world, at, Sound.BLOCK_BEACON_DEACTIVATE, 0.9f, 1.2f);
    }

    private static void play(World world, Location at, Sound sound, float volume, float pitch) {
        if (world == null || at == null || sound == null) {
            return;
        }
        world.playSound(at, sound, volume, pitch);
    }
}
