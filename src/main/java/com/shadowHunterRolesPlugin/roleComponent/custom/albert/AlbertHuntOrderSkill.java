package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.List;

/** 艾尔伯特二技能「猎杀指令」，发射射程 25 格的信号弹标记半径 10 格的集火区域，持续 10 秒使无人机无视距离优先集火、攻速提升 50% 并追加 2 点灵魂伤害。 */
public class AlbertHuntOrderSkill extends Skill {

    public static final String ID = "albert_skill_huntOrder";

    private static final int COOLDOWN_TICKS = 240;

    private static final int ENERGY_COST = 10;

    public static final double MAX_AIM_RANGE = 25.0d;

    public static final double AIM_HIT_RADIUS = 1.4d;

    private AlbertDroneSystem drones;
    private AlbertLockOnPassive lockOn;
    private EnergyComponent energy;
    private BuffComponent buff;
    private AlbertFloatingTextComponent floatingText;

    public AlbertHuntOrderSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<AlbertHuntOrderSkill> {

        public Specification() {
            super(Component.text("猎杀指令"),
                    List.of(
                            Component.text("发射信号弹（最大射程 25 格，到达即爆开）标记半径 10 格的区域"),
                            Component.text("目标区域高亮显示，命令所有无人机集火该区域，持续 10 秒"),
                            Component.text("区域内的敌人被无人机无视距离优先攻击"),
                            Component.text("期间无人机攻击速度提升 50%"),
                            Component.text("期间无人机每次攻击额外造成 2 点灵魂伤害"),
                            Component.text("区域内所有敌人被附加「猎杀目标」"),
                            Component.text("冷却 12 秒 · 消耗 10 能量")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.GOLD_INGOT);
            requires(AlbertDroneSystem.class).requires(AlbertLockOnPassive.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class)
                    .requires(AlbertFloatingTextComponent.class).requires(FactionComponent.class);
        }

        @Override
        public AlbertHuntOrderSkill create(String id, ComponentServicesPort services) {
            return new AlbertHuntOrderSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        drones = svc().components().get(AlbertDroneSystem.class);
        lockOn = svc().components().get(AlbertLockOnPassive.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        floatingText = svc().components().get(AlbertFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || drones == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        if (energy != null && !energy.tryConsume(ENERGY_COST)) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Location from = owner.getEyeLocation();
        Location center = aimPoint(owner, from);
        if (center == null) {
            return;
        }

        drones.openFocusWindow(center, AlbertDroneSystem.FOCUS_WINDOW_TICKS);
        int marked = markAreaEnemies(owner, center);

        AlbertVfx.signalAlbertHuntOrder(world, from, center);
        AlbertSound.fireworkLaunchAlbertHuntOrderCastSound(world, from);
        AlbertSound.witherShootAlbertHuntOrderImpactSound(world, center);

        if (floatingText != null) {
            floatingText.saySkill(owner, AlbertFloatingTextComponent.MOMENT_SKILL_2);
        }

        startCooldown();
    }

    private int markAreaEnemies(Player owner, Location center) {
        if (lockOn == null || center.getWorld() == null) {
            return 0;
        }
        int count = 0;
        for (Player candidate : center.getNearbyPlayers(AlbertDroneSystem.FOCUS_RADIUS)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            lockOn.mark(candidate);
            AlbertVfx.markAlbertHuntTarget(candidate.getWorld(),
                    candidate.getLocation().clone().add(0d, 2.35d, 0d));
            count++;
        }
        return count;
    }

    private Location aimPoint(Player owner, Location eye) {
        World world = owner.getWorld();
        if (world == null) {
            return null;
        }
        Vector direction = eye.getDirection().normalize();

        double limit = MAX_AIM_RANGE;
        RayTraceResult blockHit = world.rayTraceBlocks(eye, direction, MAX_AIM_RANGE,
                FluidCollisionMode.NEVER, true);
        if (blockHit != null && blockHit.getHitPosition() != null) {
            limit = Math.min(limit, blockHit.getHitPosition().distance(eye.toVector()));
        }

        Player best = null;
        double bestAlong = Double.MAX_VALUE;
        for (Player candidate : eye.getNearbyPlayers(MAX_AIM_RANGE)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            Location chest = candidate.getLocation().clone().add(0d, 1.0d, 0d);
            Vector delta = chest.toVector().subtract(eye.toVector());
            double along = delta.dot(direction);
            if (along <= 0d || along > limit) {
                continue;
            }
            if (delta.clone().subtract(direction.clone().multiply(along)).length() > AIM_HIT_RADIUS) {
                continue;
            }
            if (along < bestAlong) {
                bestAlong = along;
                best = candidate;
            }
        }
        if (best != null) {
            return best.getLocation().clone();
        }
        if (blockHit != null && blockHit.getHitPosition() != null) {
            return blockHit.getHitPosition().toLocation(world);
        }
        return eye.clone().add(direction.clone().multiply(MAX_AIM_RANGE));
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (drones != null && drones.focusActive()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
            return stack;
        }
        if (!isCoolingDown() && canUse() && currentEnergy() < getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }
}
