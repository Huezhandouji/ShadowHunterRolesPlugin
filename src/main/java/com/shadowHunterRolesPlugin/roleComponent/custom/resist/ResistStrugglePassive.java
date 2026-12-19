package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill.ResistConquestSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill.ResistRampageSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill.ResistRoarSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Random;

/** 「抗争」被动「不停歇的斗争」，维护最高 999 秒的战斗时间（战斗中每秒加 1，脱战 10 秒后每 0.1 秒减 1）并按 5 到 40 秒八档解锁剑气增伤、抗性、速度、回血回能、冷却加速与伤害吸收，同时作为角色唯一的 ActionBar 发布者。 */
public class ResistStrugglePassive extends PassiveSkill {

    public static final String ID = "resist_struggle_passive";

    // ===== 数值常量 =====

    public static final int MAX_SECONDS = 999;

    public static final int COMBAT_IDLE_TICKS = 200;

    public static final int DECAY_INTERVAL_TICKS = 2;

    public static final int CD_ACCEL_TICKS = 4;

    public static final int GROW_INTERVAL_TICKS = 20;

    public static final int TIER_STEP = 5;

    public static final int MAX_ORBIT_PARTICLES = 8;

    public static final double SWORD_QI_PHYSICAL = 10d;

    public static final int SWORD_QI_SPECIAL_MIN = 3;
    public static final int SWORD_QI_SPECIAL_MAX = 6;

    public static final int SWORD_QI_PHYSICAL_BONUS = 5;

    private static final int HUD_KEEPALIVE_TICKS = 20;

    private VitalsComponent vitals;
    private BuffComponent buff;
    private SanTEComponent sante;
    private FactionComponent faction;

    private VitalsComponent.DamagedListener damagedEntry;

    private final Random random = new Random();

    private int battleSeconds;

    private int lastCombatTick = Integer.MIN_VALUE / 2;

    private int nextDecayTick;

    private int nextGrowthTick;

    private int lastTier;

    private int teTick;
    private int healTick;
    private int absorbTick;
    private int cdTick;
    private int effectTick;

    private int phase;
    private int ringTick;

    private int lastHudSecond = -1;
    private int hudTick;

    private boolean resistanceApplied;
    private boolean speedApplied;
    private boolean regenApplied;

    private boolean started;

    public ResistStrugglePassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<ResistStrugglePassive> {

        public Specification() {
            super(Component.text("不停歇的斗争"),
                    List.of(
                            Component.text("战斗时间上限 999 秒；每 5 秒解锁一档增益，共 8 档"),
                            Component.text("5s 剑气物理+5 / 10s 抗性 I / 15s 速度 I + 每 2 秒回 1 TE / 20s 生命回复 II"),
                            Component.text("25s 每 3 秒回 4 生命 / 30s 抗性 II + 技能 CD 加速 / 35s 剑气再+5 / 40s 每 5 秒 8 点吸收"),
                            Component.text("10 秒未命中或被攻击 ⇒ 每 0.1 秒退 1 层；每 5 层一枚绕身暴击粒子 + 一档音效"),
                            Component.text("40 层后身后常驻白灰双层圆环，每 2 秒扩大闪动一次"))
            );
            requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(SanTEComponent.class).requires(FactionComponent.class);
        }

        @Override
        public ResistStrugglePassive create(String id, ComponentServicesPort services) {
            return new ResistStrugglePassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        faction = svc().components().get(FactionComponent.class);

        if (vitals != null && damagedEntry == null) {
            damagedEntry = vitals.addDamagedListener(this, event -> onDamaged(event.source(), event.amount()));
        }

        int now = Bukkit.getCurrentTick();
        battleSeconds = 0;
        lastCombatTick = now - COMBAT_IDLE_TICKS - 1;   
        nextDecayTick = now + COMBAT_IDLE_TICKS;
        nextGrowthTick = now + GROW_INTERVAL_TICKS;
        lastTier = 0;
        teTick = now + 40;
        healTick = now + 60;
        absorbTick = now + 100;
        cdTick = now + 20;
        effectTick = 0;
        phase = 0;
        ringTick = 0;
        lastHudSecond = -1;
        hudTick = 0;
        resistanceApplied = false;
        speedApplied = false;
        regenApplied = false;
        started = true;
    }

    @Override
    public void stop() {
        Player owner = svc().self().player();
        if (owner != null) {
            ResistFov.clear(owner);
            ResistState.clear(owner);
            if (buff != null) {
                buff.removePotionEffect(PotionEffectType.RESISTANCE);
                buff.removePotionEffect(PotionEffectType.SPEED);
                buff.removePotionEffect(PotionEffectType.REGENERATION);
            }
        }
        if (damagedEntry != null && vitals != null) {
            vitals.removeDamagedListener(damagedEntry);
        }
        damagedEntry = null;
        vitals = null;
        buff = null;
        sante = null;
        faction = null;
        started = false;
    }

    @Override
    public void update() {
        if (!started) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            if (owner != null) {
                ResistFov.clear(owner);     
            }
            return;
        }

        ResistFov.tick(owner, now);
        advanceClock(owner, now);
        applyThresholds(owner, now);
        publishHud(owner);
        drawParticles(owner, now);
    }

    // ===== 读写接口 =====

    public int battleSeconds() {
        return battleSeconds;
    }

    public int tier() {
        return Math.min(MAX_ORBIT_PARTICLES, battleSeconds / TIER_STEP);
    }

    public int swordQiPhysical() {
        return swordQiPhysicalAt(battleSeconds);
    }

    /** 标记发生战斗交互，将 10 秒闲置消退计时重置。 */
    public void markCombat(int nowTick) {
        lastCombatTick = nowTick;
        nextDecayTick = nowTick + COMBAT_IDLE_TICKS;
        if (nextGrowthTick < nowTick) {
            nextGrowthTick = nowTick + GROW_INTERVAL_TICKS;
        }
    }

    /** 增加指定秒数的战斗时间并同步刷新档位音效。 */
    public void addBattleSeconds(Player owner, int seconds, int nowTick) {
        if (owner == null || seconds <= 0) {
            return;
        }
        markCombat(nowTick);
        setBattleSeconds(battleSeconds + seconds, owner);
    }

    public int rollSpecial() {
        return SWORD_QI_SPECIAL_MIN + random.nextInt(SWORD_QI_SPECIAL_MAX - SWORD_QI_SPECIAL_MIN + 1);
    }

    // ===== 时间推进与阈值 =====

    private void advanceClock(Player owner, int now) {
        boolean inCombat = now - lastCombatTick < COMBAT_IDLE_TICKS;
        if (inCombat) {
            if (now >= nextGrowthTick) {
                int steps = 1 + (now - nextGrowthTick) / GROW_INTERVAL_TICKS;
                setBattleSeconds(battleSeconds + steps, owner);
                nextGrowthTick += steps * GROW_INTERVAL_TICKS;
            }
            nextDecayTick = now + COMBAT_IDLE_TICKS;
            return;
        }
        if (battleSeconds > 0 && now >= nextDecayTick) {
            int steps = 1 + (now - nextDecayTick) / DECAY_INTERVAL_TICKS;
            setBattleSeconds(Math.max(0, battleSeconds - steps), owner);
            nextDecayTick += steps * DECAY_INTERVAL_TICKS;
        }
    }

    private void setBattleSeconds(int value, Player owner) {
        int clamped = Math.max(0, Math.min(MAX_SECONDS, value));
        battleSeconds = clamped;
        int tier = Math.min(MAX_ORBIT_PARTICLES, clamped / TIER_STEP);
        if (tier > lastTier) {
            World world = owner == null ? null : owner.getWorld();
            if (world != null) {
                for (int t = lastTier + 1; t <= tier; t++) {
                    ResistSound.tierUp(world, owner.getLocation(), t);
                }
            }
        }
        lastTier = tier;
    }

    private void applyThresholds(Player owner, int now) {
        boolean locked = ResistState.isLocked(owner, now);
        boolean protectedBuffs = ResistState.buffsProtected(owner, now);
        effectTick++;

        if (effectTick % 10 == 0 && buff != null) {
            if (!locked && !protectedBuffs) {
                if (battleSeconds >= 10) {
                    buff.applyPotionEffect(PotionEffectType.RESISTANCE, 30, battleSeconds >= 30 ? 1 : 0);
                    resistanceApplied = true;
                } else if (resistanceApplied) {
                    buff.removePotionEffect(PotionEffectType.RESISTANCE);
                    resistanceApplied = false;
                }
                if (battleSeconds >= 15) {
                    buff.applyPotionEffect(PotionEffectType.SPEED, 30, 0);
                    speedApplied = true;
                } else if (speedApplied) {
                    buff.removePotionEffect(PotionEffectType.SPEED);
                    speedApplied = false;
                }
            } else {
                resistanceApplied = false;
                speedApplied = false;
            }

            if (battleSeconds >= 20) {
                buff.applyPotionEffect(PotionEffectType.REGENERATION, 30, 1);
                regenApplied = true;
            } else if (regenApplied) {
                buff.removePotionEffect(PotionEffectType.REGENERATION);
                regenApplied = false;
            }
        }

        if (battleSeconds >= 15 && sante != null && now >= teTick) {
            sante.increase(1);
            teTick = now + 40;
        }
        if (battleSeconds >= 25 && vitals != null && now >= healTick) {
            vitals.heal(owner, 4d);
            healTick = now + 60;
        }
        if (battleSeconds >= 40 && buff != null && now >= absorbTick) {
            buff.applyPotionEffect(PotionEffectType.ABSORPTION, 120, 1);
            absorbTick = now + 100;
        }
        if (battleSeconds >= 30 && now >= cdTick) {
            accelerateCooldowns();
            cdTick = now + 20;
        }
    }

    private void accelerateCooldowns() {
        accelerate(getComponent(ResistRoarSkill.class));
        accelerate(getComponent(ResistConquestSkill.class));
        accelerate(getComponent(ResistRampageSkill.class));
    }

    private static void accelerate(com.shadowHunterRolesPlugin.roleComponent.ActiveComponent skill) {
        if (skill == null) {
            return;
        }
        int remaining = skill.remainingCooldownTicks();
        if (remaining > CD_ACCEL_TICKS) {
            skill.startCooldown(remaining - CD_ACCEL_TICKS);
        } else if (remaining > 0) {
            skill.stopCooldown();
        }
    }

    // ===== HUD 与受伤订阅 =====

    private void publishHud(Player owner) {
        boolean changed = battleSeconds != lastHudSecond;
        hudTick++;
        if (!changed && hudTick < HUD_KEEPALIVE_TICKS) {
            return;
        }
        hudTick = 0;
        lastHudSecond = battleSeconds;
        owner.sendActionBar(Component.text(hudText(battleSeconds),
                NamedTextColor.DARK_RED, TextDecoration.BOLD));
    }

    private void drawParticles(Player owner, int now) {
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        phase++;
        int tier = tier();
        if (tier > 0 && phase % 2 == 0) {
            ResistVfx.struggleOrbit(world, owner.getLocation(), tier, phase);
        }
        if (battleSeconds >= 40) {
            boolean flash = ringTick++ % 40 == 0;
            if (phase % 2 == 0) {
                ResistVfx.struggleRing(world, owner.getLocation(), owner.getLocation().getYaw(), phase, flash);
            }
            if (flash) {
                ResistSound.ringPulse(world, owner.getLocation());
            }
        }
    }

    /** 受伤监听回调，受到敌人攻击时刷新战斗状态与闲置计时。 */
    private void onDamaged(Player source, double amount) {
        if (!started) {
            return;
        }
        markCombat(Bukkit.getCurrentTick());
    }

    // ===== 纯函数 =====

    /** 格式化 ActionBar 文本为 {@code 斗争// 000 //不停}。 */
    public static String hudText(int seconds) {
        int value = Math.max(0, Math.min(MAX_SECONDS, seconds));
        return String.format(java.util.Locale.ROOT, "斗争// %03d //不停", value);
    }

    public static int swordQiPhysicalAt(int seconds) {
        int value = (int) SWORD_QI_PHYSICAL;
        if (seconds >= 5) {
            value += SWORD_QI_PHYSICAL_BONUS;
        }
        if (seconds >= 35) {
            value += SWORD_QI_PHYSICAL_BONUS;
        }
        return value;
    }

    public static int tierAt(int seconds) {
        return Math.min(MAX_ORBIT_PARTICLES, Math.max(0, seconds) / TIER_STEP);
    }

    public static int decayStepsAt(int idleTicks) {
        if (idleTicks < COMBAT_IDLE_TICKS) {
            return 0;
        }
        return 1 + (idleTicks - COMBAT_IDLE_TICKS) / DECAY_INTERVAL_TICKS;
    }

    public static boolean reached(int seconds, int threshold) {
        return seconds >= threshold;
    }
}
