package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.UUID;

/**
 * 「特克」被动「逆转天意」，普攻或突进命中敌人时减少 1 秒所有技能冷却、回复 1 点能量并叠加真理，能量不低于 90 且生命不高于 4 点时消耗全部能量换取 10 秒 20 点伤害吸收。
 * <p>本类同时封装 {@link TekTruth} 账本的读写，并通过击杀订阅与每刻无条件清扫双通道确保敌人死亡或离线时真理立刻清除。
 */
public class TekDestinyPassive extends PassiveSkill {

    public static final String ID = "tekDestinyPassive";

    // ===== 数值与特效常量 =====

    private static final int ENERGY_ON_HIT = 1;

    private static final int COOLDOWN_RELIEF_TICKS = 20;

    private static final int SHIELD_ENERGY_THRESHOLD = 90;

    private static final double SHIELD_HEALTH_THRESHOLD = 8d / 2d;

    private static final int SHIELD_DURATION_TICKS = 200;

    private static final int SHIELD_ABSORPTION_AMPLIFIER = 4;

    private static final int LAYERS_PER_PARTICLE = 2;

    /** 敌人身上真理环绕粒子的叠高封顶层数（10 层后不再增高）。 */
    private static final int TRUTH_ORBIT_MAX_LAYERS = 10;

    /** 环绕粒子数量的绝对上限。 */
    private static final int MAX_ORBIT_PARTICLES = 12;

    private static final double ORBIT_RADIUS = 0.85d;

    private static final double ORBIT_STEP_Y = 0.16d;

    /** 敌人身上真理环绕粒子的起始高度（相对目标坐标向上 0.6 格）。 */
    private static final double TRUTH_ORBIT_BASE_HEIGHT = 0.6d;

    /** 真理账本清扫与环绕粒子的刷新间隔（刻）。 */
    private static final int TRUTH_SCAN_INTERVAL_TICKS = 2;

    // ===== 依赖与运行期状态 =====

    private EnergyComponent energy;
    private VitalsComponent vitals;
    private BuffComponent buff;

    private double phase;

    private int phaseStep;

    /** 全局账本清扫的独立节流计数，即使本人离线也照常推进。 */
    private static int reapStep;

    private boolean shieldGiven;

    /** 击杀事件订阅句柄，特克亲手击杀敌人时当刻清空其真理，停用时按引用撤销。 */
    private VitalsComponent.PlayerKilledListener killedEntry;

    public TekDestinyPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<TekDestinyPassive> {

        public Specification() {
            super(Component.text("逆转天意"),
                    List.of(Component.text("普攻或突进命中敌人：减少 1 秒所有技能冷却，获得 1 点能量"),
                            Component.text("能量 ≥ 90 且生命 ≤ 4 颗心：获得 20 点伤害吸收，持续 10 秒，并清空全部能量"),
                            Component.text("每次命中叠加一层「真理」")));
            requires(EnergyComponent.class).requires(VitalsComponent.class).requires(BuffComponent.class);
        }

        @Override
        public TekDestinyPassive create(String id, ComponentServicesPort services) {
            return new TekDestinyPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        energy = svc().components().get(EnergyComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);

        if (vitals != null) {
            killedEntry = vitals.addPlayerKilledListener(this, event -> {
                if (event == null) {
                    return;
                }
                Player victim = event.getVictim();
                if (victim == null) {
                    return;
                }
                Player self = svc().self().player();
                if (self != null && event.getKiller() != self) {
                    return;
                }
                TekTruth.clearOne(victim.getUniqueId());
            });
        }
    }

    @Override
    public void stop() {
        if (vitals != null && killedEntry != null) {
            vitals.removePlayerKilledListener(killedEntry);
        }
        killedEntry = null;
        shieldGiven = false;
        phase = 0d;
        phaseStep = 0;
    }

    // ===== 命中与护盾 =====

    /** 主武器与突进命中回调，缩减 1 秒所有技能冷却、回复 1 点能量、叠加真理并检查护盾阈值。 */
    public int onHit(Player victim) {
        Player owner = svc().self().player();
        if (owner == null) {
            return 0;
        }

        reduceAllSkillCooldowns(owner);

        if (energy != null) {
            energy.increase(ENERGY_ON_HIT);
        }

        int layers = 0;
        if (victim != null) {
            UUID victimId = victim.getUniqueId();
            int before = TekTruth.layersOf(victimId);
            layers = TekTruth.addOne(victimId);
            if (crossesUnlockThreshold(before, layers)) {
                World alertWorld = owner.getWorld();
                if (alertWorld != null) {
                    TekSound.truthUnlockedAlertSound(alertWorld, owner.getLocation());
                }
            }
        }

        tryTriggerShield(owner);

        World world = owner.getWorld();
        if (world != null) {
            TekSound.destinyTickSound(world, owner.getLocation());
        }
        return layers;
    }

    /** 将本实例内所有冷却中的主动技能（不含主武器）剩余冷却减少 1 秒。 */
    private void reduceAllSkillCooldowns(Player owner) {
        for (ActiveComponent active : svc().components().getAll(ActiveComponent.class)) {
            if (active instanceof com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon) {
                continue;
            }
            if (!active.isCoolingDown()) {
                continue;
            }
            int remaining = active.remainingCooldownTicks();
            active.startCooldown(remaining - COOLDOWN_RELIEF_TICKS);
        }
    }

    /** 判断目标真理层数是否在本次叠加中恰好跨过解锁阈值（支持跌破后再次触发）。 */
    static boolean crossesUnlockThreshold(int before, int after) {
        return before < TekTruth.UNLOCK_THRESHOLD && after >= TekTruth.UNLOCK_THRESHOLD;
    }

    /** 检查护盾阈值，满足能量不低于 90 且生命不高于 4 时消耗全部能量并施加 20 点伤害吸收。 */
    private void tryTriggerShield(Player owner) {
        if (energy == null || buff == null) {
            return;
        }
        int currentEnergy = energy.current();
        double health = owner.getHealth();
        if (currentEnergy < SHIELD_ENERGY_THRESHOLD || health > SHIELD_HEALTH_THRESHOLD) {
            shieldGiven = false;
            return;
        }
        if (shieldGiven) {
            return;
        }
        shieldGiven = true;

        buff.applyPotionEffect(PotionEffectType.ABSORPTION.createEffect(
                SHIELD_DURATION_TICKS, SHIELD_ABSORPTION_AMPLIFIER));
        energy.set(0);

        World world = owner.getWorld();
        if (world != null) {
            TekSound.destinyShieldSound(world, owner.getLocation());
        }
    }

    // ===== 真理账本门面 =====

    public int addTruth(UUID target) {
        return TekTruth.addOne(target);
    }

    public int addTruth(UUID target, int amount) {
        return TekTruth.add(target, amount);
    }

    public int truthOf(UUID target) {
        return TekTruth.layersOf(target);
    }

    public int clearTruth(UUID target) {
        return TekTruth.clearOne(target);
    }

    public boolean isVerdictUnlocked() {
        return TekTruth.isUnlocked();
    }

    public int clearAllTruth() {
        return TekTruth.clearAll();
    }

    public List<TekTruth.Target> truthSnapshot() {
        return TekTruth.snapshot();
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        reapDeadCarriers();

        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }
        phase += 0.32d;

        if (phaseStep % TRUTH_SCAN_INTERVAL_TICKS == 0) {
            for (TekTruth.Target entry : TekTruth.snapshot()) {
                Player carrier = org.bukkit.Bukkit.getPlayer(entry.playerId());
                if (carrier == null) {
                    continue;   
                }
                World carrierWorld = carrier.getWorld();
                if (carrierWorld == null) {
                    continue;
                }
                int particles = orbitsFor(entry.layers());
                if (particles <= 0) {
                    continue;
                }
                TekVfx.truthOrbit(carrierWorld,
                        carrier.getLocation().clone().add(0d, TRUTH_ORBIT_BASE_HEIGHT, 0d),
                        particles, phase, ORBIT_RADIUS, ORBIT_STEP_Y);
            }
        }
        phaseStep++;

        World world = owner.getWorld();
        if (world != null) {
            Location feet = owner.getLocation().clone().add(0d, 0.05d, 0d);
            TekVfx.truthOrbit(world, feet, 3, phase, ORBIT_RADIUS, ORBIT_STEP_Y);
        }

        tryTriggerShield(owner);
    }

    /** 无条件清扫离线、死亡或血量归零的真理携带者，与击杀订阅互补。 */
    private void reapDeadCarriers() {
        if (reapStep++ % TRUTH_SCAN_INTERVAL_TICKS != 0) {
            return;
        }
        for (TekTruth.Target entry : TekTruth.snapshot()) {
            Player carrier = org.bukkit.Bukkit.getPlayer(entry.playerId());
            if (isCarrierGone(carrier == null, carrier == null || !carrier.isOnline(),
                    carrier == null || carrier.isDead(),
                    carrier == null || carrier.getHealth() <= 0d)) {
                TekTruth.clearOne(entry.playerId());
            }
        }
    }

    /** 按离线、断线、死亡与血量归零四项条件取或判断真理携带者是否已离场。 */
    static boolean isCarrierGone(boolean offline, boolean notOnline, boolean dead, boolean healthZero) {
        return offline || notOnline || dead || healthZero;
    }

    // ===== 纯函数与单测读口 =====

    public boolean shieldActive() {
        return shieldGiven;
    }

    /** 按当前真理层数计算环绕粒子颗数，10 层封顶不再叠高。 */
    public int orbitsFor(int layers) {
        int effectiveLayers = Math.min(Math.max(0, layers), TRUTH_ORBIT_MAX_LAYERS);
        return Math.min(MAX_ORBIT_PARTICLES, effectiveLayers / LAYERS_PER_PARTICLE);
    }

    RoleComponent dependencyProbe() {
        return energy;
    }

    static double truthOrbitBaseHeightForTest() {
        return TRUTH_ORBIT_BASE_HEIGHT;
    }

    static double truthOrbitStepYForTest() {
        return ORBIT_STEP_Y;
    }

    static int truthOrbitMaxLayersForTest() {
        return TRUTH_ORBIT_MAX_LAYERS;
    }

    static int layersPerParticleForTest() {
        return LAYERS_PER_PARTICLE;
    }
}
