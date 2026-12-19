package com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 「林」二技能「影袭」，沿视线方向瞬间跃进 8 格（向下分量拉平以避免低头失效，最多穿透 2 格墙体），对路径半径 2 格圆柱内敌人造成 4 点真实伤害并按命中人数回复生命，留下横向紫色螺旋粒子。 */
public class LinShadowRaidSkill extends Skill {

    public static final String ID = "lin_skill_shadowRaid";

    public static final double DASH_DISTANCE = 8.0d;

    public static final double STEP = 0.25d;

    public static final int MAX_WALL_TRAVERSE = 2;

    public static final double CYLINDER_RADIUS = 2.0d;

    public static final double TRUE_DAMAGE = 4.0d;

    public static final double HEAL_PER_TARGET = 4.0d;

    public static final int COOLDOWN_TICKS = 160;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private EnergyComponent energy;
    private BuffComponent buff;

    public LinShadowRaidSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<LinShadowRaidSkill> {

        public Specification() {
            super(Component.text("影袭"),
                    List.of(
                            Component.text("在0.1秒内向前跃进8格（可穿墙，最多2格）"),
                            Component.text("对跃进点至结束点的r=2圆柱内所有敌人造成4点真实伤害"),
                            Component.text("若成功造成伤害，则回复自己4点生命（不重复回复）"),
                            Component.text("留下横向紫色螺旋粒子，并播放跃进音效"),
                            Component.text("冷却：8秒")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.AMETHYST_BLOCK);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinShadowRaidSkill create(String id, ComponentServicesPort services) {
            return new LinShadowRaidSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Location from = owner.getLocation().clone();
        Vector direction = dashDirection(owner.getEyeLocation().getDirection());
        Location destination = dashDestination(from, direction, DASH_DISTANCE);

        LinSound.shadowRaidDashSound(world, from);

        boolean moved = destination != null && !destination.equals(from);
        if (moved) {
            owner.teleport(destination);
            owner.setFallDistance(0f);
        }

        Location hitTo = moved ? destination : from;
        int healed = resolveCylinderHit(owner, from, hitTo);
        if (healed > 0) {
            LinSound.shadowRaidHitSound(world, from);
        }

        Location spiralEnd = from.clone().add(direction.clone().multiply(DASH_DISTANCE));
        LinVfx.shadowRaidSpiral(world, from, spiralEnd);

        startCooldown();
    }

    /** 对路径圆柱内的敌对玩家结算真实伤害，按去重后的命中人数回复自身生命。 */
    private int resolveCylinderHit(Player owner, Location from, Location to) {
        if (vitals == null || from == null || to == null || from.getWorld() == null) {
            return 0;
        }
        World world = from.getWorld();
        Vector axis = to.toVector().subtract(from.toVector());
        double axisLength = axis.length();

        double minX = Math.min(from.getX(), to.getX()) - CYLINDER_RADIUS;
        double maxX = Math.max(from.getX(), to.getX()) + CYLINDER_RADIUS;
        double minY = Math.min(from.getY(), to.getY()) - CYLINDER_RADIUS;
        double maxY = Math.max(from.getY(), to.getY()) + CYLINDER_RADIUS + 2.0d;
        double minZ = Math.min(from.getZ(), to.getZ()) - CYLINDER_RADIUS;
        double maxZ = Math.max(from.getZ(), to.getZ()) + CYLINDER_RADIUS;

        Set<java.util.UUID> hit = new HashSet<>();
        List<LivingEntity> candidates = new ArrayList<>();
        for (org.bukkit.entity.Entity entity : world.getNearbyEntities(
                new Location(world,
                        (minX + maxX) / 2d, (minY + maxY) / 2d, (minZ + maxZ) / 2d),
                (maxX - minX) / 2d, (maxY - minY) / 2d, (maxZ - minZ) / 2d)) {
            if (!(entity instanceof LivingEntity living) || entity.getUniqueId().equals(owner.getUniqueId())) {
                continue;
            }
            if (isInsideCylinder(living.getLocation().add(0d, 0.9d, 0d), from, axis, axisLength)) {
                candidates.add(living);
            }
        }

        for (LivingEntity victim : candidates) {
            if (!hit.add(victim.getUniqueId())) {
                continue;
            }
            vitals.trueDamage(victim, owner, TRUE_DAMAGE);
            LinVfx.shadowRaidSpiral(victim.getWorld(),
                    victim.getLocation().clone().add(0d, 1d, 0d),
                    victim.getLocation().clone().add(0d, 1.3d, 0d));
        }

        int count = hit.size();
        if (count > 0 && vitals != null) {
            vitals.heal(owner, HEAL_PER_TARGET * count);
        }
        return count;
    }

    /** 判断目标点是否落在以 {@code from} 为起点、{@code axis} 为轴的有限圆柱内。 */
    public static boolean isInsideCylinder(Location point, Location from, Vector axis, double axisLength) {
        if (point == null || from == null || axis == null) {
            return false;
        }
        Vector toPoint = point.toVector().subtract(from.toVector());
        if (axisLength < 1.0E-6d) {
            return toPoint.lengthSquared() <= CYLINDER_RADIUS * CYLINDER_RADIUS;
        }
        Vector unit = axis.clone().multiply(1d / axisLength);
        double projection = toPoint.dot(unit);
        if (projection < -CYLINDER_RADIUS || projection > axisLength + CYLINDER_RADIUS) {
            return false;
        }
        Vector radial = toPoint.clone().subtract(unit.clone().multiply(projection));
        return radial.lengthSquared() <= CYLINDER_RADIUS * CYLINDER_RADIUS;
    }

    /** 计算跃进方向，将视线向下分量夹为 0 而保留向上分量，返回单位向量。 */
    public static Vector dashDirection(Vector look) {
        if (look == null) {
            return new Vector(0d, 0d, 1d);
        }
        Vector flat = new Vector(look.getX(), Math.max(0d, look.getY()), look.getZ());
        if (flat.lengthSquared() < 1.0E-9d) {
            return new Vector(0d, 0d, 1d);
        }
        return flat.normalize();
    }

    /** 沿跃进方向采样终点，最多允许连续穿过 {@value #MAX_WALL_TRAVERSE} 格墙体，返回最后一个可通过位置。 */
    private Location dashDestination(Location origin, Vector direction, double distance) {
        if (origin == null || origin.getWorld() == null || direction == null) {
            return origin;
        }
        Vector unit = direction.clone();
        if (unit.lengthSquared() < 1.0E-9d) {
            return origin;
        }
        unit.normalize();
        Location best = origin.clone();
        double wallBudget = MAX_WALL_TRAVERSE;
        for (double t = STEP; t <= distance + 1.0E-6d; t += STEP) {
            Location candidate = origin.clone().add(unit.clone().multiply(t));
            if (isPassable(candidate)) {
                best = candidate;
                wallBudget = MAX_WALL_TRAVERSE;
            } else {
                wallBudget -= STEP;
                if (wallBudget < 0d) {
                    break;
                }
            }
        }
        return best;
    }

    private static boolean isPassable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    // ===== 外观 =====

    /** 构建技能物品，仅能量不足时同样附加附魔光效以区分冷却状态。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (!isCoolingDown() && canUse() && currentEnergy() < getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
