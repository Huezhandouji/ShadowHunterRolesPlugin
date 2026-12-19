package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 「铁血镇压者」的跨实例攻击力削弱账本，通过 {@link Attribute#ATTACK_DAMAGE} 修饰符降低目标 2 点攻击力，持续 5 秒且重复命中只刷新时长。 */
public final class LinAttackDebuff {

    private LinAttackDebuff() {
    }

    public static final double REDUCTION = 2.0d;

    public static final int DURATION_TICKS = 100;

    private static final String MODIFIER_KEY_PREFIX = "lin_iron_blood_weaken_";

    private static final Map<UUID, Integer> UNTIL_TICK = new ConcurrentHashMap<>();

    /** 施加或刷新目标的攻击力削弱，重复命中只刷新到期刻，返回是否实际改动目标属性。 */
    public static boolean apply(Player target, int currentTick) {
        if (target == null || !target.isOnline()) {
            return false;
        }
        int until = currentTick + DURATION_TICKS;
        UNTIL_TICK.put(target.getUniqueId(), until);
        writeModifier(target);
        return true;
    }

    /** 为目标写入削弱修饰符，先移除再添加以保持幂等。 */
    private static void writeModifier(Player target) {
        var attribute = target.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attribute == null) {
            return;
        }
        AttributeModifier modifier = new AttributeModifier(
                keyFor(target), -REDUCTION, AttributeModifier.Operation.ADD_NUMBER);
        attribute.removeModifier(modifier);
        attribute.addModifier(modifier);
    }

    /** 判断指定账本条目在本刻是否应当移除。 */
    public static boolean shouldExpire(Integer storedUntil, int currentTick, boolean online, boolean alive) {
        if (storedUntil == null) {
            return true;
        }
        if (!online || !alive) {
            return true;
        }
        return currentTick >= storedUntil;
    }

    /** 清理所有已到期或目标已离线的削弱记录，在线存活目标同步摘除修饰符。 */
    public static void sweepExpired(int currentTick) {
        for (Map.Entry<UUID, Integer> entry : UNTIL_TICK.entrySet()) {
            UUID id = entry.getKey();
            Player target = org.bukkit.Bukkit.getPlayer(id);
            boolean online = target != null && target.isOnline();
            boolean alive = online && !target.isDead();
            if (!shouldExpire(entry.getValue(), currentTick, online, alive)) {
                continue;
            }
            if (online) {
                removeModifierQuietly(target);
            }
            UNTIL_TICK.remove(id);
        }
    }

    private static void removeModifierQuietly(Player target) {
        var attribute = target.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attribute == null) {
            return;
        }
        attribute.removeModifier(keyFor(target));
    }

    public static int remainingTicks(UUID target, int currentTick) {
        if (target == null) {
            return 0;
        }
        Integer until = UNTIL_TICK.get(target);
        if (until == null) {
            return 0;
        }
        return Math.max(0, until - currentTick);
    }

    public static boolean isWeakened(UUID target, int currentTick) {
        return remainingTicks(target, currentTick) > 0;
    }

    public static int size() {
        return UNTIL_TICK.size();
    }

    public static void resetForTest() {
        UNTIL_TICK.clear();
    }

    /** 生成该玩家专用的修饰符键，Bukkit 按玩家实例隔离属性表，前缀用于避免与其它属性修饰符冲突。 */
    private static org.bukkit.NamespacedKey keyFor(Player target) {
        return new org.bukkit.NamespacedKey("shadowhunterroles", MODIFIER_KEY_PREFIX + target.getUniqueId());
    }
}
