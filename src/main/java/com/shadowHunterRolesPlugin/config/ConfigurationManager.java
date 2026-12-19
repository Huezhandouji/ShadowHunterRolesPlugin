package com.shadowHunterRolesPlugin.config;

import org.bukkit.configuration.Configuration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * 配置管理器，提供带缓存的配置读取与默认值回落。
 * <p>数据目录下的 {@code config.yml} 缓存 {@value #TTL_MILLIS} 毫秒，文件修改或长度变化时立即重载，无需重启。
 * 文件缺失或读取失败时安全回落默认值，数值越界时夹取到合法范围。
 */
public final class ConfigurationManager {

    public static final ConfigKey<Integer> COMMAND_PERMISSION_LEVEL = ConfigKey.integer(
            "command-permission-level", 3, 0, 4,
            "使用本插件指令（/role 及其全部子指令）所需的最低权限等级；0-4，默认 3");

    private static final long TTL_MILLIS = 5_000L;

    private static ConfigurationManager installed;

    private final Plugin plugin;
    private final File file;
    private final Logger logger;

    private long loadedAt = 0L;
    private long fileStamp = Long.MIN_VALUE;
    private Configuration source;
    private String sourceLabel = "unread";
    private String loadFailure = null;

    private final Map<String, Object> loggedValue = new HashMap<>();

    public ConfigurationManager(Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.file = new File(plugin.getDataFolder(), "config.yml");
        this.logger = plugin.getLogger();
    }

    public static void install(ConfigurationManager manager) {
        installed = manager;
    }

    public static ConfigurationManager installed() {
        return installed;
    }

    public File getFile() {
        return file;
    }

    /** 读取配置键的当前值，缺失或非法时回落默认值，不抛异常。 */
    public <T> T get(ConfigKey<T> key) {
        Objects.requireNonNull(key, "key");
        refreshIfStale();
        Object raw = source != null ? source.get(key.getPath(), null) : null;
        ConfigKey.Resolution<T> resolution = key.resolve(raw);
        logIfChanged(key, resolution);
        return resolution.getValue();
    }

    private void refreshIfStale() {
        long now = System.currentTimeMillis();
        long stamp = file.isFile() ? (file.lastModified() * 31L + file.length()) : -1L;
        if (loadedAt != 0L && (now - loadedAt) < TTL_MILLIS && stamp == fileStamp) {
            return;
        }
        loadedAt = now;
        fileStamp = stamp;
        try {
            if (file.isFile()) {
                source = YamlConfiguration.loadConfiguration(file);
                sourceLabel = "file";
            } else {
                source = plugin.getConfig();
                sourceLabel = "jar-default";
            }
            if (loadFailure != null) {
                log("config readable again at " + file.getAbsolutePath() + " (source=" + sourceLabel + ")");
                loadFailure = null;
            }
        } catch (Throwable failure) {
            // 读盘失败时回落默认值，避免影响指令可用性
            source = null;
            sourceLabel = "unreadable";
            String reason = failure.getClass().getSimpleName() + ": " + failure.getMessage();
            if (!reason.equals(loadFailure)) {
                loadFailure = reason;
                log("config file unreadable at " + file.getAbsolutePath()
                        + " — falling back to defaults — " + reason);
            }
        }
    }

    private void logIfChanged(ConfigKey<?> key, ConfigKey.Resolution<?> resolution) {
        String path = key.getPath();
        Object raw = resolution.getRaw();
        if (resolution.isDefaultValueUsed() && raw != null) {
            log("config " + path + "=" + raw + " is not a usable value — falling back to "
                    + key.getDefaultValue());
        }
        if (resolution.isClamped()) {
            log("config " + path + "=" + raw + " out of range " + key.getMin() + "-" + key.getMax()
                    + " — clamped to " + resolution.getValue());
        }
        Object current = resolution.getValue();
        Object previous = loggedValue.get(path);
        if (previous == null) {
            loggedValue.put(path, current);
            log("config " + path + " = " + current + " (source=" + sourceLabel + ")");
        } else if (!previous.equals(current)) {
            loggedValue.put(path, current);
            log("config " + path + ": " + previous + " -> " + current + " (source=" + sourceLabel + ")");
        }
    }

    private void log(String text) {
        logger.info("[config] " + text);
    }
}
