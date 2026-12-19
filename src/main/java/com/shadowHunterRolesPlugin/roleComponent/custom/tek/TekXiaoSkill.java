package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** 「特克」一技能「刺霄」，向前方 6.5 格长廊刺击造成 10 点物理伤害并附加 1 层真理，随后瞬移到最远被命中敌人身后（身后被阻挡则留在原地）。 */
public class TekXiaoSkill extends Skill implements OperationProvider {

    public static final String ID = "tekXiaoSkill";

    // ===== 数值常量 =====

    private static final double THRUST_RANGE = 6.5d;

    private static final double THRUST_LATERAL_RADIUS = 1.5d;

    private static final double THRUST_VERTICAL_TOLERANCE = 2.5d;

    private static final double DAMAGE = 10d;

    private static final double BEHIND_DISTANCE = 1.2d;

    private static final int COOLDOWN_TICKS = 200;

    private static final String COOLDOWN_SECONDS = "10";

    private static final int ENERGY_COST = 0;

    private static final double TRAIL_STEP = 0.35d;

    private VitalsComponent vitals;
    private BuffComponent buff;
    private EnergyComponent energy;
    private TekDestinyPassive destiny;

    // ===== 诊断统计 =====

    private int scanned;

    private int rejectedHostile;

    private int rejectedGeometry;

    private int lastHits;

    public TekXiaoSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<TekXiaoSkill> {

        public Specification() {
            super(Component.text("刺霄"),
                    List.of(Component.text("向前方 " + THRUST_RANGE + " 格刺出一击，造成 "
                                    + (int) DAMAGE + " 点物理伤害并附加一层「真理」"),
                            Component.text("同时瞬移到最远的被击中敌方身后（若其后被阻挡则不会瞬移）"),
                            Component.text("冷却 " + COOLDOWN_SECONDS + " 秒")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.ECHO_SHARD);
            requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(EnergyComponent.class).requires(TekDestinyPassive.class).requires(FactionComponent.class);
        }

        @Override
        public TekXiaoSkill create(String id, ComponentServicesPort services) {
            return new TekXiaoSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        destiny = svc().components().get(TekDestinyPassive.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || vitals == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        if (energy != null && getEnergyCost() > 0 && !energy.tryConsume(getEnergyCost())) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Location eye = owner.getEyeLocation().clone();
        Vector axis = horizontal(eye.getDirection());
        if (axis == null) {
            return;
        }

        List<Player> hits = collectHits(owner);
        lastHits = hits.size();

        Location end = eye.clone().add(axis.clone().multiply(THRUST_RANGE));
        TekVfx.thrustLine(world, eye, end, TRAIL_STEP);
        TekSound.xiaoThrustSound(world, eye);

        Player farthest = null;
        double farthestDist = -1d;
        for (Player victim : hits) {
            vitals.physicalDamage(victim, owner, DAMAGE);
            if (destiny != null) {
                destiny.onHit(victim);
            } else {
                TekTruth.addOne(victim.getUniqueId());
            }
            double dist = victim.getLocation().distanceSquared(owner.getLocation());
            if (dist > farthestDist) {
                farthestDist = dist;
                farthest = victim;
            }
        }

        if (farthest != null) {
            Location behind = behindSpot(farthest, owner);
            if (behind != null) {
                Location origin = owner.getLocation().clone();
                owner.teleport(behind);
                TekVfx.blinkEcho(world, origin);
                TekSound.xiaoBlinkSound(world, behind);
            } else {
                TekSound.xiaoBlockedSound(world, owner.getLocation());
            }
        }

        startCooldown();
    }

    /** 按水平前向距离、水平侧向偏移与脚底高差收集长廊内的敌对命中玩家。 */
    private List<Player> collectHits(Player owner) {
        List<Player> hits = new ArrayList<>();
        scanned = 0;
        rejectedHostile = 0;
        rejectedGeometry = 0;

        Vector axis = horizontal(owner.getEyeLocation().getDirection());
        if (axis == null) {
            axis = horizontal(owner.getFacing().getDirection());
        }
        if (axis == null) {
            axis = new Vector(1d, 0d, 0d);
        }

        Location origin = owner.getLocation();
        double searchRadius = Math.hypot(THRUST_RANGE, THRUST_LATERAL_RADIUS);
        for (Player candidate : origin.getNearbyPlayers(searchRadius)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            scanned++;
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                rejectedHostile++;
                continue;
            }
            Location t = candidate.getLocation();
            if (!insideThrustCorridor(
                    t.getX() - origin.getX(),
                    t.getZ() - origin.getZ(),
                    t.getY() - origin.getY(),
                    axis.getX(), axis.getZ())) {
                rejectedGeometry++;
                continue;
            }
            hits.add(candidate);
        }
        return hits;
    }

    /** 判断目标相对偏移是否落在前向距离、侧向半径与脚底高差三者构成的长廊内。 */
    static boolean insideThrustCorridor(double dx, double dz, double dy,
                                       double axisX, double axisZ) {
        double along = dx * axisX + dz * axisZ;
        if (along < 0d || along > THRUST_RANGE) {
            return false;
        }
        double lateral = Math.abs(dx * axisZ - dz * axisX);
        if (lateral > THRUST_LATERAL_RADIUS) {
            return false;
        }
        return Math.abs(dy) <= THRUST_VERTICAL_TOLERANCE;
    }

    static double thrustRangeForTest() {
        return THRUST_RANGE;
    }

    static double thrustLateralRadiusForTest() {
        return THRUST_LATERAL_RADIUS;
    }

    static double thrustVerticalToleranceForTest() {
        return THRUST_VERTICAL_TOLERANCE;
    }

    private Location behindSpot(Player enemy, Player owner) {
        Vector dir = horizontal(enemy.getLocation().toVector()
                .subtract(owner.getLocation().toVector()));
        if (dir == null) {
            return null;
        }
        Location spot = enemy.getLocation().clone().add(dir.multiply(BEHIND_DISTANCE));
        return isSafeStanding(spot) ? spot : null;
    }

    private static boolean isSafeStanding(Location spot) {
        if (spot == null || spot.getWorld() == null) {
            return false;
        }
        Location feet = spot.clone();
        Location head = spot.clone().add(0d, 1d, 0d);
        Location below = spot.clone().add(0d, -0.2d, 0d);
        return !isSolid(feet) && !isSolid(head) && isSolid(below);
    }

    private static boolean isSolid(Location at) {
        Block block = at.getBlock();
        return block.getBoundingBox().getVolume() > 0d;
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

    // ===== 操作面 =====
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

    /** 组件操作面，支持 {@code state} 查询上次施放的命中与筛选统计。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) {
            return null;
        }
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length != 1 || tokens[0].isEmpty()) {
            return null;
        }
        if (!"state".equals(tokens[0])) {
            return null;
        }
        return "hits=" + lastHits
                + " scanned=" + scanned
                + " rejectedHostile=" + rejectedHostile
                + " rejectedGeometry=" + rejectedGeometry
                + " range=" + THRUST_RANGE
                + " lateral=" + THRUST_LATERAL_RADIUS
                + " vertical=" + THRUST_VERTICAL_TOLERANCE;
    }
}
