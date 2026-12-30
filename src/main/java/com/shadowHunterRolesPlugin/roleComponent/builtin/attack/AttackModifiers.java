package com.shadowHunterRolesPlugin.roleComponent.builtin.attack;

import org.bukkit.Bukkit;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * **攻击力 / 最终结算修正账本**（2026-11-11 需求）。
 *
 * <p>跨角色实例的"加减攻击力"与"最终结算倍率 / 最终结算额外增伤"都住在这里：
 * 被削弱/被增益的玩家可能装着别的角色实例，组件查找面只覆盖本实例，因此必须有一份玩家无关的账本。
 *
 * <h2>三类修正</h2>
 * <ul>
 *   <li>{@link Type#ATTACK_MODIFIER}：攻击力加成/减少（固定值，进公式括号内）；</li>
 *   <li>{@link Type#FINAL_RATIO}：最终结算倍率（加法百分比，例如 {@code 0.2} 表示额外 +20%，总倍率 = 1 + Σ）；</li>
 *   <li>{@link Type#FINAL_EXTRA}：最终结算额外增伤（固定值，加在最后）；</li>
 *   <li>{@link Type#INCOMING_FINAL_RATIO}：<b>受击方</b>最终结算倍率（护甲增幅 / 破甲），
 *       由 {@code VitalsComponent} 在伤害原语里读取。</li>
 * </ul>
 *
 * <h2>叠加 / 到期口径</h2>
 * <ul>
 *   <li>同一玩家 + 同一 {@code sourceKey} 只留一条（后写覆盖前写）⇒ 重复命中只刷新时长，不叠层；</li>
 *   <li>不同 {@code sourceKey} 各自叠加（不同技能/不同来源的增益可以共存）；</li>
 *   <li>到期即不在读取结果里出现（读取时顺手清理）；玩家死亡/角色清除时由调用方 {@link #clear(UUID)}。</li>
 * </ul>
 *
 * <p>本类不注册任何任务、不持有组件引用；读取 <b>只在伤害结算/描述渲染时</b>发生。
 */
public final class AttackModifiers {

    /** 修正类型。 */
    public enum Type {
        /** 攻击力加成/减少（固定值，括号内）。 */
        ATTACK_MODIFIER,
        /** 最终结算倍率（加法百分比：0.2 = +20%）。 */
        FINAL_RATIO,
        /** 最终结算额外增伤（固定值，最后加）。 */
        FINAL_EXTRA,
        /**
         * **受击方最终结算倍率**（2026-11-11 震颤角色需求）：
         * 由受害者/护甲状态写入，读取在 {@code VitalsComponent} 伤害原语里（不是攻击方公式）。
         * 0.15 = 受到伤害 +15%；-0.15 = 受到伤害 -15%。
         */
        INCOMING_FINAL_RATIO
    }

    /** 一条修正。{@code kind == null} 表示对所有伤害类型生效。 */
    private record Entry(Type type, AttackPower.Kind kind, double amount, int untilTick) {
    }

    private static final Map<UUID, Map<String, Entry>> ENTRIES = new ConcurrentHashMap<>();

    private AttackModifiers() {
    }

    /**
     * 写入/刷新一条修正。
     *
     * @param playerId  目标玩家
     * @param sourceKey 来源键（同一来源覆盖，不同来源叠加）
     * @param type      修正类型
     * @param kind      伤害类型；{@code null} = 所有类型
     * @param amount    数值（ATTACK_MODIFIER / FINAL_EXTRA 为固定值；FINAL_RATIO 为加法百分比）
     * @param untilTick 到期刻（{@code Bukkit.getCurrentTick()} 口径）
     */
    public static void set(UUID playerId, String sourceKey, Type type, AttackPower.Kind kind,
                           double amount, int untilTick) {
        if (playerId == null || sourceKey == null || type == null) {
            return;
        }
        ENTRIES.computeIfAbsent(playerId, ignored -> new ConcurrentHashMap<>())
                .put(sourceKey, new Entry(type, kind, amount, untilTick));
    }

    /** 移除一条修正。 */
    public static void remove(UUID playerId, String sourceKey) {
        if (playerId == null || sourceKey == null) {
            return;
        }
        Map<String, Entry> entries = ENTRIES.get(playerId);
        if (entries == null) {
            return;
        }
        entries.remove(sourceKey);
        if (entries.isEmpty()) {
            ENTRIES.remove(playerId, entries);
        }
    }

    /** 清掉某玩家的全部修正（死亡 / 角色清除）。 */
    public static void clear(UUID playerId) {
        if (playerId != null) {
            ENTRIES.remove(playerId);
        }
    }

    // ───────── 读口（带 now，便于离线单测） ─────────

    public static double attackModifier(UUID playerId, AttackPower.Kind kind, int now) {
        return sum(playerId, Type.ATTACK_MODIFIER, kind, now);
    }

    public static double finalRatio(UUID playerId, int now) {
        return 1.0d + sum(playerId, Type.FINAL_RATIO, null, now);
    }

    public static double finalExtra(UUID playerId, int now) {
        return sum(playerId, Type.FINAL_EXTRA, null, now);
    }

    /**
     * **受击方**最终结算倍率（1.0 = 不增不减）。
     * <p>只统计 {@link Type#INCOMING_FINAL_RATIO} 条目；{@code kind} 精确匹配，
     * {@code kind == null} 的条目对所有伤害类型生效（护甲增幅）。
     */
    public static double incomingFinalRatio(UUID victimId, AttackPower.Kind kind, int now) {
        return 1.0d + sum(victimId, Type.INCOMING_FINAL_RATIO, kind, now);
    }

    /** 读口（运行期）：当前刻取 {@link Bukkit#getCurrentTick()}。 */
    public static double attackModifier(UUID playerId, AttackPower.Kind kind) {
        return attackModifier(playerId, kind, nowTick());
    }

    public static double finalRatio(UUID playerId) {
        return finalRatio(playerId, nowTick());
    }

    public static double finalExtra(UUID playerId) {
        return finalExtra(playerId, nowTick());
    }

    /** 受击方最终结算倍率（运行期）：当前刻取 {@link Bukkit#getCurrentTick()}。 */
    public static double incomingFinalRatio(UUID victimId, AttackPower.Kind kind) {
        return incomingFinalRatio(victimId, kind, nowTick());
    }

    private static double sum(UUID playerId, Type type, AttackPower.Kind kind, int now) {
        if (playerId == null) {
            return 0d;
        }
        Map<String, Entry> entries = ENTRIES.get(playerId);
        if (entries == null || entries.isEmpty()) {
            return 0d;
        }
        double total = 0d;
        Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Entry> current = iterator.next();
            Entry entry = current.getValue();
            if (entry.untilTick() <= now) {
                iterator.remove();
                continue;
            }
            if (entry.type() != type) {
                continue;
            }
            if (kind != null && entry.kind() != null && entry.kind() != kind) {
                continue;
            }
            total += entry.amount();
        }
        if (entries.isEmpty()) {
            ENTRIES.remove(playerId, entries);
        }
        return total;
    }

    private static int nowTick() {
        try {
            return Bukkit.getCurrentTick();
        } catch (Throwable ignored) {
            // 离线单测 / 无服务器上下文：视为 0，不产生任何修正
            return 0;
        }
    }

    /** 测试/诊断用：当前账本条数。 */
    public static int size(UUID playerId) {
        if (playerId == null) {
            return 0;
        }
        Map<String, Entry> entries = ENTRIES.get(playerId);
        return entries == null ? 0 : entries.size();
    }

    /** 测试用：清空全部账本。 */
    public static void clearAllForTests() {
        ENTRIES.clear();
    }
}
