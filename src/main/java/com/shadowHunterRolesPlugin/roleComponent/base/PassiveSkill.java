package com.shadowHunterRolesPlugin.roleComponent.base;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;

import java.util.List;

/** 被动技能组件基类，不占用热键栏，元数据由嵌套描述符声明。 */
public abstract class PassiveSkill extends RoleComponent {

    private final Specification specification;

    /** 创建被动技能组件。 */
    public PassiveSkill(String id, ComponentServicesPort services, Specification specification){
        super(id, services);
        this.specification = specification;
    }

    public final Specification specification() {
        return specification;
    }

    public Component getDisplayName() { return specification().getDisplayName(); }

    public List<Component> getDescription() { return specification().getDescription(); }

    /** 被动技能描述符。 */
    public abstract static class Specification<P extends PassiveSkill>
            extends RoleComponent.Specification<P> {

        private final Component displayName;
        private final List<Component> description;

        protected Specification(Component displayName, List<Component> description){
            super("Passive");
            this.displayName = displayName;
            this.description = description == null ? List.of() : List.copyOf(description);
        }

        public final Component getDisplayName() { return displayName; }

        public final List<Component> getDescription() { return description; }
    }
}
