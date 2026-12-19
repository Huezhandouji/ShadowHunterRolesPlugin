package com.shadowHunterRolesPlugin.registry;

import com.shadowHunterRolesPlugin.core.Role;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 角色模板容器，保存已装配并通过依赖校验的角色定义。
 */
public class RoleRegistry {

    private final Map<String, Role> roles = new LinkedHashMap<>();

    /** 注册角色模板，同 id 重复注册会覆盖。 */
    public void register(Role role) {
        if (role == null) {
            throw new IllegalArgumentException("role cannot be null");
        }
        roles.put(role.getId(), role);
    }

    public Role get(String roleId) {
        return roleId == null ? null : roles.get(roleId);
    }

    public boolean contains(String roleId) {
        return roleId != null && roles.containsKey(roleId);
    }

    public Set<String> ids() {
        return Collections.unmodifiableSet(roles.keySet());
    }

    public Collection<Role> all() {
        return Collections.unmodifiableCollection(roles.values());
    }

    public int size() {
        return roles.size();
    }

    public boolean isEmpty() {
        return roles.isEmpty();
    }

}
