package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.DamageKind;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.damagenumber.DamageNumberRender;
import com.shadowHunterRolesPlugin.roleComponent.builtin.damagenumber.DamageNumberStyle;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * **伤害数字**（全角色内建）：被打时在**受击方靠近攻击源的一侧**飘一条数字（单条），恢复时绕身体飘一条。
 *
 * <h2>数据从哪来（三条订阅，全部走框架的 consumer 名单）</h2>
 * <ol>
 *   <li>{@code vitals.addHitListener} —— 带类型 + 实际扣血量（伤害原语结算后广播，**投递到受击方**）；</li>
 *   <li>{@code vitals.addHealedListener} —— 实际治疗量（{@code heal()} 与平台回血两条路都覆盖）；</li>
 *   <li>{@code sante.addExternalDrainListener} —— 被别人抽走的特殊值（自己花的不算）。</li>
 * </ol>
 *
 * <h2>聚合（需求：4 刻内、同一受击者、同一类型只出一条）</h2>
 * 同一受击者 4 刻内的同类型伤害**累加**成一条：首击立刻出字，后续命中**原地涨字**；
 * 超过 4 刻没有新命中才进入正常停留/淡出。
 * 例：音澜 6 发连续命中 ⇒ 只出一条逐渐上升的 {@code ➷48}。
 * <p>不同受击者不合并：本组件每个玩家一份，桶只在本实例内。
 *
 * <h2>渲染：独立渲染体，不吃工具箱上限</h2>
 * 每条数字 = **1 个 {@link org.bukkit.entity.TextDisplay}**（{@link DamageNumberRender}），
 * 不复用 {@code TextUtil} 的逐字实体、不吃 {@code Pool.MAX_SEGMENTS=5} / {@code MAX_CHARS=24}，
 * 动画完全自管：**2 刻弹出（0.5→1.18 倍过冲）、2 刻回弹、6 刻停留、3 刻放大淡出**，
 * 整条 15 刻 ≈ 0.75 秒（旧版走工具箱是 1.1~1.3 秒且逐字排队，观感拖沓）。
 *
 * <h2>几何（受击方周身 · 靠近攻击源一侧 · 单条）</h2>
 * 落点 = 受击方胸口偏上（脚上 {@value #SIDE_HEIGHT}）+ 朝「受害者 → 伤害源」方向的水平偏移
 * {@value #SIDE_OFFSET_MIN}~{@value #SIDE_OFFSET_MAX} 格（随攻击距离缩放）+ 左右 ±{@value #LATERAL_MIN}~{@value #LATERAL_MAX} 随机
 * ⇒ 字离开身体表面、落在**靠近攻击源那一侧**，一个伤害只出 1 条。
 * <p>同刻存在多种伤害类型时，第 2 条起按 {@value #STACK_SPACING} 格向下错开、奇偶行左右微错
 * ⇒ 类型之间有明显间隔，不会叠成一坨。
 * <p>为什么必须离开身体：文本放在躯体中心会被**护甲渲染层**挡住（展示实体没有提高渲染层的
 * 公开能力，{@code seeThrough} 只对**方块**生效）⇒ 必须放到身体外沿之外。
 * 文本 {@code Billboard.CENTER}，永远面向观察者。
 */
public class DamageNumberComponent extends PassiveSkill {

    public static final String ID = "damageNumber";

    // ───────── 字号 / 时长 ─────────

    /**
     * 伤害数字的基准字号（{@code 0.85 × 1.5}）。
     * <p>需求原话「基础字体大小放大到 1.5 倍」；2026-11-14 用户要求**加大回原样**（撤销上一轮 −10%）。
     */
    private static final float BASE_SCALE = 1.28f;

    /** 伤害数字的可读停留刻数（首尾合计 {@code 1+2+1+2+6+3 = 15} 刻 = 0.75 秒一条）。 */
    private static final int DAMAGE_HOLD_TICKS = 6;

    /** 同类型伤害累计窗口（刻）：**4 刻内同一玩家的同类型伤害**合并为一条，并原地涨字。 */
    private static final int AGGREGATE_WINDOW_TICKS = 4;
    /** 累计期间渲染体的超长 hold（窗口结束后 {@code release()} 恢复常规收尾）。 */
    private static final int ACCUMULATE_HOLD_TICKS = 100_000;
    /** 受击者离开当前累计文本的刷新阈值（格）：超过它就重新生成一条新文本。 */
    private static final double FOLLOW_REFRESH_DISTANCE = 2.0d;

    // ───────── 恢复类：同款「跳出」但留久一点 ─────────

    /** 恢复类字号（原 0.83 → 1.05 → 1.35，需求：再改大一点；基准 1.28 × 1.35）。 */
    private static final float RECOVERY_SCALE = 1.35f;

    /** 恢复类停留刻数（恢复不紧急，多给 0.15 秒读）。 */
    private static final int RECOVERY_HOLD_TICKS = 10;

    /** 恢复类的环绕半径下限/上限（格）—— 必须 > 角色半径，保证「不在身上」。 */
    private static final double RECOVERY_RADIUS_MIN = 0.70d;
    private static final double RECOVERY_RADIUS_MAX = 1.05d;

    /** 恢复类的落点高度范围（格，相对脚底）—— 环绕身体一圈，不只是脑袋前方。 */
    private static final double RECOVERY_HEIGHT_MIN = 1.20d;
    private static final double RECOVERY_HEIGHT_MAX = 2.00d;

    // ───────── 并发上限（独立于工具箱：一条只花 1 个实体）─────────

    /** 单个玩家同时最多几条（混战里同刻多段伤害互不打架）。 */
    private static final int MAX_LINES = 6;
    /** 全服同时最多几条。 */
    private static final int MAX_GLOBAL = 48;

    /**
     * 数字沿「受害者 → 伤害源」方向离身体的距离（格）：
     * **8 格及以上 = 1.0 格；4 格 = 0.4 格；贴身 = 0.2 格**（用户 2026-11-14 第三轮调整）。
     * <p>原因：保持敌我画面干净，同时始终落在护甲渲染层之外。
     */
    private static final double SIDE_OFFSET_MAX = 1.00d;
    private static final double SIDE_OFFSET_MIN = 0.20d;
    /** 近距锚点：4 格时离身 0.4 格；8 格时 1.0 格（两段线性，保证"越近越近"且保留远距上限）。 */
    private static final double SIDE_NEAR_DISTANCE = 4.0d;
    private static final double SIDE_NEAR_OFFSET = 0.40d;
    /** 距离缩放的满额距离（格）：≥ 这个距离一律按 1.0 格。 */
    private static final double SIDE_SCALE_DISTANCE = 8.0d;
    /** 数字高度基准（格，相对脚底）：胸口偏上；随机高度**只向下** ⇒「上最多与受击者平齐」。 */
    private static final double SIDE_HEIGHT = 1.15d;
    /** 同刻**不同伤害类型**之间的纵向间隔（格，向下错开）—— 一条比一条低，避免叠成一坨。 */
    private static final double STACK_SPACING = 0.22d;
    /** 同刻多条的横向错位（格）：奇偶行左右微错，进一步区分。 */
    private static final double STACK_SWAY = 0.18d;
    /** 左右随机距离下限/上限（格，正负随机）—— 用户：±0.8~1.3 再靠近 0.1 ⇒ ±0.7~1.2 格。 */
    private static final double LATERAL_MIN = 0.70d;
    private static final double LATERAL_MAX = 1.20d;
    /** 向下随机幅度（格）—— 「上最多与受击者平齐」，因此只向下随机。 */
    private static final double RANDOM_DOWN = 0.40d;
    /** 恢复类同刻多条（生命 / 特殊值）的纵向错位间隔（格）。 */
    private static final double RECOVERY_STACK_SPACING = 0.30d;
    /**
     * 恢复类的最小显示量：**插件自己**的 1 点/秒自然恢复不飘字（否则脱战期间每秒刷一条）。
     * <p>原版 {@link VitalsComponent.Healed#platform()} = true 的通道（自然恢复 / 再生药水 /
     * 金苹果等）**不受此限**（用户 2026-11-14 需求：检测原版生命恢复并出跳字）。
     */
    private static final int MIN_RECOVERY_DISPLAY = 2;

    /** 全服活体（主线程访问；只用于"全局并发上限"，不参与渲染）。 */
    private static final Deque<DamageNumberRender> GLOBAL_LINES = new ArrayDeque<>();

    /** 本玩家身上的活体。 */
    private final List<DamageNumberRender> lines = new ArrayList<>();
    /** 本 tick 的聚合桶（key = 伤害源 UUID + 类型）。 */
    private final Map<String, Bucket> pending = new LinkedHashMap<>();
    /** 恢复类落点的随机抖动（自持随机源 ⇒ 不与全局 {@code Math.random()} 抢，也便于复现）。 */
    private final java.util.Random random = new java.util.Random();

    /** 恢复类同刻排槽：同一 tick 内生命恢复与特殊值恢复各占一条，错位显示。 */
    private int recoveryTick = Integer.MIN_VALUE;
    private int recoverySlot;

    private VitalsComponent vitals;
    private SanTEComponent sante;

    private VitalsComponent.HitListener hitEntry;
    private VitalsComponent.HealedListener healedEntry;
    private SanTEComponent.DrainListener drainEntry;
    /** 特殊值**自身**变化（用来出 `◈` 恢复；{@code increase()} 与被人抽走都走这条）。 */
    private SanTEComponent.Listener santeChangeEntry;

    public DamageNumberComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符。 */
    public static final class Specification extends PassiveSkill.Specification<DamageNumberComponent> {

        public Specification() {
            super(Component.text("伤害数字"),
                    List.of(Component.text("被打时在伤害源连线方向飘出伤害数字（按类型区分颜色与前缀）"),
                            Component.text("破甲 ☄ / 暴击 ✖ / 减伤 〼；低于 2 点一律灰"),
                            Component.text("生命 ✚ / 特殊值 ◈ 恢复显示在身体周围（离体、更醒目）"),
                            Component.text("独立渲染：每条 1 个实体、0.7 秒快弹快散，不吃工具箱上限")));
            requires(VitalsComponent.class).requires(SanTEComponent.class);
        }

        @Override
        public DamageNumberComponent create(String id, ComponentServicesPort services) {
            return new DamageNumberComponent(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        sante = getComponent(SanTEComponent.class);
        if (vitals != null) {
            hitEntry = vitals.addHitListener(this, this::onHit);
            healedEntry = vitals.addHealedListener(this,
                    event -> onHealed(event.amount(), event.platform()));
        }
        if (sante != null) {
            drainEntry = sante.addExternalDrainListener(this, event -> onSanteDrain(event.amount()));
            santeChangeEntry = sante.addListener(this, this::onSanteChange);
        }
    }

    @Override
    public void stop() {
        //★ 2026-11-14：角色实例被清（典型 = 死亡）时，让仍在累计的数字正常收尾，
        //  不随组件一起消失（用户实测反馈：致死一击的数字会消失）。
        finishActiveBuckets();
        if (vitals != null) {
            if (hitEntry != null) {
                vitals.removeHitListener(hitEntry);
            }
            if (healedEntry != null) {
                vitals.removeHealedListener(healedEntry);
            }
        }
        if (sante != null) {
            if (drainEntry != null) {
                sante.removeExternalDrainListener(drainEntry);
            }
            if (santeChangeEntry != null) {
                sante.removeListener(santeChangeEntry);
            }
        }
        hitEntry = null;
        healedEntry = null;
        drainEntry = null;
        santeChangeEntry = null;
        for (DamageNumberRender render : List.copyOf(lines)) {
            render.remove();
        }
        lines.clear();
        pending.clear();
        vitals = null;
        sante = null;
    }

    @Override
    public void update() {
        tickBuckets();
        followAggregatedTexts();
        tickLines();
    }

    // ───────── 三个入口 ─────────

    /**
     * 受到伤害：**同刻 / 4 刻内的同类型**伤害先进入累计桶；桶一创建就立刻生成一条数字，
     * 后续命中原地涨字（用户 2026-11-14 需求："4 刻内累加，文本快速逐渐上升"）。
     *
     * <p>★ 不同敌人不合并：本组件是**每个受击者各一份**，桶只在本实例内，天然按个人聚合。
     */
    private void onHit(VitalsComponent.Hit hit) {
        if (hit == null || hit.dealt() <= 0d) {
            return;
        }
        Player victim = hit.victim() != null ? hit.victim() : self();
        if (victim == null || !victim.isOnline()) {
            return;
        }
        if (hit.lethal()) {
            spawnLethal(victim, hit);
            return;
        }
        int now = Bukkit.getCurrentTick();
        String key = hit.kind().name();
        Bucket bucket = pending.get(key);
        // 超过 4 刻没再命中 ⇒ 旧桶收尾，新开一条
        if (bucket != null && now - bucket.lastHitTick > AGGREGATE_WINDOW_TICKS) {
            finalizeBucket(bucket);
            pending.remove(key);
            bucket = null;
        }
        if (bucket == null) {
            bucket = new Bucket(victim, hit.source(), hit.kind(), now);
            pending.put(key, bucket);
            bucket.lastHitTick = now;
            bucket.dealt = hit.dealt();
            bucket.intended = hit.intended();
            startBucketRender(bucket);
            return;
        }
        // 多个来源同类型合并时，落点始终朝「最近的伤害源」
        if (bucket.source == null || distanceSquared(hit.source(), victim)
                < distanceSquared(bucket.source, victim)) {
            bucket.source = hit.source();
        }
        bucket.dealt += hit.dealt();
        bucket.intended += hit.intended();
        bucket.lastHitTick = now;
        refreshBucketRender(bucket);
    }

    /** 受害者到某伤害源的平方距离（无源 ⇒ 无穷大，让有源者优先）。 */
    private static double distanceSquared(Player source, Player victim) {
        if (source == null || victim == null || source.getWorld() != victim.getWorld()) {
            return Double.MAX_VALUE;
        }
        Location a = source.getLocation();
        Location b = victim.getLocation();
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    /**
     * **致死一击**：死亡会清掉角色实例（本组件 stop 时会把普通数字一起移除） ⇒ 致死伤害必须
     * **立刻**在死亡原地生成**独立渲染体**，并由独立调度任务推进/回收（不吃组件生命周期）。
     * <p>同时合并同刻同类型的待结算伤害（保证"同一刻同一伤害"只出一条），
     * 并在死亡点上方 1.5 格生成白色加粗大号 {@code ☠}。
     */
    private void spawnLethal(Player victim, VitalsComponent.Hit hit) {
        Player source = hit.source() != null && hit.source().isOnline() ? hit.source() : null;
        Location death = victim.getLocation().clone();
        AttackPower.Kind kind = toPowerKind(hit.kind());
        // 吸收同刻同类型的 pending 桶（同一刻同一伤害合并为一条）
        Bucket pendingSame = pending.remove(hit.kind().name());
        double dealt = hit.dealt() + (pendingSame == null ? 0d : pendingSame.dealt);
        if (pendingSame != null && pendingSame.render != null) {
            // 已经在涨字的那条直接收掉，改用死亡原地的独立文本（避免两条重复）
            pendingSame.render.remove();
        }
        int value = DamageNumberStyle.displayAmount(kind, dealt);
        if (value <= 0) {
            return;
        }
        double incoming = AttackModifiers.incomingFinalRatio(victim.getUniqueId(), kind);
        AttackPower.Settlement settlement = source == null
                ? null : AttackPower.lastSettlement(source.getUniqueId());
        double dynamic = settlement == null ? 1d : settlement.dynamicMultiplier();
        double attackerFinalRatio = settlement == null ? 0d : settlement.finalRatio();
        DamageNumberStyle.Spec spec = DamageNumberStyle.damage(kind, value, incoming, dynamic,
                attackerFinalRatio, resistanceLevel(victim), true);
        // ① 致死伤害字：留在死亡原地（独立渲染，不随实体死亡消失）
        spawnStandalone(damageAnchorAt(death, source, 0), spec,
                BASE_SCALE * spec.scale() * valueScale(value), DAMAGE_HOLD_TICKS);
        // ② 死亡标记：死亡位置上方 1.5 格，白色加粗大号 ☠，同样的时间线格式
        DamageNumberStyle.Spec skull = new DamageNumberStyle.Spec("☠", 0xFFFFFF, true, 2.0f);
        spawnStandalone(death.clone().add(0d, 1.5d, 0d), skull,
                BASE_SCALE * 2.0f, DAMAGE_HOLD_TICKS);
    }

    /**
     * 受到治疗：显示在自己身边（与治疗者无关）。
     *
     * @param platform {@code true} = 原版 {@code EntityRegainHealthEvent}（自然恢复 / 再生药水 /
     *                 金苹果等）；这类**单次 1 点也显示**（用户需求：检测原版生命恢复），
     *                 插件自己的 1 点回复仍然过滤，避免脱战每秒刷屏。
     */
    private void onHealed(double amount, boolean platform) {
        Player victim = self();
        if (victim == null) {
            return;
        }
        int value = (int) Math.round(Math.max(0d, amount));
        if (value < MIN_RECOVERY_DISPLAY && !platform) {
            return;
        }
        if (value <= 0) {
            return;
        }
        spawnRecovery(victim, DamageNumberStyle.heal(value));
    }

    /** 特殊值被外部抽走：按 `☣` 显示（自己花的不走这条）。 */
    private void onSanteDrain(int amount) {
        Player victim = self();
        if (victim == null || amount <= 0) {
            return;
        }
        Player source = lastDamager(victim);
        DamageNumberStyle.Spec spec = DamageNumberStyle.damage(AttackPower.Kind.SPECIAL, amount,
                1d, 1d, 0d, resistanceLevel(victim), false);
        // 特殊值伤害单独占一个槽位（slot 1），与同刻物理/爆炸等类型拉开间隔
        spawnNumber(victim, source, spec, damageAnchor(victim, source, 1), valueScale(amount));
    }

    /** 特殊值回升（技能/道具回复）：`◈N`，单次 1 点的自然恢复不飘。 */
    private void onSanteChange(SanTEComponent.Change change) {
        if (change == null) {
            return;
        }
        int delta = change.current() - change.previous();
        if (delta < MIN_RECOVERY_DISPLAY) {
            return;
        }
        Player victim = self();
        if (victim == null) {
            return;
        }
        spawnRecovery(victim, DamageNumberStyle.santeGain(delta));
    }

    private Player lastDamager(Player victim) {
        try {
            return victim.getKiller();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    // ───────── 聚合（4 刻窗口 + 原地涨字） ─────────

    /** 每刻收尾超过累计窗口的桶（数字已经在首击时生成，这里只让渲染体进入正常停留/淡出）。 */
    private void tickBuckets() {
        if (pending.isEmpty()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        List<String> finished = new ArrayList<>();
        for (Map.Entry<String, Bucket> entry : pending.entrySet()) {
            Bucket bucket = entry.getValue();
            if (now - bucket.lastHitTick <= AGGREGATE_WINDOW_TICKS) {
                continue;
            }
            finalizeBucket(bucket);
            finished.add(entry.getKey());
        }
        for (String key : finished) {
            pending.remove(key);
        }
    }

    /** 桶第一次出现：立刻生成一条数字（长 hold），后续命中原地涨字。 */
    private void startBucketRender(Bucket bucket) {
        Player victim = bucket.victim;
        if (victim == null || !victim.isOnline()) {
            return;
        }
        Player source = bucket.source != null && bucket.source.isOnline() ? bucket.source : null;
        DamageNumberStyle.Spec spec = specFor(bucket, source);
        if (spec == null) {
            return;
        }
        int value = DamageNumberStyle.displayAmount(toPowerKind(bucket.kind), bucket.dealt);
        int slot = bucket.kind == null ? 0 : bucket.kind.ordinal();
        Location anchor = damageAnchor(victim, source, slot);
        DamageNumberRender render = DamageNumberRender.spawn(
                anchor, spec.text(), spec.rgb(), spec.bold(),
                BASE_SCALE * spec.scale() * valueScale(value), ACCUMULATE_HOLD_TICKS);
        if (render == null) {
            return;
        }
        bucket.render = render;
        bucket.anchor = anchor;
        bucket.followOrigin = victim.getLocation().clone();
        playStandalone(render);
    }

    /**
     * **连续攻击累计文本的跟随刷新**（用户 2026-11-14 需求）：
     * 受击角色离开当前累计文本超过 **2 格** ⇒ 原文本停止改变（release 后按正常节奏淡出），
     * 在角色当前位置**重新生成一条新的累计文本**（带当前累计值，继续吃后续命中）。
     *
     * <p>只处理仍处于 4 刻累计窗口内的桶；已收尾的文本不跟随（它会很快淡出）。
     */
    private void followAggregatedTexts() {
        if (pending.isEmpty()) {
            return;
        }
        for (Bucket bucket : List.copyOf(pending.values())) {
            if (bucket.followOrigin == null || bucket.render == null || !bucket.render.isAlive()) {
                continue;
            }
            Player victim = bucket.victim;
            if (victim == null || !victim.isOnline() || victim.isDead()) {
                continue;
            }
            Location current = victim.getLocation();
            // 跨世界传送：视为"已离开文本"（不同世界的 Location#distanceSquared 会抛异常）
            if (current.getWorld() != bucket.followOrigin.getWorld()) {
                refreshBucketAt(bucket, current);
                continue;
            }
            // 以"生成新文本时角色的位置"为基准：角色位移 >2 格 ⇒ 已离开原地那一条累计文本
            if (current.distanceSquared(bucket.followOrigin)
                    <= FOLLOW_REFRESH_DISTANCE * FOLLOW_REFRESH_DISTANCE) {
                continue;
            }
            refreshBucketAt(bucket, current);
        }
    }

    /** 角色跑出 2 格：冻结旧文本（数值不再改写），在当前位置重新生成一条新累计文本。 */
    private void refreshBucketAt(Bucket bucket, Location current) {
        Player victim = bucket.victim;
        Player source = bucket.source != null && bucket.source.isOnline() ? bucket.source : null;
        DamageNumberStyle.Spec spec = specFor(bucket, source);
        if (victim == null || spec == null) {
            return;
        }
        int value = DamageNumberStyle.displayAmount(toPowerKind(bucket.kind), bucket.dealt);
        int slot = bucket.kind == null ? 0 : bucket.kind.ordinal();
        Location next = damageAnchorAt(current, source, slot);
        DamageNumberRender nextRender = DamageNumberRender.spawn(
                next, spec.text(), spec.rgb(), spec.bold(),
                BASE_SCALE * spec.scale() * valueScale(value), ACCUMULATE_HOLD_TICKS);
        if (nextRender == null) {
            return;
        }
        DamageNumberRender old = bucket.render;
        if (old != null) {
            // 旧文本：停止接收累计更新，按正常停留/淡出收尾（"原生成文本停止改变"）
            old.release(DAMAGE_HOLD_TICKS);
        }
        bucket.render = nextRender;
        bucket.anchor = next;
        bucket.followOrigin = current.clone();
        playStandalone(nextRender);
    }

    /** 桶收到新命中：用累计后的数值**原地改字**（用户：4 刻内累加的伤害文本逐渐上升）。 */
    private void refreshBucketRender(Bucket bucket) {
        if (bucket.render == null) {
            startBucketRender(bucket);
            return;
        }
        Player source = bucket.source != null && bucket.source.isOnline() ? bucket.source : null;
        DamageNumberStyle.Spec spec = specFor(bucket, source);
        if (spec == null) {
            return;
        }
        bucket.render.updateText(spec.text(), spec.rgb(), spec.bold());
    }

    /** 结束一个累计桶：让渲染体从"长 hold"切回正常收尾（停留 6 刻后淡出）。 */
    private void finalizeBucket(Bucket bucket) {
        if (bucket.render != null) {
            bucket.render.release(DAMAGE_HOLD_TICKS);
            bucket.render = null;
        }
    }

    /**
     * 组件 stop 前的兜底：让所有仍在累计的桶正常收尾。累计渲染体本身由独立调度任务推进，
     * 不随组件生命周期销毁 ⇒ 致死前一击 / 死亡同刻的其他伤害不会消失。
     */
    private void finishActiveBuckets() {
        for (Bucket bucket : pending.values()) {
            finalizeBucket(bucket);
        }
        pending.clear();
    }

    /** 把桶算成样式（累计涨字 / 致死独立文本共用）。 */
    private DamageNumberStyle.Spec specFor(Bucket bucket, Player source) {
        Player victim = bucket.victim;
        if (victim == null) {
            return null;
        }
        AttackPower.Kind kind = toPowerKind(bucket.kind);
        int value = DamageNumberStyle.displayAmount(kind, bucket.dealt);
        if (value <= 0) {
            return null;
        }
        double incoming = AttackModifiers.incomingFinalRatio(victim.getUniqueId(), kind);
        AttackPower.Settlement settlement = source == null
                ? null : AttackPower.lastSettlement(source.getUniqueId());
        //★ 2026-11-14：只认**同伤害类型**的结算快照 —— 否则爆炸/真伤会借用刚打完的物理暴击快照，
        //  表现出别的类型的 ✖/放大效果（用户："爆炸伤害显示效果要和其他类型一致"）。
        if (settlement != null && settlement.kind() != kind) {
            settlement = null;
        }
        double dynamic = settlement == null ? 1d : settlement.dynamicMultiplier();
        double attackerFinalRatio = settlement == null ? 0d : settlement.finalRatio();
        return DamageNumberStyle.damage(kind, value, incoming, dynamic,
                attackerFinalRatio, resistanceLevel(victim), bucket.lethal);
    }

    /** 生成一条**独立于组件生命周期**的数字，并用独立调度任务推进动画 / 回收。 */
    private static void spawnStandalone(Location anchor, DamageNumberStyle.Spec spec,
                                        float scale, int holdTicks) {
        if (anchor == null || spec == null) {
            return;
        }
        DamageNumberRender render = DamageNumberRender.spawn(anchor, spec.text(), spec.rgb(),
                spec.bold(), scale, holdTicks);
        playStandalone(render);
    }

    /**
     * **无角色受击者的兜底显示**（2026-11-14 用户需求）：
     * 非选取阵营 / 没有角色实例的玩家没有 {@code DamageNumberComponent}，但原版弹射物
     * （Lethe 箭矢等）与震颤爆炸的伤害仍要显示数字。
     *
     * <p>与组件内路径的差别：这里不聚合、不跟随/刷新，只生成一条独立的单次数字
     * （外加致死时的 ☠）；有角色的受击者仍走各自组件的累计/跟随逻辑。
     */
    public static void showExternalHit(Player victim, Player source, DamageKind kind,
                                       double dealt, boolean lethal) {
        if (victim == null || kind == null || dealt <= 0d) {
            return;
        }
        AttackPower.Kind powerKind = toPowerKind(kind);
        int value = DamageNumberStyle.displayAmount(powerKind, dealt);
        if (value <= 0) {
            return;
        }
        Player attacker = source != null && source.isOnline() ? source : null;
        double incoming = AttackModifiers.incomingFinalRatio(victim.getUniqueId(), powerKind);
        AttackPower.Settlement settlement = attacker == null
                ? null : AttackPower.lastSettlement(attacker.getUniqueId());
        if (settlement != null && settlement.kind() != powerKind) {
            settlement = null;
        }
        double dynamic = settlement == null ? 1d : settlement.dynamicMultiplier();
        double attackerFinalRatio = settlement == null ? 0d : settlement.finalRatio();
        DamageNumberStyle.Spec spec = DamageNumberStyle.damage(powerKind, value, incoming,
                dynamic, attackerFinalRatio, resistanceLevel(victim), lethal);
        spawnStandalone(externalAnchor(victim, attacker), spec,
                BASE_SCALE * spec.scale() * valueScale(value), DAMAGE_HOLD_TICKS);
        if (lethal) {
            DamageNumberStyle.Spec skull = new DamageNumberStyle.Spec("☠", 0xFFFFFF, true, 2.0f);
            spawnStandalone(victim.getLocation().clone().add(0d, 1.5d, 0d), skull,
                    BASE_SCALE * skull.scale(), DAMAGE_HOLD_TICKS);
        }
    }

    /** 无组件兜底数字的落点：胸口 + 朝来源方向 + 左右/向下随机（与组件同一手感）。 */
    private static Location externalAnchor(Player victim, Player source) {
        Location base = victim.getLocation().clone();
        Vector toward = towardSource(base, source);
        Vector offset = toward.clone().multiply(sideDistance(attackerDistance(base, source)));
        Vector side = new Vector(-toward.getZ(), 0d, toward.getX());
        double lateral = LATERAL_MIN + ThreadLocalRandom.current().nextDouble()
                * (LATERAL_MAX - LATERAL_MIN);
        offset.add(side.multiply(ThreadLocalRandom.current().nextBoolean() ? lateral : -lateral));
        offset.add(new Vector(0d, -ThreadLocalRandom.current().nextDouble() * RANDOM_DOWN, 0d));
        Location at = base.add(0d, SIDE_HEIGHT, 0d).add(offset);
        if (at.getY() < base.getY() + 0.45d) {
            at.setY(base.getY() + 0.45d);
        }
        return at;
    }

    /** 让一个已有的渲染体由独立调度任务推进（累计涨字 / 致死文本共用）。 */
    private static void playStandalone(DamageNumberRender render) {
        if (render == null) {
            return;
        }
        try {
            ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
            if (plugin == null) {
                render.remove();
                return;
            }
            new org.bukkit.scheduler.BukkitRunnable() {
                @Override
                public void run() {
                    if (!render.advance()) {
                        cancel();
                    }
                }
            }.runTaskTimer(plugin, 1L, 1L);
        } catch (RuntimeException ignored) {
            render.remove();
        }
    }

    /**
     * **数值 → 字体大小**（用户需求）：10 点 = 现在大小，1 点 ≈ 现在的一半；
     * 0.55（1 点）→ 1.00（10 点及以上封顶）。纯函数，可离线单测。
     */
    static float valueScale(int value) {
        double ratio = Math.min(10d, Math.max(0d, value)) / 10d;
        return (float) (0.50d + 0.50d * ratio);
    }

    /**
     * 伤害类：**一个伤害只出 1 条**（不再左右各一份）。
     *
     * <p>落点在受击方**靠近攻击源那一侧**（见 {@link #damageAnchor}），
     * 同刻不同伤害类型由 {@code slot} 拉开间隔；{@code valueScale} 按伤害数值缩放字号。
     */
    private void spawnNumber(Player victim, Player source, DamageNumberStyle.Spec spec,
                             Location anchor, float valueScale) {
        if (spec == null || anchor == null) {
            return;
        }
        DamageNumberRender render = DamageNumberRender.spawn(List.of(anchor), spec.text(), spec.rgb(),
                spec.bold(), BASE_SCALE * spec.scale() * valueScale, DAMAGE_HOLD_TICKS);
        if (render == null) {
            return;
        }
        lines.add(render);
        GLOBAL_LINES.addLast(render);
        enforceCaps();
    }

    /**
     * **恢复类专用**：同款"跳出"观感，但落点绕身体一圈、范围更大也更醒目。
     *
     * <p>恢复与伤害的差别：伤害要"指得出是谁打的"⇒ 贴着连线轴；恢复只与自己有关 ⇒
     * 环绕身体 {@value #RECOVERY_RADIUS_MIN}~{@value #RECOVERY_RADIUS_MAX} 格，
     * 既不在角色身上，也比旧版更显眼（字号 {@value #RECOVERY_SCALE}）。
     */
    private void spawnRecovery(Player victim, DamageNumberStyle.Spec spec) {
        if (victim == null || spec == null) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now == recoveryTick) {
            recoverySlot++;
        } else {
            recoveryTick = now;
            recoverySlot = 0;
        }
        DamageNumberRender render = DamageNumberRender.spawn(
                recoveryAnchor(victim, recoverySlot), spec.text(),
                spec.rgb(), spec.bold(), RECOVERY_SCALE * spec.scale(), RECOVERY_HOLD_TICKS);
        if (render == null) {
            return;
        }
        lines.add(render);
        GLOBAL_LINES.addLast(render);
        enforceCaps();
    }

    /** 容量：本玩家 ≤ {@value #MAX_LINES}、全服 ≤ {@value #MAX_GLOBAL}，超出丢**最旧**。 */
    private void enforceCaps() {
        while (lines.size() > MAX_LINES) {
            retire(lines.get(0));
        }
        while (GLOBAL_LINES.size() > MAX_GLOBAL) {
            DamageNumberRender oldest = GLOBAL_LINES.pollFirst();
            if (oldest != null) {
                oldest.remove();
                lines.remove(oldest);
            }
        }
    }

    private void tickLines() {
        if (lines.isEmpty()) {
            return;
        }
        for (DamageNumberRender render : List.copyOf(lines)) {
            if (!render.advance()) {
                retire(render);
            }
        }
    }

    private void retire(DamageNumberRender render) {
        render.remove();
        lines.remove(render);
        GLOBAL_LINES.remove(render);
    }

    // ───────── 几何 ─────────

    /**
     * **一个伤害数字的落点**：胸口高度 + 朝**伤害源方向**「贴身 0.2 / 4 格 0.4 / ≥8 格 1.0」
     * + 左右 ±0.7~1.2 随机 + 向下随机 + 同刻槽位错开。
     *
     * <h2>口径（2026-11-14 第七轮：保持敌我画面干净 + 不被护甲渲染层覆盖）</h2>
     * <ul>
     *   <li><b>同刻同类型只出 1 条</b>；</li>
     *   <li>朝伤害源方向的距离随**攻击距离**变化：贴身 0.2、4 格 0.4、≥8 格 1.0；</li>
     *   <li><b>左右随机 ±0.7~1.2 格</b>（正负随机，幅度在区间内），保证离身体足够远、不被护甲层覆盖；</li>
     *   <li><b>向下随机</b>；高度基准 = 胸口（{@value #SIDE_HEIGHT}）⇒「上最多与受击者平齐」；</li>
     *   <li>同刻第 {@code slot} 条向下错开 {@value #STACK_SPACING}×slot + 左右交替错位
     *       ⇒ 不同伤害类型的跳字之间有明确间隔。</li>
     * </ul>
     */
    Location damageAnchor(Player victim, Player source, int slot) {
        return damageAnchorAt(victim.getLocation(), source, slot);
    }

    /** 落点计算的世界位置版本（致死一击用**死亡原地**而不是可能已刷新的实体位置）。 */
    Location damageAnchorAt(Location victimBase, Player source, int slot) {
        Location chest = victimBase.clone().add(0d, SIDE_HEIGHT, 0d);
        Vector toward = towardSource(victimBase, source);
        Vector offset = damageOffset(toward, slot, attackerDistance(victimBase, source));
        // 左右随机：±0.7~1.2 格（幅度随机、方向随机）
        Vector side = new Vector(-toward.getZ(), 0d, toward.getX());
        double lateral = LATERAL_MIN + random.nextDouble() * (LATERAL_MAX - LATERAL_MIN);
        offset.add(side.multiply(random.nextBoolean() ? lateral : -lateral));
        // 向下随机：最高不超过胸口高度（用户：上最多和受击者平齐）
        offset.add(new Vector(0d, -random.nextDouble() * RANDOM_DOWN, 0d));
        Location anchor = chest.add(offset);
        // 兜底：别低于脚踝（避免数字钻到地面下）
        double floor = victimBase.getY() + 0.45d;
        if (anchor.getY() < floor) {
            anchor.setY(floor);
        }
        return anchor;
    }

    /** 攻击者到受击者的水平距离（格）；无源 / 异世界 ⇒ 按最大距离 8 处理。 */
    static double attackerDistance(Player victim, Player source) {
        return attackerDistance(victim.getLocation(), source);
    }

    private static double attackerDistance(Location victimBase, Player source) {
        if (source == null || !source.isOnline() || source.getWorld() != victimBase.getWorld()) {
            return SIDE_SCALE_DISTANCE;
        }
        Location a = source.getLocation();
        double dx = victimBase.getX() - a.getX();
        double dz = victimBase.getZ() - a.getZ();
        return Math.hypot(dx, dz);
    }

    /**
     * **纯函数**：攻击距离 → 朝伤害源方向的离身距离。
     * <p>两段线性：0 格 ⇒ {@value #SIDE_OFFSET_MIN}；4 格 ⇒ {@value #SIDE_NEAR_OFFSET}；
     * ≥8 格 ⇒ {@value #SIDE_OFFSET_MAX}（越近越近，远距保留 1 格上限）。
     */
    static double sideDistance(double attackerDistance) {
        double d = Math.max(0d, attackerDistance);
        if (d <= SIDE_NEAR_DISTANCE) {
            return SIDE_OFFSET_MIN
                    + (SIDE_NEAR_OFFSET - SIDE_OFFSET_MIN) * (d / SIDE_NEAR_DISTANCE);
        }
        if (d >= SIDE_SCALE_DISTANCE) {
            return SIDE_OFFSET_MAX;
        }
        return SIDE_NEAR_OFFSET
                + (SIDE_OFFSET_MAX - SIDE_NEAR_OFFSET)
                * ((d - SIDE_NEAR_DISTANCE) / (SIDE_SCALE_DISTANCE - SIDE_NEAR_DISTANCE));
    }

    /** 取「受害者 → 伤害源」的水平单位方向；无源 / 异世界 / 重合时退回受击方朝向。 */
    static Vector towardSource(Player victim, Player source) {
        return towardSource(victim.getLocation(), source);
    }

    private static Vector towardSource(Location victimBase, Player source) {
        Vector flat;
        if (source == null || !source.isOnline() || source.getWorld() != victimBase.getWorld()) {
            flat = victimBase.getDirection().clone();
        } else {
            flat = source.getLocation().toVector().subtract(victimBase.toVector());
        }
        flat.setY(0d);
        if (flat.lengthSquared() < 1e-6) {
            flat = victimBase.getDirection().setY(0d);
        }
        if (flat.lengthSquared() < 1e-6) {
            flat = new Vector(0d, 0d, 1d);
        }
        return flat.normalize();
    }

    /**
     * **纯几何**：给定"指向伤害源"的水平向量 + 攻击距离，算第 {@code slot} 条数字相对胸口的偏移。
     * 不碰世界 ⇒ 可离线单测。
     *
     * <p>水平分量 = 朝伤害源 {@link #sideDistance(double)} 格（≥8 格 = 1.0；越近越小，最近 0.3）；
     * {@code slot > 0} 时纵向**向下**错 {@value #STACK_SPACING}×slot（保证不高于胸口），
     * 并按奇偶加 ±{@value #STACK_SWAY}×slot 的横向错位。
     */
    static Vector damageOffset(Vector toSource, int slot, double attackerDistance) {
        Vector flat = toSource == null ? new Vector(0d, 0d, 1d) : toSource.clone();
        flat.setY(0d);
        if (flat.lengthSquared() < 1e-6) {
            flat = new Vector(0d, 0d, 1d);
        }
        flat.normalize();
        Vector offset = flat.clone().multiply(sideDistance(attackerDistance));
        if (slot > 0) {
            Vector side = new Vector(-flat.getZ(), 0d, flat.getX());
            double sway = (slot % 2 == 0 ? 1d : -1d) * STACK_SWAY * slot;
            offset.add(side.multiply(sway));
            offset.setY(-STACK_SPACING * slot);
        }
        return offset;
    }

    /**
     * 恢复类落点：**绕身体一圈的广阔分布**（半径 {@value #RECOVERY_RADIUS_MIN}~{@value #RECOVERY_RADIUS_MAX} 格、
     * 高度 {@value #RECOVERY_HEIGHT_MIN}~{@value #RECOVERY_HEIGHT_MAX}）。
     *
     * <p>比角色/护甲外壳更远 ⇒「不在角色身上」；随机方位 + 更远的半径 ⇒ 范围更大、更醒目。
     * {@code slot > 0}（同刻生命恢复 + 特殊值恢复）额外抬高
     * {@value #RECOVERY_STACK_SPACING}×slot，两条恢复文本错开。
     */
    Location recoveryAnchor(Player victim, int slot) {
        Location base = victim.getLocation();
        double angle = random.nextDouble() * Math.PI * 2d;
        double radius = RECOVERY_RADIUS_MIN
                + random.nextDouble() * (RECOVERY_RADIUS_MAX - RECOVERY_RADIUS_MIN);
        double height = RECOVERY_HEIGHT_MIN
                + random.nextDouble() * (RECOVERY_HEIGHT_MAX - RECOVERY_HEIGHT_MIN)
                + slot * RECOVERY_STACK_SPACING;
        return base.clone().add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
    }

    // ───────── 小工具 ─────────

    private Player self() {
        return svc().self().player();
    }

    private static AttackPower.Kind toPowerKind(DamageKind kind) {
        if (kind == null) {
            return AttackPower.Kind.PHYSICAL;
        }
        return switch (kind) {
            case PHYSICAL -> AttackPower.Kind.PHYSICAL;
            case TRUE -> AttackPower.Kind.TRUE;
            case EXPLOSION -> AttackPower.Kind.EXPLOSION;
            case PROJECTILE -> AttackPower.Kind.PROJECTILE;
        };
    }

    /** 抗性药水等级（I → 1、II → 2…；没有则 0）。 */
    private static int resistanceLevel(Player player) {
        PotionEffect effect = player.getPotionEffect(PotionEffectType.RESISTANCE);
        return effect == null ? 0 : effect.getAmplifier() + 1;
    }

    /** 一个聚合桶：同 tick、同源、同类型的累加值。 */
    private static final class Bucket {
        private final Player victim;
        /** 伤害源：同刻同类型合并时取**最近**的一个（用于落点朝向）；可刷新。 */
        private Player source;
        private final DamageKind kind;
        private final int createdTick;
        /** 最近一次命中的刻（4 刻窗口按它滚动）。 */
        private int lastHitTick;
        private double dealt;
        private double intended;
        private boolean lethal;
        /** 正在涨字的渲染体（首击时创建；窗口结束后 release）。 */
        private DamageNumberRender render;
        /** 当前渲染体所在落点（诊断 / 刷新时替换用）。 */
        private Location anchor;
        /** 生成当前文本时受击者所在位置（"离开超过 2 格"按它算位移）。 */
        private Location followOrigin;

        private Bucket(Player victim, Player source, DamageKind kind, int createdTick) {
            this.victim = victim;
            this.source = source;
            this.kind = kind;
            this.createdTick = createdTick;
        }
    }
}
