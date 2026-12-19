package com.shadowHunterRolesPlugin.core.ports;

/**
 * 组件服务上下文，在组件构造期由容器注入，提供自身玩家、组件查找与角色只读信息三个端口。
 */
public record ComponentServicesPort(
        SelfPort self,
        ComponentLookupPort components,
        RoleInfoPort roleInfo
) {
}
