package com.shadowHunterRolesPlugin.roleComponent.custom.seek.mainWeapon;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekItems;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekMotion;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekSounds;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekGoldSlashPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekExistAndVanishSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekReasonAndRightSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 「寻我」主武器：**不存在的利剑**。
 *
 * <h2>行为（需求逐条）</h2>
 * <ul>
 *   <li>每次攻击造成 <b>4 点物理伤害、4 点弹射物伤害、6~7 点特殊值伤害</b>；
 *       攻击 CD <b>0.2 秒</b>（{@value #ATTACK_COOLDOWN_TICKS} 刻），击退 <b>0.7</b>；</li>
 *   <li><b>每第 3 次攻击改为向前 4.5 格、r=1.5 的刺击</b>：走廊内所有敌人各结算一次完整伤害包，
 *       并<b>额外造成击退 2</b>（击退 0.7 → 2.0）；</li>
 *   <li>★ 持有「金色斩击」充能时（见 {@link SeekGoldSlashPassive}），下一次普攻由被动接管
 *       （扇形 / 突刺变体）；<b>金色斩击可直接左键释放，不需要对准敌人</b>
 *       （近战事件 = 打中敌人那一路；左键空气 = 本武器的 {@code onCast(LEFT_CLICK)} 那一路）；</li>
 *   <li>「理与义」的 3 秒追击窗在本武器结算：下一次普攻先向最近被挑飞者突进，该击击退额外 +0.5。</li>
 * </ul>
 *
 * <h2>口径申报</h2>
 * <ol>
 *   <li><b>「每第 3 次」的计数</b>：成功普攻（近战命中或左键金色释放）各记 1 次，
 *       <b>永不重置</b>（死亡 / 重装角色清零）；第 3 击<b>替换</b>单点结算为走廊刺击
 *       （被点名的敌人本就在走廊里 ⇒ 不丢伤害）。</li>
 *   <li><b>数值 → 倍率</b>（统一攻击力框架）：物理 4 ⇒ 0.4；弹射物 4 ⇒ 0.4；
 *       特殊值 6~7 ⇒ 1.2~1.4 <b>每击均匀随机</b>（纯函数 {@link #specialRatioAt} 钉区间）。</li>
 *   <li><b>击退即速度强度</b>（全库口径：击退 2 = 强度 2.0，同 Raven「击退等级 2」）。</li>
 *   <li>理与义在挑飞时充能，追击后按实际位移延长这一击的金色斩击判定。</li>
 * </ol>
 *
 * <h2>物品外观</h2>
 * 基类默认画法 + 一行<b>攻击节奏</b>（当前第几击 / 下一击是否刺击 + 金色斩击是否在手）；
 * 节奏随命中变 ⇒ 覆写 {@code dependsOnLiveState()}，由 {@code update()} 在签名变化时请求重绘。
 */
public class SeekVanishBladeMainWeapon extends MainWeapon {

    /** **本组件的登记 id**（★ 知识归属：组件自己）。 */
    public static final String ID = "seek_mainWeapon_vanishBlade";

    // ───────── 数值口径 ─────────

    /** 普攻物理倍率（4 点 ⇒ 4/10）。 */
    public static final double PHYSICAL_RATIO = 0.4d;

    /** 普攻弹射物倍率（4 点 ⇒ 4/10）。 */
    public static final double PROJECTILE_RATIO = 0.4d;

    /** 普攻特殊值倍率区间（6~7 点 ⇒ 6/5 ~ 7/5；每击均匀随机）。 */
    public static final double SPECIAL_RATIO_MIN = 1.2d;
    public static final double SPECIAL_RATIO_MAX = 1.4d;

    /** 基础击退强度（需求：击退 0.7）。 */
    public static final double BASE_KNOCKBACK = 0.7d;

    /** 第 3 击刺击的额外击退（击退 2 = 强度 2.0；全库口径）。 */
    public static final double STAB_KNOCKBACK = 2.0d;

    /** 刺击走廊长度（格）：向前 4.5 格。 */
    public static final double STAB_RANGE = 4.5d;

    /** 刺击走廊半宽（格）：r = 1.5。 */
    public static final double STAB_LATERAL = 1.5d;

    /**
     * **攻击冷却：0.2 秒 = 4 刻**（需求）。冷却中直接 return ⇒ 这一下完全不出伤。
     */
    public static final int ATTACK_COOLDOWN_TICKS = 4;

    /**
     * **攻击速度属性值**：拉到 100 ⇒ 原版攻击冷却形同不存在，
     * "能多快打下一击"只由本组件自己的冷却闸门决定（医疗铲同款手法）。
     */
    private static final double ATTACK_SPEED_VALUE = 100d;

    // ───────── 击数刻度显示（2026-11-24 需求：<斩>/<刺> 名字标记 + 耐久条刻度）─────────

    /** 金剑的原版耐久上限（金剑 = 32；刻度值都是它的绝对已损值）。 */
    private static final int GOLDEN_SWORD_DURABILITY = 32;

    /** <刺>位（第 3/6/…击将至）：**满绿**——只损 1 点（0 已损会被原版隐藏，满条必须留一点已损）。 */
    private static final int DURABILITY_STAB_DAMAGE = 1;

    /** <斩>二位（第 2/5/…击将至）：**橙中**——已损 17/32 ⇒ 余量 47%，条近半长、原版橙色段。 */
    private static final int DURABILITY_SLASH2_DAMAGE = 17;

    /** <斩>一位（第 1/4/…击将至）：**空**——0 已损 ⇒ 原版干脆不画条。 */
    private static final int DURABILITY_SLASH1_DAMAGE = 0;

    /** 攻速修饰符的键（先摘后加 ⇒ 反复重绘不叠加）。 */
    private static final NamespacedKey ATTACK_SPEED_KEY =
            KeyFactory.Registry.of("seek_vanish_blade_attack_speed");

    // ───────── 协作组件 ─────────

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private SeekGoldSlashPassive gold;
    private SeekReasonAndRightSkill reason;
    private HotbarRenderComponent render;

    /** 攻击计数（成功普攻 +1，永不重置；mod 3 = 刺击位）。 */
    private int attackCount;

    /** 上一帧的外观签名（只在真的变了时请求重绘）。 */
    private String lastRenderSignature = "";

    public SeekVanishBladeMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /**
     * 本组件的**描述符**（主武器耗能由类型恒为 0；栏位由装配点 {@code setSlot} 指定）。
     */
    public static final class Specification extends MainWeapon.Specification<SeekVanishBladeMainWeapon> {

        public Specification() {
            super(Component.text("不存在的利剑"),
                    List.of(SeekItems.line("每剑  ")
                                    .append(AttackPower.damageText("4 物理", Kind.PHYSICAL, PHYSICAL_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("4 弹射物", Kind.PROJECTILE, PROJECTILE_RATIO))
                                    .append(SeekItems.note(" + "))
                                    .append(AttackPower.damageText("6~7 特殊值", Kind.SPECIAL,
                                            SPECIAL_RATIO_MIN, SPECIAL_RATIO_MAX)),
                            SeekItems.note("间隔 0.2 秒  ·  击退 0.7"),
                            SeekItems.line("第三剑刺出 4.5 格，半径 1.5 格，额外击退 2"),
                            SeekItems.line("释放技能后，下一剑附加 4 点爆炸伤害"),
                            SeekItems.note("强化斩覆盖前方 120°、5 格，强化刺突进 6 格")),
                    Material.GOLDEN_SWORD,
                    ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(SanTEComponent.class).requires(BuffComponent.class)
                    .requires(SeekGoldSlashPassive.class).requires(SeekReasonAndRightSkill.class);
        }

        @Override
        public SeekVanishBladeMainWeapon create(String id, ComponentServicesPort services) {
            return new SeekVanishBladeMainWeapon(id, services, this);
        }
    }

    /** **开始生效**：协作组件一次查好缓存进字段（依赖只在 {@code start()} 取）。 */
    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        gold = svc().components().get(SeekGoldSlashPassive.class);
        reason = svc().components().get(SeekReasonAndRightSkill.class);
        render = svc().components().get(HotbarRenderComponent.class);
        attackCount = 0;
        lastRenderSignature = "";
    }

    @Override
    public void stop() {
        attackCount = 0;
        lastRenderSignature = "";
        vitals = null;
        sante = null;
        buff = null;
        gold = null;
        reason = null;
        render = null;
    }

    // ───────── 攻击路径（近战命中）─────────

    @Override
    public void onAttack(AttackSignal signal) {
        if (signal != null && signal.victim() != null) {
            tryAttack(signal.victim());
        }
    }

    @Override
    public void onCast(CastSignal signal) {
        if (signal != null && signal.trigger() == CastTrigger.LEFT_CLICK) {
            tryAttack(null);
        }
    }

    private void tryAttack(Player directVictim) {
        Player attacker = svc().self().player();
        if (attacker == null || !attacker.isOnline() || attacker.isDead() || !canUse()) {
            return;
        }
        if (gold != null && gold.motion().active()) {
            // 只缓存左键意图。落地时重新查充能与目标，绝不远程打中原来的点名目标。
            if (!isCoolingDown() || remainingCooldownTicks() <= 1) {
                gold.motion().buffer(() -> tryAttack(null));
            }
            return;
        }
        boolean empowered = gold != null && gold.hasCharge();
        if (isCoolingDown() || (!empowered && directVictim == null)) {
            return;
        }
        int attackIndex = ++attackCount;
        startCooldown();
        if (empowered) {
            SeekReasonAndRightSkill.Chase chase = reason == null ? null : reason.tryBeginChase(attacker);
            gold.consumeAndResolve(attacker, attackIndex, chase);
        } else {
            boolean hit;
            if (attackIndex % 3 == 0) {
                hit = applyStabAttack(attacker);
            } else {
                Location origin = attacker.getLocation();
                double distance = origin.toVector().setY(0d).distance(directVictim.getLocation().toVector().setY(0d));
                applyBladeDamage(attacker, directVictim, BASE_KNOCKBACK);
                if (gold != null) {
                    gold.beginSweep(origin, SeekMotion.facing(attacker), Math.clamp(distance, 1.15d, 3.1d),
                            false, attackIndex);
                }
                hit = true;
            }
            SeekSounds.blade(attacker.getLocation(), attackIndex, false, hit);
            if (hit) {
                SeekExistAndVanishSkill.onAttackHit(svc());
            }
        }
        requestRenderIfChanged();
    }

    /**
     * **伤害包**（物理 4 + 弹射物 4 + 特殊值 6~7）：三种入口（单点 / 刺击 / 金色斩击）共用一个口径。
     *
     * <p>★ 击退只挂在<b>物理那一笔</b>上（物理 + 弹射物两笔都挂会双份击退）；
     * 特殊值走 {@code decreaseSanTE}（SanTE 管线，天然带伤害数字 ☣）。
     */
    public void applyBladeDamage(Player attacker, Player victim, double knockback) {
        if (vitals == null || victim == null) {
            return;
        }
        SeekVfx.bladeImpact(victim.getLocation());
        vitals.physicalDamage(victim, attacker, AttackPower.physical(attacker, PHYSICAL_RATIO), knockback);
        victim.setNoDamageTicks(0);
        vitals.projectileDamage(victim, attacker, AttackPower.projectile(attacker, PROJECTILE_RATIO));
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(),
                    AttackPower.special(attacker, nextSpecialRatio()));
        }
    }

    /** 第 3 击刺击：走廊内所有敌人各一记完整伤害包，击退 2.0。 */
    private boolean applyStabAttack(Player attacker) {
        Vector axis = SeekMotion.facing(attacker);
        Location origin = attacker.getLocation();
        List<Player> hits = corridorHits(attacker, origin, axis, STAB_RANGE, STAB_LATERAL);
        for (Player victim : hits) {
            applyBladeDamage(attacker, victim, STAB_KNOCKBACK);
        }
        SeekVfx.thrust(origin, axis, STAB_RANGE, false);
        return !hits.isEmpty();
    }

    /** 走廊命中收集（敌我 + 存活 + 走廊判据；以 {@code from} 为原点）。 */
    public static List<Player> corridorHits(Player attacker, Location from, Vector axis,
                                            double range, double lateral) {
        List<Player> hits = new ArrayList<>();
        if (attacker == null || from == null || from.getWorld() == null || axis == null) {
            return hits;
        }
        for (Player candidate : from.getNearbyPlayers(range + lateral + 0.5d, SeekVfx.CORRIDOR_VERTICAL + 1d)) {
            if (candidate == null || candidate.equals(attacker) || !candidate.isOnline()
                    || candidate.isDead() || candidate.getHealth() <= 0d) {
                continue;
            }
            //敌我：与攻击方同阵营 = 友军，不打（全库口径）
            if (!com.shadowHunterRolesPlugin.platform.FactionManager
                    .isHostile(attacker.getUniqueId(), candidate.getUniqueId())) {
                continue;
            }
            Location t = candidate.getLocation();
            if (SeekVfx.insideCorridor(t.getX() - from.getX(), t.getZ() - from.getZ(),
                    t.getY() - from.getY(), axis.getX(), axis.getZ(), range, lateral)
                    && attacker.hasLineOfSight(candidate)) {
                hits.add(candidate);
            }
        }
        return hits;
    }

    // ───────── 纯函数（离线可测）─────────

    /**
     * **特殊值倍率的均匀随机落点**：{@code roll ∈ [0,1]} 映射到
     * [{@value #SPECIAL_RATIO_MIN}, {@value #SPECIAL_RATIO_MAX}]（区间外夹紧）。
     */
    public static double specialRatioAt(double roll) {
        double clamped = Math.max(0d, Math.min(1d, roll));
        return SPECIAL_RATIO_MIN + (SPECIAL_RATIO_MAX - SPECIAL_RATIO_MIN) * clamped;
    }

    /** 本击的特殊值倍率（每击均匀随机）。 */
    public static double nextSpecialRatio() {
        return specialRatioAt(ThreadLocalRandom.current().nextDouble());
    }

    /** 当前攻击计数（读口：供被动判定"第 3 击"与外观行）。 */
    public int attackCount() {
        return attackCount;
    }

    /**
     * **下一击的形态标记**（纯函数 ⇒ 离线可测）：第 3/6/…击将至 ⇒ {@code "刺"}，否则 {@code "斩"}。
     */
    public static String nextFormMark(int attackCount) {
        return (attackCount + 1) % 3 == 0 ? "刺" : "斩";
    }

    /**
     * **下一击的耐久条刻度**（纯函数 ⇒ 离线可测，2026-11-24 需求）：
     * <ul>
     *   <li>下一击 <b>&lt;刺&gt;</b>（第 3/6/…击）⇒ 满绿：损 {@value #DURABILITY_STAB_DAMAGE}
     *       （0 已损会被原版隐藏，满条必须留一点）；</li>
     *   <li>下一击 <b>&lt;斩&gt;二</b> ⇒ 橙中：损 {@value #DURABILITY_SLASH2_DAMAGE}/32
     *       ⇒ 余量约 47%，条近半长、原版橙色段；</li>
     *   <li>下一击 <b>&lt;斩&gt;一</b> ⇒ 空：损 {@value #DURABILITY_SLASH1_DAMAGE}
     *       ⇒ 原版不画条。</li>
     * </ul>
     * <p>刻度是<b>绝对已损值</b>（金剑上限 32）：每次重绘刷回 ⇒ 原版 1 点消耗永远累积不起来。
     */
    public static int durabilityDamageForNextAttack(int attackCount) {
        int next = attackCount + 1;
        if (next % 3 == 0) {
            return DURABILITY_STAB_DAMAGE;
        }
        return next % 3 == 2 ? DURABILITY_SLASH2_DAMAGE : DURABILITY_SLASH1_DAMAGE;
    }

    // ───────── 外观 ─────────

    /**
     * **物品外观**（2026-11-24 需求，四层显示）：
     * <ol>
     *   <li><b>名字形态标记</b>：名字末尾挂 <b>{@code <斩>}</b> / <b>{@code <刺>}</b>——
     *       指示<b>下一击</b>的形态（斩 = 灰、刺 = 黄，沿用基类状态色打底）；</li>
     *   <li><b>耐久条当击数刻度</b>：下一击为 <刺> ⇒ <b>满绿</b>（损 1 点）；<斩>二 ⇒
     *       <b>橙中</b>（损 17/32 ⇒ 条近半长）；<斩>一 ⇒ <b>空</b>（0 已损 ⇒ 原版不画条）。
     *       ★ 防碎口径同 {@code LinIronBloodMainWeapon}：每次重绘都把已损刷回刻度值，
     *       原版单次消耗（1 点）来不及累积成真实损耗；{@code setUnbreakable(false)}
     *       只为<b>能画条</b>（不毁物品不画耐久条）；</li>
     *   <li><b>强化普攻态</b>（金色斩击在手）：名字整体<b>改金色</b> + 末尾<b>「！」</b> +
     *       <b>附魔光效</b>（盖过基类的就绪/冷却配色——"该出强化了"一眼可见）；</li>
     *   <li>基类默认画法 + 一行攻击节奏 lore（第 N 击 / 金色斩击提示）。</li>
     * </ol>
     */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        applyAttackSpeed(meta);

        boolean nextIsStab = (attackCount + 1) % 3 == 0;
        boolean charged = gold != null && gold.hasCharge();
        boolean chasing = charged && reason != null && reason.chaseReady();
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        Component hint = !charged ? SeekItems.note("释放技能后，左键即可打出金色斩击")
                : SeekItems.heading(chasing ? "左键追击最近的挑飞目标"
                : nextIsStab ? "左键突刺 6 格  ·  无需瞄准" : "左键横斩前方 120°  ·  无需瞄准");
        SeekItems.style(meta, stack.getType(), "第 " + (attackCount % 3 + 1) + " 剑  ·  "
                + (nextIsStab ? "刺击" : "挥砍"), false, hint);

        //① 名字形态标记；强化普攻态 ⇒ 金名 + 「！」 + 附魔光效
        Component name = meta.displayName();
        if (name != null) {
            String mark = "<" + (nextIsStab ? "刺" : "斩") + ">";
            if (charged) {
                meta.displayName(name.color(NamedTextColor.GOLD)
                        .append(Component.text(" " + mark + (chasing ? " 追击" : "！")).color(NamedTextColor.GOLD)));
                meta.setEnchantmentGlintOverride(Boolean.TRUE);
            } else {
                meta.displayName(name.append(Component.text(" " + mark)
                        .color(nextIsStab ? NamedTextColor.YELLOW : NamedTextColor.GRAY)));
            }
        }

        //② 耐久条击数刻度（<刺>满绿 / <斩>二橙中 / <斩>一空）
        if (meta instanceof Damageable damageable) {
            damageable.setUnbreakable(false);
            damageable.setDamage(durabilityDamageForNextAttack(attackCount));
        }

        stack.setItemMeta(meta);
        return stack;
    }

    /**
     * **把该物品的攻速属性设到 {@value #ATTACK_SPEED_VALUE}**（先摘后加 ⇒ 反复重绘不叠加）。
     */
    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    /**
     * **外观依赖活状态**：节奏行随命中 / 充能变化 ⇒ 置 true，由 update() 的显式请求驱动刷新。
     */
    @Override
    public boolean dependsOnLiveState() {
        return true;
    }

    /** 节奏 / 充能签名变了才请求一次重绘（本组件的刷新节拍）。 */
    @Override
    public void update() {
        requestRenderIfChanged();
    }

    /** 签名变化时请求一次重绘（结算路径与 {@code update()} 共用）。 */
    private void requestRenderIfChanged() {
        if (render == null) {
            return;
        }
        String signature = attackCount + "/" + (gold != null && gold.hasCharge());
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }

    /** **闸门放行？**（基类不查容器 ⇒ 由本组件用自己的字段判）。 */
    @Override
    protected boolean canUse() {
        return buff == null || buff.canUseMainWeapon();
    }

}
