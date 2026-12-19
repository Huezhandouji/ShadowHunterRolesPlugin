package com.shadowHunterRolesPlugin.roleComponent;

/** 已调度任务的取消句柄，屏蔽平台任务与 Paper 调度任务实现差异。 */
public interface ScheduledHandle {

    void cancel();

    boolean isCancelled();
}
