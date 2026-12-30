package com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.FactionManager;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekMotion;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekSounds;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.mainWeapon.SeekVanishBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekExistAndVanishSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekReasonAndRightSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 「寻我」被动：**金色斩击**。
 *
 * <h2>行为（需求逐条）</h2>
 * <ul>
 *   <li><b>每次释放技能后获得一次强化普攻和 3 秒速度 III</b>（见 {@link #onSkillCast}；
 *       <b>上限 1 层不叠加</b>——连放两个技能只留一手，口径申报）；</li>
 *   <li>强化普攻：<b>额外造成 4 点爆炸伤害</b>，并且<b>对面前扇形区域 r=5 内敌人造成伤害</b>
 *       （每个敌人 = 完整普攻伤害包 4 物理 + 4 弹射物 + 6~7 特殊值 + 4 爆炸）；</li>
 *   <li><b>若是第三次攻击，则改为向前突刺 6 格</b>，对沿途 r=3 的敌人造成额外伤害和击退 2
 *       （★ 判定基准 = 与主武器共用攻击计数，用户已裁定：强化普攻落在第 3 击上 ⇒ 突刺变体）；</li>
 *   <li><b>可以直接按左键释放，不需要对准敌人</b>（主武器的 {@code onCast(LEFT_CLICK)} 那一路）；</li>
 *   <li>命中敌人 ⇒ <b>额外恢复自己当前已扣除特殊值的 10%</b> +
 *       <b>4 点 4 秒伤害吸收</b>，命中的敌人被标记<b>「闪金」</b>；</li>
 *   <li>友方对拥有「闪金」的目标攻击[技能，普攻，被动中<b>非持续性</b>造成伤害技能]
 *       ⇒ <b>额外造成 1 点灵魂伤害</b>（用户已裁定：灵魂伤害 = 真实伤害，走
 *       {@code baseOnlyTrue(0.1)}，与 Hunter 猎杀标记的既有口径同源）。</li>
 * </ul>
 *
 * <h2>口径申报（确认记录）</h2>
 * <ol>
 *   <li><b>「非持续性」的落点</b>（用户选项）：DoT 每跳不触发加成——红流血每跳已由
 *       {@code SustainedDamage} 打标，本被动的监听按 {@code Hit.sustained()} 跳过；
 *       同一来源同一刻对同一目标的物理、弹射物、爆炸等伤害合并为一次，后续刻的离散攻击仍触发；</li>
 *   <li><b>特殊值管线不触发</b>（如实申报的边界）：{@code SanTE} 伤害的广播载荷
 *       {@code Drain} 不带来源 ⇒ 无法归因攻击者（如马提娜神罚的每跳特殊值），
 *       灵魂加成只挂在 {@code Vitals.Hit} 管线（物理 / 真伤 / 爆炸 / 弹射物）；</li>
 *   <li><b>「友方」= 不与寻我为敌的人</b>（同阵营 SHADOW，含寻我本人；
 *       归零惩罚等系统自伤来源为空 / 本人，一律不触发）；</li>
 *   <li><b>闪金时长 4 秒</b>（需求未给，取与 4 点 4 秒吸收同拍；常数可调）；
 *       扇形为面前 120°。</li>
 * </ol>
 *
 * <h2>★ 闪金监听怎么挂（机制说明）</h2>
 * 命中即把一个 {@code HitListener} 注册到<b>受害者自己的</b> {@code VitalsComponent}
 * （跨实例查组件，{@code SanTEComponent#of} 同款手法）；本被动持有登记句柄，到期 / 停机时
 * 成对移除。加成结算有<b>重入护栏</b>（加成本身也是一记真伤、也会广播 {@code Hit}，
 * 护栏保证它不再触发自己）。
 */
public class SeekGoldSlashPassive extends PassiveSkill {

    /** **本组件的登记 id**（★ 知识归属：组件自己）。 */
    public static final String ID = "seek_passive_goldSlash";

    // ───────── 数值口径 ─────────

    /** 强化普攻的额外爆炸倍率（+4 点 ⇒ 4/10）。 */
    public static final double EXPLOSION_RATIO = 0.4d;

    /** 扇形半径（格）：r = 5。 */
    public static final double SECTOR_RADIUS = 5.0d;

    /** 面前 120°。速度 III 在 Bukkit 中的增幅为 2。 */
    public static final double SECTOR_HALF_ANGLE_DEG = 60d;
    public static final int SPEED_TICKS = 60;
    public static final int SPEED_AMPLIFIER = 2;

    /** 突刺变体距离（格）：6。 */
    public static final double DASH_RANGE = 6.0d;

    /** 突刺走廊半宽（格）：r = 3。 */
    public static final double DASH_LATERAL = 3.0d;

    /** 突刺变体击退（击退 2 = 强度 2.0）。 */
    public static final double DASH_KNOCKBACK = 2.0d;

    /** 命中回复：已扣除特殊值的 10%。 */
    public static final double SANTE_RESTORE_LOST_RATIO = 0.10d;

    /** 伤害吸收量（点）：4。 */
    public static final double ABSORB_AMOUNT = 4.0d;

    /** 伤害吸收时长（刻）：4 秒。 */
    public static final int ABSORB_TICKS = 80;

    /** 闪金加成倍率（+1 灵魂 = +1 真伤 ⇒ 1/10，BASE_ONLY）。 */
    public static final double SOUL_BONUS_RATIO = 0.1d;

    /** 「闪金」标记时长（刻）：4 秒（口径申报）。 */
    public static final int MARK_TICKS = 80;

    // ───────── 协作组件 ─────────

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private SeekVanishBladeMainWeapon weapon;

    // ───────── 运行期状态 ─────────

    /** 金色斩击充能（上限 1，不叠加）。 */
    private boolean charge;
    private final SeekMotion motion = new SeekMotion();
    private int nextMarkSoundTick;

    /** 「闪金」账本：受害者 → 登记项（监听句柄 + 到期刻）。 */
    private record Mark(VitalsComponent host, VitalsComponent.HitListener handle, int untilTick,
                        Map<UUID, Integer> lastBonusTick) {
        boolean claim(UUID source, int tick) {
            if (tick >= untilTick) {
                return false;
            }
            Integer previous = lastBonusTick.put(source, tick);
            return previous == null || previous != tick;
        }
    }

    private final Map<UUID, Mark> marks = new HashMap<>();

    /** 灵魂加成结算的重入护栏（加成真伤自身也广播 Hit ⇒ 不再触发）。 */
    private boolean settlingBonus;

    /** 充能提示相位。 */
    private double hintPhase;

    // ───────── 横斩撕裂的三帧扫掠动画（2026-11-24 需求）─────────

    /** 锁定出剑一瞬的朝向和半径，转身时余光不跟着漂移。 */
    private record Sweep(Location origin, Vector axis, double radius, double halfAngle,
                         boolean reverse, boolean empowered) {}
    private Sweep sweep;
    private int sweepFrame;

    public SeekGoldSlashPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /**
     * 本组件的**描述符**（被动不占栏位）。
     */
    public static final class Specification extends PassiveSkill.Specification<SeekGoldSlashPassive> {

        public Specification() {
            super(Component.text("金色斩击"),
                    java.util.List.of(Component.text("施放技能后获得 3 秒速度 III 和一次强化普攻"),
                            Component.text("面前 120° 扇形 5 格内 ")
                                    .append(AttackPower.damageText("+4 点爆炸伤害", Kind.EXPLOSION, EXPLOSION_RATIO))
                                    .append(Component.text(" + 普攻伤害")),
                            Component.text("落在第 3 击上则化为向前 6 格突刺（沿途 r=3，击退 2）；可直接左键释放"),
                            Component.text("命中：恢复已损特殊值的 10% + 4 点吸收 4 秒，敌人被标记「闪金」"),
                            Component.text("友方对「闪金」目标的非持续伤害额外 ")
                                    .append(AttackPower.baseOnlyDamageText("+1 点灵魂伤害", Kind.TRUE,
                                            SOUL_BONUS_RATIO))));
        }

        @Override
        public SeekGoldSlashPassive create(String id, ComponentServicesPort services) {
            return new SeekGoldSlashPassive(id, services, this);
        }
    }

    /**
     * ★ **为什么本类不 {@code requires} 主武器**：武器 {@code requires} 本被动（充能读口），
     * 若本被动再反过来 requires 武器即成环（装配期校验直接红）。武器在 {@code start()} 里
     * 防御性取得（{@code components().get}），装配期不声明。
     */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        weapon = svc().components().get(SeekVanishBladeMainWeapon.class);
        clearState();
    }

    @Override
    public void stop() {
        motion.clear(svc().self().player());
        clearState();
        vitals = null;
        sante = null;
        buff = null;
        weapon = null;
    }

    /** 状态归零：充能、闪金监听和扫掠动画。 */
    private void clearState() {
        charge = false;
        settlingBonus = false;
        nextMarkSoundTick = 0;
        sweep = null;
        sweepFrame = 0;
        removeMarks();
    }

    // ───────── 充能面（技能侧调用）─────────

    /**
     * 每段技能生效时刷新速度并保留一次充能。
     * <p>★ 上限 1 层（口径申报）：已在手时再放技能只刷新提示、不叠加——
     * 强化的是"下一次普攻"这一个动作位，叠加没有语义。
     */
    public void onSkillCast(Player owner) {
        if (owner == null) {
            return;
        }
        charge = true;
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SPEED, SPEED_TICKS, SPEED_AMPLIFIER);
        }
        if (owner.getWorld() != null) {
            SeekVfx.chargeHint(owner.getWorld(), owner.getLocation().clone().add(0d, 0.1d, 0d), 0d);
        }
    }

    /** 金色斩击充能是否在手（主武器的攻击分流读它）。 */
    public boolean hasCharge() {
        return charge;
    }

    // ───────── 强化普攻的结算（主武器调用）─────────

    /** 与普攻共用同一个短动画，避免每一剑都额外注册计时任务。 */
    public void beginSweep(Location origin, Vector axis, double radius, boolean empowered, int attackIndex) {
        sweep = new Sweep(origin.clone(), axis.clone(), radius,
                empowered ? SECTOR_HALF_ANGLE_DEG : 43d, attackIndex % 3 == 2, empowered);
        sweepFrame = 0;
        advanceSweep();
    }

    private void advanceSweep() {
        if (sweep == null) {
            return;
        }
        SeekVfx.slashFrame(sweep.origin(), sweep.axis(), sweep.radius(), sweep.halfAngle(),
                sweep.reverse(), sweep.empowered(), sweepFrame++);
        if (sweepFrame >= SeekVfx.SWEEP_FRAMES) {
            sweep = null;
        }
    }

    public SeekMotion motion() {
        return motion;
    }

    /** 只在按下时消耗本次充能。冲刺期间重新获得的充能留给下一击。 */
    public void consumeAndResolve(Player owner, int attackIndex, SeekReasonAndRightSkill.Chase chase) {
        if (owner == null || !charge || motion.active()) {
            return;
        }
        charge = false;
        Vector axis = chase != null && chase.axis() != null ? chase.axis() : SeekMotion.facing(owner);
        boolean thrust = attackIndex % 3 == 0;
        double chaseRange = chase == null ? 0d : chase.travel();
        double range = chaseRange + (thrust ? DASH_RANGE : 0d);
        if (range <= 1e-6d) {
            resolveStrike(owner, attackIndex, chase != null, owner.getLocation(), axis, 0d, 0d);
            return;
        }
        // 两段共用一条直线，追击的终点仍是第三剑伤害判定的起点。
        int ticks = strikeTicks(range);
        SeekSounds.chase(owner.getLocation());
        motion.start(owner, thrust ? SeekMotion.Kind.THRUST : SeekMotion.Kind.CHASE, axis, range, ticks,
                (player, from, direction, moved) -> resolveStrike(player, attackIndex,
                        chase != null, from, direction, Math.min(chaseRange, moved), moved), null);
    }

    /** 追击最长 5 格，第三剑最长 6 格，合并后在四刻普攻间隔内完成。 */
    public static int strikeTicks(double range) {
        return Math.clamp((int) Math.ceil(range / 2.75d), 1,
                SeekVanishBladeMainWeapon.ATTACK_COOLDOWN_TICKS);
    }

    private void resolveStrike(Player owner, int attackIndex, boolean chasing,
                               Location origin, Vector axis, double chaseRange, double moved) {
        Location landing = owner.getLocation();
        Location from = origin.clone().add(axis.clone().multiply(chaseRange));
        if (chaseRange > 0d) {
            SeekVfx.goldDashTrail(owner.getWorld(), origin.clone().add(0d, 0.72d, 0d),
                    from.clone().add(0d, 0.72d, 0d));
        }
        double bonus = chasing ? SeekReasonAndRightSkill.CHASE_KNOCKBACK_BONUS : 0d;
        java.util.List<Player> hits;
        double knockback;
        if (attackIndex % 3 == 0) {
            double reach = Math.min(DASH_RANGE, moved - chaseRange);
            if (chaseRange > 0d && reach >= DASH_RANGE - 0.12d) {
                Location tip = SeekVfx.dashDestination(landing, axis, chaseRange);
                if (tip != null) {
                    reach += landing.distance(tip);
                }
            }
            SeekVfx.thrust(from, axis, reach, true);
            hits = SeekVanishBladeMainWeapon.corridorHits(owner, from, axis, reach, DASH_LATERAL);
            knockback = DASH_KNOCKBACK + bonus;
        } else {
            double radius = SECTOR_RADIUS + chaseRange;
            hits = sectorHits(owner, landing, axis, radius);
            knockback = SeekVanishBladeMainWeapon.BASE_KNOCKBACK + bonus;
            beginSweep(landing, axis, radius, true, attackIndex);
        }
        //伤害包：普攻（武器口径）+ 爆炸
        for (Player victim : hits) {
            if (weapon != null) {
                weapon.applyBladeDamage(owner, victim, knockback);
            }
            if (vitals != null) {
                vitals.explosionDamage(victim, owner, AttackPower.explosion(owner, EXPLOSION_RATIO));
            }
        }
        SeekSounds.blade(landing, attackIndex, true, !hits.isEmpty());
        if (!hits.isEmpty()) {
            applyHitRewards(owner, hits);
            SeekExistAndVanishSkill.onAttackHit(svc());
        }
    }

    /** 扇形命中收集，基础半径 5 格，追击时按实际位移延伸。 */
    private java.util.List<Player> sectorHits(Player owner, Location from, Vector axis, double radius) {
        java.util.List<Player> hits = new java.util.ArrayList<>();
        if (from == null || from.getWorld() == null) {
            return hits;
        }
        for (Player candidate : from.getNearbyPlayers(radius + 1.0d, SeekVfx.CORRIDOR_VERTICAL + 1d)) {
            if (candidate == null || candidate.equals(owner) || !candidate.isOnline()
                    || candidate.isDead() || candidate.getHealth() <= 0d) {
                continue;
            }
            if (!FactionManager.isHostile(owner.getUniqueId(), candidate.getUniqueId())) {
                continue;
            }
            Location t = candidate.getLocation();
            if (Math.abs(t.getY() - from.getY()) <= SeekVfx.CORRIDOR_VERTICAL
                    && SeekVfx.insideSector(t.getX() - from.getX(), t.getZ() - from.getZ(),
                    axis.getX(), axis.getZ(), radius, SECTOR_HALF_ANGLE_DEG)
                    && owner.hasLineOfSight(candidate)) {
                hits.add(candidate);
            }
        }
        return hits;
    }

    /** 命中三件套：回特殊值（已损的 10%）+ 4 点吸收 4 秒 + 全体打「闪金」。 */
    private void applyHitRewards(Player owner, java.util.List<Player> hits) {
        if (sante != null) {
            sante.increase(restoreOfLost(sante.max(), sante.current()));
        }
        // 原版吸收 I 提供 4 点上限并负责到期。重复命中补满护盾，保留更高的已有吸收。
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.ABSORPTION, ABSORB_TICKS, 0, true, false);
            if (owner.hasPotionEffect(PotionEffectType.ABSORPTION)) {
                owner.setAbsorptionAmount(Math.max(owner.getAbsorptionAmount(), ABSORB_AMOUNT));
            }
        }
        for (Player victim : hits) {
            markVictim(victim);
        }
    }

    /**
     * **已扣除特殊值的 10%**（纯函数 ⇒ 离线可测）：{@code round((max − current) × 0.10)}，
     * 负值（current 超界时）按 0 兜底。
     */
    public static int restoreOfLost(int max, int current) {
        int lost = Math.max(0, max - current);
        return (int) Math.round(lost * SANTE_RESTORE_LOST_RATIO);
    }

    // ───────── 「闪金」账本与灵魂加成 ─────────

    /**
     * 给受害者挂「闪金」：到 {@code victim} 自己的 {@code VitalsComponent} 上注册一记监听，
     * {@value #MARK_TICKS} 刻内友方的非持续命中 ⇒ +1 真伤。
     */
    private void markVictim(Player victim) {
        if (victim == null || victim.isDead() || !victim.isOnline()) {
            return;
        }
        VitalsComponent hostVitals = vitalsOf(victim.getUniqueId());
        if (hostVitals == null) {
            return;     //受害者没有角色实例 ⇒ 监听挂不上（数字兜底路径里也没有加成的说法）
        }
        // 重复命中仅刷新时长，受害者换角色才需要更换监听。
        UUID id = victim.getUniqueId();
        int until = Bukkit.getCurrentTick() + MARK_TICKS;
        Mark previous = marks.get(id);
        if (previous != null && previous.host() == hostVitals) {
            marks.put(id, new Mark(hostVitals, previous.handle(), until, previous.lastBonusTick()));
            return;
        }
        unmark(id);
        VitalsComponent.HitListener handle = hostVitals.addHitListener(this, this::onMarkedHit);
        marks.put(id, new Mark(hostVitals, handle, until, new HashMap<>()));
    }

    /** 摘除一名受害者的监听并出账（不在账上则 no-op）。 */
    private void unmark(UUID victimId) {
        Mark mark = marks.remove(victimId);
        if (mark != null) {
            mark.host().removeHitListener(mark.handle());
        }
    }

    /** 全账清空（到期 / 停机）。 */
    private void removeMarks() {
        Iterator<Mark> it = marks.values().iterator();
        while (it.hasNext()) {
            Mark mark = it.next();
            mark.host().removeHitListener(mark.handle());
            it.remove();
        }
    }

    /**
     * **「闪金」命中回调**：友方的<b>非持续</b>伤害实例 ⇒ 由该友方额外结算 +1 真伤。
     *
     * <p>排除序（哪个先拦都一样，逐条申报）：持续跳伤（DoT 每跳，用户裁定排除）→
     * 空来源 / 自伤（系统惩罚等）→ 非友方（对寻我为敌的人打被标者，不给加成）→ 重入护栏。
     */
    private void onMarkedHit(VitalsComponent.Hit hit) {
        if (hit == null || settlingBonus || hit.sustained()) {
            return;
        }
        Player victim = hit.victim();
        Player source = hit.source();
        if (source == null || victim == null || source.equals(victim) || victim.isDead()) {
            return;
        }
        java.util.UUID owner = svc().self() == null ? null : svc().self().id();
        if (owner == null || FactionManager.isHostile(owner, source.getUniqueId())
                || !FactionManager.isHostile(owner, victim.getUniqueId())) {
            return;
        }
        // 一剑会依次广播物理、弹射物和爆炸命中。不同友方各算一次。
        Mark mark = marks.get(victim.getUniqueId());
        if (mark == null || !mark.claim(source.getUniqueId(), Bukkit.getCurrentTick())) {
            return;
        }
        //★ 加成以「出手的那名友方」为来源结算（击杀归属 / 数字方向都对）；
        //  结算发生在本被动自己的 VitalsComponent 原语上（原语只按参数走，实例只管广播路由）。
        if (vitals != null) {
            settlingBonus = true;
            try {
                if (source.getWorld() == victim.getWorld()) {
                    Vector towardSource = source.getLocation().toVector().subtract(victim.getLocation().toVector());
                    SeekVfx.markSpark(victim.getLocation(), SeekVfx.horizontalUnit(towardSource));
                    int now = Bukkit.getCurrentTick();
                    if (now >= nextMarkSoundTick) {
                        SeekSounds.mark(victim.getLocation());
                        nextMarkSoundTick = now + 4;
                    }
                }
                vitals.trueDamage(victim, source, AttackPower.baseOnlyTrue(SOUL_BONUS_RATIO));
            } finally {
                settlingBonus = false;
            }
        }
    }

    // ───────── 每 tick ─────────

    /** 清理闪金监听、推进剑弧和刷新充能提示。 */
    @Override
    public void update() {
        int now = Bukkit.getCurrentTick();
        if (motion.active()) {
            motion.update(svc().self().player());
        }
        //① 闪金到期（受害者实例没了 ⇒ 账本随实例一起消亡，直接出账即可）
        Iterator<Map.Entry<UUID, Mark>> it = marks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Mark> entry = it.next();
            if (now >= entry.getValue().untilTick() || Bukkit.getPlayer(entry.getKey()) == null) {
                entry.getValue().host().removeHitListener(entry.getValue().handle());
                it.remove();
            }
        }
        advanceSweep();
        if (charge) {
            Player owner = svc().self().player();
            if (owner != null && owner.isOnline() && now % 5 == 0) {
                hintPhase += Math.PI * 2d / 12d;
                SeekVfx.chargeHint(owner.getWorld(), owner.getLocation().clone().add(0d, 0.1d, 0d), hintPhase);
            }
        }
    }

    // ───────── 内部 ─────────

    /** 跨实例取某玩家的 {@code VitalsComponent}（{@code SanTEComponent#of} 同款手法）。 */
    private static VitalsComponent vitalsOf(UUID target) {
        if (target == null) {
            return null;
        }
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) {
            return null;
        }
        RoleInstance instance = plugin.roleInstanceOf(target);
        if (instance == null) {
            return null;
        }
        RoleComponent component = instance.componentRegistry().getById(VitalsComponent.ID);
        return component instanceof VitalsComponent vitals ? vitals : null;
    }
}
