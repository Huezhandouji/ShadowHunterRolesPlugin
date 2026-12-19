package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * 猎手的技能「扑击」，向前水平扑 4 格，走完后对 3 格内最近的一名敌人撕咬，
 * 造成 12 点物理伤害和 3 秒缓慢 III，咬中回复自己 4 点生命，并把视角转向目标。
 * 位移用传送逐刻推进，每刻 1 格，高度不变，冷却 3 秒。
 */
public class HunterPounceSkill extends Skill {

    public static final String ID = "hunter_skill_pounce";

    private static final int COOLDOWN_TICKS = 60;

    /** 耗能为 0，只靠冷却限制强度。 */
    private static final int ENERGY_COST = 0;

    public static final double POUNCE_DISTANCE = 4d;

    /** 4 刻走完全程，每刻 1 格。 */
    private static final int POUNCE_STEP_TICKS = 4;

    public static final double BITE_RADIUS = 3d;

    private static final double BITE_DAMAGE = 12d;

    private static final int SLOWNESS_TICKS = 60;

    /** 缓慢 III 的增幅值，增幅从 0 起算。 */
    private static final int SLOWNESS_AMPLIFIER = 2;

    private static final double SELF_HEAL = 4d;

    private VitalsComponent vitals;
    private BuffComponent buff;
    private HunterEvolutionPassive evolution;
    private HunterStealthSkill stealth;

    // ===== 扑击状态 =====

    private boolean pouncing;

    private int stepsLeft;

    /** 每刻位移向量，施放那一刻按朝向定好，中途不随转头改变。 */
    private Vector stepVector;

    public HunterPounceSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，金锭，耗能声明为 0。 */
    public static final class Specification extends Skill.Specification<HunterPounceSkill> {

        public Specification() {
            super(Component.text("扑击"),
                    List.of(
                            Component.text("向前扑击 4 格"),
                            Component.text("在结尾处撕咬 3 格内最近的一名敌人，视角转向它"),
                            Component.text("造成 12 点物理伤害与 3 秒缓慢 III"),
                            Component.text("咬中时回复自己 4 点生命"),
                            Component.text("冷却 3 秒")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.GOLD_INGOT);
            requires(VitalsComponent.class).requires(FactionComponent.class);
            requires(BuffComponent.class);
            requires(HunterEvolutionPassive.class);
            requires(HunterStealthSkill.class);
        }

        @Override
        public HunterPounceSkill create(String id, ComponentServicesPort services) {
            return new HunterPounceSkill(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        evolution = svc().components().get(HunterEvolutionPassive.class);
        stealth = svc().components().get(HunterStealthSkill.class);
    }

    /** 清空扑击状态和依赖引用，不会留下扑到一半的状态。 */
    @Override
    public void stop() {
        pouncing = false;
        stepsLeft = 0;
        stepVector = null;
        vitals = null;
        buff = null;
        evolution = null;
        stealth = null;
    }

    // ===== 施放 =====

    /** 施放入口。正在扑击时忽略，不打断也不吃冷却。 */
    @Override
    public void onCast(CastSignal signal) {
        if (pouncing) {
            return;
        }
        // 派发管道已经挡过冷却，这里再判一次是双保险
        if (isCoolingDown()) {
            return;
        }
        if (!canUse()) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            return;
        }

        // 使用技能会中断遁形
        if (stealth != null) {
            stealth.breakStealth();
        }

        Vector direction = horizontalDirection(owner);
        if (direction == null) {
            return;
        }

        pouncing = true;
        stepsLeft = POUNCE_STEP_TICKS;
        stepVector = direction.multiply(POUNCE_DISTANCE / POUNCE_STEP_TICKS);

        // 破空音只在起步播一次
        World world = owner.getWorld();
        if (world != null) {
            HunterSound.riptideHunterPounceDashSound(world, owner.getLocation());
            // 起手聚气特效
            HunterVfx.castGatherHunterPounceCharge(world, owner.getLocation());
        }
    }

    // ===== 每刻推进 =====

    /**
     * 推进扑击位移，走完全程后结算撕咬并起冷却。中途死亡或掉线时直接收工，但照常进冷却。
     */
    @Override
    public void update() {
        if (!pouncing) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            pouncing = false;
            stepsLeft = 0;
            stepVector = null;
            startCooldown(adjustedCooldownTicks());
            return;
        }

        Location current = owner.getLocation();
        Location next = current.clone().add(stepVector);
        // 高度不变，扑击是水平位移
        next.setY(current.getY());
        // 接管了位置就要自己吃掉摔落伤害
        owner.setFallDistance(0f);
        owner.teleport(next);

        // 每刻沿位移拉一段划痕，连成一条尾迹
        World world = next.getWorld();
        if (world != null) {
            HunterVfx.dashTrailHunterPounceDash(world, next, current, next);
        }

        stepsLeft--;
        if (stepsLeft <= 0) {
            pouncing = false;
            stepVector = null;
            bite(owner);
            startCooldown(adjustedCooldownTicks());
        }
    }

    // ===== 撕咬 =====

    /** 只对范围内最近的一名敌人结算，不是范围内全体，选出目标就返回。 */
    private void bite(Player owner) {
        Player victim = nearestHostile(owner);
        if (victim == null) {
            // 咬空也要有可见反馈
            World whiffWorld = owner.getWorld();
            if (whiffWorld != null) {
                HunterVfx.whiffHunterPounceWhiff(whiffWorld, owner.getLocation());
            }
            return;
        }
        if (vitals != null) {
            vitals.physicalDamage(victim, owner, BITE_DAMAGE);
        }
        // 给他人上药水要用目标自身的接口，buff 那个口只作用自己
        victim.addPotionEffect(PotionEffectType.SLOWNESS.createEffect(SLOWNESS_TICKS, SLOWNESS_AMPLIFIER));
        World world = victim.getWorld();
        if (world != null) {
            HunterSound.evokerFangsHunterPounceBiteSound(world, victim.getLocation());
        }
        if (vitals != null) {
            vitals.heal(owner, SELF_HEAL);
        }
        // 咬中的冲击特效
        if (world != null) {
            Vector axis = victim.getLocation().toVector().subtract(owner.getLocation().toVector());
            axis.setY(0d);
            HunterVfx.biteImpactHunterPounceImpact(world,
                    victim.getLocation().clone().add(0d, 1.0d, 0d), victim.getLocation(), axis);
        }
        faceTarget(owner, victim);
    }

    /** 范围内最近的敌对玩家，没有时返回 {@code null}。敌对关系问 {@code FactionComponent}。 */
    private Player nearestHostile(Player owner) {
        Location center = owner.getLocation();
        Player best = null;
        double bestDistanceSquared = Double.MAX_VALUE;
        for (Player candidate : center.getNearbyPlayers(BITE_RADIUS)) {
            if (candidate == null || candidate.equals(owner)) {
                continue;
            }
            if (!candidate.isOnline() || candidate.isDead() || candidate.getHealth() <= 0d) {
                continue;
            }
            Location at = candidate.getLocation();
            if (at.getWorld() == null || center.getWorld() == null || !at.getWorld().equals(center.getWorld())) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            double distanceSquared = at.distanceSquared(center);
            if (distanceSquared < bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                best = candidate;
            }
        }
        return best;
    }

    /** 本次应起的冷却，3 级进化起减 1 秒。 */
    private int adjustedCooldownTicks() {
        return evolution == null ? getCooldownTicks() : evolution.adjustedSkillCooldownTicks(getCooldownTicks());
    }

    /** 视线的水平单位向量。视线接近垂直时退回身体朝向，两者都退化时返回 {@code null}。 */
    private static Vector horizontalDirection(Player owner) {
        Vector view = owner.getLocation().getDirection();
        view.setY(0d);
        if (view.lengthSquared() < 1.0E-6d) {
            view = owner.getFacing().getDirection();
            view.setY(0d);
        }
        if (view.lengthSquared() < 1.0E-6d) {
            return null;
        }
        return view.normalize();
    }

    /** 原地转向目标，只改视角不改坐标。 */
    private static void faceTarget(Player owner, Player target) {
        Vector toTarget = target.getLocation().toVector().subtract(owner.getLocation().toVector());
        if (toTarget.lengthSquared() < 1.0E-6d) {
            return;
        }
        Location at = owner.getLocation().clone();
        at.setDirection(toTarget);
        owner.teleport(at);
    }

    /** 被眩晕或沉默时技能不可用。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    /** 本技能 0 耗能，直接回声明耗能，否则会多出一个能量不足态。 */
    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }
}
