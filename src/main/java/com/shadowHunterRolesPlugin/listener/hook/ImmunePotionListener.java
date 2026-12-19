package com.shadowHunterRolesPlugin.listener.hook;

import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;

/**
 * 免疫期间拦截原版和插件施加的 {@link PotionEffectTypeCategory#HARMFUL} 负面药水效果。
 */
public class ImmunePotionListener implements Listener {

    private final RoleManager roleManager;

    public ImmunePotionListener(RoleManager roleManager) {
        this.roleManager = roleManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityPotionEffect(EntityPotionEffectEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        EntityPotionEffectEvent.Action action = event.getAction();
        if (action != EntityPotionEffectEvent.Action.ADDED && action != EntityPotionEffectEvent.Action.CHANGED) {
            return;
        }

        PotionEffectType type = event.getModifiedType();
        if (type == null || type.getCategory() != PotionEffectTypeCategory.HARMFUL) {
            return;
        }

        if (!isImmune(player)) {
            return;
        }

        event.setCancelled(true);
    }

    private boolean isImmune(Player player) {
        RoleInstance instance = roleManager.getRoleInstance(player);
        if (instance == null) {
            return false;
        }
        return instance.componentRegistry().getById(BuffComponent.ID) instanceof BuffComponent buffs
                && buffs.has(BuffType.IMMUNE);
    }
}
