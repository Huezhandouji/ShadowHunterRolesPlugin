package com.shadowHunterRolesPlugin.command;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * 子指令 {@code /role debug <cooldown|sched>}，按话题分发调试命令。
 */
public class DebugCommand implements SubCommand {

    static final String CONSOLE_PREFIX = "[command-debug]";

    static void log(String text){
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if(plugin == null) return;
        plugin.getLogger().info(CONSOLE_PREFIX + " " + text);
    }

    private final Map<String, SubCommand> topics = new TreeMap<>();

    public DebugCommand(RoleManager roleManager){
        registerTopic(new DebugCooldownCommand(roleManager));
        registerTopic(new DebugSchedCommand(roleManager));
    }

    private void registerTopic(SubCommand topic){
        topics.put(topic.getName().toLowerCase(Locale.ROOT), topic);
    }

    @Override
    public String getName(){
        return "debug";
    }

    @Override
    public String getUsage(){
        return "debug <cooldown|sched> ...";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args){
        if(!(sender instanceof Player player)) return true;

        if(!CommandAccess.check(sender, "/role debug")){
            player.sendMessage(Component.text(CommandAccess.NO_PERMISSION));
            return true;
        }

        SubCommand topic = args.length == 0 ? null : topics.get(args[0].toLowerCase(Locale.ROOT));
        if(topic == null){
            player.sendMessage(Component.text("Wrong arguments. Use /role help to learn how to use."));
            return true;
        }

        String[] rest = new String[args.length - 1];
        System.arraycopy(args, 1, rest, 0, rest.length);
        return topic.execute(player, rest);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args){
        if(!(sender instanceof Player player) || !CommandAccess.check(sender, "/role debug (tab)")) return List.of();

        if(args.length == 1) return SubCommand.filter(topics.keySet(), args[0]);

        SubCommand topic = topics.get(args[0].toLowerCase(Locale.ROOT));
        if(topic == null) return List.of();

        String[] rest = new String[args.length - 1];
        System.arraycopy(args, 1, rest, 0, rest.length);
        return topic.onTabComplete(player, rest);
    }
}
