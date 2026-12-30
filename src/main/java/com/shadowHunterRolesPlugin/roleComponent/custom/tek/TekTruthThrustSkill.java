package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.UUID;

/**
 * 「特克」技能三：**真理之刺 · 下界之心**（终结技）。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li><b>解锁条件</b>：当场上有「真理」≥ {@link TekTruth#UNLOCK_THRESHOLD}（= 10）的角色时才可解锁使用；</li>
 *   <li><b>引导</b>：按下后先引导 <b>0.3 秒</b>（{@value #CHANNEL_TICKS} 刻），期间脚下白色真理尘向心收拢；</li>
 *   <li><b>突进</b>：引导完成后朝目标<b>快速突进</b> —— 约 <b>1 秒</b>（{@value #DASH_TICKS} 刻）内最多
 *       前进 <b>60 格</b>（{@value #DASH_MAX_BLOCKS} 格，每刻 {@link #DASH_STEP} 格，逐刻追踪目标当前位置）；</li>
 *   <li><b>最终命中</b>：对命中敌人造成 15 点真实伤害，并在其身上炸出
 *       <b>3 个错位的大型白色菱形 + 6 条高速自转的三角放射线</b>（约 1.2 秒缓缓消失）；</li>
 *   <li>去除场上所有「真理」层数，并回复特克 20 生命值；</li>
 *   <li>冷却 20 秒（= 400 刻）。</li>
 * </ol>
 *
 * <h2>「最近的一名真理 ≥ 10 的角色」怎么选</h2>
 * 候选 = {@link TekTruth#snapshot()}（场上所有真理 ≥ {@value TekTruth#UNLOCK_THRESHOLD} 的玩家 UUID）
 * ∩ **在线 + 存活 + 敌对 + 同世界**，在其中取离自己最近的一个。找不到 ⇒ 不施放、不进冷却。
 *
 * <h2>为什么突进逐刻传送而不是给速度</h2>
 * 需求要的是"1 秒 60 格"的确定性位移（且要逐刻追踪目标 ⇒ 目标移动也追得上）；
 * 速度/惯性会被地形、碰撞、击退干扰，逐刻 teleport 是唯一可控口径 —— 与林 Lin 的突进同策略。
 *
 * <h2>阶段状态机（全部由 {@link #update()} 逐刻驱动，不注册额外任务）</h2>
 * <pre>
 *   IDLE ──onCast（有合格目标）──► CHANNEL（6 刻）
 *        ──引导完成──────────────► DASH（≤20 刻 / ≤60 格）
 *        ──命中敌人──────────────► IMPACT（24 刻余韵）──► IDLE
 *        ──60 格 / 20 刻用尽─────► 落空收尾 ───────────► IDLE
 * </pre>
 * 引导中目标死亡 / 下线 / 换维度 ⇒ 直接中止（不结算、不进冷却）。
 */
public class TekTruthThrustSkill extends Skill {

    /** 本组件的登记 id。 */
    public static final String ID = "tekTruthThrustSkill";

    // ───────── 数值口径（唯一修改点）─────────

    /** 真实伤害。 */
    private static final double TRUE_DAMAGE = 15d;

    /** 真实伤害倍率（旧伤害 15 ⇒ 15/10；BASE_ONLY：只吃基础攻击力）。 */
    private static final double TRUE_DAMAGE_RATIO = 1.5d;

    /** 回复自身生命值（需求：回复特克 20 生命值）。 */
    private static final double HEAL = 20d;

    /** 冷却（刻）：20 秒 = 400 刻。 */
    private static final int COOLDOWN_TICKS = 400;

    /** 冷却（秒；文案用）。 */
    private static final String COOLDOWN_SECONDS = "20";

    /** 能量消耗：0。 */
    private static final int ENERGY_COST = 0;

    // ───────── 表演口径（2026-11-15 重构）─────────

    /** 引导（刻）：0.3 秒 = 6 刻。 */
    private static final int CHANNEL_TICKS = 6;

    /** 突进时长（刻）：约 1 秒 = 20 刻。 */
    private static final int DASH_TICKS = 20;

    /** 突进最大距离（格）：60 格。 */
    private static final double DASH_MAX_BLOCKS = 60d;

    /** 每刻突进步长（格）：60 / 20 = 3 格每刻。 */
    private static final double DASH_STEP = DASH_MAX_BLOCKS / DASH_TICKS;

    /** 命中半径（格）：进入这个距离就结算（不再贴脸）。 */
    private static final double HIT_RADIUS = 1.8d;

    /** 命中后余韵（刻）：24 刻 ≈ 1.2 秒，菱形 / 三角缓缓消失。 */
    private static final int IMPACT_TICKS = 24;

    /** 突进停在目标前多远（格）：避免玩家模型重叠进目标身体。 */
    private static final double DASH_STOP_GAP = 0.8d;

    private enum Phase { IDLE, CHANNEL, DASH, IMPACT }

    private VitalsComponent vitals;
    private BuffComponent buff;
    private EnergyComponent energy;
    private TekDestinyPassive destiny;
    private HotbarRenderComponent render;

    /**
     * 彩虹跳字的**相位**（每刻推进 ⇒ 颜色在字间流动）。
     */
    private int rainbowPhase;

    // ───────── 阶段状态（2026-11-15）─────────

    private Phase phase = Phase.IDLE;
    private int phaseTicks;

    /** 本次突进锁定的目标（UUID；目标中途死亡 ⇒ 中止 / 落空）。 */
    private UUID rushTargetId;

    /** 最近一次已知的目标位置（目标在突进中下线时用作落空终点）。 */
    private Location rushFallback;

    /** 本次突进的前向轴（命中时作为"被击中方向"传给余韵特效）。 */
    private Vector dashDir;

    /** 本次突进已经走过的距离（格）。 */
    private double dashTraveled;

    /** 突进上一帧位置（画拖尾用）。 */
    private Location dashLast;

    // ───────── 命中余韵状态 ─────────

    private UUID impactTargetId;
    private Location impactLoc;
    private Vector impactDir;
    /**
     * **本此命中的放射方向**（{@value TekVfx#RAY_COUNT} 条，落在"命中方向"的 60° 圆锥内）。
     *
     * <p>★ 只在 {@link #impact} 里算一次，之后 24 帧复用同一组方向 —— 每帧重随机会让射线疯狂抖动。
     */
    private List<Vector> impactRayDirs;

    public TekTruthThrustSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的描述符（栏位由装配点 {@code setSlot} 指定）。 */
    public static final class Specification extends Skill.Specification<TekTruthThrustSkill> {

        public Specification() {
            super(Component.text("真理之刺"),
                    List.of(Component.text("当场上有「真理」≥ " + TekTruth.UNLOCK_THRESHOLD
                                    + " 的角色时解锁"),
                            Component.text("引导 0.3 秒，随即在 1 秒内沿真理突进最多 60 格"),
                            Component.text("对最终命中的敌人进行 ")
                                    .append(AttackPower.baseOnlyDamageText(
                                            (int) TRUE_DAMAGE + " 点真实伤害", Kind.TRUE, TRUE_DAMAGE_RATIO))
                                    .append(Component.text("的刺击，并爆出真理碎晶")),
                            Component.text("去除场上所有「真理」层数，并回复特克 " + (int) HEAL + " 生命值"),
                            Component.text("冷却 " + COOLDOWN_SECONDS + " 秒")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.NETHER_STAR);
            requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(EnergyComponent.class).requires(TekDestinyPassive.class)
                    .requires(HotbarRenderComponent.class).requires(FactionComponent.class);
        }

        @Override
        public TekTruthThrustSkill create(String id, ComponentServicesPort services) {
            return new TekTruthThrustSkill(id, services, this);
        }
    }

    /** 依赖只在 {@code start()} 取。 */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        destiny = svc().components().get(TekDestinyPassive.class);
        render = svc().components().get(HotbarRenderComponent.class);
    }

    /** 组件停止（换角色 / 插件停用）时清空表演状态，避免残留的突进/余韵继续跑。 */
    @Override
    public void stop() {
        resetPhase();
    }

    /**
     * **每刻**：
     * <ol>
     *   <li>推进表演状态机（引导 → 突进 → 命中余韵）；</li>
     *   <li>已解锁时推进彩虹相位并请求重绘（需求：技能名变彩虹跳字）。</li>
     * </ol>
     */
    @Override
    public void update() {
        if (phase != Phase.IDLE) {
            advancePhase();
        }
        boolean unlocked = canUse() && isUnlocked();
        if (!unlocked) {
            if (rainbowPhase != 0) {
                rainbowPhase = 0;
                repaint();
            }
            return;
        }
        rainbowPhase++;
        repaint();
    }

    /** 请求热键栏重绘（取渲染组件再调；拿不到就静默跳过）。 */
    private void repaint() {
        if (render != null) {
            render.markDirty();
        }
    }

    // ───────── 状态机推进 ─────────

    /** 按当前阶段推进一帧；玩家死亡 / 下线 ⇒ 中止。 */
    private void advancePhase() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            abortCast();
            return;
        }
        switch (phase) {
            case CHANNEL -> tickChannel(owner);
            case DASH -> tickDash(owner);
            case IMPACT -> tickImpact(owner);
            default -> {
                // IDLE：无操作
            }
        }
    }

    /** **引导 0.3 秒**：白色真理尘向心收拢；目标失效 ⇒ 中止。 */
    private void tickChannel(Player owner) {
        Player target = resolveRushTarget();
        if (target == null) {
            abortCast();
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            abortCast();
            return;
        }
        phaseTicks++;
        double progress = Math.min(1d, phaseTicks / (double) CHANNEL_TICKS);
        TekVfx.truthChannel(world, owner.getLocation().clone().add(0d, 0.05d, 0d), progress, phaseTicks);
        if (phaseTicks % 2 == 0) {
            TekSound.verdictChannelNote(world, owner.getLocation(),
                    phaseTicks / 2 - 1, CHANNEL_TICKS / 2);
        }
        if (phaseTicks >= CHANNEL_TICKS) {
            startDash(owner, target);
        }
    }

    /** 引导完成 ⇒ 进入突进：起手爆发 + 破空音，方向指向目标当前位置。 */
    private void startDash(Player owner, Player target) {
        World world = owner.getWorld();
        if (world == null) {
            abortCast();
            return;
        }
        rushFallback = target.getLocation().clone();
        Vector aim = dashAim(owner, rushFallback);
        if (aim == null) {
            // 已经贴脸：直接结算，不再走突进动画
            impact(owner, target, rushFallback);
            return;
        }
        dashDir = aim.clone().normalize();
        dashLast = owner.getLocation().clone();
        phase = Phase.DASH;
        phaseTicks = 0;
        dashTraveled = 0d;
        faceDirection(owner, dashDir);
        TekVfx.truthDashLaunch(world, owner.getEyeLocation().clone(), dashDir);
        TekSound.verdictDashSound(world, owner.getLocation());
        repaint();
    }

    /** **突进**：每刻 3 格追踪目标；命中 / 60 格 / 20 刻 / 目标失效 都会结束。 */
    private void tickDash(Player owner) {
        Player target = resolveRushTarget();
        if (target != null) {
            rushFallback = target.getLocation().clone();
        }
        if (rushFallback == null || !owner.getWorld().equals(rushFallback.getWorld())) {
            abortCast();
            return;
        }
        double distance = owner.getLocation().distance(rushFallback);
        if (target != null && distance <= HIT_RADIUS) {
            impact(owner, target, rushFallback);
            return;
        }
        double step = dashStepToward(distance);
        if (step < 0.05d) {
            if (target != null) {
                impact(owner, target, rushFallback);
            } else {
                whiff(owner);
            }
            return;
        }
        Vector aim = dashAim(owner, rushFallback);
        if (aim == null) {
            if (target != null) {
                impact(owner, target, rushFallback);
            } else {
                whiff(owner);
            }
            return;
        }
        Vector dir = aim.clone().normalize();
        Location next = owner.getLocation().clone().add(dir.clone().multiply(step));
        next.setDirection(dir);
        owner.teleport(next);
        owner.setFallDistance(0f);
        dashTraveled += step;
        TekVfx.truthDashTrail(owner.getWorld(), dashLast, next, dir, phaseTicks);
        if (phaseTicks % 3 == 0) {
            TekSound.verdictDashWhoosh(owner.getWorld(), next);
        }
        dashLast = next.clone();
        phaseTicks++;
        if (target != null && next.distance(rushFallback) <= HIT_RADIUS) {
            impact(owner, target, rushFallback);
            return;
        }
        if (dashExhausted(phaseTicks, dashTraveled)) {
            whiff(owner);
        }
    }

    /** **命中余韵**：菱形 / 三角 / 冲击环逐帧推进，结束即回到 IDLE。 */
    private void tickImpact(Player owner) {
        Player target = impactTargetId == null ? null : Bukkit.getPlayer(impactTargetId);
        if (target != null && target.isOnline() && !target.isDead()
                && target.getWorld().equals(owner.getWorld())) {
            impactLoc = target.getLocation().clone().add(0d, 1d, 0d);
        }
        World world = impactLoc == null ? null : impactLoc.getWorld();
        if (world != null) {
            TekVfx.truthFinisherFrame(world, impactLoc, impactDir, phaseTicks, IMPACT_TICKS, impactRayDirs);
        }
        phaseTicks++;
        if (phaseTicks >= IMPACT_TICKS) {
            resetPhase();
        }
    }

    // ───────── 施放 / 结算 ─────────

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || vitals == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        if (phase != Phase.IDLE) {
            return; // 上一段表演还没走完（引导 / 突进 / 余韵）
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        // ① 解锁闸门（二次校验）：场上必须有真理 ≥ 10 的**可打击**角色
        Player target = nearestUnlockedTarget(owner);
        if (target == null) {
            TekSound.verdictLockedSound(world, owner.getLocation());
            return;
        }

        // ② 进入 0.3 秒引导（此时不结算、不进冷却；目标中途死亡可无消耗中止）
        phase = Phase.CHANNEL;
        phaseTicks = 0;
        rushTargetId = target.getUniqueId();
        rushFallback = target.getLocation().clone();
        dashDir = null;
        dashTraveled = 0d;
        dashLast = owner.getLocation().clone();
        impactTargetId = null;
        impactLoc = null;
        impactDir = null;
        TekSound.verdictCastSound(world, owner.getLocation());
        TekVfx.verdictAura(world, owner.getLocation().clone().add(0d, 0.05d, 0d), 1.8d, 0d, 20);
        repaint();
    }

    /**
     * **最终命中**：结算真实伤害 / 收走全场真理 / 回血，然后在目标身上开始
     * 3 个错位白色菱形 + 6 条旋转三角放射线的余韵（{@value #IMPACT_TICKS} 刻）。
     */
    private void impact(Player owner, Player target, Location targetLoc) {
        if (target == null || !isAlive(target)) {
            whiff(owner);
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            abortCast();
            return;
        }
        Vector hitDir = dashDir != null
                ? dashDir.clone()
                : dashAim(owner, targetLoc);
        Location to = target.getLocation().clone().add(0d, 1d, 0d);

        // 定格在目标身前、面向目标（不做地形检查：突进刺击允许穿墙观感）
        Vector stopDir = hitDir == null
                ? new Vector(targetLoc.getX() - owner.getLocation().getX(), 0d,
                        targetLoc.getZ() - owner.getLocation().getZ())
                : hitDir.clone().setY(0d);
        if (stopDir.lengthSquared() > 1.0E-6d) {
            stopDir.normalize();
            Location stop = targetLoc.clone().subtract(stopDir.multiply(DASH_STOP_GAP));
            stop.setY(owner.getLocation().getY());
            stop.setDirection(to.toVector().subtract(stop.toVector()));
            owner.teleport(stop);
        }
        faceTowards(owner, target);

        // 结算：真实伤害 + 剥离真理 + 回复（与原口径逐字一致）
        vitals.trueDamage(target, owner, AttackPower.baseOnlyTrue(TRUE_DAMAGE_RATIO));
        TekSound.verdictStrikeSound(world, to);
        TekVfx.truthStripped(world, to, TekTruth.layersOf(target.getUniqueId()));
        if (destiny != null) {
            destiny.clearAllTruth();
        } else {
            TekTruth.clearAll();
        }
        vitals.heal(owner, HEAL);
        TekSound.verdictConsumeSound(world, owner.getLocation());

        // 命中余韵：3 个错位大型白菱形 + 6 条旋转三角放射线，缓缓消失
        phase = Phase.IMPACT;
        phaseTicks = 0;
        impactTargetId = target.getUniqueId();
        impactLoc = to.clone();
        impactDir = hitDir == null ? new Vector(0d, 0d, 1d) : hitDir.clone();
        //★ 放射方向只在命中这一刻算一次：命中方向的 60° 圆锥内随机（之后 24 帧复用，避免抖动）
        impactRayDirs = TekVfx.coneDirections(impactDir, TekVfx.RAY_COUNT,
                TekVfx.RAY_CONE_HALF_ANGLE_DEG, java.util.concurrent.ThreadLocalRandom.current());
        TekVfx.truthImpactBurst(world, to, impactDir);
        TekSound.verdictImpactSound(world, to);
        startCooldown();
        repaint();
    }

    /** 没有命中（60 格 / 20 刻用尽 / 目标中途消失）：落空收尾并进冷却。 */
    private void whiff(Player owner) {
        World world = owner == null ? null : owner.getWorld();
        Location end = dashLast != null ? dashLast : (owner == null ? null : owner.getLocation());
        if (world != null && end != null) {
            TekVfx.thrustWhiff(world, end);
        }
        resetPhase();
        startCooldown();
        repaint();
    }

    /** 中止（引导中目标死亡 / 玩家死亡下线）：不结算、不进冷却。 */
    private void abortCast() {
        boolean wasActive = phase != Phase.IDLE;
        resetPhase();
        if (wasActive) {
            repaint();
        }
    }

    /** 清空全部表演状态（不改冷却 / 不改热键栏）。 */
    private void resetPhase() {
        phase = Phase.IDLE;
        phaseTicks = 0;
        rushTargetId = null;
        rushFallback = null;
        dashDir = null;
        dashTraveled = 0d;
        dashLast = null;
        impactTargetId = null;
        impactLoc = null;
        impactDir = null;
        impactRayDirs = null;
    }

    // ───────── 目标解析 / 纯函数（可离线穷举）─────────

    /** 解析本次突进锁定的目标：必须在线 + 存活 + 同世界；否则 {@code null}。 */
    private Player resolveRushTarget() {
        if (rushTargetId == null) {
            return null;
        }
        Player owner = svc().self().player();
        Player target = Bukkit.getPlayer(rushTargetId);
        if (owner == null || target == null || !target.isOnline() || target.isDead()) {
            return null;
        }
        return target.getWorld().equals(owner.getWorld()) ? target : null;
    }

    /** 到目标脚下位置的瞄准向量（长度 &le; 0 ⇒ {@code null}）。 */
    private static Vector dashAim(Player owner, Location targetLoc) {
        if (owner == null || targetLoc == null) {
            return null;
        }
        Vector aim = targetLoc.toVector().subtract(owner.getLocation().toVector());
        return aim.lengthSquared() < 1.0E-6d ? null : aim;
    }

    /** 本刻突进步长：最多 {@link #DASH_STEP}，在目标前 {@link #DASH_STOP_GAP} 格停下。 */
    static double dashStepToward(double distanceToTarget) {
        return Math.min(DASH_STEP, Math.max(0d, distanceToTarget - DASH_STOP_GAP));
    }

    /** 是否进入命中半径。 */
    static boolean withinHitReach(double distanceToTarget) {
        return distanceToTarget <= HIT_RADIUS;
    }

    /** 突进是否耗尽（任一条到限就结束）：刻数到限 或 距离到限。 */
    static boolean dashExhausted(int ticksDone, double traveled) {
        return ticksDone >= DASH_TICKS || traveled >= DASH_MAX_BLOCKS;
    }

    // 测试读口（包内可见，不改变运行语义）

    static int channelTicksForTest() {
        return CHANNEL_TICKS;
    }

    static int dashTicksForTest() {
        return DASH_TICKS;
    }

    static double dashMaxBlocksForTest() {
        return DASH_MAX_BLOCKS;
    }

    static double dashStepForTest() {
        return DASH_STEP;
    }

    static double hitRadiusForTest() {
        return HIT_RADIUS;
    }

    static int impactTicksForTest() {
        return IMPACT_TICKS;
    }

    // ───────── 目标选择 ─────────

    /**
     * **最近的一名"真理 ≥ 10 且可打击"的角色**。
     *
     * <p>候选来自 {@link TekTruth#snapshot()}（场上账本），逐个过滤：必须在线、存活、与自身敌对；
     * 在其中取离自己最近的一个。
     *
     * @return 目标；无合格者 ⇒ {@code null}
     */
    private Player nearestUnlockedTarget(Player owner) {
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        Location here = owner.getLocation();
        for (TekTruth.Target entry : TekTruth.snapshot()) {
            if (entry.layers() < TekTruth.UNLOCK_THRESHOLD) {
                continue;
            }
            UUID id = entry.playerId();
            Player candidate = Bukkit.getPlayer(id);
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate)) {
                continue;
            }
            if (!candidate.getWorld().equals(owner.getWorld())) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(id)) {
                continue;
            }
            double dist = candidate.getLocation().distanceSquared(here);
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate;
            }
        }
        return best;
    }

    /** 让 {@code owner} 面向 {@code target}（水平朝向）。 */
    private static void faceTowards(Player owner, Player target) {
        Vector dir = target.getLocation().toVector().subtract(owner.getLocation().toVector());
        if (dir.lengthSquared() < 1.0E-6d) {
            return;
        }
        Location look = owner.getLocation().clone();
        look.setDirection(dir);
        owner.teleport(look);
    }

    /** 让 {@code owner} 朝某个方向（水平 + 俯仰）。 */
    private static void faceDirection(Player owner, Vector dir) {
        if (owner == null || dir == null || dir.lengthSquared() < 1.0E-6d) {
            return;
        }
        Location look = owner.getLocation().clone();
        look.setDirection(dir);
        owner.teleport(look);
    }

    /** 是否已解锁（排障 / 探针读口）。 */
    public boolean isUnlocked() {
        return TekTruth.isUnlocked();
    }

    /** 存活判定。 */
    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    // ───────── 引导 / 使用中显示口径 ─────────

    /**
     * **引导 / 使用中**：从按下到余韵结束都返回 {@code true}
     * ⇒ 热键栏显示青色「引导中」，而不是屏障 DISABLE。
     */
    @Override
    public boolean isChannelling() {
        return phase != Phase.IDLE;
    }

    // ───────── 技能物品画法：角色只给"钩子"，画法归基类 ─────────

    /**
     * **额外资源维度 = 「真理」**（{@code TRUTHLACK} 的缺词来源）。
     *
     * <p>本技能耗能 0，唯一的释放门槛就是"场上有人真理 ≥ 10" ⇒ 这条门槛必须作为
     * **额外资源**交给基类，缺的时候才会画出「结构空位 + 发光 + 灰名 + {@code TRUTHLACK}」（S8）。
     */
    @Override
    protected String extraResourceName() {
        return "TRUTH";
    }

    /** 真理是否满足释放条件（= 场上有人真理 ≥ {@link TekTruth#UNLOCK_THRESHOLD}）。 */
    @Override
    protected boolean extraResourceReady() {
        return isUnlocked();
    }

    /**
     * **就绪态名字 = 彩虹跳字**（需求："3 技能名称变为彩虹跳字"）。
     */
    @Override
    protected Component readyName(Component rawName) {
        return TekRainbow.animated(super.readyName(rawName), rainbowPhase);
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }
}
