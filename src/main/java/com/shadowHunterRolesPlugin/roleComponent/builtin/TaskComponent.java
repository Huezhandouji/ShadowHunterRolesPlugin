package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 任务调度组件，按请求组件归属统一排定与回收 Paper 全局调度任务，并在实例销毁时兜底全清。 */
public class TaskComponent extends RoleComponent {

    public static final String ID = "tasks";

    private static final String PLUGIN_NAME = "ShadowHunterRolesPlugin";

    private final Map<ScheduledTask, RoleComponent> live = new LinkedHashMap<>();

    public TaskComponent(String id, ComponentServicesPort services) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<TaskComponent> {

        public Specification() {
            super("Task");
        }

        @Override
        public TaskComponent create(String id, ComponentServicesPort services) {
            return new TaskComponent(id, services);
        }
    }

    // ===== 调度接口 =====

    /** 在下一 tick 执行一次任务。 */
    public ScheduledHandle addSchedule(RoleComponent requester, Runnable task) {
        return schedule(requester, scheduler().run(plugin(), ignored -> task.run()));
    }

    /** 延迟指定刻数后执行一次任务。 */
    public ScheduledHandle addScheduleLater(RoleComponent requester, long delayTicks, Runnable task) {
        return schedule(requester, scheduler().runDelayed(plugin(), ignored -> task.run(), delayTicks));
    }

    /** 按指定首次延迟与周期重复执行任务，首次延迟不大于 0 时归一为 1。 */
    public ScheduledHandle addScheduleRepeating(RoleComponent requester, long initialDelayTicks,
                                                long periodTicks, Runnable task) {
        return schedule(requester, scheduler().runAtFixedRate(plugin(),
                ignored -> task.run(), Math.max(1L, initialDelayTicks), periodTicks));
    }

    private ScheduledHandle schedule(RoleComponent requester, ScheduledTask handle) {
        if (handle == null) {
            return null;
        }
        live.put(handle, requesterOf(requester));
        return new Handle(handle);
    }

    // ===== 回收接口 =====

    /** 取消指定组件名下的全部任务，返回实际取消数量。 */
    public int cancelAllOf(RoleComponent requester) {
        RoleComponent owner = requesterOf(requester);
        List<ScheduledTask> doomed = new ArrayList<>();
        for (Map.Entry<ScheduledTask, RoleComponent> entry : live.entrySet()) {
            if (entry.getValue() == owner) {
                doomed.add(entry.getKey());
            }
        }
        for (ScheduledTask handle : doomed) {
            handle.cancel();
            live.remove(handle);
        }
        return doomed.size();
    }

    /** 取消本实例全部在册任务。 */
    @Override
    public void stop() {
        for (ScheduledTask handle : new ArrayList<>(live.keySet())) {
            handle.cancel();
        }
        live.clear();
    }

    public int liveTaskCount() {
        return live.size();
    }

    // ===== 内部工具 =====

    private GlobalRegionScheduler scheduler() {
        return Bukkit.getGlobalRegionScheduler();
    }

    private org.bukkit.plugin.Plugin plugin() {
        return ShadowHunterRolesPlugin.getInstance();
    }

    private RoleComponent requesterOf(RoleComponent requester) {
        return requester != null ? requester : this;
    }

    private static final class Handle implements ScheduledHandle {

        private final ScheduledTask delegate;

        private Handle(ScheduledTask delegate) {
            this.delegate = delegate;
        }

        @Override
        public void cancel() {
            delegate.cancel();
        }

        @Override
        public boolean isCancelled() {
            return delegate.isCancelled();
        }
    }
}
