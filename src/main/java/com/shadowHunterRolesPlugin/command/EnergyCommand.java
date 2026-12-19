package com.shadowHunterRolesPlugin.command;

import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 子指令 {@code /role energy get|set}，查询或修改指定在线玩家的能量值。
 */
public class EnergyCommand implements SubCommand {

    private final RoleManager roleManager;

    public EnergyCommand(RoleManager roleManager){
        this.roleManager = roleManager;
    }

    @Override
    public String getName(){
        return "energy";
    }

    @Override
    public String getUsage(){
        return "energy get [playerName] | energy set <value> [playerName]";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args){
        if(args.length < 1){
            sender.sendMessage(Component.text("Wrong arguments. Use /role help to learn how to use."));
            return true;
        }

        switch (args[0]){
            case "get":
                if(args.length == 2){
                    handleGetEnergy(sender, args[1]);
                    return true;
                }
                if(args.length == 1){
                    sender.sendMessage(Component.text(PlayerTargets.targetRequired("/role energy get <player|@s>")));
                    return true;
                }
                break;

            case "set":
                if(args.length == 3){
                    handleSetEnergy(sender, args[1], args[2]);
                    return true;
                }
                if(args.length == 2){
                    sender.sendMessage(Component.text(PlayerTargets.targetRequired(
                            "/role energy set <amount> <player|@s>")));
                    return true;
                }
                break;
        }
        HelpCommand.sendHelp(sender);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args){
        if(args.length == 1) return SubCommand.filter(List.of("get", "set"), args[0]);
        return List.of();
    }

    private void handleGetEnergy(CommandSender sender, String targetName){
        PlayerTargets.Result resolved = PlayerTargets.resolve(sender, targetName);
        Player target = resolved.player();
        if(target == null || !target.isOnline()){
            sender.sendMessage(Component.text(PlayerTargets.rejection(targetName, resolved,
                    "Cannot find the player you provided: " + targetName)));
            return;
        }
        if(!roleManager.hasRole(target)) {
            sender.sendMessage(Component.text(target.getName() + " has no role!"));
            return;
        }
        sender.sendMessage(Component.text("The current energy level of [" + target.getName() + "] is: " + energyOf(roleManager, target)));
    }

    private void handleSetEnergy(CommandSender sender, String energyLevel, String targetName){
        PlayerTargets.Result resolved = PlayerTargets.resolve(sender, targetName);
        Player target = resolved.player();
        if(target == null || !target.isOnline()){
            sender.sendMessage(Component.text(PlayerTargets.rejection(targetName, resolved,
                    "Cannot find the player you provided: " + targetName)));
            return;
        }
        if(!roleManager.hasRole(target)) {
            sender.sendMessage(Component.text(target.getName() + " has no role!"));
            return;
        }

        try{
            int el = Integer.parseInt(energyLevel);
            writeEnergy(roleManager, target, el);
        }
        catch (NumberFormatException e){
            return;
        }
    }

    private static int energyOf(RoleManager roleManager, Player target){
        EnergyComponent energy = energyComponentOf(roleManager, target);
        return energy == null ? 0 : energy.current();
    }

    private static void writeEnergy(RoleManager roleManager, Player target, int amount){
        EnergyComponent energy = energyComponentOf(roleManager, target);
        if (energy != null) {
            energy.set(amount);
        }
    }

    private static EnergyComponent energyComponentOf(RoleManager roleManager, Player target){
        RoleInstance instance = roleManager.getRoleInstance(target);
        RoleComponent component = instance == null ? null
                : instance.componentRegistry().getById(EnergyComponent.ID);
        return component instanceof EnergyComponent energy ? energy : null;
    }
}