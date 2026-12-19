package com.shadowHunterRolesPlugin.platform;

/**
 * 调度器抽象端口，底层由 {@link BukkitSchedulerAdapter} 适配到 Paper 的 {@code GlobalRegionScheduler}。
 * {@code initialDelayTicks <= 0} 会在实现层归一为 1 tick。
 */
public interface Scheduler {

    Task run(Runnable task);

    Task runLater(Runnable task, long delayTicks);

    Task runRepeating(Runnable task, long initialDelayTicks, long periodTicks);
}
