package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 「芹泽沙耶香」三技能「剑刃风暴」，释放后进入解除移动限制的纳刀态并获得抗性 II 与免疫控制，每隔 1 秒发动共三段范围 8 格斩击（瞬移至敌人身后或向前 4 格，造成 15 物理、10 失衡与对爆发目标额外 5 真伤），结束后对 12 米内敌人施加 10 秒黑暗。 */
public class SayakaBladeStormSkill extends Skill {

    public static final String ID = "sayaka_blade_storm_skill";

    // ===== 数值常量 =====

    public static final int STAGES = 3;

    public static final int STAGE_INTERVAL_TICKS = 20;

    public static final double STAGE_RADIUS = 8.0d;

    public static final double STAGE_PHYSICAL = 15d;

    public static final int STAGE_IMBALANCE = 10;

    public static final double BURST_BONUS_TRUE = 5d;

    public static final double FINAL_RADIUS = 12.0d;

    public static final int FINAL_DARKNESS_TICKS = 200;

    public static final double FORWARD_STEP = 4.0d;

    public static final double SEEK_RADIUS = 12.0d;

    public static final double TELEPORT_BEHIND = 1.2d;

    public static final int RESISTANCE_AMPLIFIER = 1;

    public static final int COOLDOWN_TICKS = 1200;

    public static final int ENERGY_COST = 30;

    private static final double SAMPLE_STEP = 0.4d;

    // ===== 协作组件 =====

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private BuffComponent buff;
    private FactionComponent faction;
    private SayakaBladeMainWeapon weapon;
    private SayakaFloatingTextComponent voice;

    // ===== 运行期状态 =====

    private boolean stormActive;

    private int stageIndex;

    private int nextStageTick;

    private final Map<UUID, Integer> locked = new HashMap<>();

    private int lockPhase;

    public SayakaBladeStormSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<SayakaBladeStormSkill> {

        public Specification() {
            super(Component.text("剑刃风暴"),
                    List.of(Component.text("解放影切进入剑刃风暴：共三段、每段间隔 1 秒；同时进入纳刀状态且移动限制解除"),
                            Component.text("间隔中持续居合判定；位移改为直接瞬移至敌人身后（无敌人则向前位移 4 格）"),
                            Component.text("每段对周围 8 格敌人 15 点物理 + 10 点失衡；对失衡爆发的敌人每段额外 5 点真实伤害"),
                            Component.text("进入范围的敌人会被两枚红黑翻滚菱形粒子锁定（进入瞬间有锁定提示）"),
                            Component.text("三段全部释放后：周围 12 米内所有敌人黑暗 10 秒"),
                            Component.text("释放期间获得抗性 2、免疫控制；冷却 60 秒、消耗 30 点能量")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.COBWEB);
            requires(VitalsComponent.class).requires(EnergyComponent.class)
                    .requires(BuffComponent.class).requires(FactionComponent.class)
                    .requires(SayakaBladeMainWeapon.class).requires(SayakaFloatingTextComponent.class);
        }

        @Override
        public SayakaBladeStormSkill create(String id, ComponentServicesPort services) {
            return new SayakaBladeStormSkill(id, services, this);
        }
    }

    // ===== 生命周期与每刻推进 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        weapon = svc().components().get(SayakaBladeMainWeapon.class);
        voice = svc().components().get(SayakaFloatingTextComponent.class);
        stormActive = false;
        stageIndex = 0;
        nextStageTick = 0;
        locked.clear();
        lockPhase = 0;
    }

    @Override
    public void stop() {
        if (stormActive && weapon != null) {
            weapon.endStorm();
        }
        stormActive = false;
        locked.clear();
        vitals = null;
        energy = null;
        buff = null;
        faction = null;
        weapon = null;
        voice = null;
    }

    @Override
    public void update() {
        if (!stormActive) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            finishStorm(false);     
            return;
        }
        int now = Bukkit.getCurrentTick();
        maintainStormEffects(owner, now);
        updateLockOn(owner);
        while (stormActive && stageIndex < STAGES && now >= nextStageTick) {
            resolveStage(owner, stageIndex);
            stageIndex++;
            if (stageIndex < STAGES) {
                nextStageTick += STAGE_INTERVAL_TICKS;
            } else {
                finalizeStorm(owner);   
            }
        }
    }

    /** 维持风暴期间的抗性 II 并逐刻清除眩晕与控制类药水。 */
    private void maintainStormEffects(Player owner, int now) {
        if (buff != null) {
            if (now % 10 == 0) {
                buff.applyPotionEffect(PotionEffectType.RESISTANCE, 40, RESISTANCE_AMPLIFIER);
            }
            buff.remove(BuffType.STUN);     
        }
        owner.removePotionEffect(PotionEffectType.SLOWNESS);
        owner.removePotionEffect(PotionEffectType.BLINDNESS);
        owner.removePotionEffect(PotionEffectType.DARKNESS);
        PotionEffect jump = owner.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (jump != null && jump.getAmplifier() >= 128) {
            owner.removePotionEffect(PotionEffectType.JUMP_BOOST);   
        }
    }

    /** 扫描半径 8 格内敌人，首次入圈播报锁定音效与收束环，持续在圈内绘制双枚翻滚红黑菱形。 */
    private void updateLockOn(Player owner) {
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        lockPhase++;
        Set<UUID> present = new HashSet<>();
        for (Player victim : world.getNearbyPlayers(owner.getLocation(), STAGE_RADIUS)) {
            if (victim == null || victim.equals(owner) || !isAlive(victim) || !isHostile(victim)) {
                continue;
            }
            UUID id = victim.getUniqueId();
            present.add(id);
            if (!locked.containsKey(id)) {
                locked.put(id, lockPhase);
                SayakaVfx.stormLockOn(world, victim.getLocation());
                SayakaSound.stormLockOn(world, victim.getLocation(), stageIndex);
            }
            SayakaVfx.stormLock(world, victim.getLocation(), lockPhase, id.hashCode());
        }
        locked.keySet().retainAll(present);
    }

    // ===== 施放与段结算 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !canUse() || isCoolingDown() || stormActive) {
            return;
        }
        if (energy == null || energy.current() < ENERGY_COST || !energy.tryConsume(ENERGY_COST)) {
            SayakaSound.grenadeDenied(owner.getWorld(), owner.getLocation());
            if (voice != null) {
                voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_ENERGY_OUT);
            }
            return;
        }
        stormActive = true;
        stageIndex = 0;
        locked.clear();
        lockPhase = 0;
        nextStageTick = Bukkit.getCurrentTick() + STAGE_INTERVAL_TICKS;   
        startCooldown(COOLDOWN_TICKS);
        if (weapon != null) {
            weapon.beginStorm();    
        }
        SayakaSound.stormStart(owner.getWorld(), owner.getLocation());
        SayakaVfx.stormStage(owner.getWorld(), owner.getLocation(), STAGE_RADIUS, 0);
        if (voice != null) {
            voice.saySkill(owner, SayakaFloatingTextComponent.MOMENT_STORM_START);
        }
    }

    // ===== 单段结算 =====

    private void resolveStage(Player owner, int stage) {
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        Location from = owner.getLocation().clone();
        Player target = nearestEnemy(owner);
        boolean resolved = false;
        if (target != null) {
            Location behind = behindSpot(owner, target);
            if (behind != null) {
                owner.teleport(behind);
                owner.setFallDistance(0f);
                SayakaVfx.blink(world, from, behind);
                SayakaSound.dash(world, behind);
                resolved = true;
            }
        }
        if (!resolved) {
            Location forward = forwardSpot(owner, FORWARD_STEP);
            if (forward != null) {
                owner.teleport(forward);
                owner.setFallDistance(0f);
                SayakaVfx.blink(world, from, forward);
                SayakaSound.dash(world, forward);
            }
        }
        Location center = owner.getLocation();
        int now = Bukkit.getCurrentTick();
        if (vitals != null) {
            for (Player victim : world.getNearbyPlayers(center, STAGE_RADIUS)) {
                if (victim == null || victim.equals(owner) || !isAlive(victim) || !isHostile(victim)) {
                    continue;
                }
                vitals.physicalDamage(victim, owner, STAGE_PHYSICAL);
                if (SayakaImbalance.isBursting(victim.getUniqueId(), now)) {
                    vitals.trueDamage(victim, owner, BURST_BONUS_TRUE);
                }
                SayakaImbalance.add(victim.getUniqueId(), STAGE_IMBALANCE, now, owner.getUniqueId());
                victim.setNoDamageTicks(0);
            }
        }
        SayakaVfx.stormStage(world, center, STAGE_RADIUS, stage);
        SayakaSound.stormStage(world, center, stage);
        if (voice != null) {
            String moment = switch (stage) {
                case 0 -> SayakaFloatingTextComponent.MOMENT_STORM_STAGE_1;
                case 1 -> SayakaFloatingTextComponent.MOMENT_STORM_STAGE_2;
                default -> SayakaFloatingTextComponent.MOMENT_STORM_STAGE_3;
            };
            voice.saySpecial(owner, moment);
        }
    }

    private void finalizeStorm(Player owner) {
        World world = owner.getWorld();
        if (world != null) {
            for (Player victim : world.getNearbyPlayers(owner.getLocation(), FINAL_RADIUS)) {
                if (victim == null || victim.equals(owner) || !isAlive(victim) || !isHostile(victim)) {
                    continue;
                }
                victim.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS,
                        FINAL_DARKNESS_TICKS, 0, true, false, true));
            }
            SayakaVfx.stormFinal(world, owner.getLocation(), FINAL_RADIUS);
            SayakaSound.stormFinal(world, owner.getLocation());
        }
        if (voice != null) {
            voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_STORM_END);
        }
        finishStorm(true);
    }

    private void finishStorm(boolean withFeedback) {
        stormActive = false;
        stageIndex = 0;
        locked.clear();
        if (weapon != null) {
            weapon.endStorm();
        }
    }

    // ===== 落点几何 =====

    private Player nearestEnemy(Player owner) {
        World world = owner.getWorld();
        if (world == null) {
            return null;
        }
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : world.getNearbyPlayers(owner.getLocation(), SEEK_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate) || !isHostile(candidate)) {
                continue;
            }
            double distance = candidate.getLocation().distanceSquared(owner.getLocation());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private Location behindSpot(Player owner, Player enemy) {
        Vector dir = horizontal(enemy.getLocation().toVector().subtract(owner.getLocation().toVector()));
        if (dir == null) {
            return null;
        }
        Location continuing = enemy.getLocation().clone().add(dir.clone().multiply(TELEPORT_BEHIND));
        if (isSafeStanding(continuing)) {
            return continuing;
        }
        Location opposite = enemy.getLocation().clone().add(dir.clone().multiply(-TELEPORT_BEHIND));
        if (isSafeStanding(opposite)) {
            return opposite;
        }
        return null;
    }

    private Location forwardSpot(Player owner, double distance) {
        Vector axis = horizontal(owner.getEyeLocation().getDirection());
        if (axis == null) {
            axis = horizontal(owner.getFacing().getDirection());
        }
        if (axis == null) {
            return null;
        }
        Location origin = owner.getLocation();
        Location best = null;
        for (double t = SAMPLE_STEP; t <= distance + 1.0E-6d; t += SAMPLE_STEP) {
            Location candidate = origin.clone().add(axis.clone().multiply(t));
            if (isStandable(candidate)) {
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isSafeStanding(Location spot) {
        if (spot == null || spot.getWorld() == null) {
            return false;
        }
        Location below = spot.clone().add(0d, -0.2d, 0d);
        return isStandable(spot) && isSolid(below);
    }

    private static boolean isStandable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    private static boolean isSolid(Location at) {
        return at.getBlock().getBoundingBox().getVolume() > 0d;
    }

    // ===== 纯函数与读口 =====

    public static int stageTick(int stage) {
        return (Math.max(0, stage) + 1) * STAGE_INTERVAL_TICKS;
    }

    public static boolean stageIsFinale(int stage) {
        return stage >= STAGES - 1;
    }

    public static boolean inRadius(double distanceSquared, double radius) {
        return distanceSquared <= radius * radius;
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    public boolean isStormActive() {
        return stormActive;
    }

    private static Vector horizontal(Vector vector) {
        if (vector == null) {
            return null;
        }
        Vector flat = new Vector(vector.getX(), 0d, vector.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return null;
        }
        return flat.normalize();
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }
}
