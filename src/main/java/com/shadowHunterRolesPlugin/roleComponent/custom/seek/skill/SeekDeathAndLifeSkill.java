package com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarText;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekItems;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekMotion;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekSounds;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekGoldSlashPassive;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 「寻我」技能之一：**死与生**。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>第一段：向前在 <b>0.25 秒内突刺 8 格</b>；路径上所有敌人
 *       <b>4 点物理 + 4 点弹射物 + 4~6 点特殊值伤害</b>；落点周围 <b>r=5</b> 额外造成
 *       <b>5 点物理 + 6~8 点特殊值</b>的回旋斩击；</li>
 *   <li>进入第二段：<b>5 秒内再次释放 ⇒ 向后突进 8 格</b>，同样造成以上伤害、落点同样回旋斩；</li>
 *   <li>冷却 <b>10 秒</b>（用户裁定：<b>完全结束后起算</b>——二段放完、或 5 秒窗口过期那刻）；</li>
 *   <li>特效（需求原文落地 + 2026-11-24 强化）：身左右两条<b>斜向金色射线</b>，技能开始后
 *       <b>先于突刺前分批生成</b>；突进结束后 <b>0.1 秒</b>绕射线中心快速旋转后消失；
 *       <b>突进道路上每 2 格竖一枚正三角门</b>（一路穿门而过）+ 冲刺流光；
 *       落地三角收锋，双弧扫完一圈。</li>
 * </ol>
 *
 * <h2>口径申报</h2>
 * <ol>
 *   <li><b>「所有角色」= 仅敌人</b>（与全库口径一致，不误伤友军；走廊半宽 1.5、高差 2.5，
 *       同 Sayaka 连斩的走廊容差）；</li>
 *   <li>五刻内速度逐渐收缓，墙前提前收步，按实际路径和落点结算。</li>
 *   <li><b>窗口期技能保持可用</b>（二段是"再次释放"的特殊口径，照 Sayaka 连斩窗口），
 *       突进中可预输入下一次动作；</li>
 *   <li>数值 → 倍率：路径 4/4/4~6 ⇒ 0.4 / 0.4 / 0.8~1.2；回旋 5 / 6~8 ⇒ 0.5 / 1.2~1.6；</li>
 *   <li>二段也算一次「技能释放」⇒ 同样给被动充一手「金色斩击」（上限 1，已确认）。</li>
 * </ol>
 */
public class SeekDeathAndLifeSkill extends Skill {

    /** **本组件的登记 id**。 */
    public static final String ID = "seek_skill_deathAndLife";

    // ───────── 数值口径 ─────────

    /** 突进距离（格）：8。 */
    public static final double DASH_DISTANCE = 8.0d;

    /** 两段突进均为 0.25 秒，即 5 刻。 */
    public static final int DASH_TICKS = 5;

    /** 路径走廊半宽（格）：1.5（口径申报，同连斩走廊）。 */
    public static final double PATH_LATERAL = 1.5d;

    /** 路径物理 / 弹射物倍率（4 点 ⇒ 4/10 ×2）。 */
    public static final double PATH_PHYSICAL_RATIO = 0.4d;
    public static final double PATH_PROJECTILE_RATIO = 0.4d;

    /** 路径特殊值倍率区间（4~6 点 ⇒ 4/5 ~ 6/5）。 */
    public static final double PATH_SPECIAL_MIN = 0.8d;
    public static final double PATH_SPECIAL_MAX = 1.2d;

    /** 落点回旋斩半径（格）：r = 5。 */
    public static final double SPIN_RADIUS = 5.0d;

    /** 回旋斩物理倍率（5 点 ⇒ 5/10）。 */
    public static final double SPIN_PHYSICAL_RATIO = 0.5d;

    /** 回旋斩特殊值倍率区间（6~8 点 ⇒ 6/5 ~ 8/5）。 */
    public static final double SPIN_SPECIAL_MIN = 1.2d;
    public static final double SPIN_SPECIAL_MAX = 1.6d;

    /** 二段窗口（刻）：5 秒。 */
    public static final int WINDOW_TICKS = 100;

    /** 冷却（刻）：10 秒（完全结束后起算，用户裁定）。 */
    public static final int COOLDOWN_TICKS = 200;

    /** 射线旋散的延后（刻）：到位后 0.1 秒。 */
    public static final int SPIN_OUT_DELAY_TICKS = 2;

    // ───────── 协作组件 ─────────

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private TaskComponent timer;
    private SeekGoldSlashPassive gold;

    // ───────── 运行期状态 ─────────

    private boolean dashing;
    private boolean backward;
    private World castWorld;

    /** 大招在位移中刷新时，当前突进仍结算，落地后直接回到第一段。 */
    private boolean refreshedDuringDash;

    /** 二段是否在手 + 窗口到期刻。 */
    private boolean stageTwoAvailable;
    private int windowUntilTick;

    /** 射线旋散的任务句柄（帧计数降到 0 自停）。 */
    private ScheduledHandle spinTask;

    /** 落点三角迸发的剩余帧（> 0 = 迸发还在扩）。 */
    private int landingBurstFrames;

    /** 落点三角迸发的位置快照。 */
    private Location landingBurstLoc;

    /** 上一帧外观签名。 */
    private String lastRenderSignature = "";

    public SeekDeathAndLifeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的**描述符**（栏位由装配点 {@code setSlot} 指定）。 */
    public static final class Specification extends Skill.Specification<SeekDeathAndLifeSkill> {

        public Specification() {
            super(Component.text("死与生"),
                    List.of(SeekItems.line("0.25 秒前突 8 格，落地回旋斩"),
                            SeekItems.line("沿途  ")
                                    .append(AttackPower.damageText("4 物理", Kind.PHYSICAL, PATH_PHYSICAL_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("4 弹射物", Kind.PROJECTILE, PATH_PROJECTILE_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("4~6 特殊值", Kind.SPECIAL,
                                            PATH_SPECIAL_MIN, PATH_SPECIAL_MAX)),
                            SeekItems.line("落点 5 格内  ")
                                    .append(AttackPower.damageText("5 物理", Kind.PHYSICAL, SPIN_PHYSICAL_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("6~8 特殊值", Kind.SPECIAL,
                                            SPIN_SPECIAL_MIN, SPIN_SPECIAL_MAX)),
                            SeekItems.line("5 秒内再按可后撤 8 格，造成相同伤害"),
                            SeekItems.note("突进中可预按下一招，落地接续"),
                            SeekItems.note("二段结束或过期后冷却 10 秒")),
                    COOLDOWN_TICKS,
                    0,
                    Material.GOLD_NUGGET);
            requires(VitalsComponent.class).requires(SanTEComponent.class).requires(BuffComponent.class)
                    .requires(TaskComponent.class).requires(SeekGoldSlashPassive.class);
        }

        @Override
        public SeekDeathAndLifeSkill create(String id, ComponentServicesPort services) {
            return new SeekDeathAndLifeSkill(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        timer = svc().components().get(TaskComponent.class);
        gold = svc().components().get(SeekGoldSlashPassive.class);
        resetState();
    }

    @Override
    public void stop() {
        resetState();
        vitals = null;
        sante = null;
        buff = null;
        timer = null;
        gold = null;
    }

    /** 状态归零（含任务句柄；幂等）。 */
    private void resetState() {
        castWorld = null;
        dashing = false;
        backward = false;
        refreshedDuringDash = false;
        stageTwoAvailable = false;
        windowUntilTick = 0;
        if (spinTask != null) {
            spinTask.cancel();
            spinTask = null;
        }
        landingBurstFrames = 0;
        landingBurstLoc = null;
        lastRenderSignature = "";
    }

    /** 大招刷新必须同时清掉待释放的后撤段，否则下一次使用仍会向后突进。 */
    public void refresh() {
        stopCooldown();
        stageTwoAvailable = false;
        windowUntilTick = 0;
        refreshedDuringDash = dashing;
        requestRenderIfChanged();
    }

    // ───────── 施放 ─────────

    /** 记住施放方向，移动中可以自由转镜头。提前按下二段只在一段成功落地后执行。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d || gold == null) {
            return;
        }
        checkWorld(owner);
        if (!canUse() || isCoolingDown()) {
            return;
        }
        SeekMotion motion = gold.motion();
        if (motion.active()) {
            if (!dashing) {
                motion.buffer(() -> onCast(signal));
            } else if (!backward && !refreshedDuringDash) {
                motion.buffer(() -> {
                    if (stageTwoAvailable) {
                        onCast(signal);
                    }
                });
            }
            return;
        }
        if (stageTwoAvailable && Bukkit.getCurrentTick() >= windowUntilTick) {
            endWindow();
            return;
        }
        backward = stageTwoAvailable;
        stageTwoAvailable = false;
        castWorld = owner.getWorld();
        Location from = owner.getLocation();
        Vector axis = SeekMotion.facing(owner).multiply(backward ? -1d : 1d);
        dashing = true;
        SeekSounds.dashStart(from, backward);
        SeekVfx.goldenRayVolley(castWorld, from, axis, 0, 2);
        gold.onSkillCast(owner);
        motion.start(owner, SeekMotion.Kind.DASH, axis, DASH_DISTANCE, DASH_TICKS,
                this::resolveArrival, this::abortDash);
        requestRenderIfChanged();
    }

    private void abortDash() {
        if (!dashing) {
            return;
        }
        boolean shouldCool = !refreshedDuringDash;
        resetState();
        if (shouldCool) {
            endWindow();
        }
    }

    // ───────── 每 tick ─────────

    private void checkWorld(Player owner) {
        if (castWorld != null && castWorld != owner.getWorld()) {
            boolean interrupted = stageTwoAvailable || (dashing && !refreshedDuringDash);
            resetState();
            if (interrupted) {
                endWindow();
            }
        }
    }

    /** 推进落地特效，检查二段窗口。位移由共用的 SeekMotion 推进。 */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            resetState();
            return;
        }
        checkWorld(owner);
        int now = Bukkit.getCurrentTick();
        //落点三角迸发的后续两帧（第 0 帧在到位结算时已画）
        if (landingBurstFrames > 0 && landingBurstLoc != null) {
            SeekVfx.triangleBurst(owner.getWorld(), landingBurstLoc, 3 - landingBurstFrames);
            landingBurstFrames--;
            if (landingBurstFrames == 0) {
                landingBurstLoc = null;
            }
        }
        if (!dashing && stageTwoAvailable && now >= windowUntilTick && !isCoolingDown()) {
            endWindow();     //窗口空过 ⇒ 这一刻起 CD
        }
        requestRenderIfChanged();
    }

    // ───────── 到位结算 ─────────

    /**
     * **到位结算**：路径伤害 → 落点回旋斩 → 窗口 / 冷却切换 → 射线旋散排程。
     */
    private void resolveArrival(Player owner, Location from, Vector axis, double distance) {
        dashing = false;
        if (owner.getWorld() != from.getWorld() || !owner.isOnline() || owner.isDead()) {
            resetState();
            return;
        }
        int now = Bukkit.getCurrentTick();
        World world = owner.getWorld();
        Location landing = owner.getLocation().clone();
        //① 路径伤害（无击退——突刺是位移，伤害不加推力）
        if (distance == 0d) {
            SeekVfx.goldenRayVolley(world, from, axis, 1, 2);
        }
        List<Player> hits = collectCorridor(owner, from, axis, Math.min(distance, DASH_DISTANCE));
        for (Player victim : hits) {
            if (vitals != null) {
                vitals.physicalDamage(victim, owner, AttackPower.physical(owner, PATH_PHYSICAL_RATIO));
                victim.setNoDamageTicks(0);
                vitals.projectileDamage(victim, owner, AttackPower.projectile(owner, PATH_PROJECTILE_RATIO));
            }
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(), AttackPower.special(owner, nextPathSpecialRatio()));
            }
            victim.setNoDamageTicks(0);
        }
        //② 落点 r=5 回旋斩（敌我 + 存活；无击退）
        List<Player> spun = new ArrayList<>();
        for (Player candidate : landing.getNearbyPlayers(SPIN_RADIUS + 1.0d)) {
            if (candidate.equals(owner) || !candidate.isOnline() || candidate.isDead()
                    || candidate.getHealth() <= 0d) {
                continue;
            }
            if (!com.shadowHunterRolesPlugin.platform.FactionManager
                    .isHostile(owner.getUniqueId(), candidate.getUniqueId())) {
                continue;
            }
            Location t = candidate.getLocation();
            if (landing.toVector().setY(0d).distance(t.toVector().setY(0d)) <= SPIN_RADIUS
                    && Math.abs(t.getY() - landing.getY()) <= SeekVfx.CORRIDOR_VERTICAL
                    && owner.hasLineOfSight(candidate)) {
                spun.add(candidate);
            }
        }
        for (Player victim : spun) {
            if (vitals != null) {
                vitals.physicalDamage(victim, owner, AttackPower.physical(owner, SPIN_PHYSICAL_RATIO));
            }
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(), AttackPower.special(owner, nextSpinSpecialRatio()));
            }
            victim.setNoDamageTicks(0);
        }
        //同一段的路径和落点共用一次大招减冷却，多目标与多伤害类型不叠加。
        if (!hits.isEmpty() || !spun.isEmpty()) {
            SeekExistAndVanishSkill.onAttackHit(svc());
        }
        //②b 落点三角迸发（2026-11-24 需求）：第 0 帧立即画，剩余两帧由 update() 逐帧补
        SeekVfx.triangleBurst(world, landing, 0);
        landingBurstFrames = 2;
        landingBurstLoc = landing.clone();
        SeekSounds.dashEnd(landing, backward, !hits.isEmpty() || !spun.isEmpty());
        //③ 射线旋散（需求：突进结束后 0.1 秒开始，3 帧旋散即灭）
        scheduleRaySpinOut(world, from, axis);
        //④ 段位切换（用窗口态区分一段 / 二段到位）：
        //   窗口未开 = 一段 ⇒ 开 5 秒二段窗（冷却先不起）；
        //   窗口已开 = 二段到位（onCast 已置 false）或窗口空过的兜底 ⇒ 完全结束 ⇒ 进冷却（用户裁定）
        if (refreshedDuringDash) {
            refreshedDuringDash = false;
        } else if (!backward) {
            stageTwoAvailable = true;
            windowUntilTick = now + WINDOW_TICKS;
        } else {
            endWindow();
        }
    }

    /** 射线旋散排程：+0.1 秒起、3 帧每刻一拍，帧完自停（句柄自持）。 */
    private void scheduleRaySpinOut(World world, Location rayOrigin, Vector axis) {
        if (world == null || rayOrigin == null || axis == null || timer == null) {
            return;
        }
        //两段贴墙瞬发时先收回前段句柄，避免旧任务取消新任务后一直运行。
        if (spinTask != null) {
            spinTask.cancel();
        }
        Location origin = rayOrigin.clone();
        Vector dir = axis.clone();
        int[] frame = {0};
        spinTask = timer.addScheduleRepeating(this, SPIN_OUT_DELAY_TICKS, 1L, () -> {
            Player owner = svc().self().player();
            if (owner != null && owner.isOnline() && !owner.isDead() && owner.getWorld() == world) {
                SeekVfx.goldenRaySpinOut(world, origin, dir, frame[0]++);
                if (frame[0] < 3) {
                    return;
                }
            }
            if (spinTask != null) {
                spinTask.cancel();
                spinTask = null;
            }
        });
    }

    /** 二段窗收口：清窗 + 起冷却（幂等）。 */
    private void endWindow() {
        stageTwoAvailable = false;
        windowUntilTick = 0;
        startCooldown(COOLDOWN_TICKS);
        requestRenderIfChanged();
    }

    // ───────── 纯函数（离线可测）─────────

    /** 路径特殊值倍率的均匀随机落点（roll ∈ [0,1] 夹紧后映射）。 */
    public static double pathSpecialRatioAt(double roll) {
        double clamped = Math.max(0d, Math.min(1d, roll));
        return PATH_SPECIAL_MIN + (PATH_SPECIAL_MAX - PATH_SPECIAL_MIN) * clamped;
    }

    /** 回旋斩特殊值倍率的均匀随机落点（同上）。 */
    public static double spinSpecialRatioAt(double roll) {
        double clamped = Math.max(0d, Math.min(1d, roll));
        return SPIN_SPECIAL_MIN + (SPIN_SPECIAL_MAX - SPIN_SPECIAL_MIN) * clamped;
    }

    private static double nextPathSpecialRatio() {
        return pathSpecialRatioAt(java.util.concurrent.ThreadLocalRandom.current().nextDouble());
    }

    private static double nextSpinSpecialRatio() {
        return spinSpecialRatioAt(java.util.concurrent.ThreadLocalRandom.current().nextDouble());
    }

    /** 走廊命中收集（与主武器同判据，半宽 1.5）。 */
    private static List<Player> collectCorridor(Player owner, Location from, Vector axis, double range) {
        List<Player> hits = new ArrayList<>();
        if (owner == null || from == null || from.getWorld() == null || axis == null || range <= 0d) {
            return hits;
        }
        for (Player candidate : from.getNearbyPlayers(range + 2.0d)) {
            if (candidate.equals(owner) || !candidate.isOnline() || candidate.isDead()
                    || candidate.getHealth() <= 0d) {
                continue;
            }
            if (!com.shadowHunterRolesPlugin.platform.FactionManager
                    .isHostile(owner.getUniqueId(), candidate.getUniqueId())) {
                continue;
            }
            Location t = candidate.getLocation();
            if (SeekVfx.insideCorridor(t.getX() - from.getX(), t.getZ() - from.getZ(),
                    t.getY() - from.getY(), axis.getX(), axis.getZ(), range, PATH_LATERAL)
                    && owner.hasLineOfSight(candidate)) {
                hits.add(candidate);
            }
        }
        return hits;
    }

    // ───────── 闸门 / 外观 ─────────

    /** 缓存的输入在落地时也要重新检查沉默和眩晕。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();     //本技能不耗能（声明 0）⇒ 恒满足
    }

    /** 将动作方向和剩余时间直接放在技能名旁。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        Material type = stack.getType();
        stack.editMeta(meta -> {
            SeekItems.style(meta, type, stageTwoAvailable ? "二段  ·  后撤" : "一段  ·  突进", false);
            if (type == Material.GOLD_NUGGET) {
                // 仅借用箭的原版模型，避免弓或弩将技能当作弹药消耗。
                meta.setItemModel(NamespacedKey.minecraft(stageTwoAvailable ? "clock" : "spectral_arrow"));
                if (stageTwoAvailable) meta.setEnchantmentGlintOverride(true);
            }
        });
        return stack;
    }

    @Override
    protected String countText() {
        return stageTwoAvailable ? "后撤 " + HotbarText.seconds(windowUntilTick - Bukkit.getCurrentTick()) : null;
    }

    @Override
    protected NamedTextColor countColor() {
        return NamedTextColor.GOLD;
    }

    @Override
    protected List<Component> extraLoreLines() {
        if (stageTwoAvailable) {
            return List.of(Component.text("再按一次，向当前视线的反方向撤步", NamedTextColor.GOLD));
        }
        return List.of();
    }

    /** 二段窗口内即使没有其他技能在冷却，仍每 0.1 秒更新一次提示。 */
    private void requestRenderIfChanged() {
        com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent render =
                svc().components().get(com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent.class);
        if (render == null) {
            return;
        }
        String signature = stageTwoAvailable ? "back/" + (windowUntilTick - Bukkit.getCurrentTick()) / 2
                : dashing ? "dash" : "ready";
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }
}
