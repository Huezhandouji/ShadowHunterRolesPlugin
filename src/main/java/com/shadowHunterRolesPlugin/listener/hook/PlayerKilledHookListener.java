package com.shadowHunterRolesPlugin.listener.hook;

import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * 玩家击杀事件监听器，以 {@link EventPriority#LOWEST} 在死亡清角色前向击杀者生命组件投递击杀通知。
 */
public class PlayerKilledHookListener implements Listener {

    private final RoleManager roleManager;

    public PlayerKilledHookListener(RoleManager roleManager) {
        this.roleManager = roleManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();

        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return;
        }

        RoleInstance killerInstance = roleManager.getRoleInstance(killer);
        if (killerInstance == null) {
            return;
        }

        if (!(killerInstance.componentRegistry().getById(VitalsComponent.ID) instanceof VitalsComponent vitals)) {
            return;
        }

        VitalsComponent.PlayerKilledEvent killed = new VitalsComponent.PlayerKilledEvent(
                killer,
                victim,
                roleIdOf(killerInstance),
                roleIdOf(roleManager.getRoleInstance(victim))
        );

        vitals.forEachPlayerKilledListener(entry ->
                killerInstance.deliverHook(entry.owner(), "onPlayerKilled",
                        () -> entry.listener().accept(killed)));
    }

    private static String roleIdOf(RoleInstance instance) {
        if (instance == null || instance.getRole() == null) {
            return null;
        }
        return instance.getRole().getId();
    }
}
