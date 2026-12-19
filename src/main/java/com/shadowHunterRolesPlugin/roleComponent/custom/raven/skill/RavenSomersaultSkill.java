package com.shadowHunterRolesPlugin.roleComponent.custom.raven.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.RavenVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenAirMobilityPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenFloatingTextComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Random;

/**
 * 「林晨霜」三技能「涅斯捷罗夫筋斗」，地面形态在 0.2 秒内跃起 12 格并沿射线求得的落点高速俯冲砸地，造成半径 7 格范围伤害、1.5 秒眩晕与击飞。
 * <p>浮空形态跳过跃起并提升至 25 点物理伤害与 2 秒眩晕，同时联动触发落地冲击。手持且冷却就绪时实时预览落点标记，俯冲最长 10 秒，超时或撞墙即就地垂直砸地。
 */
public class RavenSomersaultSkill extends Skill {

    public static final String ID = "raven_somersault_skill";

    public static final int COOLDOWN_TICKS = 800;

    private static final int ENERGY_COST = 0;

    public static final double RISE_HEIGHT = 12.0d;

    public static final int RISE_TICKS = 4;

    public static final double RAY_LENGTH = 25.0d;

    public static final double RAY_STEP = 0.25d;

    public static final double LANDING_CLEARANCE = 3.0d;

    public static final double MAX_FOOT_ABOVE_SELF = 6.0d;

    public static final double DIVE_STEP_PER_TICK = 1.25d;

    public static final double IMPACT_RADIUS = 7.0d;

    public static final double GROUND_PHYSICAL_DAMAGE = 15d;

    public static final double HOVER_PHYSICAL_DAMAGE = 25d;

    public static final int IMPACT_SANTE_MIN = 4;
    public static final int IMPACT_SANTE_MAX = 7;

    public static final int GROUND_STUN_TICKS = 30;

    public static final int HOVER_STUN_TICKS = 40;

    public static final double LAUNCH_UP = 1.0d;

    public static final double LAUNCH_OUT = 0.45d;

    /** 俯冲阶段最长持续时间（10 秒），超时后停止水平突进并就地垂直砸地。 */
    public static final int MAX_FLIGHT_TICKS = 200;

    private static final int PLUNGE_GUARD_TICKS = 200;

    /** 俯冲单刻动作决策，继续朝落点推进或转入就地垂直下坠。 */
    public enum DiveAction {
        ADVANCE,
        PLUNGE
    }

    /** 技能运行阶段。 */
    public enum Phase {
        IDLE,
        RISE,
        DIVE
    }

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private FactionComponent faction;
    private RavenAirMobilityPassive flight;

    private RavenFloatingTextComponent voice;

    private HotbarRenderComponent render;

    private final Random random = new Random();

    // ===== 运行期状态 =====

    private Phase phase = Phase.IDLE;

    private Location riseOrigin;

    private int riseTick;

    private Location dashTarget;

    private int plungeTicks;

    private boolean plunging;

    private int flightDeadlineTick;

    private boolean hoverForm;

    private double phaseAngle;

    public RavenSomersaultSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<RavenSomersaultSkill> {

        public Specification() {
            super(Component.text("涅斯捷罗夫筋斗"),
                    List.of(
                            Component.text("地面：身下 1.5 格内需有方块；0.2 秒内垂直跃起 12 格后高速俯冲"),
                            Component.text("落点判定：以头部射出 25 格射线；遇可穿越方块穿过，遇不可穿越方块则"),
                            Component.text("  要求它上方有 2 格净空、且高度低于（跃起后高度 − 3），取它上方为落点"),
                            Component.text("  若整条射线没有合格落点 ⇒ 在射线末端垂直下坠，取垂足（不得高于自己 6 格）"),
                            Component.text("冷却走完且可以释放时，手持才显示落地区域标记（圈与叉），与俯冲目标同源"),
                            Component.text("落地对 r7 内敌人造成 15 点物理伤害、4~7 点特殊值伤害、1.5 秒眩晕并击飞"),
                            Component.text("浮空机动中使用：不再跃起，伤害提升至 25 点、眩晕提升至 2 秒，并与落地冲击一同触发"),
                            Component.text("最长持续 10 秒；超时或撞墙则不再突进，就地砸地；使用后清除浮空机动状态；冷却 40 秒")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.HEAVY_CORE);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(FactionComponent.class)
                    .requires(RavenAirMobilityPassive.class)
                    .requires(RavenFloatingTextComponent.class);
        }

        @Override
        public RavenSomersaultSkill create(String id, ComponentServicesPort services) {
            return new RavenSomersaultSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        flight = svc().components().get(RavenAirMobilityPassive.class);
        voice = svc().components().get(RavenFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        resetState();
    }

    @Override
    public void stop() {
        resetState();
        vitals = null;
        sante = null;
        buff = null;
        faction = null;
        flight = null;
        voice = null;
        render = null;
    }

    private void resetState() {
        phase = Phase.IDLE;
        riseOrigin = null;
        riseTick = 0;
        dashTarget = null;
        plungeTicks = 0;
        plunging = false;
        flightDeadlineTick = 0;
        hoverForm = false;
        phaseAngle = 0d;
    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            resetState();       
            return;
        }
        phaseAngle += 0.6d;
        switch (phase) {
            case IDLE -> drawLandingMarker(owner, resolveLandingPoint(owner));
            case RISE -> advanceRise(owner);
            case DIVE -> advanceDive(owner);
        }
    }

    /** 手持技能且不在冷却、闸门放行时在预测落点绘制圈叉标记。 */
    private void drawLandingMarker(Player owner, Location landing) {
        boolean holding = ID.equals(Skill.Utils.getSkillId(owner.getInventory().getItemInMainHand()));
        if (!shouldShowLandingMarker(holding, isCoolingDown(), canUse())) {
            return;
        }
        World world = owner.getWorld();
        if (world == null || landing == null) {
            return;
        }
        RavenVfx.ravenLandingMarker(world, landing.clone().add(0d, 0.06d, 0d), IMPACT_RADIUS);
    }

    private void advanceRise(Player owner) {
        if (riseOrigin == null || riseOrigin.getWorld() != owner.getWorld()) {
            resetState();
            return;
        }
        riseTick++;
        double targetY = riseOrigin.getY() + (RISE_HEIGHT * riseTick) / RISE_TICKS;
        Location at = riseOrigin.clone();
        at.setY(Math.min(targetY, riseOrigin.getY() + RISE_HEIGHT));
        boolean blocked = at.getBlock().getBoundingBox().getVolume() > 0d
                || at.clone().add(0d, 1d, 0d).getBlock().getBoundingBox().getVolume() > 0d;
        if (!blocked) {
            owner.teleport(at);
            owner.setFallDistance(0f);
        }
        RavenVfx.ravenSomersaultDiveTrail(owner.getWorld(), owner.getLocation(), phaseAngle);
        drawLandingMarker(owner, dashTarget);       
        if (blocked || riseTick >= RISE_TICKS) {
            phase = nextPhase(Phase.RISE, false);
            riseOrigin = null;
            riseTick = 0;
            RavenSound.ravenSomersaultDiveSound(owner.getWorld(), owner.getLocation());
        }
    }

    /** 推进俯冲，在到位、撞墙或超过 10 秒时转入垂直砸地，落地后结算范围效果。 */
    private void advanceDive(Player owner) {
        World world = owner.getWorld();
        if (world == null || dashTarget == null) {
            resetState();
            return;
        }
        Location current = owner.getLocation();
        if (current.getY() <= world.getMinHeight() + 1d) {
            resetState();
            return;
        }
        if (isOnGround(owner)) {
            resolveLanding(owner);
            return;
        }
        if (!plunging && shouldStopAdvancing(org.bukkit.Bukkit.getCurrentTick(), flightDeadlineTick)) {
            plunging = true;
        }

        Vector delta = dashTarget.toVector().subtract(current.toVector());
        boolean arrived = delta.length() <= DIVE_STEP_PER_TICK + 1.0E-6d;
        Location candidate = arrived ? current.clone()
                : current.clone().add(delta.normalize().multiply(DIVE_STEP_PER_TICK));
        boolean blocked = !arrived && candidate.getBlock().getBoundingBox().getVolume() > 0d;

        Location next;
        if (diveAction(plunging, arrived, blocked) == DiveAction.PLUNGE) {
            plunging = true;        
            next = plungeStep(world, current);
        } else {
            next = candidate;
        }

        if (plunging) {
            plungeTicks++;
            if (plungeTicks > PLUNGE_GUARD_TICKS) {
                resetState();
                return;
            }
        }
        owner.teleport(next);
        owner.setFallDistance(0f);
        RavenVfx.ravenSomersaultDiveTrail(world, owner.getLocation(), phaseAngle);
        drawLandingMarker(owner, dashTarget);

        if (isOnGround(owner)) {
            resolveLanding(owner);
        }
    }

    /** 按当前列地面高度向下夹紧推进单步下坠，避免嵌入半砖或台阶。 */
    private static Location plungeStep(World world, Location current) {
        double ground = groundYAt(world, current);
        double nextY = Math.max(ground, current.getY() - DIVE_STEP_PER_TICK);
        Location next = current.clone();
        next.setY(nextY);
        return next;
    }

    private static double groundYAt(World world, Location from) {
        int bx = from.getBlockX();
        int bz = from.getBlockZ();
        return RavenAirMobilityPassive.groundLevelY(from.getBlockY() - 1, world.getMinHeight(),
                by -> world.getBlockAt(bx, by, bz).getBoundingBox().getVolume() > 0d);
    }

    /** 判断当前刻是否已超过 10 秒最长突进期限。 */
    public static boolean shouldStopAdvancing(int nowTick, int deadlineTick) {
        return nowTick >= deadlineTick;
    }

    /** 根据当前下坠标志、到位判定与前方阻挡决定继续突进或转入垂直砸地。 */
    public static DiveAction diveAction(boolean alreadyPlunging, boolean arrived, boolean blocked) {
        if (alreadyPlunging || arrived || blocked) {
            return DiveAction.PLUNGE;
        }
        return DiveAction.ADVANCE;
    }

    private void resolveLanding(Player owner) {
        World world = owner.getWorld();
        Location center = owner.getLocation();
        if (world == null) {
            resetState();
            return;
        }
        double physical = hoverForm ? HOVER_PHYSICAL_DAMAGE : GROUND_PHYSICAL_DAMAGE;
        int stunTicks = hoverForm ? HOVER_STUN_TICKS : GROUND_STUN_TICKS;

        RavenSound.ravenSomersaultLandSound(world, center);
        RavenVfx.ravenSomersaultLandBurst(world, center.clone().add(0d, 0.1d, 0d), IMPACT_RADIUS);

        for (Entity entity : owner.getNearbyEntities(IMPACT_RADIUS, IMPACT_RADIUS, IMPACT_RADIUS)) {
            if (!(entity instanceof Player victim) || victim.equals(owner)) {
                continue;
            }
            if (victim.isDead() || !victim.isOnline()) {
                continue;
            }
            if (faction != null && !faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            if (vitals != null) {
                vitals.physicalDamage(victim, owner, physical);
            }
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(),
                        rollInclusive(random, IMPACT_SANTE_MIN, IMPACT_SANTE_MAX));
            }
            if (buff != null) {
                buff.addTo(victim, BuffType.STUN, stunTicks);
            }
            victim.setVelocity(launchVelocity(
                    victim.getLocation().getX() - center.getX(),
                    victim.getLocation().getZ() - center.getZ()));
            victim.setNoDamageTicks(0);
        }
        resetState();
    }

    // ===== 施放 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (phase != Phase.IDLE) {
            return;     
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        boolean hovering = flight != null && flight.isHovering();
        if (!hovering && (flight == null || !flight.canTakeOffHere())) {
            return;     
        }

        Location target = resolveLandingPoint(owner);
        if (target == null) {
            return;
        }
        hoverForm = hovering;
        dashTarget = target;
        plungeTicks = 0;
        plunging = false;
        flightDeadlineTick = org.bukkit.Bukkit.getCurrentTick() + MAX_FLIGHT_TICKS;

        if (hovering && flight != null) {
            flight.armLandingImpactForCurrentHeight();
        }
        if (flight != null) {
            flight.endHover();      
        }

        if (voice != null) {
            voice.saySkill(owner, RavenFloatingTextComponent.MOMENT_SKILL_SOMERSAULT);
        }

        phase = nextPhase(Phase.IDLE, hovering);
        if (phase == Phase.RISE) {
            riseOrigin = owner.getLocation().clone();
            riseTick = 0;
            RavenSound.ravenSomersaultLaunchSound(world, owner.getLocation());
        } else {
            riseOrigin = null;
            riseTick = 0;
            owner.setFallDistance(0f);
            RavenSound.ravenSomersaultDiveSound(world, owner.getLocation());
        }
        startCooldown();
        if (render != null) {
            render.requestRepaint();
        }
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    // ===== 状态读口 =====

    public Phase phase() {
        return phase;
    }

    public Location dashTarget() {
        return dashTarget == null ? null : dashTarget.clone();
    }

    // ===== 纯函数 =====

    /** 根据当前阶段与起手是否浮空返回下一运行阶段。 */
    public static Phase nextPhase(Phase current, boolean startHovering) {
        if (current == null) {
            return Phase.IDLE;
        }
        return switch (current) {
            case IDLE -> startHovering ? Phase.DIVE : Phase.RISE;
            case RISE -> Phase.DIVE;
            case DIVE -> Phase.IDLE;
        };
    }

    /** 计算跃起后的参考高度，浮空形态直接返回当前高度。 */
    public static double apexYFor(double currentY, boolean hovering) {
        return currentY + (hovering ? 0d : RISE_HEIGHT);
    }

    /** 判断候选方块顶面是否低于跃起高度减 {@value #LANDING_CLEARANCE} 从而允许落脚。 */
    public static boolean isLandable(double surfaceY, double apexY) {
        return surfaceY < apexY - LANDING_CLEARANCE;
    }

    /** 判断手持落点标记是否满足主手持有、未冷却且闸门放行三个条件。 */
    public static boolean shouldShowLandingMarker(boolean holdingSkill, boolean coolingDown, boolean castable) {
        return holdingSkill && !coolingDown && castable;
    }

    public static boolean hasHeadroom(boolean aboveOnePassable, boolean aboveTwoPassable) {
        return aboveOnePassable && aboveTwoPassable;
    }

    public static boolean isFootAcceptable(double footY, double selfY) {
        return footY <= selfY + MAX_FOOT_ABOVE_SELF;
    }

    /** 计算落点对目标的击飞速度向量，含固定竖直冲量与向外水平冲量。 */
    public static Vector launchVelocity(double offsetX, double offsetZ) {
        Vector flat = new Vector(offsetX, 0d, offsetZ);
        if (flat.lengthSquared() > 1.0E-6d) {
            flat.normalize().multiply(LAUNCH_OUT);
        } else {
            flat = new Vector(0d, 0d, 0d);
        }
        return new Vector(flat.getX(), LAUNCH_UP, flat.getZ());
    }

    public static int rollInclusive(Random random, int min, int max) {
        if (random == null || max <= min) {
            return min;
        }
        return min + random.nextInt(max - min + 1);
    }

    // ===== 落点算法 =====

    /** 从眼部沿视线扫描 25 格求解落点，未命中合格方块时在射线末端垂直下坠求垂足，供预览标记与实际俯冲共用。 */
    private Location resolveLandingPoint(Player owner) {
        Location eye = owner.getEyeLocation();
        World world = owner.getWorld();
        if (eye == null || world == null) {
            return null;
        }
        Vector direction = eye.getDirection();
        if (direction.lengthSquared() < 1.0E-6d) {
            return null;
        }
        Vector unit = direction.clone().normalize();
        double apexY = apexYFor(owner.getLocation().getY(),
                flight != null && flight.isHovering());

        for (double t = RAY_STEP; t <= RAY_LENGTH + 1.0E-6d; t += RAY_STEP) {
            Location at = eye.clone().add(unit.clone().multiply(t));
            Block block = at.getBlock();
            if (block.isPassable()) {
                continue;                       
            }
            int bx = block.getX();
            int by = block.getY();
            int bz = block.getZ();
            boolean headroom = hasHeadroom(
                    world.getBlockAt(bx, by + 1, bz).isPassable(),
                    world.getBlockAt(bx, by + 2, bz).isPassable());
            if (!headroom) {
                continue;                       
            }
            double surfaceY = by + 1d;
            if (!isLandable(surfaceY, apexY)) {
                continue;
            }
            return new Location(world, bx + 0.5d, surfaceY, bz + 0.5d);
        }

        Location end = eye.clone().add(unit.clone().multiply(RAY_LENGTH));
        return footBelow(world, end, owner.getLocation().getY());
    }

    /** 从射线末端垂直下坠查找首个不可穿越方块顶面，高于自身 6 格或无地面时退化为同高度末端。 */
    private static Location footBelow(World world, Location from, double selfY) {
        int bx = from.getBlockX();
        int bz = from.getBlockZ();
        for (int by = from.getBlockY(); by >= world.getMinHeight(); by--) {
            if (!world.getBlockAt(bx, by, bz).isPassable()) {
                double footY = by + 1d;
                if (isFootAcceptable(footY, selfY)) {
                    return new Location(world, bx + 0.5d, footY, bz + 0.5d);
                }
                break;      
            }
        }
        return new Location(world, from.getX(), selfY, from.getZ());
    }

    private static boolean isOnGround(Player owner) {
        return RavenAirMobilityPassive.isTouchingGround(heightAboveGround(owner));
    }

    private static double heightAboveGround(Player owner) {
        Location at = owner.getLocation();
        World world = at.getWorld();
        if (world == null) {
            return 0d;
        }
        int bx = at.getBlockX();
        int bz = at.getBlockZ();
        double ground = RavenAirMobilityPassive.groundLevelY(at.getBlockY() - 1, world.getMinHeight(),
                by -> world.getBlockAt(bx, by, bz).getBoundingBox().getVolume() > 0d);
        return at.getY() - ground;
    }
}
