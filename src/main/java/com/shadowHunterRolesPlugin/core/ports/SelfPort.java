package com.shadowHunterRolesPlugin.core.ports;

import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * 组件所属玩家端口，角色实例存活期间返回的玩家非空。
 */
public interface SelfPort {

    Player player();

    UUID id();
}
