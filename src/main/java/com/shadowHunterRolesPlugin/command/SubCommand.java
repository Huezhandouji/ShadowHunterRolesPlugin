package com.shadowHunterRolesPlugin.command;

import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * {@code /role} 子指令接口，传给 {@link #execute} 与 {@link #onTabComplete} 的参数均已剥离子指令名。
 */
public interface SubCommand {

    String getName();

    String getUsage();

    boolean execute(CommandSender sender, String[] args);

    default List<String> onTabComplete(CommandSender sender, String[] args) {
        return List.of();
    }

    /** 按前缀不区分大小写过滤候选项。 */
    static List<String> filter(Collection<String> candidates, String prefix) {
        List<String> result = new ArrayList<>();
        String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(lowerPrefix)) {
                result.add(candidate);
            }
        }
        return result;
    }
}
