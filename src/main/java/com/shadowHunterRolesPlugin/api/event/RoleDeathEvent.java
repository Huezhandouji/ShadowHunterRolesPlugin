package com.shadowHunterRolesPlugin.api.event;

import java.util.UUID;

/**
 * 持有角色的玩家死亡时发布的只读事件，在自动清除角色之前触发，随后会紧跟 {@link RoleClearEvent}。
 */
public final class RoleDeathEvent extends RoleEvent {

    public RoleDeathEvent(UUID playerUuid, String roleId) {
        super(playerUuid, roleId);
    }
}
