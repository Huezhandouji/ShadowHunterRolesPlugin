package com.shadowHunterRolesPlugin.command;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 玩家目标参数解析器，支持 {@code @s}、Bukkit 目标选择器与在线玩家名。
 * 仅当解析结果恰好为 1 名在线玩家时成功，否则返回具体失败原因。
 */
final class PlayerTargets {

    enum Failure {
        MALFORMED,
        NO_MATCH,
        MULTIPLE,
        NOT_FOUND
    }

    record Result(Player player, Failure failure, int matched) {

        static Result hit(Player player) {
            return new Result(player, null, 1);
        }

        static Result miss(Failure failure, int matched) {
            return new Result(null, failure, matched);
        }

        boolean resolved() {
            return player != null;
        }
    }

    private PlayerTargets() {
    }

    static Result resolve(CommandSender sender, String raw) {        if (raw == null || raw.isBlank()) {
            return selfOrMiss(sender);
        }
        if (ComponentOperationDispatcher.SELF_TOKEN.equalsIgnoreCase(raw)) {
            return selfOrMiss(sender);
        }
        if (raw.startsWith("@")) {
            return resolveSelector(sender, raw);
        }
        Player exact = Bukkit.getPlayerExact(raw);
        if (exact != null) {
            return exact.isOnline() ? Result.hit(exact) : Result.miss(Failure.NOT_FOUND, 0);
        }
        Player lenient = Bukkit.getPlayer(raw);
        if (lenient == null || !lenient.isOnline()) {
            return Result.miss(Failure.NOT_FOUND, 0);
        }
        return Result.hit(lenient);
    }

    static String targetRequired(String commandName) {
        return "The target is required: pass a player name or a selector (use @s for yourself)."
                + "  Usage: " + commandName;
    }

    static String rejection(String token, Result result, String notFoundSentence) {
        return switch (result.failure()) {
            case MALFORMED -> "Cannot parse the target selector you provided: " + token;
            case NO_MATCH -> "No online player matched the target selector you provided: " + token;
            case MULTIPLE -> "The target selector you provided matched " + result.matched()
                    + " players; it must match exactly one: " + token;
            case NOT_FOUND -> notFoundSentence;
        };
    }

    private static Result resolveSelector(CommandSender sender, String raw) {
        List<Entity> selected;
        try {
            selected = Bukkit.selectEntities(sender, raw);
        } catch (IllegalArgumentException malformed) {
            ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
            if (plugin != null) {
                plugin.getLogger().info("[target-selector] rejected token=" + raw
                        + " exception=" + malformed.getClass().getName());
            }
            return Result.miss(Failure.MALFORMED, 0);
        }
        if (selected == null || selected.isEmpty()) {
            return Result.miss(Failure.NO_MATCH, 0);
        }
        if (selected.size() > 1) {
            return Result.miss(Failure.MULTIPLE, selected.size());
        }
        Entity only = selected.get(0);
        if (!(only instanceof Player player) || !player.isOnline()) {
            return Result.miss(Failure.NO_MATCH, selected.size());
        }
        return Result.hit(player);
    }

    private static Result selfOrMiss(CommandSender sender) {
        return sender instanceof Player player ? Result.hit(player) : Result.miss(Failure.NOT_FOUND, 0);
    }
}
