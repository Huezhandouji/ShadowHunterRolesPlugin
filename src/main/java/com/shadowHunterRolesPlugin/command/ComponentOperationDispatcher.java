package com.shadowHunterRolesPlugin.command;
import com.shadowHunterRolesPlugin.core.component.ComponentRegistry;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.api.RoleAPI;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.manager.RoleManager;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 组件操作指令的校验、权限检查、派发与审计入口，须在服务器主线程调用。
 */
public final class ComponentOperationDispatcher {

    public static final String PERMISSION_PREFIX = "shadowhunterroles.operation";
    private static final String AUDIT_PREFIX = "[component-operation]";
    public static final String SELF_TOKEN = "@s";

    private final RoleManager roleManager;
    private final RoleAPI roleAPI;

    public ComponentOperationDispatcher(RoleManager roleManager, RoleAPI roleAPI) {
        this.roleManager = roleManager;
        this.roleAPI = roleAPI;
    }

    /**
     * 校验目标玩家、定位组件、核查权限并调用 {@link RoleAPI#executeComponentOperation}，同时记录审计日志。
     */
    public Outcome dispatch(CommandSender sender, String targetToken, String componentId, String payload) {
        String auditTarget = (targetToken == null || targetToken.isBlank()) ? SELF_TOKEN : targetToken;

        if (!Bukkit.isPrimaryThread()) {
            return refuse(sender, auditTarget, componentId, payload, "not-on-primary-thread",
                    "This command can only run on the server thread.");
        }

        Player target = resolveTarget(sender, targetToken);
        if (target == null) {
            boolean known = targetToken != null && !targetToken.isBlank()
                    && Bukkit.getOfflinePlayer(targetToken).hasPlayedBefore();
            return refuse(sender, auditTarget, componentId, payload, known ? "target-offline" : "target-not-found",
                    known
                            ? "Player '" + targetToken + "' is not online."
                            : "No online player named '" + targetToken + "'. (Use @s for yourself.)");
        }

        RoleInstance instance = roleManager.getRoleInstance(target);
        if (instance == null) {
            return refuse(sender, auditTarget, componentId, payload, "no-role-instance",
                    "Player '" + target.getName() + "' has no role instance.");
        }

        List<RoleComponent> components = instance.componentRegistry().all();
        Resolution resolution = resolve(components, componentId);
        switch (resolution.kind()) {
            case NO_SUCH_ID -> {
                return refuse(sender, auditTarget, componentId, payload, "no-such-component-id",
                        "No component with id '" + resolution.id() + "' on " + target.getName()
                                + ". Available ids: " + String.join(", ", resolution.availableIds())
                                + " (if you meant a player, make sure they are online).");
            }
            case AMBIGUOUS -> {
                return refuse(sender, auditTarget, componentId, payload, "ambiguous-component-id",
                        "Id '" + resolution.id() + "' matches " + resolution.matches()
                                + " components on " + target.getName() + "; use '" + resolution.id() + "#<index>'"
                                + " (indexes are 0-based: 0.." + (resolution.matches() - 1) + ").");
            }
            case BAD_INDEX -> {
                return refuse(sender, auditTarget, componentId, payload, "bad-index",
                        "'#" + resolution.indexToken() + "' is not a usable index for '" + resolution.id()
                                + "' (0-based, available: 0.." + (resolution.matches() - 1) + ").");
            }
            case OK -> {
            }
        }

        String node = PERMISSION_PREFIX + "." + resolution.id();
        if (!CommandAccess.check(sender, "/role operation " + resolution.id())) {
            CommandAccess.sendNoPermission(sender);
            return audit(sender, auditTarget, componentId, payload, "denied-by-gate", null, false,
                    Component.empty());
        }
        if (!sender.hasPermission(node)) {
            Component echo = Component.text("You do not have permission to operate this component.");
            if (sender instanceof Player player) {
                player.sendMessage(echo);
            }
            return audit(sender, auditTarget, componentId, payload, "denied-by-node:" + node, null, false, echo);
        }

        String returned;
        try {
            returned = roleAPI.executeComponentOperation(target.getUniqueId(), componentId, payload);
        } catch (RuntimeException unexpected) {
            return refuse(sender, auditTarget, componentId, payload,
                    "unexpected:" + unexpected.getClass().getSimpleName(), "The operation failed and was refused.");
        }

        String reason = returned == null ? "refused-by-component" : "ok";
        Component echo = returned == null
                ? Component.text("§c§l[OPERATION FAILED]§r ").append(Component.text("Unknown operation, or the component refused it.", NamedTextColor.WHITE))
                : Component.text("§a§l[OPERATION SUCCEED]§r ").append(Component.text(returned.isEmpty() ? "(no value)" : returned));
        if (sender instanceof Player player) {
            player.sendMessage(echo);
        }
        return audit(sender, auditTarget, componentId, payload, reason, returned, returned != null, echo);
    }

    /** 按 {@code id} 或 {@code id#index}（0 基）定位唯一组件。 */
    static Resolution resolve(List<RoleComponent> components, String componentId) {
        String raw = componentId == null ? "" : componentId;
        int separator = raw.lastIndexOf('#');
        String id = separator < 0 ? raw : raw.substring(0, separator);
        String indexToken = separator < 0 ? null : raw.substring(separator + 1);

        List<String> available = availableIds(components);
        if (id.isEmpty()) {
            return new Resolution(Resolution.Kind.NO_SUCH_ID, null, raw, null, indexToken, 0, available);
        }

        List<RoleComponent> matches = new ArrayList<>();
        for (RoleComponent component : components) {
            if (component != null && id.equals(component.getId())) {
                matches.add(component);
            }
        }
        if (matches.isEmpty()) {
            return new Resolution(Resolution.Kind.NO_SUCH_ID, null, id, null, indexToken, 0, available);
        }

        if (indexToken == null) {
            if (matches.size() > 1) {
                return new Resolution(Resolution.Kind.AMBIGUOUS, null, id, null, null, matches.size(), available);
            }
            return new Resolution(Resolution.Kind.OK, matches.get(0), id, null, null, 1, available);
        }

        int index;
        try {
            index = Integer.parseInt(indexToken);
        } catch (NumberFormatException notAnIndex) {
            return new Resolution(Resolution.Kind.BAD_INDEX, null, id, null, indexToken, matches.size(), available);
        }
        if (index < 0 || index >= matches.size()) {
            return new Resolution(Resolution.Kind.BAD_INDEX, null, id, index, indexToken, matches.size(), available);
        }
        return new Resolution(Resolution.Kind.OK, matches.get(index), id, index, indexToken, matches.size(), available);
    }

    static List<String> availableIds(List<RoleComponent> components) {
        List<String> ids = new ArrayList<>();
        for (RoleComponent component : components) {
            if (component == null) continue;
            String id = component.getId();
            if (id != null && !ids.contains(id)) {
                ids.add(id);
            }
        }
        return List.copyOf(ids);
    }

    public record Resolution(Kind kind, RoleComponent target, String id, Integer index, String indexToken,
                             int matches, List<String> availableIds) {

        public enum Kind {
            OK,
            NO_SUCH_ID,
            AMBIGUOUS,
            BAD_INDEX
        }
    }

    public record Outcome(boolean handled, Component message) {
    }

    private static Player resolveTarget(CommandSender sender, String targetToken) {
        if (targetToken == null || targetToken.isBlank() || SELF_TOKEN.equalsIgnoreCase(targetToken)) {
            return sender instanceof Player player ? player : null;
        }
        return Bukkit.getPlayerExact(targetToken);
    }

    private static String firstToken(String payload) {
        if (payload == null) {
            return "<null>";
        }
        String trimmed = payload.trim();
        int space = trimmed.indexOf(' ');
        return space < 0 ? trimmed : trimmed.substring(0, space);
    }

    private Outcome refuse(CommandSender sender, String target, String componentId, String payload,
                           String reason, String message) {
        Component echo = Component.text(message);
        if (sender instanceof Player player) {
            player.sendMessage(echo);
        }
        return audit(sender, target, componentId, payload, reason, null, false, echo);
    }

    private Outcome audit(CommandSender sender, String target, String componentId, String payload,
                          String reason, String returned, boolean handled, Component echo) {
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin != null) {
            plugin.getLogger().info(AUDIT_PREFIX + " sender=" + senderName(sender)
                    + " at=" + System.currentTimeMillis()
                    + " op=" + firstToken(payload)
                    + " target=" + target
                    + " componentId=" + componentId
                    + " payload=" + (payload == null ? "<null>" : '"' + payload + '"')
                    + " returned=" + (returned == null ? "<null>" : '"' + returned + '"')
                    + " reason=" + reason);
        }
        return new Outcome(handled, echo);
    }

    private static String senderName(CommandSender sender) {
        if (sender instanceof Player player) {
            return player.getName();
        }
        return sender == null ? "<null>" : sender.getClass().getSimpleName();
    }

    public static List<String> tabComponentIds(List<RoleComponent> components) {
        return availableIds(components);
    }

    static List<String> filterIds(List<String> ids, String prefix) {
        return SubCommand.filter(ids, prefix == null ? "" : prefix.toLowerCase(Locale.ROOT));
    }
}
