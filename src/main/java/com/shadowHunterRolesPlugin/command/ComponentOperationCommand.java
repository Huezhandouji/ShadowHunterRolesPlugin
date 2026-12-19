package com.shadowHunterRolesPlugin.command;
import com.shadowHunterRolesPlugin.core.component.ComponentRegistry;

import com.shadowHunterRolesPlugin.api.RoleAPI;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 子指令 {@code /role operation <player|@s> <componentId[#index]> <payload...>}，将操作文本转发给目标组件。
 */
public class ComponentOperationCommand implements SubCommand {

    private final RoleManager roleManager;
    private final ComponentOperationDispatcher dispatcher;

    public ComponentOperationCommand(RoleManager roleManager, RoleAPI roleAPI) {
        this.roleManager = roleManager;
        this.dispatcher = new ComponentOperationDispatcher(roleManager, roleAPI);
    }

    @Override
    public String getName() {
        return "operation";
    }

    @Override
    public String getUsage() {
        return "Usage: /role operation <player|@s> <componentId[#index]> <payload...>"
                + "  e.g. /role operation @s energy current   |   /role operation Steve energy add 5";
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text(getUsage()));
            return true;
        }

        if (!isTargetToken(args[0])) {
            sender.sendMessage(Component.text("The target is required: pass a player name or a selector"
                    + " (players may use @s for themselves)."));
            sender.sendMessage(Component.text(getUsage()));
            return true;
        }
        PlayerTargets.Result resolved = PlayerTargets.resolve(sender, args[0]);
        if (!resolved.resolved()) {
            sender.sendMessage(Component.text(PlayerTargets.rejection(args[0], resolved,
                    "No online player named '" + args[0] + "'. (Players may use @s for themselves.)")));
            return true;
        }
        String targetToken = resolved.player().getName();
        String componentId = args[1];
        int payloadFrom = 2;

        String payload = payloadFrom >= args.length
                ? ""
                : String.join(" ", Arrays.copyOfRange(args, payloadFrom, args.length));

        if (payload.isBlank()) {
            sender.sendMessage(Component.text("This needs an operation payload,"
                    + " e.g. /role operation @s " + componentId + " set 50"));
            return true;
        }

        dispatcher.dispatch(sender, targetToken, componentId, payload);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> candidates = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                candidates.add(online.getName());
            }
            candidates.add(ComponentOperationDispatcher.SELF_TOKEN);
            if (sender instanceof Player player) {
                candidates.addAll(componentIdsOf(player));
            }
            return SubCommand.filter(candidates, args[0]);
        }
        if (args.length == 2) {
            Player target = isTargetToken(args[0])
                    ? Bukkit.getPlayerExact(args[0])
                    : (sender instanceof Player player ? player : null);
            return SubCommand.filter(target == null ? List.of() : componentIdsOf(target), args[1]);
        }
        return List.of();
    }

    private boolean isTargetToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        return token.startsWith("@")
                || Bukkit.getPlayerExact(token) != null;
    }

    private List<String> componentIdsOf(Player player) {
        RoleInstance instance = roleManager.getRoleInstance(player);
        if (instance == null) {
            return List.of();
        }
        List<RoleComponent> components = instance.componentRegistry().all();
        return ComponentOperationDispatcher.tabComponentIds(components);
    }
}
