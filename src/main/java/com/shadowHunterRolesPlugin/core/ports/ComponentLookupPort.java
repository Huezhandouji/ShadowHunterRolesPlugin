package com.shadowHunterRolesPlugin.core.ports;

import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;

import java.util.List;

/**
 * 组件查找与运行期动态增删端口。
 * <p>类型查询按可赋值性匹配并返回添加顺序的首个或全部实例。动态增删在广播遍历期间或存在反向必需依赖时会拒绝并抛异常。
 */
public interface ComponentLookupPort {

    /** 按类型取首个匹配组件，未注册时返回 null。 */
    <T> T get(Class<T> type);

    /** 按类型取全部匹配组件，按添加顺序返回不可变列表。 */
    <T> List<T> getAll(Class<T> type);

    /** 按组件 id 取首个匹配组件，未注册时返回 null。 */
    RoleComponent getById(String id);

    /** 按 id 取全部匹配组件，按添加顺序返回不可变列表。 */
    List<RoleComponent> getAllById(String id);

    /** 返回容器内全部组件的不可变快照。 */
    List<RoleComponent> all();

    /** 在容器末尾动态添加组件，依次完成依赖检查、构造、注册、awake 与 start。 */
    <T extends RoleComponent> T add(String id, RoleComponent.Specification<T> specification);

    /** 在指定下标处动态插入组件。 */
    <T extends RoleComponent> T insertAt(int index, String id, RoleComponent.Specification<T> specification);

    /** 删除添加顺序中首个匹配 id 的组件，存在反向依赖或正在遍历时抛异常。 */
    boolean remove(String id);

    /** 按类型与 id 删除首个匹配组件，存在反向依赖或正在遍历时抛异常。 */
    <T> boolean remove(Class<T> type, String id);

    /** 按类型删除首个匹配组件，存在反向依赖或正在遍历时抛异常。 */
    <T> boolean remove(Class<T> type);

    /**
     * 按类型与 id 删除全部匹配组件，存在反向依赖的组件跳过并返回。
     *
     * @return 因反向依赖被跳过的组件列表，全部删完时为空列表
     * @throws IllegalStateException 正在遍历组件表
     */
    <T> List<RoleComponent> removeAll(Class<T> type, String id);
}
