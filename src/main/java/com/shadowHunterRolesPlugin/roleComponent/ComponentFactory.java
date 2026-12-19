package com.shadowHunterRolesPlugin.roleComponent;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;

/** 组件工厂接口，在构造期向组件注入服务集合。 */
@FunctionalInterface
public interface ComponentFactory<T extends RoleComponent> {

    /** 创建指定 id 的组件实例。 */
    T create(String id, ComponentServicesPort services);
}
