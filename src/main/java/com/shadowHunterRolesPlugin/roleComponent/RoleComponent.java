package com.shadowHunterRolesPlugin.roleComponent;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/** 角色组件基类，构造期注入不可变服务集合并提供生命周期钩子与同实例组件查询入口。 */
public abstract class RoleComponent {

    private final String id;
    private final ComponentServicesPort svc;

    protected RoleComponent(String id, ComponentServicesPort services) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Component id cannot be null or empty.");
        }
        if (services == null) {
            throw new NullPointerException("ComponentServicesPort");
        }
        this.id = id;
        this.svc = services;
    }

    public final String getId() {
        return id;
    }

    protected final ComponentServicesPort svc() {
        ComponentServicesPort current = this.svc;
        if (current == null) {
            throw new IllegalStateException("Component '" + id + "' is not bound to ComponentServicesPort yet.");
        }
        return current;
    }

    /** 按类型查找同实例内首个可赋值组件，未命中或服务不可用时返回 null。 */
    protected final <T> T findComponent(Class<T> type) {
        if (this.svc == null || this.svc.components() == null) {
            return null;
        }
        return this.svc.components().get(type);
    }

    /** 按类型查找同实例内首个可赋值组件，装配冻结前调用会抛出异常。 */
    protected final <T extends RoleComponent> T getComponent(Class<T> type) {
        return svc().components().get(type);
    }

    // ===== 生命周期 =====

    /** 装配阶段钩子，仅解析并缓存跨组件依赖，不得改动玩家可见状态。 */
    public void awake() {
    }

    /** 生效阶段钩子，用于初始化状态、发放装备与登记定时任务。 */
    public void start() {
    }

    /** 停止阶段钩子，与 {@link #start()} 对称释放状态，返回后框架会兜底取消未取消任务。 */
    public void stop() {
    }

    /** 每 tick 回调，禁止阻塞或直接改写热键栏。 */
    public void update() {
    }

    // ===== 装配描述符 =====

    /** 组件装配期描述符基类，声明诊断标签、提供类型、必需与可选依赖及组件构造逻辑。 */
    public abstract static class Specification<T extends RoleComponent> {

        private final String descriptorLabel;

        private boolean frozen;

        private String boundId;

        private final List<Class<? extends RoleComponent>> requiredTypes = new ArrayList<>();

        private final List<Class<? extends RoleComponent>> optionalTypes = new ArrayList<>();

        protected Specification(String descriptorLabel) {
            if (descriptorLabel == null || descriptorLabel.trim().isEmpty()) {
                throw new IllegalArgumentException("Component descriptor label cannot be null or empty.");
            }
            this.descriptorLabel = descriptorLabel;
        }

        public final String descriptorLabel() {
            return descriptorLabel;
        }

        /** 声明必需的同实例组件依赖类型，缺失时装配期校验会失败。 */
        public final Specification<T> requires(Class<? extends RoleComponent> type) {
            addDependencyType(requiredTypes, "requires", type);
            return this;
        }

        /** 声明可选的同实例组件依赖类型，缺失不阻止装配。 */
        public final Specification<T> requiresOptional(Class<? extends RoleComponent> type) {
            addDependencyType(optionalTypes, "requiresOptional", type);
            return this;
        }

        public final List<Class<? extends RoleComponent>> requiredTypes() {
            return List.copyOf(requiredTypes);
        }

        public final List<Class<? extends RoleComponent>> optionalTypes() {
            return List.copyOf(optionalTypes);
        }

        /** 返回本组件对外提供的依赖匹配类型，默认由泛型父类实参推导。 */
        public Class<? extends RoleComponent> providedType() {
            return deriveProvidedType();
        }

        @SuppressWarnings("unchecked")
        private Class<? extends RoleComponent> deriveProvidedType() {
            Class<?> current = getClass();
            while (current != null && current != Object.class) {
                Type superType = current.getGenericSuperclass();
                if (superType instanceof ParameterizedType parameterized) {
                    Type[] arguments = parameterized.getActualTypeArguments();
                    if (arguments.length == 1 && arguments[0] instanceof Class<?> raw
                            && RoleComponent.class.isAssignableFrom(raw)) {
                        return (Class<? extends RoleComponent>) raw;
                    }
                }
                current = current.getSuperclass();
            }
            return RoleComponent.class;
        }

        private static void addDependencyType(List<Class<? extends RoleComponent>> target, String entry,
                                             Class<? extends RoleComponent> type) {
            if (type == null) {
                throw new IllegalArgumentException(entry + "(...) must not be null.");
            }
            if (!target.contains(type)) {
                target.add(type);
            }
        }

        /** 校验描述符尚未冻结，供子类写方法复用。 */
        protected final void ensureMutable() {
            if (frozen) {
                throw new IllegalStateException(
                        "Component specification of kind " + descriptorLabel + " is frozen and cannot be changed.");
            }
        }

        public final void bindId(String id) {
            ensureMutable();
            if (id == null || id.trim().isEmpty()) {
                throw new IllegalArgumentException("Component ID cannot be null or empty.");
            }
            if (boundId != null && !boundId.equals(id)) {
                throw new IllegalStateException(
                        "Component specification of kind " + descriptorLabel + " is already bound to '" + boundId
                                + "'; refusing to rebind it to '" + id + "'.");
            }
            this.boundId = id;
        }

        public final String boundId() {
            return boundId;
        }

        /** 冻结前子类自检钩子。 */
        protected void validateForFreeze() {
        }

        /** 校验依赖声明并冻结描述符，返回只读快照供角色模板持有。 */
        public final Snapshot freeze() {
            validateForFreeze();
            for (Class<? extends RoleComponent> type : optionalTypes) {
                if (requiredTypes.contains(type)) {
                    throw new IllegalStateException(
                            "Component specification of kind " + descriptorLabel + " declares '" + type.getName()
                                    + "' as both required and optional; pick one.");
                }
            }
            this.frozen = true;
            return new Snapshot(descriptorLabel, this::create, providedType(), requiredTypes, optionalTypes);
        }

        public abstract T create(String id, ComponentServicesPort services);

        /** 冻结后的描述符只读快照。 */
        public static final class Snapshot {

            private final String descriptorLabel;
            private final ComponentFactory<? extends RoleComponent> factory;
            private final Class<? extends RoleComponent> providedType;
            private final List<Class<? extends RoleComponent>> requiredTypes;
            private final List<Class<? extends RoleComponent>> optionalTypes;

            private Snapshot(String descriptorLabel,
                             ComponentFactory<? extends RoleComponent> factory,
                             Class<? extends RoleComponent> providedType,
                             List<Class<? extends RoleComponent>> requiredTypes,
                             List<Class<? extends RoleComponent>> optionalTypes) {
                this.descriptorLabel = descriptorLabel;
                this.factory = factory;
                this.providedType = providedType;
                this.requiredTypes = List.copyOf(requiredTypes);
                this.optionalTypes = List.copyOf(optionalTypes);
            }

            public String getDescriptorLabel() {
                return descriptorLabel;
            }

            public ComponentFactory<? extends RoleComponent> getFactory() {
                return factory;
            }

            public Class<? extends RoleComponent> getProvidedType() {
                return providedType;
            }

            public List<Class<? extends RoleComponent>> getRequiredTypes() {
                return requiredTypes;
            }

            public List<Class<? extends RoleComponent>> getOptionalTypes() {
                return optionalTypes;
            }
        }
    }
}
