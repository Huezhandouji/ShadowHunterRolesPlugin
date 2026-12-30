package com.shadowHunterRolesPlugin.roleComponent.custom.seek;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** 寻我专属的物品配色。冷却、禁用、计时和物品身份仍由热栏框架负责。 */
public final class SeekItems {
    public static final TextColor GOLD = TextColor.color(0xFFCF60);
    private static final TextColor IVORY = TextColor.color(0xFFF1D5);
    private static final TextColor ASH = TextColor.color(0xA7A4B9);

    private SeekItems() {}

    public static Component title(String text) {
        return Component.text(text, IVORY).decorate(TextDecoration.BOLD).decoration(TextDecoration.ITALIC, false);
    }

    public static Component heading(String text) {
        return Component.text("▽  " + text, GOLD).decoration(TextDecoration.ITALIC, false);
    }

    public static Component line(String text) {
        return Component.text(text, IVORY).decoration(TextDecoration.ITALIC, false);
    }

    public static Component note(String text) {
        return Component.text(text, ASH).decoration(TextDecoration.ITALIC, false);
    }

    public static ItemStack skill(ItemStack stack, String action, boolean channelling) {
        Material type = stack.getType();
        stack.editMeta(meta -> style(meta, type, action, channelling));
        return stack;
    }

    public static void style(ItemMeta meta, Material type, String action, boolean channelling, Component... hints) {
        Component name = meta.displayName();
        boolean ready = type != Material.BARRIER && type != Material.STRUCTURE_VOID && !channelling;
        if (name != null) {
            if (ready) name = name.color(IVORY);
            meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        }

        // 只替换基类的通用状态行和分隔线，保留引导动画、倍率提示和技能追加的动态行。
        List<Component> original = meta.lore();
        if (original == null || original.size() < 2 || !(original.get(1) instanceof TextComponent divider)
                || !divider.content().equals("====================")) return;
        List<Component> lore = new ArrayList<>(original);
        Component status = switch (type) {
            case BARRIER -> Component.text("已禁用", NamedTextColor.RED);
            case STRUCTURE_VOID -> note("冷却中");
            default -> channelling ? original.getFirst() : Component.text("就绪", GOLD);
        };
        lore.set(0, heading(action).append(note("  ·  ")).append(status));
        lore.set(1, Component.empty());
        lore.addAll(1, List.of(hints));
        for (int i = 2; i < lore.size(); i++) {
            lore.set(i, lore.get(i).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
    }
}
