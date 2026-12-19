package com.shadowHunterRolesPlugin.listener;

import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class MainWeaponListener implements Listener {

    protected final RoleManager roleManager;
    private final RolesContext context;

    public MainWeaponListener(RoleManager roleManager, RolesContext context){
        this.roleManager = roleManager;
        this.context = context;
    }

    @EventHandler
    public void onAttackPlayer(EntityDamageByEntityEvent event){
        if(!(event.getDamager() instanceof Player attacker)) return;
        if(!(event.getEntity() instanceof Player victim)) return;

        ItemStack item = attacker.getInventory().getItemInMainHand();

        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(attacker);
        if(instance == null) return;

        String weaponId = MainWeapon.Utils.getWeaponId(item);

        // 先核对组件存在再取消原版伤害，避免过期武器导致攻击静默失效
        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if(!(component instanceof ActiveComponent active)){
            context.logger().warning("[attack] " + attacker.getName() + " 手持主武器项 '" + weaponId
                    + "' 但当前角色实例里没有对应组件；已保留原版伤害（不再静默取消攻击）");
            return;
        }
        event.setCancelled(true);
        instance.invokeComponentHook(component, "onAttack", () -> active.onAttack(new AttackSignal(victim)));
        requestRepaint(instance);
    }

    private boolean cast(RoleInstance instance, String weaponId, CastTrigger trigger){
        RoleComponent component = instance.componentRegistry().getById(weaponId);
        if(!(component instanceof ActiveComponent active)) return false;
        if(active.isCoolingDown()) return false;
        instance.invokeComponentHook(component, "onCast", () -> active.onCast(new CastSignal(trigger)));
        requestRepaint(instance);
        return true;
    }

    private void requestRepaint(RoleInstance instance){
        RoleComponent render = instance.componentRegistry().getById(HotbarRenderComponent.ID);
        if(render instanceof HotbarRenderComponent hotbar) hotbar.markDirty();
    }

    @EventHandler
    public void onLeftClick(PlayerInteractEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        Action action = event.getAction();
        if(action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK) return;


        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null) return;

        if(instance.isDropping()) return;


        String weaponId = MainWeapon.Utils.getWeaponId(item);

        event.setCancelled(true);

        cast(instance, weaponId, CastTrigger.LEFT_CLICK);
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        Action action = event.getAction();
        if(action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null) return;

        String weaponId = MainWeapon.Utils.getWeaponId(item);

        event.setCancelled(true);

        cast(instance, weaponId, CastTrigger.RIGHT_CLICK);
    }

    @EventHandler(ignoreCancelled = true)
    public void onQDrop(PlayerDropItemEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItemDrop().getItemStack();

        if(!MainWeapon.Utils.isMainWeapon(item)) return;

        event.setCancelled(true);

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null) return;

        String weaponId = MainWeapon.Utils.getWeaponId(item);

        instance.setDroppingState(true);
        context.scheduler().runLater(() -> {
            instance.setDroppingState(false);
        }, 1L);


        cast(instance, weaponId, CastTrigger.DROP);

    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event){
        if(!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if(MainWeapon.Utils.isMainWeapon(clicked)){
            event.setCancelled(true);
            return;
        }

        ItemStack cursor = event.getCursor();
        if(MainWeapon.Utils.isMainWeapon(cursor)){
            event.setCancelled(true);
            return;
        }
    }
}
