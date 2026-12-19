package com.shadowHunterRolesPlugin.api;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;


/**
 * 角色系统的对外 API 入口，通过 Bukkit ServicesManager 注册。
 * 阵营读写经 {@link #executeComponentOperation(UUID, String, String)} 转发给 {@code faction} 组件，不设专用方法。
 */
public interface RoleAPI {

    boolean isValidRoleId(String id);

    boolean setPlayerRole(UUID uuid, String roleId);

    boolean clearPlayerRole(UUID uuid);

    String getPlayerRoleId(UUID uuid);

    Component getPlayerRoleDisplayName(UUID uuid);

    boolean hasRole(UUID uuid);

    Component getRoleDisplayName(String roleId);
    List<Component> getRoleDescription(String roleId);
    Material getRoleIcon(String roleId);

    Set<String> getAllRoleIds();
    List<RoleInfo> getRoles();

    /**
     * 订阅角色事件流，按订阅顺序在主线程同步分发。单个处理器异常只记日志，不影响其余订阅者。
     * <p>事件仅经本插件内部总线派发，不走 Bukkit 监听器体系。插件停用后会清空全部订阅。
     *
     * @param handler 事件处理器，按具体 {@link Event} 子类型分派
     * @return 订阅令牌，用于幂等退订
     * @throws IllegalArgumentException handler 为 null
     */
    RoleEventSubscription subscribeEvents(Consumer<Event> handler);

    /**
     * 执行组件操作，是读写角色状态的统一入口。payload 首 token 为操作动词，由目标组件自行解析。
     * <p>目标组件未实现 {@code OperationProvider}、未匹配到唯一组件或参数无效时返回 null。
     * 写操作无回值时返回空串，读操作或有返回值的写操作返回规范化字符串。
     *
     * @param uuid        目标玩家 UUID
     * @param componentId 组件 id，多实例消歧形如 {@code energy#2}
     * @param payload     操作文本
     * @return 执行结果，未识别或失败时返回 null
     */
    String executeComponentOperation(UUID uuid, String componentId, String payload);
}
