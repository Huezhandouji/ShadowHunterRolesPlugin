package com.shadowHunterRolesPlugin.core.component;

import com.shadowHunterRolesPlugin.platform.Task;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 有序组件注册表，维护组件实例、依赖声明、反向依赖计算与每实例调度任务资源表。
 * <p>冻结前禁止跨组件查询，遍历窗口期间禁止动态增删。
 */
public final class ComponentRegistry {

    private final List<RoleComponent> components = new ArrayList<>();
    private final Map<RoleComponent, List<Task>> resources = new IdentityHashMap<>();
    private final Map<RoleComponent, Declaration> declarations = new IdentityHashMap<>();
    private boolean frozen;
    private int iterationDepth;

    // ===== 写入与删除 =====

    public void register(RoleComponent component) {
        insert(components.size(), component, null);
    }

    public void register(RoleComponent component, Declaration declaration) {
        insert(components.size(), component, declaration);
    }

    public void insert(int index, RoleComponent component) {
        insert(index, component, null);
    }

    public void insert(int index, RoleComponent component, Declaration declaration) {
        if (component == null) {
            throw new NullPointerException("component");
        }
        if (isIterating()) {
            throw new IllegalStateException("ComponentRegistry is being iterated (the container is broadcasting); "
                    + "modifying it now is forbidden. Defer the change until after the broadcast (or call it from a non-broadcast path).");
        }
        if (index < 0 || index > components.size()) {
            throw new IndexOutOfBoundsException("Component index " + index + " is out of range [0, " + components.size() + "].");
        }
        components.add(index, component);
        resources.computeIfAbsent(component, key -> new ArrayList<>());
        declarations.put(component, declaration != null ? declaration : Declaration.of(component));
    }

    public boolean remove(RoleComponent component) {
        if (component == null) {
            return false;
        }
        if (isIterating()) {
            throw new IllegalStateException("ComponentRegistry is being iterated (the container is broadcasting); "
                    + "removing '" + component.getId() + "' now is forbidden.");
        }
        if (!components.remove(component)) {
            return false;
        }
        declarations.remove(component);
        cancelAll(component);
        return true;
    }

    public boolean removeById(String id) {
        RoleComponent component = findById(id);
        return component != null && remove(component);
    }

    // ===== 依赖与反向依赖 =====

    public record Declaration(String id,
                              Class<? extends RoleComponent> providedType,
                              List<Class<? extends RoleComponent>> requiredTypes) {

        public Declaration {
            if (id == null || id.trim().isEmpty()) {
                throw new IllegalArgumentException("Component declaration id cannot be null or empty.");
            }
            if (providedType == null) {
                throw new NullPointerException("providedType");
            }
            requiredTypes = requiredTypes == null ? List.of() : List.copyOf(requiredTypes);
        }

        public static Declaration of(RoleComponent component) {
            return new Declaration(component.getId(), component.getClass(), List.of());
        }
    }

    public Declaration declarationOf(String id) {
        RoleComponent component = findById(id);
        return component != null ? declarations.get(component) : null;
    }

    public Map<String, Class<? extends RoleComponent>> requiredBy(String id) {
        return requiredBy(findById(id));
    }

    /** 按实例计算依赖该组件的其他组件，同 id 阻止者按出现次序以 {@code #n} 区分。 */
    public Map<String, Class<? extends RoleComponent>> requiredBy(RoleComponent target) {
        Map<String, Class<? extends RoleComponent>> blockers = new LinkedHashMap<>();
        if (target == null) {
            return blockers;
        }
        Declaration targetDeclaration = declarations.get(target);
        if (targetDeclaration == null) {
            return blockers;
        }
        Map<String, Integer> occurrences = new HashMap<>();
        for (RoleComponent component : components) {
            if (component == target) {
                continue;
            }
            Declaration declaration = declarations.get(component);
            if (declaration == null) {
                continue;
            }
            Class<? extends RoleComponent> matched = null;
            for (Class<? extends RoleComponent> required : declaration.requiredTypes()) {
                if (required.isAssignableFrom(targetDeclaration.providedType())) {
                    matched = required;
                    break;
                }
            }
            if (matched == null) {
                continue;
            }
            String base = declaration.id();
            int occurrence = occurrences.merge(base, 1, Integer::sum);
            blockers.put(occurrence == 1 ? base : base + "#" + occurrence, matched);
        }
        return blockers;
    }

    public Map<String, Class<? extends RoleComponent>> missingProviders(Declaration candidate) {
        Map<String, Class<? extends RoleComponent>> missing = new LinkedHashMap<>();
        if (candidate == null) {
            return missing;
        }
        for (Class<? extends RoleComponent> required : candidate.requiredTypes()) {
            boolean satisfied = false;
            for (RoleComponent component : components) {
                Declaration declaration = declarations.get(component);
                if (declaration != null && required.isAssignableFrom(declaration.providedType())) {
                    satisfied = true;
                    break;
                }
            }
            if (!satisfied) {
                missing.put(required.getName(), required);
            }
        }
        return missing;
    }

    // ===== 遍历窗口与查询 =====

    public void beginIteration() {
        iterationDepth++;
    }

    public void endIteration() {
        if (iterationDepth > 0) {
            iterationDepth--;
        }
    }

    public boolean isIterating() {
        return iterationDepth > 0;
    }

    /** 标记装配完成，允许跨组件查询。 */
    public void freeze() {
        this.frozen = true;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public List<RoleComponent> all() {
        return List.copyOf(components);
    }

    public int size() {
        return components.size();
    }

    public int indexOf(RoleComponent component) {
        return components.indexOf(component);
    }

    public <T> T get(Class<T> type) {
        return getByType(type);
    }

    /** 按可赋值性返回添加顺序中首个匹配组件，冻结前调用会抛异常。 */
    public <T> T getByType(Class<T> type) {
        if (type == null) {
            throw new NullPointerException("type");
        }
        if (!frozen) {
            throw new IllegalStateException("ComponentRegistry is not frozen yet; getComponent() is only allowed after assembly.");
        }
        for (RoleComponent component : components) {
            if (type.isInstance(component)) {
                return type.cast(component);
            }
        }
        return null;
    }

    public <T> List<T> getAll(Class<T> type) {
        if (type == null) {
            throw new NullPointerException("type");
        }
        if (!frozen) {
            throw new IllegalStateException("ComponentRegistry is not frozen yet; getAll() is only allowed after assembly.");
        }
        List<T> matches = new ArrayList<>();
        for (RoleComponent component : components) {
            if (type.isInstance(component)) {
                matches.add(type.cast(component));
            }
        }
        return List.copyOf(matches);
    }

    public RoleComponent getById(String id) {
        if (id == null) {
            return null;
        }
        if (!frozen) {
            throw new IllegalStateException("ComponentRegistry is not frozen yet; getById() is only allowed after assembly.");
        }
        return findById(id);
    }

    private RoleComponent findById(String id) {
        if (id == null) {
            return null;
        }
        for (RoleComponent component : components) {
            if (id.equals(component.getId())) {
                return component;
            }
        }
        return null;
    }

    // ===== 资源跟踪 =====

    public void track(RoleComponent component, Task task) {
        if (component == null || task == null) {
            return;
        }
        resources.computeIfAbsent(component, key -> new ArrayList<>()).add(task);
    }

    public int cancelAll(RoleComponent component) {
        List<Task> tasks = resources.remove(component);
        if (tasks == null) {
            return 0;
        }
        int cancelled = 0;
        for (Task task : tasks) {
            if (!task.isCancelled()) {
                task.cancel();
                cancelled++;
            }
        }
        return cancelled;
    }

    public int cancelAllAndClear() {
        int cancelled = 0;
        for (RoleComponent component : new ArrayList<>(resources.keySet())) {
            cancelled += cancelAll(component);
        }
        return cancelled;
    }
}
