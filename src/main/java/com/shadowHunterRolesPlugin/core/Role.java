package com.shadowHunterRolesPlugin.core;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;


import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import com.shadowHunterRolesPlugin.roleComponent.ComponentDependencyException;
import com.shadowHunterRolesPlugin.roleComponent.ComponentFactory;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;


/**
 * 角色模板，保存角色的静态元数据、有序组件装配表与默认阵营。
 */
public class Role {

    private final String id;
    private final Component displayName;
    private final List<Component> description;

    private final Map<String, ComponentEntry> components;
    private final Set<String> skillIds;
    private final Set<String> passiveIds;
    private final Set<String> mainWeaponIds;
    private final Faction defaultFaction;
    private final Material icon;

    private Role(Builder builder){
        this.id = builder.id;
        this.displayName = builder.displayName;
        this.description = builder.description;
        this.defaultFaction = builder.faction;

        this.components = Collections.unmodifiableMap(new LinkedHashMap<>(builder.components));
        this.skillIds = Collections.unmodifiableSet(filterIds(this.components, Skill.Specification.class));
        this.passiveIds = Collections.unmodifiableSet(filterIds(this.components, PassiveSkill.Specification.class));
        this.mainWeaponIds = Collections.unmodifiableSet(filterIds(this.components, MainWeapon.Specification.class));

        this.icon = builder.icon;
    }

    private static Set<String> filterIds(Map<String, ComponentEntry> components, Class<?> descriptorType){
        Set<String> ids = new LinkedHashSet<>();
        for(Map.Entry<String, ComponentEntry> entry : components.entrySet()){
            if(descriptorType.isAssignableFrom(entry.getValue().getDescriptorType())){
                ids.add(entry.getKey());
            }
        }
        return ids;
    }

    public RoleInstance createInstance(Player player, RolesContext context){
        verifyDependencies();
        return new RoleInstance(player, this, context);
    }

    // ===== 依赖检查 =====

    /**
     * 校验模板内所有组件声明的必需依赖均由其他组件提供，组件自身不计为提供者。
     *
     * @throws ComponentDependencyException 存在缺失的必需依赖
     */
    public void verifyDependencies(){
        List<String> problems = new ArrayList<>(missingRequiredDependencies());
        if(!problems.isEmpty()){
            throw new ComponentDependencyException(
                    "Role '" + id + "' failed the assembly-time dependency check: " + String.join(" | ", problems));
        }
    }

    public List<String> missingRequiredDependencies(){
        List<String> problems = new ArrayList<>();
        for(Map.Entry<String, ComponentEntry> entry : components.entrySet()){
            String componentId = entry.getKey();
            ComponentEntry component = entry.getValue();
            for(Class<? extends RoleComponent> required : component.getRequiredTypes()){
                if(!hasProviderOtherThan(componentId, required)){
                    problems.add("component '" + componentId + "' (provides " + component.getProvidedType().getName()
                            + ") requires missing component type '" + required.getName() + "'");
                }
            }
        }
        return problems;
    }

    private boolean hasProviderOtherThan(String requesterId, Class<? extends RoleComponent> required){
        for(Map.Entry<String, ComponentEntry> entry : components.entrySet()){
            if(entry.getKey().equals(requesterId)) continue;
            if(required.isAssignableFrom(entry.getValue().getProvidedType())) return true;
        }
        return false;
    }

    public RoleComponent createComponent(String id, ComponentServicesPort services){
        ComponentEntry entry = components.get(id);
        if(entry == null) return null;
        return entry.getFactory().create(id, services);
    }

    public Material getIcon(){
        return icon;
    }

    /** 单个组件的不可变装配条目，记录工厂、描述符类型与依赖声明。 */
    public static final class ComponentEntry{

        private final ComponentFactory<? extends RoleComponent> factory;
        private final Class<?> descriptorType;
        private final Class<? extends RoleComponent> providedType;
        private final List<Class<? extends RoleComponent>> requiredTypes;
        private final List<Class<? extends RoleComponent>> optionalTypes;

        ComponentEntry(ComponentFactory<? extends RoleComponent> factory, Class<?> descriptorType,
                       Class<? extends RoleComponent> providedType,
                       List<Class<? extends RoleComponent>> requiredTypes,
                       List<Class<? extends RoleComponent>> optionalTypes){
            this.factory = factory;
            this.descriptorType = descriptorType;
            this.providedType = providedType;
            this.requiredTypes = List.copyOf(requiredTypes);
            this.optionalTypes = List.copyOf(optionalTypes);
        }

        public ComponentFactory<? extends RoleComponent> getFactory() { return factory; }

        public Class<?> getDescriptorType() { return descriptorType; }

        public Class<? extends RoleComponent> getProvidedType() { return providedType; }

        public List<Class<? extends RoleComponent>> getRequiredTypes() { return requiredTypes; }

        public List<Class<? extends RoleComponent>> getOptionalTypes() { return optionalTypes; }
    }

    public static class Builder{

        private final String id;
        private Component displayName;
        private List<Component> description = new ArrayList<>();
        private Faction faction = Faction.UNKNOWN;
        private final Map<String, ComponentEntry> components = new LinkedHashMap<>();
        private Material icon;

        public Builder(String id){
            if(id == null || id.trim().isEmpty()){
                throw new IllegalArgumentException("Role ID cannot be null or empty.");
            }
            this.id = id;
        }

        public Builder displayName(Component displayName){
            this.displayName = displayName;
            return this;
        }

        public Builder description(List<Component> description) {
            this.description = description != null ? new ArrayList<>(description) : new ArrayList<>();
            return this;
        }

        public Builder addLineOfDescription(Component description){
            this.description.add(description);
            return this;
        }

        public Builder faction(Faction faction) {
            this.faction = faction != null ? faction : Faction.UNKNOWN;
            return this;
        }

        /** 绑定组件 id 并冻结描述符快照，写入有序组件表。 */
        public Builder addComponent(String id, RoleComponent.Specification<?> specification){
            Objects.requireNonNull(specification);
            specification.bindId(id);
            RoleComponent.Specification.Snapshot snapshot = specification.freeze();
            return addComponentInternal(id, specification.getClass(),
                    snapshot.getFactory(), snapshot.getDescriptorLabel(),
                    snapshot.getProvidedType(), snapshot.getRequiredTypes(), snapshot.getOptionalTypes());
        }

        private Builder addComponentInternal(String id, Class<?> descriptorType,
                                             ComponentFactory<? extends RoleComponent> factory,
                                             String descriptorLabel,
                                             Class<? extends RoleComponent> providedType,
                                             List<Class<? extends RoleComponent>> requiredTypes,
                                             List<Class<? extends RoleComponent>> optionalTypes){
            Objects.requireNonNull(factory);

            if(id == null || id.trim().isEmpty()){
                throw new IllegalArgumentException("Component ID cannot be null or empty.");
            }
            if(descriptorType == null){
                throw new IllegalArgumentException("Component descriptor type cannot be null.");
            }
            if(providedType == null){
                throw new IllegalArgumentException("Component provided type cannot be null.");
            }
            ensureIdNotRegistered(descriptorLabel, id);

            components.put(id, new ComponentEntry(factory, descriptorType, providedType,
                    requiredTypes, optionalTypes));

            return this;
        }

        public Builder icon(Material icon){
            this.icon = icon;
            return this;
        }

        private void ensureIdNotRegistered(String descriptorLabel, String id){
            if (components.containsKey(id)) {
                throw new IllegalArgumentException(descriptorLabel + " already registered: " + id);
            }
        }

        public Role build(){
            if(displayName == null) displayName = Component.text(id);
            if(description.isEmpty()) description = new ArrayList<>(List.of(Component.text("No description yet.")));

            return new Role(this);
        }

    }

    public String getId() { return id; }
    public Component getDisplayName() { return displayName; }
    public List<Component> getDescription() { return description; }
    public Set<String> getSkillIds(){
        return skillIds;
    }
    public Set<String> getPassiveSkillIds() {
        return passiveIds;
    }
    public Set<String> getMainWeaponIds(){
        return mainWeaponIds;
    }

    /** 返回按装配顺序排列的只读组件表。 */
    public Map<String, ComponentEntry> getComponents(){
        return components;
    }

    public Class<?> descriptorTypeOf(String id){
        ComponentEntry entry = components.get(id);
        return entry != null ? entry.getDescriptorType() : null;
    }

    /** 返回角色模板声明的默认阵营。 */
    public Faction getDefaultFaction() { return defaultFaction; }

}
