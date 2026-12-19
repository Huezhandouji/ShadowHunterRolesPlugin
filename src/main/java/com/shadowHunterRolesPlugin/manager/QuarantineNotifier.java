package com.shadowHunterRolesPlugin.manager;

import com.shadowHunterRolesPlugin.platform.RolesContext;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * 故障隔离通知器，向全服发送简报并向 OP 发送详情，同一角色与组件在 {@link #DEDUP_WINDOW_MS} 毫秒内只播报一次。
 */
public final class QuarantineNotifier {

    public static final long DEDUP_WINDOW_MS = 30_000L;

    private final RolesContext context;

    private final Map<String, Long> lastAnnouncement = new HashMap<>();

    private long announcedCount = 0;
    private long suppressedCount = 0;

    public QuarantineNotifier(RolesContext context) {
        this.context = context;
    }

    /** 判断给定键在当前时刻是否允许播报，窗口内重复触发会被限流计数。 */
    public boolean shouldAnnounce(String key, long now) {
        Long last = lastAnnouncement.get(key);
        if (last != null && now - last < DEDUP_WINDOW_MS) {
            suppressedCount++;
            return false;
        }
        lastAnnouncement.put(key, now);
        announcedCount++;
        return true;
    }

    public long announcedCount() {
        return announcedCount;
    }

    public long suppressedCount() {
        return suppressedCount;
    }

    public int trackedKeys() {
        return lastAnnouncement.size();
    }

    /** 播报一次故障隔离通知，被限流时返回 false。 */
    public boolean announce(String roleId, String playerName, String componentId, String phase, Throwable failure) {
        String key = roleId + ":" + componentId;
        if (!shouldAnnounce(key, System.currentTimeMillis())) {
            context.logger().info("[quarantine] announcement suppressed by the rate limiter (key=" + key
                    + ", window=" + DEDUP_WINDOW_MS + "ms, announced=" + announcedCount
                    + ", suppressed=" + suppressedCount + ")");
            return false;
        }

        Component brief = Component.text("[ShadowHunter] " + playerName + "'s role '" + roleId
                + "' has been disabled after a component failure.", NamedTextColor.RED);

        Component detail = Component.text("[ShadowHunter/OP] role=" + roleId
                + " | player=" + playerName
                + " | component=" + componentId
                + " | phase=" + phase
                + " | exception=" + (failure == null ? "null" : failure.getClass().getName())
                + (failure == null || failure.getMessage() == null ? "" : ": " + failure.getMessage())
                + stackSummary(failure), NamedTextColor.GOLD);

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(brief);
            if (online.isOp()) {
                online.sendMessage(detail);
            }
        }
        context.logger().info("[quarantine] announced role=" + roleId + " component=" + componentId
                + " to " + Bukkit.getOnlinePlayers().size() + " online player(s) (rate-limit key=" + key + ").");
        return true;
    }

    private static String stackSummary(Throwable failure) {
        if (failure == null) {
            return "";
        }
        StackTraceElement[] trace = failure.getStackTrace();
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < Math.min(3, trace.length); i++) {
            summary.append(" <- ").append(trace[i]);
        }
        return summary.toString();
    }
}
