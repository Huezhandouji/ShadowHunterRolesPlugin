package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 「命运的征服」命中时的短暂 FOV 脉冲工具，通过添加 0.1 秒 {@code Attribute.MOVEMENT_SPEED} 标量修饰符实现视野放大，到期后由 {@link #tick} 回收。 */
public final class ResistFov {

    private ResistFov() {
    }

    private static final NamespacedKey PULSE_KEY = KeyFactory.Registry.of("resist_fov_pulse");

    private static final double PULSE_AMOUNT = 0.85d;

    private static final AttributeModifier PULSE = new AttributeModifier(
            PULSE_KEY, PULSE_AMOUNT, AttributeModifier.Operation.ADD_SCALAR);

    private static final Map<UUID, Integer> UNTIL = new ConcurrentHashMap<>();

    /** 触发一次持续指定刻数的 FOV 脉冲，重复触发先移除再添加。 */
    public static void punch(Player player, int nowTick, int ticks) {
        if (player == null || ticks <= 0) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(PULSE);
        speed.addModifier(PULSE);
        UNTIL.put(player.getUniqueId(), nowTick + ticks);
    }

    public static void tick(Player player, int nowTick) {
        if (player == null) {
            return;
        }
        UUID id = player.getUniqueId();
        Integer until = UNTIL.get(id);
        if (until == null) {
            return;
        }
        if (nowTick >= until) {
            clear(player);
        }
    }

    public static void clear(Player player) {
        if (player == null) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(PULSE);
        }
        UNTIL.remove(player.getUniqueId());
    }

    public static boolean isPulsing(Player player) {
        return player != null && UNTIL.containsKey(player.getUniqueId());
    }

    public static double pulseAmount() {
        return PULSE_AMOUNT;
    }
}
