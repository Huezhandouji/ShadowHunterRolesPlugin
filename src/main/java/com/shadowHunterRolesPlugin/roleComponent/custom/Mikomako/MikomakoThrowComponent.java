package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.FluidCollisionMode;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 主武器「决爵」的离手投掷组件，管理高速飞出、插地或插敌、拾回与超时飞回逻辑，由 {@code update()} 逐刻推进。 */
public class MikomakoThrowComponent extends RoleComponent {

    public static final String ID = "mikomako_throw";

    public static final double SPEED_PER_TICK = 50d / 20d;

    public static final double STRAIGHT_DISTANCE = 20d;

    public static final double GRAVITY_PER_TICK = 0.055d;

    public static final int RETURN_DELAY_TICKS = 200;

    public static final double RETURN_DISTANCE = 50d;

    public static final double PICKUP_RADIUS = 2.5d;

    public static final double HIT_RADIUS = 1.2d;

    public static final double SAMPLE_STEP = 0.2d;

    public static final double HIT_PHYSICAL = 15d;

    public static final int HIT_SANTE_MIN = 8;
    public static final int HIT_SANTE_MAX = 12;

    public static final double CHARGE_TRUE_PER_STACK = 3d;

    public static final double PICKUP_FROM_ENEMY_PHYSICAL = 10d;

    private enum Mode {
        NONE,
        FLYING,
        GROUND,
        ENEMY,
        RETURNING
    }

    private VitalsComponent vitals;
    private FactionComponent faction;
    private SanTEComponent sante;
    private MikomakoChargeComponent charge;
    private MikomakoSanDrainComponent sanDrain;
    private HotbarRenderComponent render;
    private MikomakoFloatingTextComponent voice;

    private Mode mode = Mode.NONE;
    private ItemDisplay display;
    private Vector velocity = new Vector(0, 0, 0);
    private double traveled;
    private int age;
    private int idleTicks;
    private UUID stuckTarget;
    private int phase;

    private static final float MODEL_FLATTEN_DEGREES = -45f;

    private static final boolean HEAD_AT_POSITIVE_X = true;

    public static final double VERTICAL_TUMBLE_CHANCE = 0.9d;

    private boolean verticalTumble = true;

    private Vector flightDir = new Vector(0, 0, 1);

    public MikomakoThrowComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<MikomakoThrowComponent> {

        public Specification() {
            super("MikomakoThrow");
            requires(VitalsComponent.class).requires(FactionComponent.class).requires(SanTEComponent.class)
                    .requires(MikomakoChargeComponent.class)
                    .requires(MikomakoSanDrainComponent.class);
            requiresOptional(HotbarRenderComponent.class);
            requiresOptional(MikomakoFloatingTextComponent.class);
        }

        @Override
        public MikomakoThrowComponent create(String id, ComponentServicesPort services) {
            return new MikomakoThrowComponent(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        faction = getComponent(FactionComponent.class);
        sante = getComponent(SanTEComponent.class);
        charge = getComponent(MikomakoChargeComponent.class);
        sanDrain = getComponent(MikomakoSanDrainComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        voice = getComponent(MikomakoFloatingTextComponent.class);
    }

    public boolean isOut() {
        return mode != Mode.NONE;
    }

    public boolean isStuckOnEnemy() {
        return mode == Mode.ENEMY;
    }

    public String modeName() {
        return mode.name();
    }

    public boolean throwWeapon(Player player) {
        if (mode != Mode.NONE || player == null || !player.isOnline()) {
            return false;
        }
        World world = player.getWorld();
        Vector dir = player.getEyeLocation().getDirection().normalize();
        Location spawn = player.getEyeLocation().add(dir.clone().multiply(1.2d));
        spawn.setYaw(0f);
        spawn.setPitch(0f);

        display = (ItemDisplay) world.spawnEntity(spawn, EntityType.ITEM_DISPLAY);
        ItemStack model = new ItemStack(Material.DIAMOND_HOE);
        if (charge != null && charge.hasCharge()) {
            ItemMeta meta = model.getItemMeta();
            if (meta != null) {
                meta.setEnchantmentGlintOverride(true);
                model.setItemMeta(meta);
            }
        }
        display.setItemStack(model);
        display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
        display.setBillboard(Display.Billboard.FIXED);
        display.setGravity(false);
        display.setInvulnerable(true);
        display.setPersistent(false);
        display.setSilent(true);
        display.setTeleportDuration(1);
        display.setViewRange(2.0f);
        applyTransform(0d);

        velocity = dir.clone().multiply(SPEED_PER_TICK);
        flightDir = dir.clone();
        verticalTumble = ThreadLocalRandom.current().nextDouble() < VERTICAL_TUMBLE_CHANCE;
        traveled = 0d;
        age = 0;
        idleTicks = 0;
        stuckTarget = null;
        mode = Mode.FLYING;
        requestRepaint();
        return true;
    }

    @Override
    public void update() {
        if (mode == Mode.NONE) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            despawn();
            return;
        }
        if (display == null || !display.isValid()) {
            reset();
            return;
        }

        age++;
        phase++;

        if (mode != Mode.RETURNING && display.getWorld().equals(owner.getWorld())
                && display.getLocation().distanceSquared(owner.getLocation()) > RETURN_DISTANCE * RETURN_DISTANCE) {
            mode = Mode.RETURNING;
            stickyClear();
        }

        switch (mode) {
            case FLYING -> tickFlying(owner);
            case GROUND -> tickGrounded(owner);
            case ENEMY -> tickOnEnemy(owner);
            case RETURNING -> tickReturning(owner);
            default -> {
            }
        }
    }

    // ===== 飞行与插驻 =====

    /** 按步长扫掠推进投掷物飞行，先判敌方玩家再判方块碰撞。 */
    private void tickFlying(Player owner) {
        Location from = display.getLocation();
        if (traveled >= STRAIGHT_DISTANCE) {
            velocity.setY(velocity.getY() - GRAVITY_PER_TICK);
        }
        Location next = from.clone().add(velocity);
        traveled += velocity.length();

        Vector delta = next.toVector().subtract(from.toVector());
        double length = delta.length();

        List<Player> candidates = new ArrayList<>();
        for (Player candidate : from.getNearbyPlayers(length + HIT_RADIUS + 1.0d)) {
            if (candidate == null || candidate.equals(owner) || !faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            candidates.add(candidate);
        }

        int steps = Math.max(1, (int) Math.ceil(length / SAMPLE_STEP));

        RayTraceResult blockHit = null;
        if (length > 1e-6) {
            blockHit = from.getWorld().rayTraceBlocks(from, delta.clone().normalize(), length,
                    FluidCollisionMode.NEVER, true);
        }
        double blockDistance = blockHit == null ? Double.MAX_VALUE
                : from.toVector().distance(blockHit.getHitPosition());

        for (int i = 1; i <= steps; i++) {
            double stepDistance = length * i / (double) steps;
            if (stepDistance > blockDistance) {
                break;
            }
            Location point = from.clone().add(delta.clone().multiply(i / (double) steps));
            Player victim = nearestCandidate(point, candidates);
            if (victim != null) {
                stickOnEnemy(owner, victim, point);
                return;
            }
        }

        if (blockHit != null) {
            Location hit = blockHit.getHitPosition().toLocation(from.getWorld())
                    .add(delta.clone().normalize().multiply(-0.05d));
            stickOnGround(hit, false);
            return;
        }

        if (next.getY() < next.getWorld().getMinHeight() - 5) {
            despawn();
            return;
        }

        display.teleport(next);
        applyTransform(age * (verticalTumble ? 22d : 14d));
        MikomakoVfx.throwTrail(next, phase);
    }

    private Player nearestCandidate(Location point, List<Player> candidates) {
        Player best = null;
        double bestDistance = HIT_RADIUS * HIT_RADIUS;
        for (Player candidate : candidates) {
            if (candidate == null || !candidate.isOnline() || candidate.isDead()) {
                continue;
            }
            double distance = candidate.getLocation().add(0d, 0.9d, 0d).distanceSquared(point);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private void tickGrounded(Player owner) {
        idleTicks++;
        Location at = display.getLocation();
        if (idleTicks % 4 == 0) {
            MikomakoVfx.stuckPulse(at, phase);
        }
        if (idleTicks >= RETURN_DELAY_TICKS) {
            mode = Mode.RETURNING;
            idleTicks = 0;
            return;
        }
        tryPickup(owner, at);
    }

    private void tickOnEnemy(Player owner) {
        Player target = stuckTarget == null ? null : Bukkit.getPlayer(stuckTarget);
        if (target == null || !target.isOnline() || target.isDead() || target.getHealth() <= 0d
                || !target.getWorld().equals(owner.getWorld())) {
            mode = Mode.RETURNING;
            stickyClear();
            return;
        }
        idleTicks++;
        Location at = target.getLocation().add(0d, 0.9d, 0d);
        display.teleport(at);
        applyTransform(0d);
        if (phase % 3 == 0) {
            MikomakoVfx.stuckPulse(at, phase);
        }
        if (idleTicks >= RETURN_DELAY_TICKS) {
            mode = Mode.RETURNING;
            idleTicks = 0;
            return;
        }
        tryPickup(owner, at);
    }

    private void tickReturning(Player owner) {
        Location at = display.getLocation();
        Location target = owner.getEyeLocation();
        if (!at.getWorld().equals(target.getWorld())) {
            display.teleport(target);
            pickup(owner, false);
            return;
        }
        Vector delta = target.toVector().subtract(at.toVector());
        double distance = delta.length();
        if (distance <= PICKUP_RADIUS) {
            pickup(owner, false);
            return;
        }
        Location next = at.clone().add(delta.normalize().multiply(Math.min(SPEED_PER_TICK, distance)));
        display.teleport(next);
        applyTransform(phase * 20d);
        MikomakoVfx.throwTrail(next, phase);
    }

    // ===== 命中与拾回 =====

    private void stickOnEnemy(Player owner, Player victim, Location at) {
        vitals.physicalDamage(victim, owner, HIT_PHYSICAL);
        int special = HIT_SANTE_MIN + (int) (Math.random() * (HIT_SANTE_MAX - HIT_SANTE_MIN + 1));
        sante.decreaseSanTE(victim.getUniqueId(), special);
        if (sanDrain != null) {
            sanDrain.onHit();
        }

        int used = charge == null ? 0 : charge.consume(Integer.MAX_VALUE);
        if (used > 0) {
            vitals.trueDamage(victim, owner, CHARGE_TRUE_PER_STACK * used);
        }

        MikomakoVfx.impact(at, used > 0);
        MikomakoSound.impact(at, used > 0);
        MikomakoVfx.hitMarker(victim, phase);

        if (victim.isDead() || victim.getHealth() <= 0d) {
            mode = Mode.RETURNING;
            stickyClear();
            requestRepaint();
            return;
        }

        stuckTarget = victim.getUniqueId();
        mode = Mode.ENEMY;
        idleTicks = 0;
        display.teleport(victim.getLocation().add(0d, 0.9d, 0d));
        applyTransform(0d);
        requestRepaint();
    }

    private void stickOnGround(Location at, boolean wasOnEnemy) {
        Location ground = at.clone();
        display.teleport(ground);
        applyTransform(0d);
        mode = Mode.GROUND;
        idleTicks = 0;
        stuckTarget = null;
        MikomakoVfx.impact(ground, false);
        MikomakoSound.impact(ground, false);
        if (wasOnEnemy) {
            MikomakoVfx.stuckPulse(ground, phase);
        }
    }

    private void stickyClear() {
        stuckTarget = null;
        idleTicks = 0;
    }

    private void tryPickup(Player owner, Location at) {
        if (!at.getWorld().equals(owner.getWorld())) {
            return;
        }
        if (at.distanceSquared(owner.getLocation().add(0d, 1.0d, 0d)) > PICKUP_RADIUS * PICKUP_RADIUS) {
            return;
        }
        boolean fromEnemy = mode == Mode.ENEMY;
        Player target = fromEnemy && stuckTarget != null ? Bukkit.getPlayer(stuckTarget) : null;
        if (fromEnemy && target != null && target.isOnline() && !target.isDead()) {
            vitals.physicalDamage(target, owner, PICKUP_FROM_ENEMY_PHYSICAL);
            MikomakoVfx.hitMarker(target, phase);
        }
        pickup(owner, fromEnemy);
    }

    private void pickup(Player owner, boolean fromEnemy) {
        MikomakoVfx.pickup(owner.getLocation().add(0d, 0.6d, 0d));
        MikomakoSound.pickup(owner);
        if (voice != null) {
            voice.sayMoment(owner, MikomakoFloatingTextComponent.MOMENT_PICKUP);
        }
        despawn();
    }

    private void despawn() {
        if (display != null && display.isValid()) {
            display.remove();
        }
        reset();
    }

    private void reset() {
        display = null;
        mode = Mode.NONE;
        velocity = new Vector(0, 0, 0);
        traveled = 0d;
        idleTicks = 0;
        stuckTarget = null;
        requestRepaint();
    }

    @Override
    public void stop() {
        despawn();
    }

    /** 更新投掷物展示实体的旋转与朝向变换，默认竖向翻滚，小概率沿长轴自旋。 */
    private void applyTransform(double spinDegrees) {
        if (display == null || !display.isValid()) {
            return;
        }
        Vector3f target = new Vector3f((float) flightDir.getX(), (float) flightDir.getY(),
                (float) flightDir.getZ());
        if (target.lengthSquared() < 1e-6f) {
            target.set(0f, 0f, 1f);
        }
        target.normalize();

        Quaternionf flatten = new Quaternionf(
                new AxisAngle4f((float) Math.toRadians(MODEL_FLATTEN_DEGREES), 0f, 0f, 1f));

        Quaternionf left;
        if (verticalTumble) {
            Quaternionf upright = new Quaternionf(
                    new AxisAngle4f((float) Math.toRadians(90d), 0f, 0f, 1f));
            Quaternionf base = upright.mul(flatten);
            Vector3f axis = new Vector3f(target.z, 0f, -target.x);
            if (axis.lengthSquared() < 1e-6f) {
                axis.set(1f, 0f, 0f);
            }
            axis.normalize();
            Quaternionf spin = new Quaternionf(
                    new AxisAngle4f((float) Math.toRadians(spinDegrees), axis.x, axis.y, axis.z));
            left = spin.mul(base);
        } else {
            Quaternionf spin = new Quaternionf(
                    new AxisAngle4f((float) Math.toRadians(spinDegrees), 1f, 0f, 0f));
            Vector3f headAxis = HEAD_AT_POSITIVE_X ? new Vector3f(1f, 0f, 0f) : new Vector3f(-1f, 0f, 0f);
            Quaternionf align = new Quaternionf().rotateTo(headAxis, target);
            left = align.mul(spin).mul(flatten);
        }

        display.setTransformation(new Transformation(
                new Vector3f(0f, 0f, 0f), left, new Vector3f(1.15f), new Quaternionf()));
    }

    private void requestRepaint() {
        if (render != null) {
            render.markDirty();
        }
    }
}
