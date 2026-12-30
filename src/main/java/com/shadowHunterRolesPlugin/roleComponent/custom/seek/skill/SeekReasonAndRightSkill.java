package com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.FactionManager;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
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
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 「寻我」技能之二：**理与义**。
 *
 * <h2>需求逐条</h2>
 * <ol>
 *   <li>用 0.1 秒向前突进 <b>2 格</b> 并尝试挑飞落点周围
 *       <b>r=3</b> 的敌人，向上击退 3，
 *       <b>8 点物理 + 4 点弹射物 + 7~8 点特殊值伤害</b>；</li>
 *   <li><b>3 秒内的下一次普攻</b>将向<b>最近被挑飞过的敌人</b>突进 <b>5 格（最长）</b>；
 *       敌人距离过近 ⇒ 突进至其与自己连线上、距敌 <b>0.5 格</b>的点；</li>
 *   <li>该次普攻<b>击退等级额外 +0.5</b>；<b>本次突进的距离会延长下次普攻的范围</b>；</li>
 *   <li>冷却 <b>12 秒</b>（技能即发即完 ⇒ 施放当刻起算）。</li>
 * </ol>
 *
 * <h2>口径申报</h2>
 * <ol>
 *   <li>按追击实际移动距离延长本次强化普攻的判定。撞墙被截断时只计算已移动的距离。</li>
 *   <li>被挑飞名单存 3 秒（含技能窗口到期即清）；追击一口窗只吃<b>一次</b>普攻；</li>
 *   <li>数值 → 倍率：8/4/7~8 ⇒ 0.8 / 0.4 / 1.4~1.6；伤害不加水平击退
 *       （挑飞本身就是位移，避免双重推力）。</li>
 * </ol>
 */
public class SeekReasonAndRightSkill extends Skill {

    /** **本组件的登记 id**。 */
    public static final String ID = "seek_skill_reasonAndRight";

    // ───────── 数值口径 ─────────

    /** 起手突进距离（格）：2。 */
    public static final double HOP_DISTANCE = 2.0d;

    /** 挑飞半径（格）：r = 3。 */
    public static final double LAUNCH_RADIUS = 3.0d;

    /** 沿用 DamageUtil.applyKnockback 的竖直分量，去掉水平外推。 */
    public static final double LAUNCH_KNOCKBACK = 3.0d;
    public static final double LAUNCH_UP = LAUNCH_KNOCKBACK * 0.2d;

    /** 挑飞前的突进用时。 */
    public static final int HOP_TICKS = 2;

    /** 挑飞物理 / 弹射物倍率（8 / 4 ⇒ 8/10、4/10）。 */
    public static final double LAUNCH_PHYSICAL_RATIO = 0.8d;
    public static final double LAUNCH_PROJECTILE_RATIO = 0.4d;

    /** 挑飞特殊值倍率区间（7~8 ⇒ 7/5 ~ 8/5）。 */
    public static final double LAUNCH_SPECIAL_MIN = 1.4d;
    public static final double LAUNCH_SPECIAL_MAX = 1.6d;

    /** 追击窗（刻）：3 秒。 */
    public static final int CHASE_WINDOW_TICKS = 60;

    /** 追击最长突进距离（格）：5。 */
    public static final double CHASE_MAX_TRAVEL = 5.0d;

    /** 追击收步距离（格）：距敌 0.5 前收步。 */
    public static final double CHASE_STANDOFF = 0.5d;

    /** 追击那一次普攻的击退加值（+0.5）。 */
    public static final double CHASE_KNOCKBACK_BONUS = 0.5d;

    /** 冷却（刻）：12 秒。 */
    public static final int COOLDOWN_TICKS = 240;

    // ───────── 协作组件 ─────────

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private SeekGoldSlashPassive gold;
    private HotbarRenderComponent render;

    // ───────── 运行期状态 ─────────

    /** 同一次挑飞的敌人共用一个 3 秒追击窗口。 */
    private final Set<UUID> launched = new HashSet<>();

    /** 追击窗到期刻（0 = 无窗）。 */
    private int chaseUntilTick;

    private boolean launching;

    /** 追击是否已被这一次普攻吃掉（窗内只吃一击）。 */
    private boolean chaseConsumed;

    /** 上一帧外观签名。 */
    private String lastRenderSignature = "";

    public SeekReasonAndRightSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 本组件的**描述符**（栏位由装配点 {@code setSlot} 指定）。 */
    public static final class Specification extends Skill.Specification<SeekReasonAndRightSkill> {

        public Specification() {
            super(Component.text("理与义"),
                    List.of(SeekItems.line("0.1 秒前突 2 格，挑飞落点 3 格内的敌人"),
                            SeekItems.line("挑飞  ")
                                    .append(AttackPower.damageText("8 物理", Kind.PHYSICAL, LAUNCH_PHYSICAL_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("4 弹射物", Kind.PROJECTILE, LAUNCH_PROJECTILE_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("7~8 特殊值", Kind.SPECIAL,
                                            LAUNCH_SPECIAL_MIN, LAUNCH_SPECIAL_MAX)),
                            SeekItems.line("3 秒内出剑，追击最近的挑飞目标"),
                            SeekItems.note("最多追 5 格，近身时停在目标前 0.5 格"),
                            SeekItems.note("本剑射程按追击距离延长，击退 +0.5"),
                            SeekItems.note("向上击退 3  ·  冷却 12 秒")),
                    COOLDOWN_TICKS,
                    0,
                    Material.FEATHER);
            requires(VitalsComponent.class).requires(SanTEComponent.class).requires(BuffComponent.class)
                    .requires(SeekGoldSlashPassive.class);
        }

        @Override
        public SeekReasonAndRightSkill create(String id, ComponentServicesPort services) {
            return new SeekReasonAndRightSkill(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        gold = svc().components().get(SeekGoldSlashPassive.class);
        render = svc().components().get(HotbarRenderComponent.class);
        resetState();
    }

    @Override
    public void stop() {
        resetState();
        vitals = null;
        sante = null;
        buff = null;
        gold = null;
        render = null;
    }

    /** 状态归零（幂等）。 */
    private void resetState() {
        launched.clear();
        chaseUntilTick = 0;
        chaseConsumed = true;       //无窗 = 视为已消耗
        launching = false;
        lastRenderSignature = "";
    }

    // ───────── 施放 ─────────

    /** 之前的两刻原地前摇改为两刻短冲，落地判定挑飞。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || !canUse() || isCoolingDown() || gold == null) {
            return;
        }
        if (gold.motion().active()) {
            if (!launching) {
                gold.motion().buffer(() -> onCast(signal));
            }
            return;
        }
        closeChase();
        launching = true;
        startCooldown(COOLDOWN_TICKS);
        Vector axis = SeekMotion.facing(owner);
        SeekSounds.launchStart(owner.getLocation());
        SeekVfx.windupTriangles(owner.getWorld(), owner.getLocation(), axis, 0);
        gold.motion().start(owner, SeekMotion.Kind.LAUNCH, axis, HOP_DISTANCE, HOP_TICKS,
                this::performLaunch, () -> launching = false);
        requestRenderIfChanged();
    }

    private void performLaunch(Player owner, Location from, Vector axis, double distance) {
        launching = false;
        int now = Bukkit.getCurrentTick();
        Location landing = owner.getLocation();
        SeekVfx.goldDashTrail(owner.getWorld(), from.clone().add(0d, 0.7d, 0d),
                landing.clone().add(0d, 0.7d, 0d));
        gold.onSkillCast(owner);
        //② 挑飞落点 r=3 的敌人
        List<Player> hits = new ArrayList<>();
        for (Player candidate : landing.getNearbyPlayers(LAUNCH_RADIUS + 1.0d)) {
            if (candidate.equals(owner) || !candidate.isOnline() || candidate.isDead()
                    || candidate.getHealth() <= 0d) {
                continue;
            }
            if (!FactionManager.isHostile(owner.getUniqueId(), candidate.getUniqueId())) {
                continue;
            }
            Location t = candidate.getLocation();
            if (landing.toVector().setY(0d).distance(t.toVector().setY(0d)) <= LAUNCH_RADIUS
                    && Math.abs(t.getY() - landing.getY()) <= SeekVfx.CORRIDOR_VERTICAL
                    && owner.hasLineOfSight(candidate)) {
                hits.add(candidate);
            }
        }
        for (Player victim : hits) {
            //伤害（无水平击退——上抛本身就是位移）
            if (vitals != null) {
                vitals.physicalDamage(victim, owner, AttackPower.physical(owner, LAUNCH_PHYSICAL_RATIO));
                vitals.projectileDamage(victim, owner, AttackPower.projectile(owner, LAUNCH_PROJECTILE_RATIO));
            }
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(),
                        AttackPower.special(owner, nextLaunchSpecialRatio()));
            }
            victim.setNoDamageTicks(0);
            if (victim.isDead() || !victim.isOnline() || victim.getWorld() != owner.getWorld()) {
                continue;
            }
            victim.setVelocity(new Vector(0d, LAUNCH_UP, 0d));
            SeekVfx.launchMark(victim.getWorld(), victim.getLocation().clone());
            launched.add(victim.getUniqueId());
        }
        //②b 三角风暴（2026-11-24 需求：大量三角形）+ 每名被挑飞者的上升三角流
        SeekVfx.triangleStorm(owner.getWorld(), landing);
        for (Player victim : hits) {
            SeekVfx.launchTriangleStream(victim.getWorld(), victim.getLocation().clone());
        }
        if (!hits.isEmpty()) {
            SeekExistAndVanishSkill.onAttackHit(svc());
            SeekVfx.launchBurst(owner.getWorld(), landing);
        }
        SeekSounds.launchEnd(landing, !hits.isEmpty());
        //③ 追击窗
        if (!launched.isEmpty()) {
            chaseUntilTick = now + CHASE_WINDOW_TICKS;
            chaseConsumed = false;
        }
        requestRenderIfChanged();
    }

    // ───────── 追击面（主武器调用）─────────

    /** 追击的方向和期望距离，伤害结算时再按实际位移修正。 */
    public record Chase(Vector axis, double travel) {}

    public Chase tryBeginChase(Player owner) {
        if (owner == null || chaseConsumed || chaseUntilTick == 0) {
            return null;
        }
        int now = Bukkit.getCurrentTick();
        if (now >= chaseUntilTick) {
            closeChase();
            return null;
        }
        //最近的被挑飞者（名单里还活着的那一个）
        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        Location from = owner.getLocation();
        for (UUID id : launched) {
            Player candidate = Bukkit.getPlayer(id);
            if (candidate == null || !candidate.isOnline() || candidate.isDead()
                    || candidate.getHealth() <= 0d || candidate.getWorld() != from.getWorld()
                    || !FactionManager.isHostile(owner.getUniqueId(), id) || !owner.hasLineOfSight(candidate)) {
                continue;
            }
            double distance = from.distanceSquared(candidate.getLocation());
            if (distance < nearestDistance) {
                nearest = candidate;
                nearestDistance = distance;
            }
        }
        closeChase();
        if (nearest == null) {
            return null;
        }
        //落点：朝敌人方向、收步在 0.5 格前、最长 5 格（撞墙截断）
        Vector self = from.toVector();
        Vector enemy = nearest.getLocation().toVector();
        Vector target = SeekVfx.chasePoint(self, enemy, CHASE_MAX_TRAVEL, CHASE_STANDOFF);
        Vector axis = SeekVfx.horizontalUnit(enemy.clone().subtract(self));
        // 只选定目标。强化第三剑会把追击和刺击合成一次运动，避免同刻连传两次。
        return new Chase(axis, self.distance(target));
    }

    /** 窗口收口（幂等）。 */
    private void closeChase() {
        chaseUntilTick = 0;
        chaseConsumed = true;
        launched.clear();
        requestRenderIfChanged();
    }

    // ───────── 每 tick ─────────

    /** 名单与追击窗的到期清理 + 外观签名刷新。 */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            resetState();
            return;
        }
        int now = Bukkit.getCurrentTick();
        // 追击窗口到期。
        if (chaseUntilTick > 0 && now >= chaseUntilTick) {
            closeChase();
        }
        requestRenderIfChanged();
    }

    // ───────── 纯函数（离线可测）─────────

    /** 挑飞特殊值倍率的均匀随机落点（roll ∈ [0,1] 夹紧后映射）。 */
    public static double launchSpecialRatioAt(double roll) {
        double clamped = Math.max(0d, Math.min(1d, roll));
        return LAUNCH_SPECIAL_MIN + (LAUNCH_SPECIAL_MAX - LAUNCH_SPECIAL_MIN) * clamped;
    }

    private static double nextLaunchSpecialRatio() {
        return launchSpecialRatioAt(ThreadLocalRandom.current().nextDouble());
    }

    // ───────── 闸门 / 外观 ─────────

    /** 闸门：沉默 / 眩晕不放行（技能本身无引导 / 无生效期）。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();     //不耗能（声明 0）
    }

    public boolean chaseReady() {
        return !chaseConsumed && chaseUntilTick > Bukkit.getCurrentTick();
    }

    @Override
    public ItemStack buildItem() {
        return SeekItems.skill(super.buildItem(), chaseReady() ? "挑飞  ·  可追击" : "挑飞  ·  追击", false);
    }

    @Override
    protected String countText() {
        return chaseReady() ? "追击 " + HotbarText.seconds(chaseUntilTick - Bukkit.getCurrentTick()) : null;
    }

    @Override
    protected NamedTextColor countColor() {
        return NamedTextColor.GOLD;
    }

    @Override
    protected List<Component> extraLoreLines() {
        if (chaseReady()) {
            return List.of(Component.text("切回利剑，左键追击最近被挑飞的敌人", NamedTextColor.GOLD));
        }
        return List.of();
    }

    /** 窗口态变化才请求重绘（倒计时本身靠 dependsOnLiveState 逐刻刷）。 */
    private void requestRenderIfChanged() {
        if (render == null) {
            return;
        }
        String signature = chaseReady() ? "chase/" + (chaseUntilTick - Bukkit.getCurrentTick()) / 2 : "idle";
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }
}
