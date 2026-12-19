package com.shadowHunterRolesPlugin.platform;

import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * 基于 Paper {@link GlobalRegionScheduler} 的 {@link Scheduler} 实现。
 */
public final class BukkitSchedulerAdapter implements Scheduler {

    private final Plugin plugin;

    public BukkitSchedulerAdapter(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Task run(Runnable task) {
        return wrap(Bukkit.getGlobalRegionScheduler().run(plugin, scheduledTask -> task.run()));
    }

    @Override
    public Task runLater(Runnable task, long delayTicks) {
        return wrap(Bukkit.getGlobalRegionScheduler().runDelayed(plugin, scheduledTask -> task.run(), delayTicks));
    }

    @Override
    public Task runRepeating(Runnable task, long initialDelayTicks, long periodTicks) {
        // GlobalRegionScheduler 要求 initialDelay >= 1
        long normalisedInitialDelay = Math.max(1L, initialDelayTicks);
        return wrap(Bukkit.getGlobalRegionScheduler().runAtFixedRate(
                plugin, scheduledTask -> task.run(), normalisedInitialDelay, periodTicks));
    }

    private static Task wrap(ScheduledTask scheduledTask) {
        return new Task() {
            @Override
            public void cancel() {
                scheduledTask.cancel();
            }

            @Override
            public boolean isCancelled() {
                return scheduledTask.isCancelled();
            }
        };
    }
}
