package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 艾尔伯特被动「锁定」，维护「猎杀目标」20 秒标记账本与近战积攒的「零件」层数。 */
public class AlbertLockOnPassive extends PassiveSkill {

    public static final String ID = "albert_passive_lockOn";

    public static final int MARK_DURATION_TICKS = 400;

    public static final int PARTS_REQUIRED = 4;

    public static final double MARK_TRUE_DAMAGE_BONUS = 1d;

    public static final double MARK_SOUL_BONUS_DAMAGE = 1d;

    private static final int MARK_VISUAL_INTERVAL_TICKS = 10;

    private final Map<UUID, Integer> marks = new HashMap<>();

    private int parts;

    private int visualTick;

    public AlbertLockOnPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<AlbertLockOnPassive> {

        public Specification() {
            super(Component.text("锁定"),
                    List.of(
                            Component.text("无人机优先攻击范围内的「猎杀目标」"),
                            Component.text("你对「猎杀目标」的攻击附加 1 点真实伤害"),
                            Component.text("击杀「猎杀目标」时立刻部署一架无人机（不超过上限）"),
                            Component.text("近战每命中一次积攒 1 层「零件」，满 4 层自动部署一架高斯无人机")
                    ));
        }

        @Override
        public AlbertLockOnPassive create(String id, ComponentServicesPort services) {
            return new AlbertLockOnPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        marks.clear();
        parts = 0;
        visualTick = 0;
    }

    @Override
    public void stop() {
        marks.clear();
        parts = 0;
        visualTick = 0;
    }

    @Override
    public void update() {
        if (marks.isEmpty()) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        marks.entrySet().removeIf(entry -> isMarkExpired(now, entry.getValue()));

        visualTick++;
        if (visualTick % MARK_VISUAL_INTERVAL_TICKS != 0) {
            return;
        }
        // ===== 标记账本 =====
        for (UUID id : new HashSet<>(marks.keySet())) {
            Player target = Bukkit.getPlayer(id);
            if (target == null || !target.isOnline() || target.isDead() || target.getWorld() == null) {
                continue;
            }
            Location at = target.getLocation().clone().add(0d, 2.35d, 0d);
            AlbertVfx.markAlbertHuntTarget(target.getWorld(), at);
        }
    }

    public boolean mark(Player target) {
        if (target == null) {
            return false;
        }
        int until = Bukkit.getCurrentTick() + MARK_DURATION_TICKS;
        Integer previous = marks.put(target.getUniqueId(), until);
        return previous == null || isMarkExpired(Bukkit.getCurrentTick(), previous);
    }

    public boolean isMarked(UUID target) {
        if (target == null) {
            return false;
        }
        Integer until = marks.get(target);
        return until != null && !isMarkExpired(Bukkit.getCurrentTick(), until);
    }

    public boolean consumeMark(UUID target) {
        if (target == null) {
            return false;
        }
        Integer until = marks.remove(target);
        return until != null && !isMarkExpired(Bukkit.getCurrentTick(), until);
    }

    public void clearMarks() {
        marks.clear();
    }

    public int markCount() {
        return marks.size();
    }

    // ===== 零件层数 =====

    public int parts() {
        return parts;
    }

    public boolean addPart() {
        parts++;
        if (parts >= PARTS_REQUIRED) {
            parts = 0;
            return true;
        }
        return false;
    }

    public void clearParts() {
        parts = 0;
    }

    // ===== 纯函数 =====

    public static boolean isMarkExpired(int nowTick, int untilTick) {
        return nowTick >= untilTick;
    }

    public static int partsAfterHit(int current) {
        int next = current + 1;
        return next >= PARTS_REQUIRED ? 0 : Math.max(0, next);
    }

    static Material displayIcon() {
        return Material.IRON_INGOT;
    }
}
