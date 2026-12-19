package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** 「芹泽沙耶香」体系的跨实例「影稳态失衡」全局账本，维护最高 30 点失衡层数、满层触发 20 秒失衡爆发（期间禁止叠层、每秒结算 1 拍）以及 10 秒未叠层后每 0.3 秒退 1 层的闲置消退。 */
public final class SayakaImbalance {

    private SayakaImbalance() {
    }

    // ===== 数值常量 =====

    public static final int MAX = 30;

    public static final int BURST_TICKS = 400;

    public static final int BURST_DRAIN_INTERVAL = 20;

    public static final int BURST_DRAIN_COUNT = BURST_TICKS / BURST_DRAIN_INTERVAL;

    /** 闲置消退起算时长（10 秒），从最后一次成功叠层开始计算。 */
    public static final int DECAY_IDLE_TICKS = 200;

    public static final int DECAY_INTERVAL_TICKS = 6;

    private static final long STALE_MILLIS = 3L * 60L * 1000L;

    private static final Map<UUID, Entry> LEDGER = new ConcurrentHashMap<>();

    /** 单条失衡账目，所有复合读写均在条目同步锁内完成。 */
    private static final class Entry {
        private int amount;
        private int burstUntilTick;
        private int burstStartTick;
        private boolean startProcessed;
        private int drainedCount;
        private UUID burstOwner;
        private int lastStackTick;
        private long touchedAt;

        private Entry(long nowMillis) {
            this.touchedAt = nowMillis;
        }
    }

    // ===== 结果载荷 =====

    /** 单次叠层结算结果。 */
    public record AddResult(int before, int after, boolean triggered, boolean blockedDuringBurst) {
    }

    /** 只读失衡账目快照。 */
    public record View(UUID target, int amount, int burstUntilTick, int burstStartTick,
                       boolean startProcessed, int drainedCount, UUID burstOwner) {
    }

    /** 单次闲置消退事件。 */
    public record DecayEvent(UUID target, int before, int after) {
    }

    // ===== 写入与清扫 =====

    /** 叠加失衡层数，满 {@value #MAX} 时归零并触发爆发，爆发期间忽略新叠层。 */
    public static AddResult add(UUID target, int amount, int nowTick, UUID owner) {
        if (target == null || amount <= 0) {
            return new AddResult(0, 0, false, false);
        }
        Entry entry = LEDGER.computeIfAbsent(target, key -> new Entry(System.currentTimeMillis()));
        synchronized (entry) {
            entry.touchedAt = System.currentTimeMillis();
            if (isBursting(entry, nowTick)) {
                return new AddResult(entry.amount, entry.amount, false, true);
            }
            entry.lastStackTick = nowTick;
            int before = entry.amount;
            int after = Math.min(MAX, before + amount);
            if (after >= MAX) {
                entry.amount = 0;
                entry.burstStartTick = nowTick;
                entry.burstUntilTick = nowTick + BURST_TICKS;
                entry.startProcessed = false;
                entry.drainedCount = 0;
                entry.burstOwner = owner;
                return new AddResult(before, 0, true, false);
            }
            entry.amount = after;
            return new AddResult(before, after, false, false);
        }
    }

    public static void markStartProcessed(UUID target) {
        Entry entry = target == null ? null : LEDGER.get(target);
        if (entry == null) {
            return;
        }
        synchronized (entry) {
            entry.startProcessed = true;
            entry.touchedAt = System.currentTimeMillis();
        }
    }

    public static void markDrained(UUID target) {
        Entry entry = target == null ? null : LEDGER.get(target);
        if (entry == null) {
            return;
        }
        synchronized (entry) {
            if (entry.drainedCount < BURST_DRAIN_COUNT) {
                entry.drainedCount++;
            }
            entry.touchedAt = System.currentTimeMillis();
        }
    }

    /** 目标死亡时提前结束失衡爆发并清零全部爆发进度与层数。 */
    public static void endBurst(UUID target) {
        Entry entry = target == null ? null : LEDGER.get(target);
        if (entry == null) {
            return;
        }
        synchronized (entry) {
            entry.amount = 0;
            entry.burstUntilTick = 0;
            entry.burstStartTick = 0;
            entry.startProcessed = false;
            entry.drainedCount = 0;
            entry.burstOwner = null;
            entry.lastStackTick = 0;
            entry.touchedAt = System.currentTimeMillis();
        }
    }

    public static void clear(UUID target) {
        if (target != null) {
            endBurst(target);
            LEDGER.remove(target);
        }
    }

    /** 周期清扫离线、死亡、空条目或久未触碰的账目，须在每刻早退守卫前调用。 */
    public static void sweep(int nowTick, Predicate<UUID> isGone) {
        long nowMillis = System.currentTimeMillis();
        List<UUID> removal = new ArrayList<>();
        for (Map.Entry<UUID, Entry> pair : LEDGER.entrySet()) {
            UUID target = pair.getKey();
            Entry entry = pair.getValue();
            boolean gone;
            boolean idleEmpty;
            boolean stale;
            synchronized (entry) {
                gone = isGone != null && isGone.test(target);
                idleEmpty = !isBursting(entry, nowTick) && entry.amount <= 0;
                stale = !isBursting(entry, nowTick) && nowMillis - entry.touchedAt > STALE_MILLIS;
            }
            if (gone || idleEmpty || stale) {
                removal.add(target);
            }
        }
        for (UUID target : removal) {
            LEDGER.remove(target);
        }
    }

    /** 推进全部非爆发条目的闲置消退，返回本刻发生消退的事件列表。 */
    public static List<DecayEvent> decay(int nowTick) {
        List<DecayEvent> events = new ArrayList<>();
        for (Map.Entry<UUID, Entry> pair : LEDGER.entrySet()) {
            Entry entry = pair.getValue();
            synchronized (entry) {
                if (entry.amount <= 0 || isBursting(entry, nowTick)) {
                    continue;
                }
                int after = decayedAmount(entry.amount, nowTick, entry.lastStackTick);
                if (after < entry.amount) {
                    int before = entry.amount;
                    entry.amount = after;
                    events.add(new DecayEvent(pair.getKey(), before, after));
                }
            }
        }
        return events;
    }

    // ===== 查询读口 =====

    public static boolean isBursting(UUID target, int nowTick) {
        Entry entry = target == null ? null : LEDGER.get(target);
        if (entry == null) {
            return false;
        }
        synchronized (entry) {
            return isBursting(entry, nowTick);
        }
    }

    public static int amountOf(UUID target) {
        Entry entry = target == null ? null : LEDGER.get(target);
        if (entry == null) {
            return 0;
        }
        synchronized (entry) {
            return entry.amount;
        }
    }

    public static List<View> snapshot() {
        List<View> views = new ArrayList<>();
        for (Map.Entry<UUID, Entry> pair : LEDGER.entrySet()) {
            Entry entry = pair.getValue();
            synchronized (entry) {
                views.add(new View(pair.getKey(), entry.amount, entry.burstUntilTick, entry.burstStartTick,
                        entry.startProcessed, entry.drainedCount, entry.burstOwner));
            }
        }
        return views;
    }

    public static int size() {
        return LEDGER.size();
    }

    // ===== 纯函数 =====

    private static boolean isBursting(Entry entry, int nowTick) {
        return entry.burstUntilTick > nowTick;
    }

    public static int triggersBurst(int current, int amount) {
        return Math.min(MAX, Math.max(0, current) + Math.max(0, amount)) >= MAX ? 1 : 0;
    }

    /** 按爆发已过刻数计算应到达的每秒结算总拍数，用于掉刻补结。 */
    public static int drainTargetFor(int elapsedTicks, int drained) {
        int target = Math.max(0, elapsedTicks) / BURST_DRAIN_INTERVAL;
        return Math.max(Math.max(0, drained), Math.min(BURST_DRAIN_COUNT, target));
    }

    /** 根据当前层数、当前刻与最后叠层刻计算闲置消退后的剩余层数。 */
    public static int decayedAmount(int amount, int nowTick, int lastStackTick) {
        int current = Math.max(0, amount);
        if (current <= 0) {
            return 0;
        }
        int idle = nowTick - lastStackTick;
        if (idle < DECAY_IDLE_TICKS) {
            return current;     
        }
        int steps = 1 + (idle - DECAY_IDLE_TICKS) / DECAY_INTERVAL_TICKS;
        return Math.max(0, current - steps);
    }
}
