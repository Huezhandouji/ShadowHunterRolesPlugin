package com.shadowHunterRolesPlugin.roleComponent.builtin.damagenumber;

import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;

/**
 * 伤害数字的**样式纯函数**：类型 / 数值 / 倍率 → 「文本 + 颜色 + 粗细 + 缩放」。
 *
 * <h2>为什么单独成类</h2>
 * 这一层全是纯函数（不碰 Bukkit、不碰实体），因此可以离线单测把口径钉死 ——
 * 这堆规则（前缀顺序、灰化三档、放大曲线）写错时**不会报错**，只会"看起来不对"。
 *
 * <h2>规则速查</h2>
 * <ul>
 *   <li>前缀顺序：{@code ☄ 破甲 → ✖ 暴击 → 〼 减伤 → 类型符号 → 数值 [→ ✝ 致死]}；</li>
 *   <li>类型：物理 {@code ＊} 红 / 弹射 {@code ➷} 橙 / 爆炸 {@code ☆} 白 / 真伤 {@code ✟} 青 / 特殊值 {@code ☣} 紫；</li>
 *   <li>基础一律**加粗**；衰减档 ③ 才取消加粗；</li>
 *   <li>衰减：incoming ≥ 1 且无抗性 ⇒ 无；{@code (0.75,1)} 或抗性 I ⇒ 变淡；{@code [0.5,0.75)} 或抗性 II ⇒ 变灰；
 *       {@code <0.5} 或抗性 III+ ⇒ 全灰 + 取消加粗（取两者更严重的一档）；</li>
 *   <li>最终值 {@code < 2} ⇒ 纯灰（覆盖类型色，仍加粗，不再叠衰减）；</li>
 *   <li>放大：受击方 {@code incoming > 1}、动态倍率（暴击）{@code > 1}、攻击方最终倍率 {@code > 0}
 *       各加 0.35×超出量，总封顶 2.0。</li>
 * </ul>
 */
public final class DamageNumberStyle {

    // ───────── 符号 ─────────

    public static final String MARK_PHYSICAL = "＊";
    public static final String MARK_PROJECTILE = "➷";
    public static final String MARK_EXPLOSION = "☆";
    public static final String MARK_TRUE = "✟";
    public static final String MARK_SPECIAL = "☣";
    public static final String MARK_ARMOR_BREAK = "☄";
    public static final String MARK_CRITICAL = "✖";
    public static final String MARK_REDUCED = "〼";
    public static final String MARK_HEAL = "✚";
    public static final String MARK_SANTE = "◈";
    public static final String MARK_LETHAL = "✝";

    // ───────── 颜色（0xRRGGBB） ─────────

    public static final int COLOR_PHYSICAL = 0xFF3B30;
    public static final int COLOR_PROJECTILE = 0xFF9F0A;
    public static final int COLOR_EXPLOSION = 0xFFFFFF;
    public static final int COLOR_TRUE = 0x00E5FF;
    public static final int COLOR_SPECIAL = 0xB44BFF;
    public static final int COLOR_HEAL = 0x4CE65A;
    public static final int COLOR_SANTE = 0xFFE44D;
    public static final int COLOR_GRAY = 0x9E9E9E;

    /** 低于这个数值一律纯灰（需求原话："造成伤害低于 2 的统一用灰色"）。 */
    public static final int LOW_DAMAGE = 2;

    /** 一档放大 / 衰减的斜率（0.35 = 每 100% 倍率放大 35%）。 */
    private static final double BOOST_SLOPE = 0.35d;
    /** 放大封顶。 */
    private static final double BOOST_CAP = 2.0d;
    /** 「变淡」档的亮度系数。 */
    private static final double DIM_FACTOR = 0.65d;

    /**
     * 一段数字的成品样式。
     *
     * @param text  完整文本（前缀 + 符号 + 数字 + 可选后缀）
     * @param rgb   颜色（{@code 0xRRGGBB}；调用方自行补 alpha）
     * @param bold  是否加粗
     * @param scale 缩放（1.0 = 基准；配合组件自己的基准缩放）
     */
    public record Spec(String text, int rgb, boolean bold, float scale) {
    }

    private DamageNumberStyle() {
    }

    // ───────── 数值：整数化与取整口径 ─────────

    /**
     * **实际扣血量 → 显示整数**：与技能描述的文本血量**同一套收口**
     * （{@link AttackPower#finish} = 四舍五入到 0.1 + 保底 1；特殊值走 7 舍 8 入）。
     *
     * @return 显示值；{@code <= 0} 表示"不值得显示"（完全被吸收 / 无效伤害）
     */
    public static int displayAmount(AttackPower.Kind kind, double dealt) {
        if (kind == null || dealt <= 0d) {
            return 0;
        }
        double finished = AttackPower.finish(kind, dealt);
        return kind.isSpecial() ? (int) finished : (int) Math.round(finished);
    }

    // ───────── 伤害数字 ─────────

    /**
     * 组装一段伤害数字。
     *
     * @param kind               伤害类型
     * @param value              显示值（已在 {@link #displayAmount} 里整数化）
     * @param incomingRatio      受击方 {@code INCOMING_FINAL_RATIO}（{@code 1.0} = 无修正）
     * @param dynamicMultiplier  攻击方动态倍率（暴击等；{@code 1.0} = 无）
     * @param attackerFinalRatio 攻击方最终倍率（加法百分比；{@code 0} = 无）
     * @param resistanceLevel    受击方抗性药水等级（{@code 0} = 无；I~V = 1~5）
     * @param lethal             这一下是否致死
     */
    public static Spec damage(AttackPower.Kind kind, int value, double incomingRatio,
                              double dynamicMultiplier, double attackerFinalRatio,
                              int resistanceLevel, boolean lethal) {
        //★ 2026-11-14 用户口径：真实伤害 / 特殊值伤害不吃抗性效果 ⇒ 抗性等级对它们不参与
        //  变色与〼前缀（抗性药水本来也不减这两类伤害）。
        boolean ignoresResistance = kind == AttackPower.Kind.TRUE
                || kind == AttackPower.Kind.SPECIAL;
        int effectiveResistance = ignoresResistance ? 0 : resistanceLevel;
        boolean lowDamage = value < LOW_DAMAGE;
        int rgb = lowDamage ? COLOR_GRAY : colorOf(kind);
        boolean bold = true;

        if (!lowDamage) {
            int tier = degradeTier(incomingRatio, effectiveResistance);
            if (tier == 1) {
                rgb = dim(rgb, DIM_FACTOR);
            } else if (tier == 2) {
                rgb = mixGray(rgb, 0.70d);
            } else if (tier >= 3) {
                rgb = mixGray(rgb, 1d);
                bold = false;
            }
        }

        StringBuilder text = new StringBuilder(8);
        if (incomingRatio > 1d) {
            text.append(MARK_ARMOR_BREAK);
        }
        if (dynamicMultiplier > 1d) {
            text.append(MARK_CRITICAL);
        }
        if (incomingRatio < 1d || effectiveResistance > 0) {
            text.append(MARK_REDUCED);
        }
        text.append(glyphOf(kind)).append(value);
        if (lethal) {
            text.append(MARK_LETHAL);
        }
        return new Spec(text.toString(), rgb, bold,
                scaleOf(incomingRatio, dynamicMultiplier, attackerFinalRatio));
    }

    /** 生命恢复：{@code ✚N}。 */
    public static Spec heal(int value) {
        return new Spec(MARK_HEAL + Math.max(0, value), COLOR_HEAL, true, 1f);
    }

    /** 特殊值恢复：{@code ◈N}。 */
    public static Spec santeGain(int value) {
        return new Spec(MARK_SANTE + Math.max(0, value), COLOR_SANTE, true, 1f);
    }

    // ───────── 纯计算件（单测直接打） ─────────

    /**
     * 衰减档位（0 = 无衰减）：取「受击方倍率」与「抗性药水等级」里**更严重**的一档。
     * <p>抗性 I → 1 / II → 2 / III 及以上 → 3（IV、V 同 III）。
     */
    public static int degradeTier(double incomingRatio, int resistanceLevel) {
        int fromRatio;
        if (incomingRatio >= 1d) {
            fromRatio = 0;
        } else if (incomingRatio < 0.5d) {
            fromRatio = 3;
        } else if (incomingRatio < 0.75d) {
            fromRatio = 2;
        } else {
            fromRatio = 1;
        }
        int fromResistance = Math.clamp(resistanceLevel, 0, 3);
        return Math.max(fromRatio, fromResistance);
    }

    /** 放大系数（{@code 1.0} = 不放大，封顶 {@value #BOOST_CAP}）。 */
    public static float scaleOf(double incomingRatio, double dynamicMultiplier, double attackerFinalRatio) {
        double boost = 0d;
        if (incomingRatio > 1d) {
            boost += BOOST_SLOPE * (incomingRatio - 1d);
        }
        if (dynamicMultiplier > 1d) {
            boost += BOOST_SLOPE * (dynamicMultiplier - 1d);
        } else if (attackerFinalRatio > 0d) {
            //暴击与本条不叠加（同一个"自身增伤"维度，取更明显的那个）
            boost += BOOST_SLOPE * Math.min(attackerFinalRatio, 1d);
        }
        return (float) Math.min(BOOST_CAP, 1d + boost);
    }

    /** 类型 → 符号（未知类型回 {@code ?}，不抛异常 —— 数字显示不值得让整角色下线）。 */
    public static String glyphOf(AttackPower.Kind kind) {
        if (kind == null) {
            return "?";
        }
        return switch (kind) {
            case PHYSICAL -> MARK_PHYSICAL;
            case PROJECTILE -> MARK_PROJECTILE;
            case EXPLOSION -> MARK_EXPLOSION;
            case TRUE -> MARK_TRUE;
            case SPECIAL -> MARK_SPECIAL;
        };
    }

    /** 类型 → 颜色。 */
    public static int colorOf(AttackPower.Kind kind) {
        if (kind == null) {
            return COLOR_GRAY;
        }
        return switch (kind) {
            case PHYSICAL -> COLOR_PHYSICAL;
            case PROJECTILE -> COLOR_PROJECTILE;
            case EXPLOSION -> COLOR_EXPLOSION;
            case TRUE -> COLOR_TRUE;
            case SPECIAL -> COLOR_SPECIAL;
        };
    }

    /** 变淡：把每个通道乘一个系数（Minecraft 文本不支持 alpha，只能压亮度）。 */
    public static int dim(int rgb, double factor) {
        double f = Math.clamp(factor, 0d, 1d);
        int r = (int) Math.round(((rgb >> 16) & 0xFF) * f);
        int g = (int) Math.round(((rgb >> 8) & 0xFF) * f);
        int b = (int) Math.round((rgb & 0xFF) * f);
        return (r << 16) | (g << 8) | b;
    }

    /** 变灰：按比例向 {@link #COLOR_GRAY} 混合（{@code amount=1} ⇒ 全灰）。 */
    public static int mixGray(int rgb, double amount) {
        double a = Math.clamp(amount, 0d, 1d);
        int gr = (COLOR_GRAY >> 16) & 0xFF;
        int gg = (COLOR_GRAY >> 8) & 0xFF;
        int gb = COLOR_GRAY & 0xFF;
        int r = (int) Math.round(((rgb >> 16) & 0xFF) * (1d - a) + gr * a);
        int g = (int) Math.round(((rgb >> 8) & 0xFF) * (1d - a) + gg * a);
        int b = (int) Math.round((rgb & 0xFF) * (1d - a) + gb * a);
        return (r << 16) | (g << 8) | b;
    }
}
