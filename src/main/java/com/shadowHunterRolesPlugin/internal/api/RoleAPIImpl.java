package com.shadowHunterRolesPlugin.internal.api;
import com.shadowHunterRolesPlugin.api.RoleAPI;
import com.shadowHunterRolesPlugin.api.RoleEventSubscription;
import com.shadowHunterRolesPlugin.api.RoleInfo;
import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.internal.event.RoleEventBus;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.registry.RoleRegistry;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public class RoleAPIImpl implements RoleAPI {

    private final RoleManager roleManager;
    private final RoleRegistry registry;
    private final RoleEventBus eventBus;

    public RoleAPIImpl(RoleManager roleManager, RoleRegistry registry, RoleEventBus eventBus){
        this.roleManager = roleManager;
        this.registry = registry;
        this.eventBus = eventBus;
    }

    @Override
    public boolean isValidRoleId(String id) {
        return registry.contains(id);
    }

    @Override
    public boolean setPlayerRole(UUID uuid, String roleId) {
        return roleManager.selectRole(uuid, roleId);
    }


    @Override
    public boolean clearPlayerRole(UUID uuid) {
        return roleManager.clearRole(uuid);
    }


    private RoleInstance getRoleInstance(Player player){
        return roleManager.getRoleInstance(player);
    }
    private RoleInstance getRoleInstance(UUID uuid){
        return roleManager.getRoleInstance(uuid);
    }


    @Override
    public String getPlayerRoleId(UUID uuid) {
        RoleInstance instance = getRoleInstance(uuid);
        return instance != null ? instance.getRole().getId() : null;
    }


    @Override
    public Component getPlayerRoleDisplayName(UUID uuid) {
        RoleInstance instance = getRoleInstance(uuid);
        return instance != null ? instance.getRole().getDisplayName() : null;
    }


    @Override
    public boolean hasRole(UUID uuid) {
        return roleManager.hasRole(uuid);
    }

    @Override
    public Component getRoleDisplayName(String roleID){
        Role role = registry.get(roleID);
        if(role == null){
            return Component.text("");
        }
        else{
            return role.getDisplayName();
        }
    }

    @Override
    public List<Component> getRoleDescription(String roleID){
        Role role = registry.get(roleID);
        if(role == null){
            return List.of(Component.text(""));
        }
        else{
            return role.getDescription();
        }
    }

    @Override
    public Material getRoleIcon(String roleID){
        Role role = registry.get(roleID);
        if(role == null){
            return Material.AIR;
        }
        else {
            return role.getIcon();
        }
    }






    @Override
    public RoleEventSubscription subscribeEvents(Consumer<Event> handler) {
        return eventBus.subscribe(Event.class, handler)::unsubscribe;
    }

    @Override
    public Set<String> getAllRoleIds() {
        return registry.ids();
    }

    @Override
    public List<RoleInfo> getRoles() {
        List<RoleInfo> result = new ArrayList<>();
        for (Role role : registry.all()) {
            result.add(new RoleInfo(role.getId(), role.getDisplayName(), role.getDescription(), role.getIcon()));
        }
        return result;
    }

    @Override
    public String executeComponentOperation(UUID uuid, String componentId, String payload) {
        if (uuid == null || componentId == null) return null;
        RoleInstance instance = getRoleInstance(uuid);
        if (instance == null) return null;
        return dispatchOperation(instance.componentRegistry().all(), componentId, payload);
    }

    /**
     * 按组件 id 定位目标组件并转发操作文本，{@code componentId} 可带 {@code #index}（0 基）消歧。
     * 未匹配到唯一组件、下标非法、未实现 {@link OperationProvider} 或执行抛出运行时异常时返回 null。
     */
    static String dispatchOperation(List<RoleComponent> components, String componentId, String payload) {
        if (components == null || componentId == null) return null;

        int separator = componentId.lastIndexOf('#');
        String id = separator < 0 ? componentId : componentId.substring(0, separator);
        String indexToken = separator < 0 ? null : componentId.substring(separator + 1);
        if (id.isEmpty()) return null;

        Integer index = null;
        if (indexToken != null) {
            try {
                index = Integer.parseInt(indexToken);
            } catch (NumberFormatException notAnIndex) {
                return null;
            }
            if (index < 0) return null;
        }

        List<RoleComponent> matches = new ArrayList<>();
        for (RoleComponent component : components) {
            if (component != null && id.equals(component.getId())) {
                matches.add(component);
            }
        }
        if (matches.isEmpty()) return null;

        RoleComponent target;
        if (index == null) {
            if (matches.size() > 1) return null;
            target = matches.get(0);
        } else {
            if (index >= matches.size()) return null;
            target = matches.get(index);
        }

        if (!(target instanceof OperationProvider provider)) return null;
        try {
            return provider.onOperationCommand(payload);
        } catch (RuntimeException componentFailure) {
            return null;
        }
    }

}
