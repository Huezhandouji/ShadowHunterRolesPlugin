package com.shadowHunterRolesPlugin.listener;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastTrigger;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.core.*;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.platform.RolesContext;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public class SkillListener implements Listener {

    private final RoleManager roleManager;
    private final RolesContext context;

    public SkillListener(RoleManager roleManager, RolesContext context){
        this.roleManager = roleManager;
        this.context = context;
    }

    @EventHandler
    public void onPlayerRightClickSkillItem(PlayerInteractEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        if(!Skill.Utils.isSkillItem(item)) return;

        if(event.getAction() != Action.RIGHT_CLICK_AIR &&
            event.getAction() != Action.RIGHT_CLICK_BLOCK){
            return;
        }

        event.setCancelled(true);


        String skillId = Skill.Utils.getSkillId(item);

        if(skillId == null){
            player.sendMessage(Component.text("Unknown skill!"));
            return;
        }


        RoleInstance instance = roleManager.getRoleInstance(player);

        if(instance == null){
            player.sendMessage(Component.text("You have no role yet, but trying to cast a skill!"));
            return;
        }

        if(instance.componentRegistry().getById(skillId) == null){
            player.sendMessage(Component.text("unknown skill!"));
            return;
        }
        cast(instance, skillId, CastTrigger.RIGHT_CLICK);


    }

    @EventHandler
    public void onPlayerLeftClickSkillItem(PlayerInteractEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        if(!Skill.Utils.isSkillItem(item)) return;

        Action action = event.getAction();
        if(action != Action.LEFT_CLICK_AIR &&
            action != Action.LEFT_CLICK_BLOCK){
            return;
        }

        event.setCancelled(true);


        String skillId = Skill.Utils.getSkillId(item);

        if(skillId == null){
            player.sendMessage(Component.text("Unknown skill!"));
            return;
        }

        RoleInstance instance = roleManager.getRoleInstance(player);

        if(instance == null){
            player.sendMessage(Component.text("You have no role yet, but trying to cast a skill!"));
            return;
        }

        if(instance.isDropping()) return;

        if(instance.componentRegistry().getById(skillId) == null){
            player.sendMessage(Component.text("unknown skill!"));
            return;
        }
        cast(instance, skillId, CastTrigger.LEFT_CLICK);

    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerQDropSkillItem(PlayerDropItemEvent event){
        Player player = event.getPlayer();
        ItemStack item = event.getItemDrop().getItemStack();

        if(!Skill.Utils.isSkillItem(item)) return;

        event.setCancelled(true);

        String skillId = Skill.Utils.getSkillId(item);

        if(skillId == null){
            player.sendMessage(Component.text("Unknown skill!"));
            return;
        }

        RoleInstance instance = roleManager.getRoleInstance(player);

        if(instance == null){
            player.sendMessage(Component.text("You have no role yet, but trying to cast a skill!"));
            return;
        }

        // 抑制丢弃附带触发的左键交互
        instance.setDroppingState(true);
        context.scheduler().runLater(() -> {
            instance.setDroppingState(false);
        }, 1L);

        if(instance.componentRegistry().getById(skillId) == null){
            player.sendMessage(Component.text("unknown skill!"));
            return;
        }
        cast(instance, skillId, CastTrigger.DROP);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event){
        if(!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if(Skill.Utils.isSkillItem(clicked)){
            event.setCancelled(true);
            return;
        }

        ItemStack cursor = event.getCursor();
        if(Skill.Utils.isSkillItem(cursor)){
            event.setCancelled(true);
            return;
        }
    }

    private boolean cast(RoleInstance instance, String skillId, CastTrigger trigger){
        RoleComponent component = instance.componentRegistry().getById(skillId);
        if(!(component instanceof ActiveComponent active)) return false;
        if(active.isCoolingDown()) return false;
        //★ S10：显示 DISABLE 就必须真的放不出来（沉默/眩晕/引导/生效/被禁用统一走 canUse 闸门）
        if(!active.isUsageAllowed()){
            RoleComponent render = instance.componentRegistry().getById(HotbarRenderComponent.ID);
            if(render instanceof HotbarRenderComponent hotbar) hotbar.markDirty();
            return false;
        }
        instance.invokeComponentHook(component, "onCast", () -> active.onCast(new CastSignal(trigger)));
        RoleComponent render = instance.componentRegistry().getById(HotbarRenderComponent.ID);
        if(render instanceof HotbarRenderComponent hotbar) hotbar.markDirty();
        return true;
    }
}