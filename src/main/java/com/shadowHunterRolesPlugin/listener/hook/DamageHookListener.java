package com.shadowHunterRolesPlugin.listener.hook;

import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;

/**
 * 玩家受伤与受治疗的事件钩子监听器，只读不取消事件，逐条投递给生命组件的订阅者。
 */
public class DamageHookListener implements Listener {

    private final RoleManager roleManager;

    public DamageHookListener(RoleManager roleManager) {
        this.roleManager = roleManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        RoleInstance instance = roleManager.getRoleInstance(victim);
        if (instance == null) {
            return;
        }
        Player source = null;
        if (event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent byEntity
                && byEntity.getDamager() instanceof Player damager) {
            source = damager;
        }
        deliverDamaged(instance, new VitalsComponent.Damaged(source, event.getDamage()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityRegainHealth(EntityRegainHealthEvent event) {
        if (!(event.getEntity() instanceof Player healed)) {
            return;
        }
        RoleInstance instance = roleManager.getRoleInstance(healed);
        if (instance == null) {
            return;
        }
        deliverHealed(instance, new VitalsComponent.Healed(event.getAmount()));
    }

    private void deliverDamaged(RoleInstance instance, VitalsComponent.Damaged damaged) {
        if (!(instance.componentRegistry().getById(VitalsComponent.ID) instanceof VitalsComponent vitals)) {
            return;
        }
        vitals.forEachDamagedListener(entry ->
                instance.deliverHook(entry.owner(), "onDamaged", () -> entry.listener().accept(damaged)));
    }

    private void deliverHealed(RoleInstance instance, VitalsComponent.Healed healed) {
        if (!(instance.componentRegistry().getById(VitalsComponent.ID) instanceof VitalsComponent vitals)) {
            return;
        }
        vitals.forEachHealedListener(entry ->
                instance.deliverHook(entry.owner(), "onHealed", () -> entry.listener().accept(healed)));
    }
}
