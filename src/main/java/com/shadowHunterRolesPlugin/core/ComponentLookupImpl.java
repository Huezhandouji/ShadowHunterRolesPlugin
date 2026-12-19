package com.shadowHunterRolesPlugin.core;

import com.shadowHunterRolesPlugin.core.component.ComponentRegistry;
import com.shadowHunterRolesPlugin.core.ports.ComponentLookupPort;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * {@link ComponentLookupPort} 的默认实现，编排组件查找、动态插装、依赖预检与反向依赖删除守卫。
 */
final class ComponentLookupImpl implements ComponentLookupPort {

    private final ComponentRegistry registry;
    private final Function<String, ComponentServicesPort> servicesFactory;
    private final Logger logger;

    ComponentLookupImpl(ComponentRegistry registry,
                        Function<String, ComponentServicesPort> servicesFactory,
                        Logger logger) {
        this.registry = registry;
        this.servicesFactory = servicesFactory;
        this.logger = logger;
    }

    @Override
    public <T> T get(Class<T> type) {
        return registry.get(type);
    }

    @Override
    public <T> List<T> getAll(Class<T> type) {
        return registry.getAll(type);
    }

    @Override
    public RoleComponent getById(String id) {
        return registry.getById(id);
    }

    @Override
    public List<RoleComponent> getAllById(String id) {
        if (id == null) {
            return List.of();
        }
        List<RoleComponent> matches = new ArrayList<>();
        for (RoleComponent component : registry.all()) {
            if (id.equals(component.getId())) {
                matches.add(component);
            }
        }
        return List.copyOf(matches);
    }

    @Override
    public List<RoleComponent> all() {
        return registry.all();
    }

    @Override
    public <T extends RoleComponent> T add(String id, RoleComponent.Specification<T> specification) {
        return insertAt(registry.size(), id, specification);
    }

    @Override
    public <T extends RoleComponent> T insertAt(int index, String id, RoleComponent.Specification<T> specification) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Component ID cannot be null or empty.");
        }
        if (specification == null) {
            throw new NullPointerException("specification");
        }
        if (registry.isIterating()) {
            throw new IllegalStateException("Cannot add component '" + id + "' while the container is iterating "
                    + "(the framework is broadcasting component hooks); defer it until after the broadcast.");
        }
        if (index < 0 || index > registry.size()) {
            throw new IndexOutOfBoundsException("Component index " + index + " is out of range [0, " + registry.size() + "].");
        }

        specification.bindId(id);
        RoleComponent.Specification.Snapshot snapshot = specification.freeze();
        ComponentRegistry.Declaration declaration =
                new ComponentRegistry.Declaration(id, snapshot.getProvidedType(), snapshot.getRequiredTypes());

        Map<String, Class<? extends RoleComponent>> missing = registry.missingProviders(declaration);
        if (!missing.isEmpty()) {
            String message = "Refused to add component '" + id + "' to role instance: it requires missing component type(s) "
                    + String.join(", ", missing.keySet()) + ".";
            logger.warning(message);
            throw new IllegalStateException(message);
        }

        ComponentServicesPort services = servicesFactory.apply(id);
        T component = create(snapshot, id, services);
        try {
            registry.insert(index, component, declaration);
            component.awake();
            component.start();
        } catch (Throwable failure) {
            // 初始化失败时回滚已注册的组件与任务
            try {
                component.stop();
            } catch (Throwable ignored) {
            }
            registry.cancelAll(component);
            registry.remove(component);
            throw failure;
        }
        return component;
    }

    @Override
    public <T> boolean remove(Class<T> type, String id) {
        if (type == null) {
            throw new NullPointerException("type");
        }
        if (registry.isIterating()) {
            throw new IllegalStateException("Cannot remove components while the container is iterating "
                    + "(the framework is broadcasting component hooks); defer it until after the broadcast.");
        }
        RoleComponent first = firstMatch(type, id);
        return first != null && removeChecked(first);
    }

    @Override
    public <T> boolean remove(Class<T> type) {
        if (type == null) {
            throw new NullPointerException("type");
        }
        if (registry.isIterating()) {
            throw new IllegalStateException("Cannot remove components while the container is iterating "
                    + "(the framework is broadcasting component hooks); defer it until after the broadcast.");
        }
        RoleComponent first = firstMatch(type, null);
        return first != null && removeChecked(first);
    }

    @Override
    public <T> List<RoleComponent> removeAll(Class<T> type, String id) {
        if (type == null) {
            throw new NullPointerException("type");
        }
        if (registry.isIterating()) {
            throw new IllegalStateException("Cannot remove components while the container is iterating "
                    + "(the framework is broadcasting component hooks); defer it until after the broadcast.");
        }
        List<RoleComponent> skipped = new ArrayList<>();
        for (RoleComponent candidate : registry.all()) {
            if (id == null || !id.equals(candidate.getId()) || !type.isInstance(candidate)) {
                continue;
            }
            if (!removeChecked(candidate)) {
                skipped.add(candidate);
            }
        }
        return List.copyOf(skipped);
    }

    private <T> RoleComponent firstMatch(Class<T> type, String id) {
        for (RoleComponent candidate : registry.all()) {
            if (id != null && !id.equals(candidate.getId())) {
                continue;
            }
            if (type.isInstance(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean removeChecked(RoleComponent target) {
        if (target == null) {
            return false;
        }
        Map<String, Class<? extends RoleComponent>> blockers = registry.requiredBy(target);
        if (!blockers.isEmpty()) {
            StringBuilder detail = new StringBuilder();
            for (Map.Entry<String, Class<? extends RoleComponent>> blocker : blockers.entrySet()) {
                if (detail.length() > 0) {
                    detail.append("; ");
                }
                detail.append("component '").append(blocker.getKey())
                        .append("' (requires '").append(blocker.getValue().getName()).append("')");
            }
            logger.warning("Refused to remove component '" + target.getId()
                    + "' from role instance: still required by " + detail + ".");
            return false;
        }
        target.stop();
        registry.cancelAll(target);
        return registry.remove(target);
    }

    @Override
    public boolean remove(String id) {
        RoleComponent component = registry.getById(id);
        if (component == null) {
            return false;
        }
        Map<String, Class<? extends RoleComponent>> blockers = registry.requiredBy(id);
        if (!blockers.isEmpty()) {
            StringBuilder detail = new StringBuilder();
            for (Map.Entry<String, Class<? extends RoleComponent>> blocker : blockers.entrySet()) {
                if (detail.length() > 0) {
                    detail.append("; ");
                }
                detail.append("component '").append(blocker.getKey())
                        .append("' (requires '").append(blocker.getValue().getName()).append("')");
            }
            String message = "Refused to remove component '" + id + "' from role instance: still required by "
                    + detail + ".";
            logger.warning(message);
            throw new IllegalStateException(message);
        }
        component.stop();
        registry.cancelAll(component);
        return registry.remove(component);
    }

    @SuppressWarnings("unchecked")
    private static <T extends RoleComponent> T create(RoleComponent.Specification.Snapshot snapshot,
                                                      String id, ComponentServicesPort services) {
        T component = (T) snapshot.getFactory().create(id, services);
        if (component == null) {
            throw new IllegalStateException("Component factory for '" + id + "' returned null.");
        }
        return component;
    }
}
