package com.shadowHunterRolesPlugin.api.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * 角色生命周期事件的只读基类，所有事件均在主线程同步发布。
 * <p>继承 {@link Event} 仅用于统一外部订阅类型，实际通过 {@code RoleAPI#subscribeEvents} 经内部总线派发，不经 Bukkit 事件系统。
 */
public abstract class RoleEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final UUID playerUuid;
    private final String roleId;

    protected RoleEvent(UUID playerUuid, String roleId) {
        this.playerUuid = playerUuid;
        this.roleId = roleId;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getRoleId() {
        return roleId;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
