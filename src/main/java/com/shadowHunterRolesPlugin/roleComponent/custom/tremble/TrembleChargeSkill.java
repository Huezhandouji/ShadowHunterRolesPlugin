package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * 「震颤」技能之二：**猛冲**（岩浆块图标）。
 *
 * <h2>行为（需求逐条）</h2>
 * <ol>
 *   <li>左键 / 右键 / Q：向视线水平方向冲撞，最长 {@value #MAX_DISTANCE} 格，速度 15 格/秒
 *       （={@value #STEP} 格/刻），自动上 1 格坡；</li>
 *   <li>撞墙 ⇒ 在被阻挡位置触发一次震颤并结束；</li>
 *   <li>冲撞期间技能与主武器禁用（{@code state.lockFor(...)} 覆盖整段冲刺，结束 {@code unlock()}）；</li>
 *   <li>触碰第一个敌对玩家（触碰距离 r={@value #TOUCH_RADIUS}）⇒ 立刻停止冲刺，
 *       以目标位置为心 r={@value #IMPACT_RADIUS} 对所有敌人：
 *       10 点爆炸伤害 / 击退 5 格 / 4 秒破甲（物理·弹射物·爆炸各 +15% 最终承伤）/
 *       缓慢 4 两秒 / 反胃两秒；</li>
 *   <li>被击退的目标落地约 {@value #ROOT_DELAY_TICKS} 刻后施加 {@value #ROOT_TICKS} 刻
 *       amplifier {@value #ROOT_AMPLIFIER} 的高倍缓慢（"定身"），用 {@link #pendingRoots} 维护；</li>
 *   <li>结束：{@code startCooldown(15 秒)}（技能完全结束后才起算）。</li>
 * </ol>
 *
 * <h2>口径申报</h2>
 * <ul>
 *   <li><b>平滑位移</b>：每 tick 直接 {@code teleport} 前进 {@value #STEP} 格（保留 yaw/pitch、
 *       {@code setFallDistance(0)}），不用 {@code setVelocity} —— 与「抗争·咆哮」的突进口径一致；</li>
 *   <li><b>自动上 1 格坡</b>：同一 y 的落点脚/头任一方块不可通过 ⇒ 试 y+1；仍不可通过 ⇒ 视为撞墙；</li>
 *   <li><b>破甲走受击方最终倍率</b>：三条 {@link AttackModifiers.Type#INCOMING_FINAL_RATIO}，
 *       只挂 PHYSICAL / PROJECTILE / EXPLOSION 三种 Kind（不碰 TRUE / SPECIAL），
 *       固定 sourceKey ⇒ 重复命中只刷新时长；</li>
 *   <li><b>冷却在技能完全结束后才起算</b>：onCast 只 {@code lockFor(...)} 挡重复施放，
 *       {@link #finishDash(Player, boolean)} 才 {@code startCooldown(300)}；</li>
 *   <li><b>定身延迟结算</b>：命中当场只击退 + 挂缓慢 4，{@code update()} 每刻扫
 *       {@link #pendingRoots}，到点再补一发 amplifier 6 的 4 刻缓慢（击退落地后再定住）；</li>
 *   <li><b>中途死亡 / 掉线</b> ⇒ 收拾状态并解锁，**不给冷却**（技能没有真的结束）。</li>
 * </ul>
 */
public class TrembleChargeSkill extends Skill {

    /** 本组件的登记 id（装配点 {@code RoleLoader} 读它）。 */
    public static final String ID = "tremble_charge";

    /** 冷却（刻）—— 需求 15 秒，**技能完全结束后**才起算。 */
    public static final int COOLDOWN_TICKS = 300;

    /** 最大冲撞距离（需求 20 格）。 */
    public static final double MAX_DISTANCE = 20.0d;

    /** 每刻前进距离（需求 15 格/秒 = 0.75 格/刻）。 */
    public static final double STEP = 0.75d;

    /** 理论最大冲刺刻数（供锁时长兜底）。 */
    public static final int MAX_TICKS = (int) Math.ceil(MAX_DISTANCE / STEP);

    /** 冲刺期间的技能锁时长（覆盖整段冲刺 + 少量冗余；结束时无论如何都会解锁）。 */
    public static final int LOCK_TICKS = MAX_TICKS + 6;

    /** 触碰检测半径（需求 r=2）。 */
    public static final double TOUCH_RADIUS = 2.0d;

    /** 命中结算半径（需求以目标为心 r=3）。 */
    public static final double IMPACT_RADIUS = 3.0d;

    /** 命中爆炸伤害倍率（需求 10 点 ⇒ 10 × 1.0）。 */
    public static final double IMPACT_EXPLOSION_RATIO = 1.0d;

    /** 击退：水平速度（约 5 格）与竖直小抬升。 */
    public static final double KNOCKBACK_HORIZONTAL = 0.5d;
    public static final double KNOCKBACK_VERTICAL = 0.25d;

    /** 破甲：受击方最终倍率 +15%（四个秒）。 */
    public static final double ARMOR_BREAK_AMOUNT = 0.15d;

    /** 破甲持续（刻）—— 需求 4 秒。 */
    public static final int ARMOR_BREAK_TICKS = 80;

    /** 命中附带的缓慢 4 / 反胃时长（需求各 2 秒）。 */
    public static final int IMPACT_DEBUFF_TICKS = 40;

    /** 命中附带缓慢 4 ⇒ amplifier 3。 */
    public static final int IMPACT_SLOWNESS_AMPLIFIER = 3;

    /** 被击退目标落地定身的延迟（约 0.2 秒 = 10 刻）。 */
    public static final int ROOT_DELAY_TICKS = 10;

    /** 定身持续时间（4 刻）。 */
    public static final int ROOT_TICKS = 4;

    /** 定身缓慢倍率（amplifier 6）。 */
    public static final int ROOT_AMPLIFIER = 6;

    /** 破甲来源键（固定 ⇒ 同源刷新不叠层；三种伤害类型各一条）。 */
    public static final String SOURCE_KEY_BREAK_PHYSICAL = "tremble_charge_break_physical";
    public static final String SOURCE_KEY_BREAK_PROJECTILE = "tremble_charge_break_projectile";
    public static final String SOURCE_KEY_BREAK_EXPLOSION = "tremble_charge_break_explosion";

    private static final int PHASE_IDLE = 0;
    private static final int PHASE_DASH = 1;

    private BuffComponent buff;
    private FactionComponent faction;
    private TrembleStateComponent state;

    /** 0 空闲 / 1 冲刺。 */
    private int phase;

    /** 同一 tick 的去重（可放置物品右键会补发一个 LEFT_CLICK ⇒ 一次输入只认一次）。 */
    private int lastTriggerTick = Integer.MIN_VALUE;

    /** 已冲撞距离（格）。 */
    private double travelled;

    /** 冲刺方向（水平单位向量）。 */
    private Vector direction = new Vector(0d, 0d, 1d);

    /** 待执行的「落地定身」（击退后约 10 刻补 amplifier 6 缓慢）。 */
    private final List<PendingRoot> pendingRoots = new ArrayList<>();

    /** 一条待执行的落地定身。 */
    private record PendingRoot(UUID target, int applyAtTick) {
    }

    public TrembleChargeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 技能描述符（无参构造，栏位由装配点 {@code setSlot(2)} 指定）。 */
    public static final class Specification extends Skill.Specification<TrembleChargeSkill> {

        public Specification() {
            super(Component.text("猛冲"),
                    List.of(
                            Component.text("向前猛冲最多 20 格（15 格/秒），自动上 1 格坡"),
                            Component.text("撞墙时在被阻挡位置触发一次震颤并停止"),
                            Component.text("触碰首个敌人立刻停止，以目标位置为心 3 格内所有敌人："),
                            Component.text("受 ")
                                    .append(AttackPower.damageText("10 点爆炸伤害",
                                            AttackPower.Kind.EXPLOSION, IMPACT_EXPLOSION_RATIO))
                                    .append(Component.text("，并被击退 5 格")),
                            Component.text("4 秒破甲：物理 / 弹射物 / 爆炸 受到伤害 +15%"),
                            Component.text("缓慢 4 与反胃各 2 秒；击退落地约 0.2 秒后定身"),
                            Component.text("冷却 15 秒（技能完全结束后开始）")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.MAGMA_BLOCK);
            requires(VitalsComponent.class)
                    .requires(FactionComponent.class)
                    .requires(TrembleStateComponent.class);
        }

        @Override
        public TrembleChargeSkill create(String id, ComponentServicesPort services) {
            return new TrembleChargeSkill(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        buff = findComponent(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        state = svc().components().get(TrembleStateComponent.class);
    }

    @Override
    public void stop() {
        if (phase != PHASE_IDLE && state != null) {
            state.unlock();
        }
        phase = PHASE_IDLE;
        travelled = 0d;
        direction = new Vector(0d, 0d, 1d);
        pendingRoots.clear();
        buff = null;
        faction = null;
        state = null;
    }

    /** 现在允许施放吗？冲刺中由 {@code phase} 挡；技能锁由共享状态给。 */
    @Override
    protected boolean canUse() {
        if (phase != PHASE_IDLE) {
            return false;
        }
        if (state != null && state.isLocked()) {
            return false;
        }
        return buff == null || buff.canCastSkill();
    }

    /** 整段冲刺是"使用中"（撞墙 / 到点才结束，没有固定时长 ⇒ 名字不带秒；硬禁时不发光）。 */
    @Override
    public boolean isActivePhase() {
        return phase != PHASE_IDLE && (buff == null || buff.canCastSkill());
    }

    /** 本技能 0 耗能。 */
    @Override
    protected int currentEnergy() {
        return 0;
    }

    // ───────── 施放 ─────────

    @Override
    public void onCast(CastSignal signal) {
        if (signal == null) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || state == null || !canUse() || isCoolingDown()) {
            return;
        }
        int triggerTick = Bukkit.getCurrentTick();
        if (lastTriggerTick != Integer.MIN_VALUE && triggerTick - lastTriggerTick <= 1) {
            return;     // 同一次右键可能补发 LEFT_CLICK ⇒ 同一 tick 只认一次
        }
        lastTriggerTick = triggerTick;
        phase = PHASE_DASH;
        travelled = 0d;
        direction = dashDirection(owner);
        pendingRoots.clear();
        // 冲刺开始到技能结束：技能 + 主武器全锁；结束才 unlock
        state.lockFor(LOCK_TICKS);

        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.0f, 1.1f);
            // 起跳：蓄力塌缩（大地先被踩下去）+ 螺旋尘柱 kick + 爆点
            TrembleVfx.convergeShell(world, owner.getLocation(), 1.8d, Bukkit.getCurrentTick() * 0.6d);
            TrembleVfx.spiralColumns(world, owner.getLocation(), Bukkit.getCurrentTick(), 2.2d);
            world.spawnParticle(Particle.EXPLOSION, owner.getLocation().clone().add(0d, 0.8d, 0d), 1);
        }
    }

    // ───────── 每刻 ─────────

    @Override
    public void update() {
        // 落地定身与冲刺互不依赖：即使施法者已掉线也把已排队的定身结算掉
        applyPendingRoots();
        if (phase == PHASE_IDLE) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            abortDash();
            return;
        }
        tickDash(owner);
    }

    /** 冲刺一 tick：前进 0.75 格（自动上 1 格坡）→ 撞墙 / 触碰 / 跑满 20 格则收工。 */
    private void tickDash(Player owner) {
        if (travelled >= MAX_DISTANCE) {
            finishDash(owner, false);
            return;
        }
        Location current = owner.getLocation();
        double step = Math.min(STEP, MAX_DISTANCE - travelled);
        Location next = current.clone().add(direction.clone().multiply(step));
        next.setYaw(current.getYaw());
        next.setPitch(current.getPitch());

        Location resolved = resolveStep(next);
        if (resolved == null) {
            // 撞墙：在被阻挡位置做一次震颤，然后结束
            Location blocked = current.clone().add(direction.clone().multiply(step));
            TrembleTremor.tremble(owner, blocked, state, faction);
            finishDash(owner, true);
            return;
        }

        owner.teleport(resolved);
        owner.setFallDistance(0f);
        travelled += step;
        spawnTrail(current, resolved);

        Player touched = findTouchTarget(owner, resolved);
        if (touched != null) {
            settleImpact(owner, touched);
            finishDash(owner, false);
            return;
        }
        if (travelled >= MAX_DISTANCE) {
            finishDash(owner, false);
        }
    }

    /**
     * 求本 tick 的落点：原落点可通过就原地；否则抬高 1 格（自动上坡）；都不行 ⇒ 撞墙（{@code null}）。
     */
    private static Location resolveStep(Location next) {
        if (isPassable(next)) {
            return next;
        }
        Location up = next.clone().add(0d, 1d, 0d);
        if (isPassable(up)) {
            return up;
        }
        return null;
    }

    /** 该位置能否站人（脚 + 头两个方块都可通过）。 */
    private static boolean isPassable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    /** 前进点 r=2 内最近的敌对玩家（触碰目标）。 */
    private Player findTouchTarget(Player owner, Location at) {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (Player candidate : at.getNearbyPlayers(TOUCH_RADIUS)) {
            if (!isEnemy(owner, candidate)) {
                continue;
            }
            double distance = candidate.getLocation().distanceSquared(at);
            if (distance < best) {
                best = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    /**
     * 命中结算：以目标位置为心 r=3 内所有敌人 —— 10 点爆炸伤害、击退 5 格、4 秒破甲、
     * 缓慢 4 / 反胃各 2 秒，并把「落地定身」排进 {@link #pendingRoots}。
     */
    private void settleImpact(Player owner, Player target) {
        Location center = target.getLocation().clone();
        World world = center.getWorld();
        int now = Bukkit.getCurrentTick();
        List<Player> victims = new ArrayList<>();
        if (world != null) {
            victims.addAll(center.getNearbyPlayers(IMPACT_RADIUS));
        }
        for (Player victim : victims) {
            if (!isEnemy(owner, victim)) {
                continue;
            }
            TrembleDamage.explosion(owner, victim, IMPACT_EXPLOSION_RATIO);
            // 被动「颤栗」：每次成功造成伤害都要挂（爆炸伤害也是伤害）
            TrembleChillPassive.chill(victim, owner);
            applyArmorBreak(victim.getUniqueId(), now);
            applyPotionTo(victim, PotionEffectType.SLOWNESS, IMPACT_DEBUFF_TICKS, IMPACT_SLOWNESS_AMPLIFIER);
            applyPotionTo(victim, PotionEffectType.NAUSEA, IMPACT_DEBUFF_TICKS, 0);
            applyKnockback(victim);
            pendingRoots.add(new PendingRoot(victim.getUniqueId(), now + ROOT_DELAY_TICKS));
            if (world != null) {
                // 破甲落在谁身上：一小圈地火尘收进那个身体（+15% 承伤的可视化）
                TrembleVfx.convergeShell(world, victim.getLocation(), 0.8d,
                        Bukkit.getCurrentTick() * 0.5d + victims.indexOf(victim));
            }
        }
        if (world != null) {
            world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.8f);
            world.playSound(center, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.7f);
            world.spawnParticle(Particle.EXPLOSION_EMITTER, center.clone().add(0d, 0.6d, 0d), 1);
            spawnImpact(world, center, direction);
        }
    }

    /** 破甲：三条 INCOMING_FINAL_RATIO（物理 / 弹射物 / 爆炸）各 +15%，4 秒。 */
    private static void applyArmorBreak(UUID victimId, int now) {
        int until = now + ARMOR_BREAK_TICKS;
        AttackModifiers.set(victimId, SOURCE_KEY_BREAK_PHYSICAL,
                AttackModifiers.Type.INCOMING_FINAL_RATIO, AttackPower.Kind.PHYSICAL,
                ARMOR_BREAK_AMOUNT, until);
        AttackModifiers.set(victimId, SOURCE_KEY_BREAK_PROJECTILE,
                AttackModifiers.Type.INCOMING_FINAL_RATIO, AttackPower.Kind.PROJECTILE,
                ARMOR_BREAK_AMOUNT, until);
        AttackModifiers.set(victimId, SOURCE_KEY_BREAK_EXPLOSION,
                AttackModifiers.Type.INCOMING_FINAL_RATIO, AttackPower.Kind.EXPLOSION,
                ARMOR_BREAK_AMOUNT, until);
    }

    /** 击退：水平朝冲刺方向给速度，竖直小抬升（约 5 格，需求口径）。 */
    private void applyKnockback(Player victim) {
        Vector push = direction.clone().multiply(KNOCKBACK_HORIZONTAL);
        push.setY(KNOCKBACK_VERTICAL);
        victim.setVelocity(push);
    }

    /** 到点执行排队的「落地定身」（amplifier 6 的 4 刻缓慢）。 */
    private void applyPendingRoots() {
        if (pendingRoots.isEmpty()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        Iterator<PendingRoot> iterator = pendingRoots.iterator();
        while (iterator.hasNext()) {
            PendingRoot pending = iterator.next();
            if (now < pending.applyAtTick()) {
                continue;
            }
            iterator.remove();
            Player target = Bukkit.getPlayer(pending.target());
            if (target == null || !target.isOnline() || target.isDead()) {
                continue;
            }
            applyPotionTo(target, PotionEffectType.SLOWNESS, ROOT_TICKS, ROOT_AMPLIFIER);
            World world = target.getWorld();
            if (world != null) {
                // 定身：地面咬住目标（塌缩圈 + 墨黑一抹）
                TrembleVfx.rootGrip(world, target.getLocation());
            }
        }
    }

    /** 收工：解锁 + 起正式冷却（15 秒）。 */
    private void finishDash(Player owner, boolean hitWall) {
        if (state != null) {
            state.unlock();
        }
        phase = PHASE_IDLE;
        travelled = 0d;
        World world = owner == null ? null : owner.getWorld();
        if (world != null && hitWall) {
            world.playSound(owner.getLocation(), Sound.BLOCK_DEEPSLATE_BREAK, 1.0f, 0.6f);
        }
        // 需求：技能完全结束后才进 CD
        startCooldown(COOLDOWN_TICKS);
    }

    /** 中途被打断（死亡 / 掉线）：收拾状态、解锁，但不给冷却。 */
    private void abortDash() {
        if (state != null) {
            state.unlock();
        }
        phase = PHASE_IDLE;
        travelled = 0d;
    }

    // ───────── 表现（全部走地脉 TrembleVfx：几何随刻演化，不原地叠粒） ─────────

    /** 冲刺拖尾：翻滚着前进的尘墙 + 落地火星。 */
    private static void spawnTrail(Location from, Location to) {
        World world = to.getWorld();
        if (world == null) {
            return;
        }
        TrembleVfx.chargeTrail(world, from, to, Bukkit.getCurrentTick());
        if (Bukkit.getCurrentTick() % 4 == 0) {
            world.playSound(to, Sound.ENTITY_RAVAGER_STEP, 0.8f, 1.2f);
        }
    }

    /** 命中重击：定向地火扇 + 地面裂纹 + 天降碎屑 + 白热内环（全部由 TrembleVfx 编排）。 */
    private static void spawnImpact(World world, Location center, Vector direction) {
        TrembleVfx.impactSlam(world, center, direction);
    }

    // ───────── 工具 ─────────

    /** 冲刺方向 = 视线水平分量；垂直向下瞄准时退回 yaw 朝向（保证永远冲得出去）。 */
    private static Vector dashDirection(Player owner) {
        Vector look = owner.getEyeLocation().getDirection();
        Vector flat = new Vector(look.getX(), 0d, look.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            double yaw = Math.toRadians(owner.getLocation().getYaw());
            flat = new Vector(-Math.sin(yaw), 0d, Math.cos(yaw));
        }
        return flat.normalize();
    }

    /** 敌人 = 在线活着、创造/旁观除外、且阵营敌对。 */
    private boolean isEnemy(Player owner, Player candidate) {
        return candidate != null
                && !candidate.equals(owner)
                && isOnlineAlive(candidate)
                && faction != null
                && faction.isHostileTo(candidate.getUniqueId());
    }

    /** 在线且活着（创造 / 旁观者不参与伤害与减速）。 */
    private static boolean isOnlineAlive(Player player) {
        return player != null
                && player.isOnline()
                && !player.isDead()
                && player.getHealth() > 0d
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
    }

    /** 给目标上药水：优先走目标自己的 buff 账本；取不到 buff 组件时退回原版写入。 */
    private void applyPotionTo(Player target, PotionEffectType type, int durationTicks, int amplifier) {
        if (buff != null) {
            buff.applyPotionEffectTo(target, type, durationTicks, amplifier);
            return;
        }
        target.addPotionEffect(new PotionEffect(type, durationTicks, amplifier, false, true, true));
    }
}
