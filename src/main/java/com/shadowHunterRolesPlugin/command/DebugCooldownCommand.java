package com.shadowHunterRolesPlugin.command;
import com.shadowHunterRolesPlugin.core.component.ComponentRegistry;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 子指令 {@code /role debug cooldown <status|end|restart> <slot|componentId>}，查看或修改活动组件的冷却状态。
 */
public class DebugCooldownCommand implements SubCommand {

    private final RoleManager roleManager;

    public DebugCooldownCommand(RoleManager roleManager){
        this.roleManager = roleManager;
    }

    @Override
    public String getName(){
        return "cooldown";
    }

    @Override
    public String getUsage(){
        return "Usage: /role debug cooldown <status|end|restart> <slot|componentId>";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args){
        if(!(sender instanceof Player player)) return true;

        if(args.length < 2){
            send(player, getUsage());
            return true;
        }
        if(!roleManager.hasRole(player)){
            send(player, "You have no role yet!");
            return true;
        }

        RoleInstance instance = roleManager.getRoleInstance(player);
        if(instance == null){
            send(player, "Role instance not found for you.");
            return true;
        }

        String action = args[0];
        String target = args[1];
        String componentId = resolveComponentId(instance, target);
        if(componentId == null){
            send(player, "No component found for: " + target);
            return true;
        }
        RoleComponent component = instance.componentRegistry().getById(componentId);
        if(!(component instanceof ActiveComponent active)){
            send(player, "Not an active component (skill/main weapon): " + componentId);
            return true;
        }
        int declared = active.getCooldownTicks();

        switch (action){
            case "status":{
                int remaining = active.remainingCooldownTicks();
                boolean cooling = active.isCoolingDown();
                send(player, "[cooldown] " + componentId
                        + " | cooling=" + cooling
                        + " | remainingTicks=" + remaining
                        + " | remainingSeconds=" + String.format("%.2f", remaining / 20.0)
                        + " | declaredTicks=" + declared);
                return true;
            }
            case "end":{
                boolean wasCooling = active.isCoolingDown();
                active.stopCooldown();
                boolean ended = wasCooling;
                send(player, "[cooldown] end(" + componentId + ") returned=" + ended
                        + " | wasCooling=" + wasCooling
                        + (ended ? " | state cleared (component-side)" : " | no-op (was not cooling)"));
                return true;
            }
            case "restart":{
                boolean wasCooling = active.isCoolingDown();
                active.startCooldown(declared);
                int remaining = active.remainingCooldownTicks();
                send(player, "[cooldown] restart(" + componentId + ") wasCooling=" + wasCooling
                        + (wasCooling ? " | old segment dropped (component-side overwrite)" : " | no old segment was cooling")
                        + " | newRemainingTicks=" + remaining);
                return true;
            }
            default:
                send(player, getUsage());
                return true;
        }
    }

    private void send(Player player, String text){
        player.sendMessage(Component.text(text));
        DebugCommand.log(text);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args){
        if(args.length == 1) return SubCommand.filter(List.of("status", "end", "restart"), args[0]);
        return List.of();
    }

    /** 纯数字按热键栏槽位反查组件 id，否则按组件 id 直接校验。 */
    private String resolveComponentId(RoleInstance instance, String target){
        if(target.matches("\\d+")){
            int slot = Integer.parseInt(target);
            RoleComponent render = instance.componentRegistry().getById(HotbarRenderComponent.ID);
            if(render instanceof HotbarRenderComponent hotbar){
                return hotbar.componentIdAtSlot(instance.componentRegistry().all(), slot);
            }
            return null;
        }
        return instance.componentRegistry().getById(target) != null ? target : null;
    }
}
