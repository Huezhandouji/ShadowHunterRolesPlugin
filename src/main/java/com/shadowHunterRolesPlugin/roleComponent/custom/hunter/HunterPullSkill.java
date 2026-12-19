package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;

/**
 * 猎手的技能「拉回」。引导 0.3 秒后向前方 12 格长廊穿刺，造成 15 点物理伤害，最多命中一名敌人。
 * 命中后不进冷却，0.8 秒起把目标以每秒 10 格拽向视角前方，再次释放加速到每秒 20 格，
 * 目标到位、逃脱、死亡或超过 2.5 秒才进冷却。目标自己位移超过 2.5 格视为脱离控制。
 */
public class HunterPullSkill extends Skill {

    public static final String ID = "hunter_skill_pullback";

    /** 冷却 6 秒，打空或拉回结束后才起算。 */
    private static final int COOLDOWN_TICKS = 120;

    private static final int ENERGY_COST = 0;

    private static final int CHANNEL_TICKS = 6;

    public static final double THRUST_RANGE = 12d;

    /** 穿刺的侧向容差，长廊半宽。 */
    public static final double THRUST_LATERAL = 1.6d;

    /** 穿刺的高差容差，脚底对脚底。 */
    public static final double THRUST_VERTICAL = 2.5d;

    private static final double THRUST_DAMAGE = 15d;

    private static final int PULL_DELAY_TICKS = 16;

    public static final double PULL_SPEED_PER_TICK = 10d / 20d;

    /** 每次再次释放给拉回速度加的增量，按一次就到上限。 */
    public static final double PULL_ACCELERATION_STEP_PER_TICK = 10d / 20d;

    /** 拉回速度上限，每秒 20 格。 */
    public static final double PULL_SPEED_MAX_PER_TICK = 20d / 20d;

    /** 加速次数的计数上限，只为不让计数器无限增长。 */
    private static final int MAX_PULL_ACCELERATION = 8;

    public static final double PULL_ANCHOR_DISTANCE = 2.5d;

    /** 离锚点这么近就算到位。 */
    private static final double PULL_ARRIVE_DISTANCE = 1.0d;

    /** 蓄力粒子中心沿朝向前移的距离，让开准星。 */
    private static final double CHANNEL_CENTER_FORWARD = 0.65d;

    /** 蓄力粒子中心相对脚底的高度，压在腰前让开准星。 */
    private static final double CHANNEL_CENTER_HEIGHT = 0.8d;

    public static final int PULL_MAX_TICKS = 50;

    /** 脱离控制的位移阈值，走路和落地抖动够不着，技能位移能超过。 */
    public static final double ESCAPE_DISTANCE = 2.5d;

    /** 屏幕微小缩放的持续刻数。 */
    public static final int SCREEN_ZOOM_TICKS = 1;

    /** 屏幕微小缩放的缓慢增幅，0 是最轻的一档。 */
    public static final int SCREEN_ZOOM_AMPLIFIER = 0;

    /** 状态机相位。 */
    private enum Phase {
        /** 空闲。 */
        IDLE,
        /** 引导中（0.3 秒）。 */
        CHANNEL,
        /** 已命中，等待 0.8 秒后再拉，此时不在冷却里，可再次释放加速。 */
        DELAY,
        /** 正在拉，此时不在冷却里，可再次释放加速。 */
        PULL
    }

    private VitalsComponent vitals;
    private BuffComponent buff;
    private SanTEComponent sante;
    private HunterEvolutionPassive evolution;
    private HunterStealthSkill stealth;

    // ===== 状态机字段 =====

    private Phase phase = Phase.IDLE;

    private int channelLeft;

    private int delayLeft;

    private int pullLeft;

    private UUID pullTargetId;

    /** 上一次把目标写到的位置，下一刻用它判断是否脱离。 */
    private Location expected;

    /** 本轮累计的加速次数，只在 {@link #reset()} 里归零。 */
    private int pullAcceleration;

    public HunterPullSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，垂泪藤。 */
    public static final class Specification extends Skill.Specification<HunterPullSkill> {

        public Specification() {
            super(Component.text("拉回"),
                    List.of(
                            Component.text("引导 0.3 秒后向前方 12 格穿刺，造成 15 点物理伤害"),
                            Component.text("一次最多命中一名敌人"),
                            Component.text("0.8 秒后把被命中者以每秒 8 格拽向视角前方"),
                            Component.text("命中后不进入冷却：可再次释放加速拖拽，敌人到位后才进冷却"),
                            Component.text("对方可用一次技能位移脱离控制；冷却 6 秒")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.WEEPING_VINES);
            requires(VitalsComponent.class).requires(FactionComponent.class);
            requires(BuffComponent.class);
            requires(HunterEvolutionPassive.class);
            requires(HunterStealthSkill.class);
        }

        @Override
        public HunterPullSkill create(String id, ComponentServicesPort services) {
            return new HunterPullSkill(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        evolution = svc().components().get(HunterEvolutionPassive.class);
        stealth = svc().components().get(HunterStealthSkill.class);
    }

    /** 清空状态机和依赖引用，不起冷却。 */
    @Override
    public void stop() {
        reset();
        vitals = null;
        buff = null;
        sante = null;
        evolution = null;
        stealth = null;
    }

    // ===== 施放 =====

    /** 施放入口。空闲时进入引导，等待或拖拽中再次释放则加速，引导中忽略。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            return;
        }

        if (phase == Phase.DELAY || phase == Phase.PULL) {
            acceleratePull(owner);
            return;
        }
        if (phase != Phase.IDLE) {
            return;
        }
        if (isCoolingDown() || !canUse()) {
            return;
        }

        // 使用技能会中断遁形
        if (stealth != null) {
            stealth.breakStealth();
        }

        phase = Phase.CHANNEL;
        channelLeft = CHANNEL_TICKS;

        World world = owner.getWorld();
        if (world != null) {
            HunterSound.crossbowLoadHunterPullChannelSound(world, owner.getLocation());
            // 蓄力汇聚特效
            HunterVfx.channelGatherHunterPullChannel(world, pullChannelCenter(owner), horizontalAxis(owner), 0);
        }
    }

    // ===== 每刻推进 =====

    /** 每刻推进状态机，被命中者失效时立刻收工并进冷却。 */

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            if (phase != Phase.IDLE) {
                // 技能已经放出去了，照常进冷却
                finishPullCycle();
            }
            return;
        }

        // 被命中者没了就立刻收工，不再拖拽尸体
        if (pullTargetId != null && pullTarget() == null) {
            finishPullCycle();
            return;
        }

        switch (phase) {
            case CHANNEL -> {
                // 蓄力汇聚逐刻收束
                World channelWorld = owner.getWorld();
                if (channelWorld != null) {
                    HunterVfx.channelGatherHunterPullChannel(channelWorld, pullChannelCenter(owner),
                            horizontalAxis(owner), CHANNEL_TICKS - channelLeft);
                }
                channelLeft--;
                if (channelLeft <= 0) {
                    resolveThrust(owner);
                }
            }
            case DELAY -> {
                // 等待期间的锁链特效
                Player delayed = pullTarget();
                World delayWorld = owner.getWorld();
                if (delayed != null && delayWorld != null) {
                    HunterVfx.delayLockHunterPullDelay(delayWorld,
                            delayed.getLocation().clone().add(0d, 1.0d, 0d), pullAnchor(owner), delayLeft);
                }
                delayLeft--;
                if (delayLeft <= 0) {
                    beginPull();
                }
            }
            case PULL -> stepPull(owner);
            case IDLE -> {
            }
        }
    }

    // ===== 穿刺 =====

    /** 引导结束，播投出音和屏幕缩放后找一名敌人打穿刺。打中不进冷却转入等待，没打中立刻进冷却。 */
    private void resolveThrust(Player owner) {
        phase = Phase.IDLE;

        // 投出表现，三叉戟投出音加屏幕微小缩放
        World world = owner.getWorld();
        if (world != null) {
            HunterSound.tridentThrowHunterPullCastSound(world, owner.getLocation());
        }
        applyScreenZoom(owner);

        Player target = findThrustTarget(owner);

        // 投出路径无条件画，有目标画到目标胸口，没目标沿水平前向画满射程
        if (world != null) {
            Location from = owner.getEyeLocation();
            Location to = target != null
                    ? target.getLocation().clone().add(0d, 1.0d, 0d)
                    : thrustEndpoint(owner);
            HunterVfx.purpleThrustHunterPullCast(world, from, to);
        }

        if (target == null || vitals == null) {
            // 空放，进冷却
            finishPullCycle();
            return;
        }

        vitals.physicalDamage(target, owner, THRUST_DAMAGE);

        if (world != null) {
            Location chest = target.getLocation().clone().add(0d, 1.0d, 0d);
            // 命中者身上的特效
            HunterVfx.critBurstHunterPullHit(world, chest);
            HunterVfx.purpleDiamondHunterPullHit(world, target.getLocation());
            Vector pullDirection = owner.getLocation().toVector().subtract(target.getLocation().toVector());
            HunterVfx.impactFanHunterPullHit(world, chest, pullDirection);
            HunterSound.tridentHitHunterPullImpactSound(world, chest);
        }

        // 这一击把目标打死就不进等待相，当场收工并进冷却
        if (!isDraggable(target.isOnline(), target.isDead(), target.getHealth())) {
            finishPullCycle();
            return;
        }

        // 命中且目标仍活着，不进冷却，转入等待
        pullTargetId = target.getUniqueId();
        phase = Phase.DELAY;
        delayLeft = PULL_DELAY_TICKS;
    }

    /** 空放时投出路径的终点，从眼睛沿水平前向推满射程，与命中范围同一口径。朝向退化时就是起点。 */
    private static Location thrustEndpoint(Player owner) {
        Location from = owner.getEyeLocation();
        Vector axis = horizontalAxis(owner);
        if (axis == null) {
            return from.clone();
        }
        return from.clone().add(axis.clone().multiply(THRUST_RANGE));
    }

    /** 前方长廊内最近的一名敌人。不用射线，准星稍偏也能打中。 */
    private Player findThrustTarget(Player owner) {
        Location center = owner.getLocation();
        Vector axis = horizontalAxis(owner);
        if (axis == null) {
            return null;
        }
        Player best = null;
        double bestAlong = Double.MAX_VALUE;
        for (Player candidate : center.getNearbyPlayers(THRUST_RANGE)) {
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
            double dx = at.getX() - center.getX();
            double dz = at.getZ() - center.getZ();
            double dy = at.getY() - center.getY();
            if (!insideThrustCorridor(dx, dz, dy, axis.getX(), axis.getZ())) {
                continue;
            }
            double along = dx * axis.getX() + dz * axis.getZ();
            if (along < bestAlong) {
                bestAlong = along;
                best = candidate;
            }
        }
        return best;
    }

    // ===== 拉回 =====

    /** 0.8 秒到点，进入拉回相。 */
    private void beginPull() {
        Player target = pullTarget();
        if (target == null) {
            // 等待期间目标没了，本轮收工并进冷却
            finishPullCycle();
            return;
        }
        phase = Phase.PULL;
        pullLeft = PULL_MAX_TICKS;
        expected = target.getLocation().clone();

        // 起拉瞬间的特效
        Player owner = svc().self().player();
        World world = target.getWorld();
        if (owner != null && world != null) {
            HunterVfx.gripBurstHunterPullBegin(world,
                    target.getLocation().clone().add(0d, 1.0d, 0d), pullAnchor(owner));
        }
    }

    /** 拉回一拍。目标没了、逃脱、到位或超时都收工并进冷却。 */
    private void stepPull(Player owner) {
        Player target = pullTarget();
        if (target == null) {
            finishPullCycle();
            return;
        }

        Location actual = target.getLocation();

        // 目标实际位置离上次写入的位置太远，说明它自己位移了，放它走
        if (expected != null && pullEscaped(
                expected.getX(), expected.getY(), expected.getZ(),
                actual.getX(), actual.getY(), actual.getZ(),
                ESCAPE_DISTANCE)) {
            if (actual.getWorld() != null) {
                HunterVfx.escapePuffHunterPullEscape(actual.getWorld(), actual.clone().add(0d, 1.0d, 0d));
            }
            finishPullCycle();
            return;
        }

        // 锚点每刻重算，施法者转身会把目标拽向新方向
        Location anchor = pullAnchor(owner);

        if (actual.getWorld() == null || anchor.getWorld() == null
                || !actual.getWorld().equals(anchor.getWorld())) {
            finishPullCycle();
            return;
        }
        if (actual.distance(anchor) <= PULL_ARRIVE_DISTANCE) {
            HunterVfx.arriveBurstHunterPullImpact(actual.getWorld(), actual);
            finishPullCycle();
            return;
        }

        // 朝锚点挪一步，保持目标原有朝向
        Vector direction = anchor.toVector().subtract(actual.toVector());
        if (direction.lengthSquared() < 1.0E-6d) {
            finishPullCycle();
            return;
        }
        direction.normalize().multiply(acceleratedPullSpeed(pullAcceleration));
        Location next = actual.clone().add(direction);
        next.setYaw(actual.getYaw());
        next.setPitch(actual.getPitch());

        // 这里是全技能唯一对别人写位置的地方，写入前再确认一次目标还活着
        if (!isDraggable(target.isOnline(), target.isDead(), target.getHealth())) {
            finishPullCycle();
            return;
        }
        target.teleport(next);
        expected = next.clone();

        World world = next.getWorld();
        if (world != null) {
            HunterVfx.pullTetherHunterPullDrag(world, next, anchor);
        }

        pullLeft--;
        if (pullLeft <= 0) {
            finishPullCycle();
        }
    }

    /** 再次释放时加速拖拽，只累加计数，不重置状态机也不重新引导。 */
    private void acceleratePull(Player owner) {
        if (pullAcceleration < MAX_PULL_ACCELERATION) {
            pullAcceleration++;
        }
        World world = owner.getWorld();
        if (world != null) {
            HunterSound.riptideHunterPullAccelerateSound(world, owner.getLocation());
            Player target = pullTarget();
            HunterVfx.accelerateBurstHunterPullSprint(world, owner.getLocation(),
                    target == null ? null : target.getLocation().clone().add(0d, 1.0d, 0d));
        }
    }

    /** 给自己 1 刻缓慢，借原版视野随速度变化做出一次屏幕微小缩放。 */
    private void applyScreenZoom(Player owner) {
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, SCREEN_ZOOM_TICKS, SCREEN_ZOOM_AMPLIFIER);
        }
    }

    /** 当前待拉或正拉的目标，没有或已失效时返回 {@code null}。 */
    private Player pullTarget() {
        if (pullTargetId == null) {
            return null;
        }
        Player target = org.bukkit.Bukkit.getPlayer(pullTargetId);
        if (target == null) {
            return null;
        }
        return isDraggable(target.isOnline(), target.isDead(), target.getHealth()) ? target : null;
    }

    /** 目标此刻还能不能被拖拽，在线、未死且有血量三条同时成立。 */
    static boolean isDraggable(boolean online, boolean dead, double health) {
        return online && !dead && health > 0d;
    }

    /** 锚点在施法者当前位置的视线水平前方 {@value #PULL_ANCHOR_DISTANCE} 格，高度取施法者脚底。 */
    private static Location pullAnchor(Player owner) {
        Location base = owner.getLocation();
        Vector axis = horizontalAxis(owner);
        if (axis == null) {
            return base.clone();
        }
        return base.clone().add(axis.clone().multiply(PULL_ANCHOR_DISTANCE));
    }

    /** 蓄力粒子的中心，放在腰前而不是眼睛位置，免得挡住准星。 */
    private static Location pullChannelCenter(Player owner) {
        Location base = owner.getLocation().add(0d, CHANNEL_CENTER_HEIGHT, 0d);
        Vector axis = horizontalAxis(owner);
        if (axis == null) {
            return base;
        }
        return base.add(axis.clone().multiply(CHANNEL_CENTER_FORWARD));
    }

    /** 水平朝向单位向量，视线近垂直时退回身体朝向，都退化时返回 {@code null}。 */
    private static Vector horizontalAxis(Player owner) {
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

    /** 本轮收工，清状态机并起冷却。 */
    private void finishPullCycle() {
        reset();
        startCooldown(adjustedCooldownTicks());
    }

    /** 回到空闲并清掉全部状态机字段（含加速计数）。 */
    private void reset() {
        phase = Phase.IDLE;
        channelLeft = 0;
        delayLeft = 0;
        pullLeft = 0;
        pullTargetId = null;
        expected = null;
        pullAcceleration = 0;
    }

    /** 本次应起的冷却（3 级进化起减 1 秒）。 */
    private int adjustedCooldownTicks() {
        return evolution == null ? getCooldownTicks() : evolution.adjustedSkillCooldownTicks(getCooldownTicks());
    }

    /** 被眩晕或沉默时不可用。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    /** 本技能 0 耗能，直接回声明耗能，否则会多出一个能量不足态。 */
    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    // ===== 纯函数 =====

    /** 加速后的拉回速度，格每刻。每次加速加一个增量，封顶每秒 20 格，负数按 0 次。 */
    public static double acceleratedPullSpeed(int accelerationCount) {
        if (accelerationCount <= 0) {
            return PULL_SPEED_PER_TICK;
        }
        double speed = PULL_SPEED_PER_TICK + accelerationCount * PULL_ACCELERATION_STEP_PER_TICK;
        return Math.min(PULL_SPEED_MAX_PER_TICK, speed);
    }

    /**
     * 判断是否在前方长廊内。前向投影在 0 到射程之间，水平叉积的侧向偏差和脚底对脚底的高差都在容差内。
     * 全部以水平面和脚底为基准，避免眼睛和脚底差 1.62 格污染侧向。
     */
    public static boolean insideThrustCorridor(double dx, double dz, double dy, double axisX, double axisZ) {
        double along = dx * axisX + dz * axisZ;
        if (along < 0d || along > THRUST_RANGE) {
            return false;
        }
        double lateral = Math.abs(dx * axisZ - dz * axisX);
        if (lateral > THRUST_LATERAL) {
            return false;
        }
        return Math.abs(dy) <= THRUST_VERTICAL;
    }

    /** 目标实际位置离上次写入位置超过阈值就算脱离控制。阈值不大于 0 时返回 {@code false}。 */
    public static boolean pullEscaped(double expectedX, double expectedY, double expectedZ,
                                      double actualX, double actualY, double actualZ,
                                      double threshold) {
        if (!(threshold > 0d)) {
            return false;
        }
        double dx = actualX - expectedX;
        double dy = actualY - expectedY;
        double dz = actualZ - expectedZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz) > threshold;
    }
}
