package com.shadowHunterRolesPlugin.command;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/**
 * 子指令 {@code /role help}，输出主指令与各子指令的用法说明。
 */
public class HelpCommand implements SubCommand {

    @Override
    public String getName(){
        return "help";
    }

    @Override
    public String getUsage(){
        return "help";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args){
        sendHelp(sender);
        return true;
    }

    static void sendHelp(CommandSender sender){
        sender.sendMessage(Component.text("=== ROLE SYSTEM COMMAND ==="));
        sender.sendMessage(Component.text("/role set <roleId> <playerName>  --set role"));
        sender.sendMessage(Component.text("/role set <roleId>  --set role for yourself"));
        sender.sendMessage(Component.text("/role clear <playerName>  --clear role"));
        sender.sendMessage(Component.text("/role clear  --clear your role"));
        sender.sendMessage(Component.text("/role energy get [playerName]  --read energy"));
        sender.sendMessage(Component.text("/role energy set <value> [playerName]  --set energy"));
        sender.sendMessage(Component.text("/role debug <cooldown|sched> ...  --debug tools"));
        sender.sendMessage(Component.text("/role operation <player|@s> <componentId[#index]> [payload]  --operate a component"));
    }
}
