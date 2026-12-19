package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/** 「抗争」的静态音效工具。 */
public final class ResistSound {

    private ResistSound() {
    }

    // ===== 主武器 =====

    public static void mainHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.65f, 1.45f);
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.75f);
    }

    public static void swordQiSplash(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.35f, 1.8f);
    }

    // ===== 谷底的怒吼 =====

    public static void roar(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.0f);
        world.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 0.7f, 0.85f);
    }

    public static void controlBreak(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.35f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.8f, 0.9f);
    }

    public static void swordsErupt(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.7f);
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.9f, 0.6f);
    }

    // ===== 命运的征服 =====

    public static void conquestCharge(World world, Location at, int step) {
        if (world == null || at == null) {
            return;
        }
        float pitch = 0.7f + Math.max(0, Math.min(4, step)) * 0.12f;
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.55f, pitch);
        if (step >= 2) {
            world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.35f, pitch + 0.3f);
        }
    }

    public static void conquestSlash(World world, Location at, int stage) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 0.65f);
        world.playSound(at, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.9f, 1.1f);
        if (stage >= 3) {
            world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.8f);
        }
    }

    public static void conquestHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 1.0f, 0.95f);
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.8f, 1.25f);
    }

    // ===== 被欺压者的咆哮 =====

    public static void rampageCharge(World world, Location at, int step) {
        if (world == null || at == null) {
            return;
        }
        float pitch = 0.85f - Math.max(0, Math.min(3, step)) * 0.08f;
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.7f, pitch);
    }

    public static void rampageDash(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_TRIDENT_RIPTIDE_2, 1.0f, 0.8f);
        world.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 0.5f, 0.7f);
    }

    public static void rampageLanding(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.7f);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 0.85f);
        world.playSound(at, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.0f, 0.6f);
    }

    // ===== 斗争被动 =====

    public static void tierUp(World world, Location at, int tier) {
        if (world == null || at == null || tier <= 0) {
            return;
        }
        int t = Math.min(8, tier);
        float pitch = 0.75f + t * 0.11f;
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.75f, pitch);
        world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 0.5f, pitch);
        if (t >= 7) {
            world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.35f, pitch + 0.25f);
        }
    }

    public static void ringPulse(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 0.35f, 1.6f);
    }
}
