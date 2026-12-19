package com.shadowHunterRolesPlugin.roleComponent;

/** 装配期组件依赖校验失败时抛出的异常，阻止缺少必需依赖的角色模板注册。 */
public class ComponentDependencyException extends IllegalStateException {

    public ComponentDependencyException(String message) {
        super(message);
    }
}
