package com.shadowHunterRolesPlugin.listener.hook;

import com.shadowHunterRolesPlugin.roleComponent.HotbarItems;
import com.shadowHunterRolesPlugin.roleComponent.base.BowWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * 热键栏技能与武器物品的保护监听器，拦截拖拽、副手交换、容器搬运与合成。
 */
public class HotbarItemProtectionListener implements Listener {

    private static boolean isProtected(ItemStack item) {
        return HotbarItems.isSystemItem(item);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        for (Map.Entry<Integer, ItemStack> entry : event.getNewItems().entrySet()) {
            if (isProtected(entry.getValue())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHandItems(PlayerSwapHandItemsEvent event) {
        if (isProtected(event.getMainHandItem()) || isProtected(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryMoveItem(InventoryMoveItemEvent event) {
        if (isProtected(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPrepareItemCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getContents()) {
            if (isProtected(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }
}
