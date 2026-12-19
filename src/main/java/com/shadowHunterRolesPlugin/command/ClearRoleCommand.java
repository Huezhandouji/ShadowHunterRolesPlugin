package com.shadowHunterRolesPlugin.command;

import com.shadowHunterRolesPlugin.manager.RoleManager;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * 子指令 {@code /role clear <player|@s>}，清除指定在线玩家的角色。
 */
public class ClearRoleCommand implements SubCommand {

    private final RoleManager roleManager;

    public ClearRoleCommand(RoleManager roleManager){
        this.roleManager = roleManager;
    }

    @Override
    public String getName(){
        return "clear";
    }

    @Override
    public String getUsage(){
        return "clear <player|@s>";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args){
        if(args.length == 0){
            sender.sendMessage(Component.text(PlayerTargets.targetRequired("/role clear <player|@s>")));
            return true;
        }
        if(args.length == 1){
            handleClear(sender, args[0]);
            return true;
        }
        return true;
    }

    private void handleClear(CommandSender sender, String targetName){
        PlayerTargets.Result resolved = PlayerTargets.resolve(sender, targetName);
        Player target = resolved.player();
        if(target == null || !target.isOnline()){
            sender.sendMessage(Component.text(PlayerTargets.rejection(targetName, resolved,
                    "Cannot find the player you provided: " + targetName)));
            return;
        }

        if(!roleManager.hasRole(target)){
            if(target.equals(sender)){
                sender.sendMessage(Component.text("You have no role yet!"));
            }
            else{
                sender.sendMessage(Component.text("[" + targetName + "] has no role yet!"));
            }
            return;
        }

        boolean success = roleManager.clearRole(target);
        if(success){
            if(target.equals(sender)){
                sender.sendMessage(Component.text("Your role has been cleared."));
            }
            else{
                sender.sendMessage(Component.text("The role of [" + targetName + "] has been cleared."));
                target.sendMessage(Component.text("Your role has been cleared."));
            }
        }
        else {
            sender.sendMessage(Component.text("Failed to clear the role."));
        }
    }
}
