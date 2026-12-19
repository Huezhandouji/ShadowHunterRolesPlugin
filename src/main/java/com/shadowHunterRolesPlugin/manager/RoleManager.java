package com.shadowHunterRolesPlugin.manager;

import com.shadowHunterRolesPlugin.api.event.RoleClearEvent;
import com.shadowHunterRolesPlugin.api.event.RoleSetEvent;
import com.shadowHunterRolesPlugin.core.*;
import com.shadowHunterRolesPlugin.internal.event.RoleEventBus;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import com.shadowHunterRolesPlugin.registry.RoleRegistry;
import com.shadowHunterRolesPlugin.roleComponent.HotbarItems;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

public class RoleManager {

    private final Map<UUID, RoleInstance> playerRoleMap = new HashMap<>();

    private final RolesContext context;
    private final RoleRegistry roleRegistry;
    private final RoleEventBus eventBus;
    private final QuarantineNotifier quarantineNotifier;

    public RoleManager(RolesContext context, RoleRegistry roleRegistry, RoleEventBus eventBus){
        this.context = context;
        this.roleRegistry = roleRegistry;
        this.eventBus = eventBus;
        this.quarantineNotifier = new QuarantineNotifier(context);
    }

    public QuarantineNotifier quarantineNotifier(){
        return quarantineNotifier;
    }

    /**
     * 为玩家装配角色。先校验依赖并完成无副作用的实例构造，再清理旧角色并激活新实例，最后入表并发布 {@link RoleSetEvent}。
     */
    public boolean selectRole(Player player, String roleId){
        if(!roleRegistry.contains(roleId)) return false;


        Role role = roleRegistry.get(roleId);
        if(role == null) return false;

        try {
            role.verifyDependencies();
        } catch (Throwable failure) {
            context.logger().log(Level.SEVERE,
                    "Role '" + roleId + "' failed the assembly-time dependency check for " + player.getName()
                            + "; the previous role is kept.", failure);
            return false;
        }

        RoleInstance instance;
        try {
            instance = role.createInstance(player, context);
        } catch (Throwable failure) {
            context.logger().log(Level.SEVERE,
                    "Role '" + roleId + "' failed to instantiate for " + player.getName()
                            + "; the previous role is kept.", failure);
            return false;
        }

        // 须在激活前绑定，保证激活阶段的异常也能触发隔离
        instance.bindQuarantineHandler(this::onInstanceQuarantined);

        // 新实例构造完成后再清旧角色，避免旧角色清理误删新实例修饰符或物品
        if(hasRole(player)) clearRole(player);

        try {
            instance.activate();
        } catch (Throwable failure) {
            context.logger().log(Level.SEVERE,
                    "Role '" + roleId + "' failed to activate for " + player.getName()
                            + "; the previous role was already released, the half-activated instance was cleaned up.",
                    failure);
            instance.clear();
            return false;
        }

        if(instance.isQuarantined()) {
            return false;
        }

        playerRoleMap.put(player.getUniqueId(), instance);
        eventBus.publish(new RoleSetEvent(player.getUniqueId(), roleId));

        return true;
    }

    public boolean selectRole(UUID uuid, String roleId){
        if(!roleRegistry.contains(roleId)) return false;

        Player player = Bukkit.getPlayer(uuid);
        if(player == null) return false;

        Role role = roleRegistry.get(roleId);
        if(role == null) return false;

        try {
            role.verifyDependencies();
        } catch (Throwable failure) {
            context.logger().log(Level.SEVERE,
                    "Role '" + roleId + "' failed the assembly-time dependency check for " + uuid
                            + "; the previous role is kept.", failure);
            return false;
        }

        RoleInstance instance;
        try {
            instance = role.createInstance(player, context);
        } catch (Throwable failure) {
            context.logger().log(Level.SEVERE,
                    "Role '" + roleId + "' failed to instantiate for " + uuid
                            + "; the previous role is kept.", failure);
            return false;
        }

        instance.bindQuarantineHandler(this::onInstanceQuarantined);

        if(hasRole(uuid)) clearRole(uuid);

        try {
            instance.activate();
        } catch (Throwable failure) {
            context.logger().log(Level.SEVERE,
                    "Role '" + roleId + "' failed to activate for " + uuid
                            + "; the previous role was already released, the half-activated instance was cleaned up.",
                    failure);
            instance.clear();
            return false;
        }

        if(instance.isQuarantined()) {
            return false;
        }

        playerRoleMap.put(player.getUniqueId(), instance);
        eventBus.publish(new RoleSetEvent(player.getUniqueId(), roleId));

        return true;
    }

    private void onInstanceQuarantined(RoleInstance instance, String componentId, String phase, Throwable failure) {
        if (instance == null) {
            return;
        }
        Player player = instance.getPlayer();
        String roleId = instance.getRole() == null ? "<unknown>" : instance.getRole().getId();
        String playerName = player == null ? "<unknown>" : player.getName();
        UUID uuid = player == null ? null : player.getUniqueId();

        quarantineNotifier.announce(roleId, playerName, componentId, phase, failure);

        if (uuid != null && playerRoleMap.containsKey(uuid)) {
            clearRole(uuid);
        } else {
            instance.clear();
        }
    }

    public RoleInstance getRoleInstance(Player player){
        return playerRoleMap.getOrDefault(player.getUniqueId(), null);
    }
    public RoleInstance getRoleInstance(UUID uuid){
        return playerRoleMap.getOrDefault(uuid, null);
    }

    public boolean hasRole(Player player){
        return playerRoleMap.containsKey(player.getUniqueId());
    }
    public boolean hasRole(UUID uuid){
        return playerRoleMap.containsKey(uuid);
    }

    /** 回收全部在线玩家的角色并在清空完成后逐条发布 {@link RoleClearEvent}。 */
    public void clearAllPlayersRole(){
        List<RoleClearEvent> clearedEvents = new ArrayList<>();
        for(Map.Entry<UUID, RoleInstance> entry : new ArrayList<>(playerRoleMap.entrySet())){
            entry.getValue().clear();
            clearedEvents.add(new RoleClearEvent(entry.getKey(), roleIdOf(entry.getValue())));
        }
        playerRoleMap.clear();
        for(RoleClearEvent cleared : clearedEvents){
            eventBus.publish(cleared);
        }
    }

    public boolean clearRole(Player player){
        RoleInstance removed = playerRoleMap.remove(player.getUniqueId());
        if(removed != null){
            removed.clear();
            HotbarItems.clearFrom(player);
            eventBus.publish(new RoleClearEvent(player.getUniqueId(), roleIdOf(removed)));
            return true;
        }
        return false;
    }

    public boolean clearRole(UUID uuid){
        RoleInstance removed = playerRoleMap.remove(uuid);
        if(removed != null){
            removed.clear();
            Player online = Bukkit.getPlayer(uuid);
            if(online != null){
                HotbarItems.clearFrom(online);
            }
            eventBus.publish(new RoleClearEvent(uuid, roleIdOf(removed)));
            return true;
        }
        return false;
    }

    private static String roleIdOf(RoleInstance instance) {
        return instance == null || instance.getRole() == null ? null : instance.getRole().getId();
    }

}
