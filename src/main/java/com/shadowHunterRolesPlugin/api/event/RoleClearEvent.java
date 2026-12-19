package com.shadowHunterRolesPlugin.api.event;

import java.util.UUID;

/**
 * 角色被清除后发布的只读事件，此时玩家已无角色。
 * 换角色时会先发布旧角色的本事件，再发布新角色的 {@link RoleSetEvent}。
 */
public final class RoleClearEvent extends RoleEvent {

    public RoleClearEvent(UUID playerUuid, String roleId) {
        super(playerUuid, roleId);
    }
}
