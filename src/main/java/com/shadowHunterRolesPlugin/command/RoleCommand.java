package com.shadowHunterRolesPlugin.command;
import com.shadowHunterRolesPlugin.command.ComponentOperationCommand;

import com.shadowHunterRolesPlugin.api.RoleAPI;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.registry.RoleRegistry;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 主指令 {@code /role} 的路由、权限门禁与补全入口。
 */
public class RoleCommand implements CommandExecutor, TabCompleter {

    private final Map<String, SubCommand> subCommands = new TreeMap<>();

    public RoleCommand(RoleManager roleManager, RoleRegistry roleRegistry, RoleAPI roleAPI){
        registerSubCommand(new SetRoleCommand(roleManager, roleRegistry));
        registerSubCommand(new ClearRoleCommand(roleManager));
        registerSubCommand(new EnergyCommand(roleManager));
        registerSubCommand(new DebugCommand(roleManager));
        registerSubCommand(new ComponentOperationCommand(roleManager, roleAPI));
        registerSubCommand(new HelpCommand());
    }

    private void registerSubCommand(SubCommand subCommand){
        subCommands.put(subCommand.getName().toLowerCase(Locale.ROOT), subCommand);
    }

    private static boolean gate(CommandSender sender, String action){
        if(CommandAccess.check(sender, action)) return true;
        CommandAccess.sendNoPermission(sender);
        return false;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if(!gate(sender, "/role")){
            return true;
        }

        if(args.length == 0){
            return true;
        }

        SubCommand subCommand = subCommands.get(args[0].toLowerCase(Locale.ROOT));
        if(subCommand == null){
            sender.sendMessage(Component.text("Wrong arguments. Use /role help to learn how to use."));
            return true;
        }

        String[] subArgs = new String[args.length - 1];
        System.arraycopy(args, 1, subArgs, 0, subArgs.length);
        return subCommand.execute(sender, subArgs);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if(!gate(sender, "/role (tab)")){
            return List.of();
        }

        if(args.length == 1){
            return SubCommand.filter(subCommands.keySet(), args[0]);
        }

        SubCommand subCommand = subCommands.get(args[0].toLowerCase(Locale.ROOT));
        if(subCommand == null){
            return List.of();
        }

        String[] subArgs = new String[args.length - 1];
        System.arraycopy(args, 1, subArgs, 0, subArgs.length);
        return subCommand.onTabComplete(sender, subArgs);
    }
}
