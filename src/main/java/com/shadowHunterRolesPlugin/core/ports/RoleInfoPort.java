package com.shadowHunterRolesPlugin.core.ports;

/**
 * 当前角色模板的只读信息端口，不包含阵营状态。
 */
public interface RoleInfoPort {

    String id();

    /** 纯文本角色描述，多行以换行符拼接，无描述时返回空串。 */
    String description();
}
