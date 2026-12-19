package com.shadowHunterRolesPlugin.platform;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 跨实例阵营注册表，维护在线玩家的阵营组件并提供敌对查询。
 * 未注册的玩家按 {@link Faction#UNKNOWN} 处理，由 {@code FactionComponent} 在构造和停止时自行注册与注销。
 */
public final class FactionManager {

    private static final Map<UUID, FactionComponent> COMPONENTS = new ConcurrentHashMap<>();

    private FactionManager() {
    }

    public static void register(FactionComponent component) {
        if (component != null && component.ownerId() != null) {
            COMPONENTS.put(component.ownerId(), component);
        }
    }

    /** 仅当当前登记项为同一组件实例时移除，避免换角色期间旧实例注销误删新登记。 */
    public static void unregister(FactionComponent component) {
        if (component != null && component.ownerId() != null) {
            COMPONENTS.remove(component.ownerId(), component);
        }
    }

    public static Faction factionOf(UUID uuid) {
        FactionComponent component = uuid != null ? COMPONENTS.get(uuid) : null;
        return component != null ? component.faction() : Faction.UNKNOWN;
    }

    /** 判断 {@code self} 阵营是否视目标玩家为敌人。 */
    public static boolean isHostile(Faction self, UUID other) {
        return other != null
                && Hostility.isHostileTo(self, factionOf(other),
                        CombatPresence.participates(onlinePlayer(other)));
    }

    /** 判断 {@code first} 是否视 {@code second} 为敌人。 */
    public static boolean isHostile(UUID first, UUID second) {
        return first != null && second != null && isHostile(factionOf(first), second);
    }

    public static int registeredCount() {
        return COMPONENTS.size();
    }

    private static Player onlinePlayer(UUID uuid) {
        return Bukkit.getServer() == null ? null : Bukkit.getPlayer(uuid);
    }
}
