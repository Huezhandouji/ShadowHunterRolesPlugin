package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/** 「特克」的静态音效工具。 */
public final class TekSound {

    private TekSound() {
    }

    // ===== 主武器「逆命天理」 =====

    public static void tridentHitSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_HIT, 0.9f, 1.25f);
    }

    public static void tridentTrueHitSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_THUNDER, 0.35f, 1.6f);
    }

    public static void chargeStartSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.7f, 0.9f);
    }

    public static void chargeUpNote(World world, Location at, int index, int total) {
        int steps = Math.max(1, total);
        int clamped = Math.max(0, Math.min(index, steps - 1));
        float pitch = 0.7f + (1.2f * clamped / steps);
        play(world, at, Sound.BLOCK_NOTE_BLOCK_HARP, 0.9f, pitch);
        play(world, at, Sound.BLOCK_BEACON_POWER_SELECT, 0.25f, pitch);
    }

    public static void chargeArmedSound(World world, Location at) {
        play(world, at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.9f);
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.6f, 1.7f);
    }

    public static void chargeAbortSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
    }

    public static void dashLaunchSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_3, 1f, 1.1f);
    }

    public static void dashImpactSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RETURN, 0.9f, 1.3f);
    }

    public static void dashReadySound(World world, Location at) {
        play(world, at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.8f);
    }

    // ===== 被动「逆转天意」 =====

    public static void destinyTickSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BIT, 0.45f, 1.9f);
    }

    public static void destinyShieldSound(World world, Location at) {
        play(world, at, Sound.ITEM_TOTEM_USE, 0.6f, 1.5f);
        play(world, at, Sound.BLOCK_BEACON_POWER_SELECT, 0.8f, 1.2f);
    }

    // ===== 刺霄 =====

    public static void xiaoThrustSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.9f, 1.4f);
        play(world, at, Sound.ENTITY_ARROW_SHOOT, 0.6f, 1.6f);
    }

    public static void xiaoBlinkSound(World world, Location at) {
        play(world, at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.5f);
    }

    public static void xiaoBlockedSound(World world, Location at) {
        play(world, at, Sound.BLOCK_ANVIL_LAND, 0.35f, 1.9f);
    }

    // ===== 落岳 =====

    public static void yueLeapSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.8f, 1.5f);
    }

    public static void yueAccelerateSound(World world, Location at) {
        play(world, at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.9f, 0.8f);
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 1.4f);
    }

    public static void yueImpactSound(World world, Location at) {
        play(world, at, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.1f);
        play(world, at, Sound.BLOCK_STONE_BREAK, 1f, 0.7f);
    }

    public static void yueAbortSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.6f);
    }

    // ===== 真理之刺 =====

    public static void verdictCastSound(World world, Location at) {
        play(world, at, Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.85f);
        play(world, at, Sound.ITEM_TRIDENT_THUNDER, 0.8f, 0.9f);
    }

    public static void verdictStrikeSound(World world, Location at) {
        play(world, at, Sound.ENTITY_WITHER_HURT, 0.6f, 1.6f);
    }

    public static void verdictConsumeSound(World world, Location at) {
        play(world, at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.9f, 1.4f);
        play(world, at, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
    }

    public static void verdictLockedSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BASS, 0.7f, 0.7f);
    }

    public static void truthUnlockedAlertSound(World world, Location at) {
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.2f);
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.5f);
        play(world, at, Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.9f);
        play(world, at, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.4f);
    }

    private static void play(World world, Location at, Sound sound, float volume, float pitch) {
        if (world == null || at == null || sound == null) {
            return;
        }
        world.playSound(at, sound, volume, pitch);
    }
}
