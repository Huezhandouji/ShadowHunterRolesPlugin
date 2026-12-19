package com.shadowHunterRolesPlugin.command;

import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.registry.RoleRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 子指令 {@code /role set <roleId> <player|@s>}，为指定在线玩家装配角色。
 */
public class SetRoleCommand implements SubCommand {

    private final RoleManager roleManager;
    private final RoleRegistry roleRegistry;

    public SetRoleCommand(RoleManager roleManager, RoleRegistry roleRegistry){
        this.roleManager = roleManager;
        this.roleRegistry = roleRegistry;
    }

    @Override
    public String getName(){
        return "set";
    }

    @Override
    public String getUsage(){
        return "set <roleId> <player|@s>";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args){
        if(args.length == 1){
            sender.sendMessage(Component.text(PlayerTargets.targetRequired("/role set <roleId> <player|@s>")));
            return true;
        }
        if(args.length == 2){
            handleSet(sender, args[0], args[1]);
            return true;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args){
        if(args.length == 1) return SubCommand.filter(roleRegistry.ids(), args[0]);
        return List.of();
    }

    private void handleSet(CommandSender sender, String roleId, String targetName){
        if(!roleRegistry.contains(roleId)){
            sender.sendMessage(Component.text("Role '" + roleId + "' not exist!"));
            return;
        }

        PlayerTargets.Result resolved = PlayerTargets.resolve(sender, targetName);
        Player target = resolved.player();
        if(target == null || !target.isOnline()){
            sender.sendMessage(Component.text(PlayerTargets.rejection(targetName, resolved,
                    "Cannot find the player you provided: " + targetName)));
            return;
        }

        boolean success = roleManager.selectRole(target, roleId);
        if(success){
            sender.sendMessage(Component.text("The role of player [ " + target.getName() + "] has been set: " + roleRegistry.get(roleId).getId()));
        }
        else{
            sender.sendMessage(Component.text("Role set operation failed."));
        }
    }
}
