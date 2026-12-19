package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 「特克」体系的跨实例「真理」全局内存账本，带惰性过期清扫，不做阵营判定与副作用。 */
public final class TekTruth {

    private TekTruth() {
    }

    // ===== 常量与存储 =====

    public static final int UNLOCK_THRESHOLD = 10;

    public static final int MAX_LAYERS = 99;

    private static final long STALE_MILLIS = 3L * 60L * 1000L;

    private static final Map<UUID, Entry> LEDGER = new ConcurrentHashMap<>();

    /** 单条真理账目，所有复合操作在条目同步锁内完成。 */
    private static final class Entry {
        private int layers;
        private long touchedAt;

        private Entry(int layers, long touchedAt) {
            this.layers = layers;
            this.touchedAt = touchedAt;
        }
    }

    // ===== 写入操作 =====

    /** 为目标叠加指定层数真理并返回叠加后层数。 */
    public static int add(UUID target, int amount) {
        if (target == null || amount == 0) {
            return layersOf(target);
        }
        long now = System.currentTimeMillis();
        Entry entry = LEDGER.computeIfAbsent(target, key -> new Entry(0, now));
        synchronized (entry) {
            entry.touchedAt = now;
            entry.layers = clamp(entry.layers + amount);
            if (entry.layers <= 0) {
                LEDGER.remove(target);
                return 0;
            }
            return entry.layers;
        }
    }

    public static int addOne(UUID target) {
        return add(target, 1);
    }

    public static int clearOne(UUID target) {
        if (target == null) {
            return 0;
        }
        Entry removed = LEDGER.remove(target);
        if (removed == null) {
            return 0;
        }
        synchronized (removed) {
            return removed.layers;
        }
    }

    /** 清空全场所有真理层数并返回被清除的总层数。 */
    public static int clearAll() {
        int total = 0;
        for (UUID key : new ArrayList<>(LEDGER.keySet())) {
            total += clearOne(key);
        }
        return total;
    }

    // ===== 查询与维护 =====

    public static int layersOf(UUID target) {
        if (target == null) {
            return 0;
        }
        Entry entry = LEDGER.get(target);
        if (entry == null) {
            return 0;
        }
        synchronized (entry) {
            return entry.layers;
        }
    }

    /** 判断场上是否存在真理层数不低于阈值的角色，并顺带清理过期条目。 */
    public static boolean anyAtLeast(int threshold) {
        expireStale();
        for (Entry entry : LEDGER.values()) {
            synchronized (entry) {
                if (entry.layers >= threshold) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isUnlocked() {
        return anyAtLeast(UNLOCK_THRESHOLD);
    }

    /** 返回当前全部真理目标及层数的不可变快照列表。 */
    public static List<Target> snapshot() {
        expireStale();
        List<Target> result = new ArrayList<>();
        for (Map.Entry<UUID, Entry> e : LEDGER.entrySet()) {
            synchronized (e.getValue()) {
                if (e.getValue().layers > 0) {
                    result.add(new Target(e.getKey(), e.getValue().layers));
                }
            }
        }
        return List.copyOf(result);
    }

    public static int size() {
        return LEDGER.size();
    }

    public static void resetForTest() {
        LEDGER.clear();
    }

    public record Target(UUID playerId, int layers) {
    }

    private static int clamp(int value) {
        if (value < 0) {
            return 0;
        }
        return Math.min(value, MAX_LAYERS);
    }

    private static void expireStale() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Entry> e : LEDGER.entrySet()) {
            synchronized (e.getValue()) {
                if (now - e.getValue().touchedAt > STALE_MILLIS) {
                    LEDGER.remove(e.getKey());
                }
            }
        }
    }
}
