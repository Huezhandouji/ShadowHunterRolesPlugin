package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/** 「芹泽沙耶香」的静态音效工具。 */
public final class SayakaSound {

    private SayakaSound() {
    }

    // ===== 主武器与居合 =====

    public static void meleeHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.1f);
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.5f, 0.9f);
    }

    public static void chargeLoad(World world, Location at, int level) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.9f, 0.8f + 0.15f * Math.max(1, level));
        world.playSound(at, Sound.ITEM_TRIDENT_RIPTIDE_1, 0.5f, 1.4f);
    }

    public static void chargeConsumed(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.6f, 1.5f);
    }

    public static void chargeDenied(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.6f, 0.7f);
    }

    public static void iaiChargeTick(World world, Location at, int step) {
        if (world == null || at == null) {
            return;
        }
        int s = Math.max(0, Math.min(4, step));
        float pitch = 0.75f + 0.11f * s;
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.30f, pitch);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.16f, pitch + 0.45f);
        if (s >= 3) {
            world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 0.12f, 1.2f + 0.1f * s);
        }
    }

    public static void iaiReady(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 0.75f, 1.55f);
        world.playSound(at, Sound.ITEM_TRIDENT_RETURN, 0.55f, 1.15f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.5f, 1.9f);
    }

    public static void sheathePrep(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_TRIDENT_RETURN, 0.8f, 1.3f);
    }

    public static void sheathed(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 0.7f, 0.8f);
    }

    public static void drawn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.8f, 1.3f);
        world.playSound(at, Sound.ITEM_TRIDENT_RETURN, 0.5f, 1.6f);
    }

    public static void iai(World world, Location at, boolean defensive) {
        if (world == null || at == null) {
            return;
        }
        if (defensive) {
            world.playSound(at, Sound.ITEM_TRIDENT_HIT, 1.0f, 1.2f);
            world.playSound(at, Sound.BLOCK_ANVIL_LAND, 0.5f, 1.6f);
        } else {
            world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.35f);
            world.playSound(at, Sound.ITEM_MACE_SMASH_AIR, 0.6f, 1.4f);
        }
    }

    public static void immuneShield(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 1.8f);
    }

    // ===== 失衡与爆发 =====

    public static void imbalanceHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.35f, 1.7f);
    }

    public static void imbalanceDecay(World world, Location at, int remaining) {
        if (world == null || at == null) {
            return;
        }
        float pitch = 0.75f + Math.max(0, Math.min(remaining, 10)) * 0.03f;
        world.playSound(at, Sound.BLOCK_SOUL_SAND_STEP, 0.28f, pitch);
    }

    public static void burstTriggered(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_TRIDENT_THUNDER, 1.0f, 0.9f);
        world.playSound(at, Sound.ENTITY_WITHER_SHOOT, 0.7f, 1.2f);
    }

    public static void burstTick(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_WITHER_HURT, 0.25f, 1.8f);
    }

    // ===== 笼手 =====

    public static void chargeStored(World world, Location at, boolean fromBurst) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, fromBurst ? 0.8f : 0.45f, fromBurst ? 1.1f : 1.6f);
    }

    // ===== 影稳态榴弹 =====

    public static void grenadeFire(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_IRON_GOLEM_ATTACK, 0.85f, 0.62f);
        world.playSound(at, Sound.ITEM_MACE_SMASH_AIR, 0.65f, 0.85f);
        world.playSound(at, Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.7f);
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 0.35f, 1.6f);
    }

    public static void grenadeRecoil(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.45f, 0.75f);
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.3f, 0.55f);
    }

    public static void grenadeExplode(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.75f);
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 1.0f, 0.65f);
        world.playSound(at, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 0.8f, 1.2f);
        world.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.35f, 1.35f);
    }

    public static void fieldTick(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_AMBIENT, 0.35f, 0.6f);
    }

    public static void grenadeDenied(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.6f, 0.75f);
    }

    // ===== 瞬影连斩与剑刃风暴 =====

    public static void dash(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.7f, 1.5f);
        world.playSound(at, Sound.ITEM_TRIDENT_RIPTIDE_3, 0.8f, 1.1f);
    }

    public static void chainHit(World world, Location at, int chainIndex) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.0f + 0.12f * Math.max(0, chainIndex));
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 0.5f, 1.0f + 0.1f * Math.max(0, chainIndex));
    }

    public static void chainMissed(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_ANVIL_LAND, 0.4f, 0.6f);
    }

    public static void stormStage(World world, Location at, int stage) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.0f + 0.1f * Math.max(0, stage));
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND, 0.9f, 0.9f + 0.08f * Math.max(0, stage));
        world.playSound(at, Sound.ENTITY_WITHER_SHOOT, 0.45f, 1.3f);
    }

    public static void stormFinal(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 1.0f, 0.8f);
        world.playSound(at, Sound.ITEM_TRIDENT_THUNDER, 0.9f, 0.7f);
        world.playSound(at, Sound.ENTITY_WARDEN_ROAR, 0.6f, 1.2f);
    }

    public static void stormStart(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.4f);
        world.playSound(at, Sound.ITEM_TRIDENT_RETURN, 0.8f, 0.9f);
    }

    public static void stormLockOn(World world, Location at, int stage) {
        if (world == null || at == null) {
            return;
        }
        int s = Math.max(0, stage);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.55f, 1.35f + 0.08f * s);
        world.playSound(at, Sound.ENTITY_ARROW_HIT_PLAYER, 0.4f, 1.6f + 0.05f * s);
    }

    // ===== 回血粒子 =====

    public static void healthMoteArrive(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.35f, 1.7f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.2f, 2.0f);
    }
}
