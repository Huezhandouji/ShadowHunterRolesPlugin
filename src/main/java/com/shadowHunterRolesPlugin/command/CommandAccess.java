package com.shadowHunterRolesPlugin.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.config.ConfigKey;
import com.shadowHunterRolesPlugin.config.ConfigurationManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 指令权限门禁，基于服务器根目录的 {@code ops.json} 等级与配置中的最低要求等级进行校验。
 * <p>控制台与 RCON 默认放行，其余发送者拒绝。{@code ops.json} 缺失或损坏时按 fail-closed 拒绝全部玩家。
 * 等级表缓存 {@value #CACHE_TTL_MILLIS} 毫秒，文件变更立即失效。
 */
final class CommandAccess {

    static final String CONFIG_KEY = ConfigurationManager.COMMAND_PERMISSION_LEVEL.getPath();
    static final int DEFAULT_REQUIRED_LEVEL = ConfigurationManager.COMMAND_PERMISSION_LEVEL.getDefaultValue();
    static final int MAX_LEVEL = ConfigurationManager.COMMAND_PERMISSION_LEVEL.getMax();
    static final String NO_PERMISSION = "You do not have permission to use this command.";

    private static final long CACHE_TTL_MILLIS = 5_000L;

    private static Map<String, Integer> levels = Map.of();
    private static long loadedAt = 0L;
    private static long loadedFileStamp = Long.MIN_VALUE;
    private static boolean lastLoadFailed = false;
    private static String lastFailureReason = null;
    private static boolean pathLogged = false;

    private CommandAccess() {
    }

    static File opsFile() {
        return new File(Bukkit.getWorldContainer(), "ops.json");
    }

    static File configFile() {
        ConfigurationManager manager = ConfigurationManager.installed();
        return manager != null ? manager.getFile() : null;
    }

    /** 判断发送者是否有权执行指令，被拒绝时写入 FINE 日志。 */
    static boolean check(CommandSender sender, String action) {
        if (sender instanceof Player player) {
            refreshIfStale();
            Integer level = levels.get(player.getName().toLowerCase(Locale.ROOT));
            int effective = level != null ? level : 0;
            int required = requiredLevel();
            boolean allowed = effective >= required;
            if (!allowed) {
                fine("denied " + action + " for " + player.getName()
                        + " (level=" + effective + ", required=" + required + ")");
            }
            return allowed;
        }
        if (sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender) {
            return true;
        }
        fine("denied " + action + " for " + sender.getClass().getSimpleName() + " (unsupported sender)");
        return false;
    }

    static int requiredLevel() {
        ConfigurationManager manager = ConfigurationManager.installed();
        if (manager == null) {
            return DEFAULT_REQUIRED_LEVEL;
        }
        return manager.get(ConfigurationManager.COMMAND_PERMISSION_LEVEL);
    }

    static void sendNoPermission(CommandSender sender) {
        if (sender instanceof Player player) {
            player.sendMessage(Component.text(NO_PERMISSION));
        }
    }

    private static void refreshIfStale() {
        long now = System.currentTimeMillis();
        File file = opsFile();
        long stamp = file.isFile() ? (file.lastModified() * 31L + file.length()) : -1L;

        boolean fresh = (now - loadedAt) < CACHE_TTL_MILLIS && stamp == loadedFileStamp && loadedAt != 0L;
        if (fresh) return;

        loadedAt = now;
        loadedFileStamp = stamp;
        try {
            Map<String, Integer> parsed = parse(file);
            levels = parsed;
            if (lastLoadFailed) {
                lastLoadFailed = false;
                lastFailureReason = null;
                log("ops.json readable again: " + file.getAbsolutePath() + " (entries=" + parsed.size() + ")");
            }
            if (!pathLogged) {
                pathLogged = true;
                log("ops.json resolved at " + file.getAbsolutePath() + " (entries=" + parsed.size() + ")");
            }
        } catch (Throwable t) {
            // 读盘失败时置空表，拒绝所有玩家
            levels = Map.of();
            String reason = t.getClass().getSimpleName() + ": " + t.getMessage();
            if (!lastLoadFailed || !reason.equals(lastFailureReason)) {
                lastLoadFailed = true;
                lastFailureReason = reason;
                severe("cannot read ops.json at " + file.getAbsolutePath()
                        + " — all players will be denied — " + reason);
            }
        }
    }

    private static Map<String, Integer> parse(File file) throws IOException {
        if (!file.isFile()) {
            throw new IOException("ops.json not found");
        }
        String raw = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        JsonElement root = JsonParser.parseString(raw);
        if (!root.isJsonArray()) {
            throw new IOException("ops.json root is not a JSON array");
        }
        Map<String, Integer> parsed = new HashMap<>();
        for (JsonElement element : root.getAsJsonArray()) {
            if (!element.isJsonObject()) {
                throw new IOException("ops.json contains a non-object entry");
            }
            JsonObject entry = element.getAsJsonObject();
            if (!entry.has("name") || entry.get("name").isJsonNull()
                    || entry.get("name").getAsString().isBlank()) {
                throw new IOException("ops.json entry without a usable name");
            }
            if (!entry.has("level") || entry.get("level").isJsonNull() || !entry.get("level").isJsonPrimitive()
                    || !entry.get("level").getAsJsonPrimitive().isNumber()) {
                throw new IOException("ops.json entry '" + entry.get("name").getAsString() + "' without an integer level");
            }
            parsed.put(entry.get("name").getAsString().toLowerCase(Locale.ROOT), entry.get("level").getAsInt());
        }
        return Map.copyOf(parsed);
    }

    private static void log(String text) {
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) return;
        plugin.getLogger().info("[command-access] " + text);
    }

    private static void fine(String text) {
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) return;
        plugin.getLogger().fine("[command-access] " + text);
    }

    private static void severe(String text) {
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) return;
        plugin.getLogger().severe("[command-access] " + text);
    }
}
