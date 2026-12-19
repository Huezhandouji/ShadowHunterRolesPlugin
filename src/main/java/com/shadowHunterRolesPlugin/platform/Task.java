package com.shadowHunterRolesPlugin.platform;

/**
 * 平台调度任务句柄，重复调用 {@link #cancel()} 无副作用。
 */
public interface Task extends com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle {

    @Override
    void cancel();

    @Override
    boolean isCancelled();
}
