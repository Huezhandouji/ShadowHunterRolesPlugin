package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;

/**
 * 冷识的音效工具，纯静态，只播放音效，不读状态，{@code world} 或 {@code at} 为 {@code null} 时静默返回。
 * 音色以钟、龙吟和凋灵、监守者三类低音为主，钟声音量压得很低，免得盖住其它音色。
 * 本类不持有任何字段，因为静态字段在插件启用前求值，只会得到 {@code null}。
 */
public final class LetheSound {

    private LetheSound() {
    }

    // ===== 主武器 =====

    /** 离弦，低沉的弓响叠一层凋灵短嘶。 */
    public static void bowShoot(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_ARROW_SHOOT, 0.9f, 0.72f);
        world.playSound(at, Sound.ENTITY_WITHER_SHOOT, 0.3f, 1.55f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.22f, 1.1f);
    }

    /** 箭命中，闷响加紫水晶被敲响的清脆一声。 */
    public static void arrowHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_ARROW_HIT, 0.85f, 1.0f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.45f, 1.35f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.3f, 1.9f);
    }

    /** 近战命中，挥击闷响加一声低紫晶体，比箭命中更贴身。 */
    public static void meleeHit(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.9f, 1.0f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.5f, 0.85f);
    }

    // ===== 共鸣圈 =====

    /** 共鸣圈生成，导管启动加一记低钟和幽灵低鸣。 */
    public static void ringSpawn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_CONDUIT_ACTIVATE, 0.6f, 0.88f);
        world.playSound(at, Sound.BLOCK_BELL_RESONATE, 0.14f, 0.55f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_SET_SPAWN, 0.65f, 0.8f);
        world.playSound(at, Sound.ENTITY_PHANTOM_AMBIENT, 0.25f, 0.9f);
    }

    /** 共鸣圈脉冲，每 0.25 秒一次。钟声不在这里，由共鸣组件按自己的节奏单独敲。 */
    public static void ringPulse(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_SOUL_SAND_STEP, 0.3f, 0.75f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.14f, 1.75f);
    }

    /** 共鸣圈的钟。节奏由调用方决定，待机 2.5 秒一记，圈在打中人时 1 秒一记。 */
    public static void ringBell(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BELL_RESONATE, 0.14f, 0.55f);
    }

    /** 共鸣圈散掉，信标熄灭、重生锚抽空加一声凋灵的痛。 */
    public static void ringExpire(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BEACON_DEACTIVATE, 0.6f, 0.7f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.55f, 0.85f);
        world.playSound(at, Sound.ENTITY_WITHER_HURT, 0.25f, 0.7f);
    }

    // ===== 遗忘 =====

    /** 遗忘落点，火把插进魂沙加末影之眼的启动声和一记钟。 */
    public static void forgetPlace(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_SOUL_SAND_PLACE, 0.9f, 0.65f);
        world.playSound(at, Sound.ENTITY_ENDER_EYE_LAUNCH, 0.7f, 0.75f);
        world.playSound(at, Sound.BLOCK_BELL_RESONATE, 0.18f, 0.5f);
        world.playSound(at, Sound.ENTITY_PHANTOM_AMBIENT, 0.35f, 0.7f);
    }

    /** 遗忘收回，三叉戟回归音叠一层抽空的闷响。 */
    public static void forgetReturn(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_TRIDENT_RETURN, 0.8f, 0.85f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.5f, 1.25f);
        world.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 0.45f, 0.8f);
    }

    // ===== 召圣 =====

    /** 抬升，导管启动加监守者蓄力和上升气流。 */
    public static void summonLift(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_CONDUIT_ACTIVATE, 0.65f, 0.9f);
        world.playSound(at, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.35f, 1.45f);
        world.playSound(at, Sound.ENTITY_BREEZE_JUMP, 0.45f, 0.85f);
    }

    /** 召回，三叉戟回归、激流和幻翼俯冲叠成一串由远到近的呼啸。 */
    public static void summonRecall(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_TRIDENT_RETURN, 0.9f, 1.35f);
        world.playSound(at, Sound.ITEM_TRIDENT_RIPTIDE_2, 0.6f, 1.45f);
        world.playSound(at, Sound.ENTITY_PHANTOM_SWOOP, 0.5f, 1.25f);
    }

    /** 超时自爆，五层从低到高叠成一根声柱，频率越低音量越大。 */
    public static void summonDetonate(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.8f);
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.0f, 0.7f);
        world.playSound(at, Sound.ENTITY_WARDEN_SONIC_BOOM, 0.55f, 1.15f);
        world.playSound(at, Sound.ENTITY_WITHER_SPAWN, 0.45f, 1.35f);
        world.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.45f, 0.8f);
    }

    // ===== 重塑 =====

    /** 重塑引导，低钟、重生锚充能和监守者蓄力，音量都压得很低。 */
    public static void reshapeChannel(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_BEACON_POWER_SELECT, 0.6f, 0.6f);
        world.playSound(at, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.45f, 0.55f);
        world.playSound(at, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.3f, 0.75f);
    }

    /** 重塑落地，重锤砸地为主，远雷、龙吟和监守者咆哮做注脚。 */
    public static void reshapeImpact(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.0f, 0.65f);
        world.playSound(at, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 0.7f);
        world.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.75f);
        world.playSound(at, Sound.ENTITY_WARDEN_ROAR, 0.35f, 1.15f);
    }

    /** 碎片浮空，旋风、气流和一记晶鸣，不用打击类音效。 */
    public static void reshapeFloat(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_BREEZE_WHIRL, 0.5f, 0.8f);
        world.playSound(at, Sound.ENTITY_BREEZE_IDLE_AIR, 0.35f, 1.25f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.25f, 1.55f);
    }

    // ===== 被动与装备 =====

    /** 进化升级，升级音、龙吟、高音钟和信标启动。 */
    public static void evolutionLevelUp(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 0.9f);
        world.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.75f, 0.9f);
        world.playSound(at, Sound.BLOCK_BELL_RESONATE, 0.22f, 0.75f);
        world.playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.2f);
    }

    /** 锻造到账，铁砧落地、下界合金被敲和一簇火焰。 */
    public static void equipForge(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_ANVIL_LAND, 0.8f, 0.85f);
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.5f, 1.35f);
        world.playSound(at, Sound.ENTITY_BLAZE_SHOOT, 0.35f, 1.15f);
    }

    /** 箭袋回收。血泪形态换成凋灵的闷痛与魂沙声。 */
    public static void quiverRestore(World world, Location at, boolean bloodTear) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.ENTITY_ITEM_PICKUP, 0.45f, 1.55f);
        world.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.25f, 1.85f);
        if (bloodTear) {
            world.playSound(at, Sound.ENTITY_WITHER_HURT, 0.35f, 0.75f);
            world.playSound(at, Sound.BLOCK_SOUL_SAND_PLACE, 0.5f, 0.6f);
        } else {
            world.playSound(at, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.3f, 1.7f);
        }
    }

    // ===== 通用反馈 =====

    /** 无法施放，下界合金闷响加发射器的空响。 */
    public static void denied(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        world.playSound(at, Sound.BLOCK_NETHERITE_BLOCK_HIT, 0.55f, 0.7f);
        world.playSound(at, Sound.BLOCK_DISPENSER_FAIL, 0.45f, 0.85f);
    }
}
