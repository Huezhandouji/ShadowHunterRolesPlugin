package com.shadowHunterRolesPlugin.api;

/**
 * 事件订阅令牌，由 {@link RoleAPI#subscribeEvents} 返回。
 * <p>外部插件应在停用时调用 {@link #unsubscribe()}，重复调用无副作用。
 */
public interface RoleEventSubscription {

    void unsubscribe();
}
