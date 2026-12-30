package com.shadowHunterRolesPlugin.roleComponent.custom.matina;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 马提娜的**持续伤害（中毒 / 凋零）无敌帧清除器**（2026-11-14 用户需求）。
 *
 * <h2>要解决什么</h2>
 * 原版中毒 / 凋零每跳伤害会给目标留下受伤无敌帧（`noDamageTicks`），效果持续期间目标
 * 频繁处于"打不动"的窗口；用户实测：被毒/凋零的敌人有长时间无敌帧，普攻与其它伤害会被吞。
 *
 * <h2>做法</h2>
 * 马提娜给敌人上毒 / 凋零时登记 UUID + 到期刻；{@code MatinaKuangPassive.update()} 每刻
 * 调用 {@link #tick()}，对仍在毒/凋零中的目标把 {@code noDamageTicks} 清零。
 * 只处理**被马提娜登记过**的目标，不影响其它角色的普通受击节奏。
 *
 * <h2>边界</h2>
 * 目标下线 / 死亡 / 毒与凋零都不在身上 / 到期 ⇒ 自动移除登记；无任务、无组件引用。
 */
public final class MatinaDotTracker {

    /** 目标 UUID → 到期刻（绝对刻）。 */
    private static final Map<UUID, Integer> UNTIL_TICK = new ConcurrentHashMap<>();

    private MatinaDotTracker() {
    }

    /** 给目标登记一次"毒 / 凋零期间清无敌帧"的窗口。 */
    public static void track(Player target, int durationTicks) {
        if (target == null || durationTicks <= 0) {
            return;
        }
        int until = Bukkit.getCurrentTick() + durationTicks;
        UNTIL_TICK.merge(target.getUniqueId(), until, Math::max);
    }

    /** 每刻清理：仍在毒/凋零中的目标，受击无敌帧归零。 */
    public static void tick() {
        if (UNTIL_TICK.isEmpty()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        Iterator<Map.Entry<UUID, Integer>> iterator = UNTIL_TICK.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            Player target = Bukkit.getPlayer(entry.getKey());
            if (target == null || !target.isOnline() || target.isDead()) {
                iterator.remove();
                continue;
            }
            boolean expired = entry.getValue() <= now;
            boolean hasDot = target.hasPotionEffect(PotionEffectType.POISON)
                    || target.hasPotionEffect(PotionEffectType.WITHER);
            if (expired || !hasDot) {
                // 收尾也清一次：最后一跳毒/凋零留下的无敌帧不要残留
                target.setNoDamageTicks(0);
                iterator.remove();
                continue;
            }
            target.setNoDamageTicks(0);
        }
    }

    /** 测试 / 诊断用：当前登记数。 */
    public static int size() {
        return UNTIL_TICK.size();
    }

    /** 测试用：清空登记。 */
    public static void clearForTests() {
        UNTIL_TICK.clear();
    }
}
