package com.shadowHunterRolesPlugin.listener;

import com.shadowHunterRolesPlugin.api.event.RoleDeathEvent;
import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.internal.event.RoleEventBus;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.HotbarItems;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class PlayerListener implements Listener {

    private final RoleManager roleManager;
    private final RoleEventBus eventBus;

    public PlayerListener(RoleManager roleManager, RoleEventBus eventBus){
        this.roleManager = roleManager;
        this.eventBus = eventBus;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event){
        Player player = event.getEntity();
        if(roleManager.hasRole(player)){
            RoleInstance instance = roleManager.getRoleInstance(player);
            // 在清除角色前发布死亡事件，让订阅者拿到死亡时的角色 id
            eventBus.publish(new RoleDeathEvent(player.getUniqueId(), roleIdOf(instance)));
            roleManager.clearRole(player);
            HotbarItems.clearFrom(player);
        }
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event){
        Player player = event.getPlayer();
        HotbarItems.clearFrom(player);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event){
        Player player = event.getPlayer();
        roleManager.clearRole(player.getUniqueId());
    }

    private static String roleIdOf(RoleInstance instance) {
        return instance == null || instance.getRole() == null ? null : instance.getRole().getId();
    }

}
