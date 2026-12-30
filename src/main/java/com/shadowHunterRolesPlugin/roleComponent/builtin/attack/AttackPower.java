package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.Locale;
import java.util.UUID;

/**
 * **统一攻击力 / 伤害结算框架**（2026-11-11 需求）。
 *
 * <h2>结算公式</h2>
 * <pre>
 * 普通伤害：
 *   raw = (基础攻击力 + 攻击力加成/减少) × 技能倍率
 *         + 条件加值（现有硬编码加值，放在动态倍率之前以保值）
 *         × 动态倍率（暴击等）
 *         × 最终结算倍率
 *         + 最终结算额外增伤
 *
 * BASE_ONLY（只吃基础攻击力）：
 *   raw = 基础攻击力 × 技能倍率
 * </pre>
 *
 * <p>收口：
 * <ul>
 *   <li>物理 / 真实 / 爆炸 / 弹射物：四舍五入到小数点后一位，再保底 1；</li>
 *   <li>特殊值（SanTE）：**7 舍 8 入**到整数（小数部分 ≥0.8 进位、否则舍去），再保底 1。</li>
 * </ul>
 *
 * <p>基础攻击力：物理 / 真实 / 爆炸 / 弹射物 = {@value #BASE_ATTACK}；特殊值 = {@value #BASE_SPECIAL}。
 * <p>攻击力加成/减少、最终结算倍率、最终结算额外增伤来自 {@link AttackModifiers} 账本（跨角色实例）。
 */
public final class AttackPower {

    /** 物理 / 真实 / 爆炸 / 弹射物的基础攻击力。 */
    public static final double BASE_ATTACK = 10.0d;

    /** 特殊值（SanTE）的基础攻击力。 */
    public static final double BASE_SPECIAL = 5.0d;

    /** 任何伤害的保底值。 */
    public static final double MIN_DAMAGE = 1.0d;

    /** 7 舍 8 入的进位阈值。 */
    private static final double SAN_CARRY_THRESHOLD = 0.8d - 1.0E-9d;

    private AttackPower() {
    }

    /** 伤害类型（决定基础攻击力与收口方式）。 */
    public enum Kind {
        PHYSICAL("物理伤害"),
        SPECIAL("特殊值伤害"),
        TRUE("真实伤害"),
        EXPLOSION("爆炸伤害"),
        PROJECTILE("弹射物伤害");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public boolean isSpecial() {
            return this == SPECIAL;
        }
    }

    // ───────── 结算快照（2026-11-14 新增：给伤害数字组件读取倍率分解用） ─────────

    /**
     * **最近一次结算的快照**（六段倍率分解 + 结果）。
     *
     * <h2>为什么需要它</h2>
     * {@code dynamicMultiplier}（动态倍率 = 暴击等临场倍率）是**调用点的局部变量**，
     * 结算完就丢了；伤害数字要判"这一下是不是暴击"就只能靠它。
     * 带 {@code attacker} 的入口本来就知道是谁在结算，因此顺手记一份，显示侧按 UUID 读。
     *
     * @param kind                伤害类型
     * @param ratio               技能倍率
     * @param attackModifier      攻击力修正（固定值，括号内）
     * @param conditionalBonus    条件加值（括号后、乘区前）
     * @param dynamicMultiplier   动态倍率（暴击等；1.0 = 无）
     * @param finalRatio          最终倍率（加法百分比）
     * @param finalExtra          最终额外（固定值）
     * @param baseOnly            是否 BASE_ONLY（只吃基础攻击力）
     * @param result              本次结算结果（已收口）
     * @param tick                写入刻（{@code Bukkit.getCurrentTick()}；读侧据此判过期）
     */
    public record Settlement(Kind kind, double ratio, double attackModifier, double conditionalBonus,
                             double dynamicMultiplier, double finalRatio, double finalExtra,
                             boolean baseOnly, double result, int tick) {
    }

    /** 结算快照账本（按攻击者 UUID；同一人只保留最近一次 —— 结算与施加伤害是同一刻的相邻两步）。 */
    private static final java.util.Map<java.util.UUID, Settlement> LAST_SETTLEMENTS =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** 快照有效期（刻）：超过就算过期，避免"上一发暴击"被下一发普通伤害借去显示。 */
    private static final int SETTLEMENT_TTL_TICKS = 2;

    /** 记一份快照（{@code id == null} 时什么都不做）。 */
    private static void remember(java.util.UUID id, Settlement settlement) {
        if (id != null && settlement != null) {
            LAST_SETTLEMENTS.put(id, settlement);
        }
    }

    /**
     * 读某攻击者**最近一次**结算快照；{@code null} = 没有或已过期（{@value #SETTLEMENT_TTL_TICKS} 刻以上）。
     */
    public static Settlement lastSettlement(java.util.UUID attackerId) {
        if (attackerId == null) {
            return null;
        }
        Settlement settlement = LAST_SETTLEMENTS.get(attackerId);
        if (settlement == null) {
            return null;
        }
        return org.bukkit.Bukkit.getCurrentTick() - settlement.tick() > SETTLEMENT_TTL_TICKS
                ? null : settlement;
    }

    /** 清空快照账本（只给离线测试用）。 */
    public static void clearSettlements() {
        LAST_SETTLEMENTS.clear();
    }

    // ───────── 基础值 / 纯结算核心（离线可直接测） ─────────    /** 该类型的"基础攻击力"。 */
    public static double base(Kind kind) {
        return kind == Kind.SPECIAL ? BASE_SPECIAL : BASE_ATTACK;
    }

    /**
     * **纯结算核心（普通伤害）**：不读任何运行期状态，供上层与单测使用。
     *
     * @param kind            伤害类型
     * @param ratio           技能倍率（1 位小数）
     * @param attackModifier  攻击力加成/减少（固定值；括号内）
     * @param conditionalBonus 条件加值（现有硬编码 +N，放在动态倍率前以保值）
     * @param dynamicMultiplier 动态倍率（暴击等；1.0 = 无）
     * @param finalRatio      最终结算倍率（1.0 = 无）
     * @param finalExtra      最终结算额外增伤（0 = 无）
     * @return 收口后的伤害（特殊值为整数面值）
     */
    public static double resolveNormal(Kind kind, double ratio, double attackModifier,
                                       double conditionalBonus, double dynamicMultiplier,
                                       double finalRatio, double finalExtra) {
        double bracket = (base(kind) + attackModifier) * ratio;
        double raw = (bracket + conditionalBonus) * dynamicMultiplier * finalRatio + finalExtra;
        return finish(kind, raw);
    }

    /** 普通伤害（特殊值专用）：返回 SanTE 扣减量（整数）。 */
    public static int resolveNormalSpecial(double ratio, double attackModifier,
                                           double conditionalBonus, double dynamicMultiplier,
                                           double finalRatio, double finalExtra) {
        double bracket = (BASE_SPECIAL + attackModifier) * ratio;
        double raw = (bracket + conditionalBonus) * dynamicMultiplier * finalRatio + finalExtra;
        return finishSpecialInt(raw);
    }

    /** **BASE_ONLY 纯核心**：只吃基础攻击力 × 技能倍率。 */
    public static double resolveBaseOnly(Kind kind, double ratio) {
        return finish(kind, base(kind) * ratio);
    }

    // ───────── 收口：四舍五入 / 7 舍 8 入 / 保底 1 ─────────

    /** 四舍五入到小数点后一位（正数；HALF_UP 语义）。 */
    public static double round1(double value) {
        return Math.round(value * 10.0d) / 10.0d;
    }

    /**
     * **7 舍 8 入**：小数部分 ≥0.8 进位，否则舍去（12.7 → 12，12.8 → 13）。
     * <p>7.999999 这类浮点误差用 {@link #SAN_CARRY_THRESHOLD} 吃掉。
     */
    public static int sanRound(double value) {
        int floor = (int) Math.floor(value);
        double fraction = value - floor;
        return fraction >= SAN_CARRY_THRESHOLD ? floor + 1 : floor;
    }

    /** 非特殊值伤害的收口：round1 + 保底 1。 */
    public static double finish(Kind kind, double raw) {
        if (kind.isSpecial()) {
            return Math.max(MIN_DAMAGE, sanRound(raw));
        }
        return Math.max(MIN_DAMAGE, round1(raw));
    }

    /** 特殊值伤害的收口：7 舍 8 入 + 保底 1（int 面值）。 */
    public static int finishSpecialInt(double raw) {
        return Math.max((int) MIN_DAMAGE, sanRound(raw));
    }

    // ───────── 玩家入口（读攻击力/最终乘区账本） ─────────

    public static double physical(org.bukkit.entity.Player attacker, double ratio) {
        return physical(attacker, ratio, 0d, 1d);
    }

    public static double physical(org.bukkit.entity.Player attacker, double ratio, double conditionalBonus) {
        return physical(attacker, ratio, conditionalBonus, 1d);
    }

    public static double physical(org.bukkit.entity.Player attacker, double ratio,
                                  double conditionalBonus, double dynamicMultiplier) {
        UUID id = attacker == null ? null : attacker.getUniqueId();
        double attackModifier = AttackModifiers.attackModifier(id, Kind.PHYSICAL);
        double finalRatio = AttackModifiers.finalRatio(id);
        double finalExtra = AttackModifiers.finalExtra(id);
        double result = resolveNormal(Kind.PHYSICAL, ratio, attackModifier,
                conditionalBonus, dynamicMultiplier, finalRatio, finalExtra);
        remember(id, new Settlement(Kind.PHYSICAL, ratio, attackModifier, conditionalBonus,
                dynamicMultiplier, finalRatio, finalExtra, false, result,
                org.bukkit.Bukkit.getCurrentTick()));
        return result;
    }

    public static double trueDamage(org.bukkit.entity.Player attacker, double ratio) {
        UUID id = attacker == null ? null : attacker.getUniqueId();
        double attackModifier = AttackModifiers.attackModifier(id, Kind.TRUE);
        double finalRatio = AttackModifiers.finalRatio(id);
        double finalExtra = AttackModifiers.finalExtra(id);
        double result = resolveNormal(Kind.TRUE, ratio, attackModifier, 0d, 1d, finalRatio, finalExtra);
        remember(id, new Settlement(Kind.TRUE, ratio, attackModifier, 0d, 1d, finalRatio, finalExtra,
                false, result, org.bukkit.Bukkit.getCurrentTick()));
        return result;
    }

    public static double explosion(org.bukkit.entity.Player attacker, double ratio) {
        UUID id = attacker == null ? null : attacker.getUniqueId();
        double attackModifier = AttackModifiers.attackModifier(id, Kind.EXPLOSION);
        double finalRatio = AttackModifiers.finalRatio(id);
        double finalExtra = AttackModifiers.finalExtra(id);
        double result = resolveNormal(Kind.EXPLOSION, ratio, attackModifier, 0d, 1d, finalRatio, finalExtra);
        remember(id, new Settlement(Kind.EXPLOSION, ratio, attackModifier, 0d, 1d, finalRatio, finalExtra,
                false, result, org.bukkit.Bukkit.getCurrentTick()));
        return result;
    }

    public static double projectile(org.bukkit.entity.Player attacker, double ratio) {
        UUID id = attacker == null ? null : attacker.getUniqueId();
        double attackModifier = AttackModifiers.attackModifier(id, Kind.PROJECTILE);
        double finalRatio = AttackModifiers.finalRatio(id);
        double finalExtra = AttackModifiers.finalExtra(id);
        double result = resolveNormal(Kind.PROJECTILE, ratio, attackModifier, 0d, 1d, finalRatio, finalExtra);
        remember(id, new Settlement(Kind.PROJECTILE, ratio, attackModifier, 0d, 1d, finalRatio, finalExtra,
                false, result, org.bukkit.Bukkit.getCurrentTick()));
        return result;
    }

    public static int special(org.bukkit.entity.Player attacker, double ratio) {
        return special(attacker, ratio, 0d, 1d);
    }

    public static int special(org.bukkit.entity.Player attacker, double ratio, double conditionalBonus) {
        return special(attacker, ratio, conditionalBonus, 1d);
    }

    public static int special(org.bukkit.entity.Player attacker, double ratio,
                              double conditionalBonus, double dynamicMultiplier) {
        UUID id = attacker == null ? null : attacker.getUniqueId();
        double attackModifier = AttackModifiers.attackModifier(id, Kind.SPECIAL);
        double finalRatio = AttackModifiers.finalRatio(id);
        double finalExtra = AttackModifiers.finalExtra(id);
        int result = resolveNormalSpecial(ratio, attackModifier,
                conditionalBonus, dynamicMultiplier, finalRatio, finalExtra);
        remember(id, new Settlement(Kind.SPECIAL, ratio, attackModifier, conditionalBonus,
                dynamicMultiplier, finalRatio, finalExtra, false, result,
                org.bukkit.Bukkit.getCurrentTick()));
        return result;
    }

    // ───────── BASE_ONLY 入口 ─────────

    public static double baseOnlyPhysical(double ratio) {
        return resolveBaseOnly(Kind.PHYSICAL, ratio);
    }

    public static double baseOnlyTrue(double ratio) {
        return resolveBaseOnly(Kind.TRUE, ratio);
    }

    public static int baseOnlySpecial(double ratio) {
        return finishSpecialInt(BASE_SPECIAL * ratio);
    }

    // ───────── 描述悬停公式（词条 hover） ─────────

    /**
     * 普通伤害词条：给该词条挂"五类字段 + 公式"的悬停文本。
     *
     * @param label 词条原文（如 {@code "12 物理"}）
     * @param kind  伤害类型
     * @param ratio 固定倍率；区间用 {@link #damageText(String, Kind, double, double)}
     */
    public static Component damageText(String label, Kind kind, double ratio) {
        return damageText(label, kind, ratio, ratio);
    }

    /** 普通伤害词条（倍率区间）。 */
    public static Component damageText(String label, Kind kind, double minRatio, double maxRatio) {
        return Component.text(label).hoverEvent(HoverEvent.showText(
                formulaTooltip(kind, minRatio, maxRatio, false)));
    }

    /** BASE_ONLY 伤害词条：悬停说明"只吃基础攻击力"。 */
    public static Component baseOnlyDamageText(String label, Kind kind, double ratio) {
        return baseOnlyDamageText(label, kind, ratio, ratio);
    }

    public static Component baseOnlyDamageText(String label, Kind kind, double minRatio, double maxRatio) {
        return Component.text(label).hoverEvent(HoverEvent.showText(
                formulaTooltip(kind, minRatio, maxRatio, true)));
    }

    /**
     * 悬停公式正文（五类字段全部显示，默认值不省略）。
     */
    public static Component formulaTooltip(Kind kind, double minRatio, double maxRatio, boolean baseOnly) {
        boolean ranged = Math.abs(maxRatio - minRatio) > 1.0E-9d;
        String baseLabel = kind.isSpecial() ? "基础特殊值攻击力" : "基础攻击力";
        String attackLabel = kind.isSpecial() ? "特殊值攻击力加成" : "攻击力加成";
        Component text = Component.text(kind.label()
                        + (baseOnly ? "（BASE_ONLY：只吃" + baseLabel + "）" : ""))
                .color(NamedTextColor.WHITE)
                .append(Component.newline())
                .append(Component.text(baseLabel + " " + format(base(kind)))
                        .color(NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text(attackLabel + " +0" + (baseOnly ? "（不吃）" : ""))
                        .color(NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("技能倍率 " + ratioText(minRatio, maxRatio, ranged))
                        .color(NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("最终结算倍率 ×1.0" + (baseOnly ? "（不吃）" : ""))
                        .color(NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("最终结算额外增伤 +0" + (baseOnly ? "（不吃）" : ""))
                        .color(NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text("= " + formulaLine(kind, baseLabel, minRatio, maxRatio, ranged, baseOnly))
                        .color(NamedTextColor.WHITE));
        return text;
    }

    private static String formulaLine(Kind kind, String baseLabel, double minRatio, double maxRatio,
                                      boolean ranged, boolean baseOnly) {
        if (baseOnly) {
            if (ranged) {
                return baseLabel + " " + format(base(kind)) + " " + ratioText(minRatio, maxRatio, true)
                        + " = " + formatResultRange(kind, minRatio, maxRatio);
            }
            return baseLabel + " " + format(base(kind)) + " " + ratioText(minRatio, maxRatio, false)
                    + " = " + formatResult(kind, resolveBaseOnly(kind, minRatio));
        }
        if (ranged) {
            return "[(" + format(base(kind)) + "+0) " + ratioText(minRatio, maxRatio, true)
                    + "] × 1.0 + 0 = " + formatResultRange(kind, minRatio, maxRatio);
        }
        return "[(" + format(base(kind)) + "+0) " + ratioText(minRatio, maxRatio, false) + "] × 1.0 + 0 = "
                + formatResult(kind, resolveNormal(kind, minRatio, 0d, 0d, 1d, 1d, 0d));
    }

    private static String formatResultRange(Kind kind, double minRatio, double maxRatio) {
        double min = kind.isSpecial()
                ? finishSpecialInt(BASE_SPECIAL * minRatio)
                : resolveBaseOnly(kind, minRatio);
        double max = kind.isSpecial()
                ? finishSpecialInt(BASE_SPECIAL * maxRatio)
                : resolveBaseOnly(kind, maxRatio);
        return format(min) + " ~ " + format(max);
    }

    private static String formatResult(Kind kind, double value) {
        return kind.isSpecial() ? Integer.toString((int) value) : format(value);
    }

    private static String ratioText(double min, double max, boolean ranged) {
        return ranged ? "×" + formatRatio(min) + "~" + formatRatio(max) : "×" + formatRatio(min);
    }

    private static String formatRatio(double ratio) {
        return String.format(Locale.ROOT, "%.1f", ratio);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
