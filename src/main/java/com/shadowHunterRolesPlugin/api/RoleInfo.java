package com.shadowHunterRolesPlugin.api;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.List;

/**
 * 角色的只读目录快照，由 {@link RoleAPI#getRoles()} 返回。
 *
 * @param id          角色 id
 * @param displayName 显示名
 * @param description 描述行
 * @param icon        图标材质
 */
public record RoleInfo(String id, Component displayName, List<Component> description, Material icon) { }
