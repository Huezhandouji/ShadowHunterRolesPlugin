package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 无状态热键栏渲染器，将渲染计划中的槽位物品直接写入玩家背包并比对上一帧基线。 */
public final class HotbarRenderer {

    /** 单条槽位渲染计划。 */
    public record Entry(int slot, ItemStack item) {
    }

    /** 本帧渲染计划供给接口。 */
    @FunctionalInterface
    public interface Plan {
        List<Entry> entries();
    }

    /** 单帧渲染结果，包含新基线与是否发生变化的标记。 */
    public record Result(Map<Integer, ItemStack> baseline, boolean changed) {

        public static final Result NOTHING = new Result(null, false);
    }

    private final Plan plan;

    public HotbarRenderer(Plan plan) {
        this.plan = plan;
    }

    private static boolean differsFromLast(Map<Integer, ItemStack> lastRendered, int slot, ItemStack incoming) {
        if (lastRendered == null) {
            return true; 
        }
        ItemStack before = lastRendered.get(slot);
        if (before == null) {
            return true; 
        }
        return !before.equals(incoming); 
    }

    /** 纯函数变化判定，首帧或槽位新增内容时返回 true。 */
    public static boolean contentDiffers(Map<Integer, ?> previous, int slot, boolean incomingDifferent) {
        if (previous == null) {
            return true;
        }
        if (!previous.containsKey(slot)) {
            return true;
        }
        return incomingDifferent;
    }

    /** 按计划逐槽写入物品并返回本帧新基线与变化结论。 */
    public Result render(Player player, Map<Integer, ItemStack> lastRendered) {
        List<Entry> entries = (plan == null) ? null : plan.entries();
        if (entries == null || entries.isEmpty() || player == null) {
            return Result.NOTHING;
        }

        Inventory inv = player.getInventory();
        Map<Integer, ItemStack> rendered = new HashMap<>();
        for (Entry entry : entries) {
            if (entry == null || entry.item() == null) continue;
            rendered.put(entry.slot(), entry.item());
        }
        if (rendered.isEmpty()) {
            return Result.NOTHING;
        }

        boolean changed = false;
        for (Map.Entry<Integer, ItemStack> written : rendered.entrySet()) {
            if (differsFromLast(lastRendered, written.getKey(), written.getValue())) {
                changed = true;
            }
            inv.setItem(written.getKey(), written.getValue());
        }
        return new Result(rendered, changed);
    }
}
