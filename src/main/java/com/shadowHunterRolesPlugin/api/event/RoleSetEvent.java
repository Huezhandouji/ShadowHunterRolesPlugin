package com.shadowHunterRolesPlugin.api.event;

import java.util.UUID;

/**
 * 角色装配成功后发布的只读事件。若此前持有旧角色，本事件之前会先发布旧角色的 {@link RoleClearEvent}。
 */
public final class RoleSetEvent extends RoleEvent {

    public RoleSetEvent(UUID playerUuid, String roleId) {
        super(playerUuid, roleId);
    }
}
