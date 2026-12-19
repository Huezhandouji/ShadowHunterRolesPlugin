package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.util.DamageUtil;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.DamageKind;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 生命与伤害结算组件，统一封装角色生命上限修饰符、治疗、四类伤害原语以及受伤、治疗、击杀监听订阅。 */
public class VitalsComponent extends RoleComponent {

    public static final String ID = "vitals";

    public static final double BASE_MAX_HEALTH = 20d;

    public static final double ROLE_HEALTH_CAP = 40d;

    public static final NamespacedKey HEALTH_MODIFIER_KEY =
            KeyFactory.Registry.of("role_health_modifier");

    public VitalsComponent(String id, ComponentServicesPort services) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<VitalsComponent> {

        public Specification() {
            super("Vitals");
        }

        @Override
        public VitalsComponent create(String id, ComponentServicesPort services) {
            return new VitalsComponent(id, services);
        }
    }

    /** 为玩家施加角色生命上限修饰符并回复满血。 */
    @Override
    public void start() {
        Player target = self();
        if (target == null) {
            return;
        }
        applyHealthModifier(HEALTH_MODIFIER_KEY, ROLE_HEALTH_CAP);
        restoreFull(target);
    }

    /** 移除角色生命上限修饰符。 */
    @Override
    public void stop() {
        Player target = self();
        if (target == null) {
            return;
        }
        removeHealthModifier(HEALTH_MODIFIER_KEY);
    }

    private Player self() {
        return svc().self().player();
    }

    // ===== 受伤与治疗订阅 =====

    /** 受伤结算载荷，非玩家伤害来源时 {@code source} 为 null。 */
    public record Damaged(Player source, double amount) {
    }

    /** 受治疗结算载荷。 */
    public record Healed(double amount) {
    }

    /** 受伤监听登记。 */
    public record DamagedListener(RoleComponent owner, Consumer<Damaged> listener) {
    }

    /** 受治疗监听登记。 */
    public record HealedListener(RoleComponent owner, Consumer<Healed> listener) {
    }

    private final List<DamagedListener> damagedListeners = new ArrayList<>();

    private final List<HealedListener> healedListeners = new ArrayList<>();

    /** 注册受伤结算后的观察监听器，返回句柄供按引用移除。 */
    public DamagedListener addDamagedListener(RoleComponent owner, Consumer<Damaged> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        DamagedListener entry = new DamagedListener(owner, listener);
        if (!damagedListeners.contains(entry)) {
            damagedListeners.add(entry);
        }
        return entry;
    }

    /** 注册受治疗结算后的观察监听器，返回句柄供按引用移除。 */
    public HealedListener addHealedListener(RoleComponent owner, Consumer<Healed> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        HealedListener entry = new HealedListener(owner, listener);
        if (!healedListeners.contains(entry)) {
            healedListeners.add(entry);
        }
        return entry;
    }

    /** 按引用移除受伤监听器。 */
    public boolean removeDamagedListener(DamagedListener entry) {
        return entry != null && damagedListeners.remove(entry);
    }

    /** 按引用移除受治疗监听器。 */
    public boolean removeHealedListener(HealedListener entry) {
        return entry != null && healedListeners.remove(entry);
    }

    public int damagedListenerCount() {
        return damagedListeners.size();
    }

    public int healedListenerCount() {
        return healedListeners.size();
    }

    /** 基于快照遍历受伤监听登记。 */
    public void forEachDamagedListener(Consumer<DamagedListener> action) {
        if (action == null) {
            return;
        }
        for (DamagedListener entry : List.copyOf(damagedListeners)) {
            action.accept(entry);
        }
    }

    /** 基于快照遍历受治疗监听登记。 */
    public void forEachHealedListener(Consumer<HealedListener> action) {
        if (action == null) {
            return;
        }
        for (HealedListener entry : List.copyOf(healedListeners)) {
            action.accept(entry);
        }
    }

    /** 逐条隔离异常地通知受伤监听器。 */
    public void notifyDamagedListeners(Damaged event) {
        if (event == null) {
            return;
        }
        forEachDamagedListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] damaged listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    /** 逐条隔离异常地通知受治疗监听器。 */
    public void notifyHealedListeners(Healed event) {
        if (event == null) {
            return;
        }
        forEachHealedListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] healed listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    // ===== 伤害与生命操作 =====

    /** 按指定伤害类型对目标玩家造成伤害，受伤回调由平台事件监听器统一派发。 */
    public void damage(Player target, double amount, DamageKind kind) {
        if (target == null || kind == null) {
            return;
        }
        switch (kind) {
            case PHYSICAL -> DamageUtil.dealtPhysicalDamage(target, self(), amount);
            case TRUE -> DamageUtil.dealtTrueDamage(target, self(), amount);
            case EXPLOSION -> DamageUtil.dealtExplosionDamage(target, self(), amount);
            case PROJECTILE -> DamageUtil.dealtProjectileDamage(target, self(), amount);
        }
    }

    /**
     * 两参兼容入口，等价于造成 {@link DamageKind#TRUE} 伤害。
     * @deprecated 改用 {@link #damage(Player, double, DamageKind)}
     */
    @Deprecated
    public void damage(Player target, double amount) {
        damage(target, amount, DamageKind.TRUE);
    }

    /** 治疗目标玩家并按其最大生命上限截断。 */
    public void heal(Player target, double amount) {
        if (target == null) {
            return;
        }
        double newHealth = Math.min(target.getHealth() + amount,
                target.getAttribute(Attribute.MAX_HEALTH).getValue());
        target.setHealth(newHealth);
    }

    /** 治疗本组件所属玩家。 */
    public void heal(double amount) {
        heal(self(), amount);
    }

    /** 将目标玩家生命恢复到当前最大生命值。 */
    public void restoreFull(Player target) {
        if (target == null) {
            return;
        }
        target.setHealth(target.getAttribute(Attribute.MAX_HEALTH).getValue());
    }

    /** 为玩家施加角色生命上限属性修饰符。 */
    public void applyHealthModifier(NamespacedKey key, double cap) {
        Player target = self();
        if (target == null || key == null) {
            return;
        }
        AttributeModifier am = new AttributeModifier(
                key,
                cap - BASE_MAX_HEALTH,
                AttributeModifier.Operation.ADD_NUMBER
        );
        target.getAttribute(Attribute.MAX_HEALTH).removeModifier(am);
        target.getAttribute(Attribute.MAX_HEALTH).addModifier(am);
    }

    /** 移除玩家身上的指定生命上限属性修饰符。 */
    public void removeHealthModifier(NamespacedKey key) {
        Player target = self();
        if (target == null || key == null) {
            return;
        }
        target.getAttribute(Attribute.MAX_HEALTH).removeModifier(key);
    }

    // ===== 分类伤害原语 =====

    /** 造成真实伤害，无视护甲。 */
    public void trueDamage(LivingEntity victim, LivingEntity source, double amount) {
        DamageUtil.dealtTrueDamage(victim, source, amount);
    }

    /** 造成真实伤害并附加击退。 */
    public void trueDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        DamageUtil.dealtTrueDamage(victim, source, amount, knockbackStrength);
    }

    /** 造成物理伤害，走护甲与通用减伤。 */
    public void physicalDamage(LivingEntity victim, LivingEntity source, double amount) {
        DamageUtil.dealtPhysicalDamage(victim, source, amount);
    }

    /** 造成物理伤害并附加击退。 */
    public void physicalDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        DamageUtil.dealtPhysicalDamage(victim, source, amount, knockbackStrength);
    }

    /** 造成爆炸伤害，受护甲与爆炸保护减免。 */
    public void explosionDamage(LivingEntity victim, LivingEntity source, double amount) {
        DamageUtil.dealtExplosionDamage(victim, source, amount);
    }

    /** 造成爆炸伤害并附加击退。 */
    public void explosionDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        DamageUtil.dealtExplosionDamage(victim, source, amount, knockbackStrength);
    }

    /** 造成弹射物伤害，受护甲与弹射物保护减免。 */
    public void projectileDamage(LivingEntity victim, LivingEntity source, double amount) {
        DamageUtil.dealtProjectileDamage(victim, source, amount);
    }

    /** 造成弹射物伤害并附加击退。 */
    public void projectileDamage(LivingEntity victim, LivingEntity source, double amount, double knockbackStrength) {
        DamageUtil.dealtProjectileDamage(victim, source, amount, knockbackStrength);
    }

    // ===== 击杀订阅 =====

    /** 玩家击杀玩家的内部事件载荷，仅经组件监听器名单投递给击杀者实例，不经 Bukkit 事件总线广播。 */
    public static final class PlayerKilledEvent extends Event {

        private static final HandlerList HANDLERS = new HandlerList();

        private final Player killer;
        private final Player victim;
        private final String killerRoleId;
        private final String victimRoleId;

        public PlayerKilledEvent(Player killer, Player victim, String killerRoleId, String victimRoleId) {
            this.killer = killer;
            this.victim = victim;
            this.killerRoleId = killerRoleId;
            this.victimRoleId = victimRoleId;
        }

        public Player getKiller() {
            return killer;
        }

        public Player getVictim() {
            return victim;
        }

        public String getKillerRoleId() {
            return killerRoleId;
        }

        public String getVictimRoleId() {
            return victimRoleId;
        }

        @Override
        public HandlerList getHandlers() {
            return HANDLERS;
        }

        public static HandlerList getHandlerList() {
            return HANDLERS;
        }
    }

    /** 击杀监听登记。 */
    public record PlayerKilledListener(RoleComponent owner, Consumer<PlayerKilledEvent> listener) {
    }

    private final List<PlayerKilledListener> playerKilledListeners = new ArrayList<>();

    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger("ShadowHunterRoles.vitals");

    /** 注册击杀玩家监听器，仅在本实例玩家作为击杀者时触发，返回句柄供按引用移除。 */
    public PlayerKilledListener addPlayerKilledListener(RoleComponent owner, Consumer<PlayerKilledEvent> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        PlayerKilledListener entry = new PlayerKilledListener(owner, listener);
        if (!playerKilledListeners.contains(entry)) {
            playerKilledListeners.add(entry);
        }
        return entry;
    }

    /** 按引用移除击杀监听器。 */
    public boolean removePlayerKilledListener(PlayerKilledListener entry) {
        return entry != null && playerKilledListeners.remove(entry);
    }

    public int playerKilledListenerCount() {
        return playerKilledListeners.size();
    }

    /** 基于快照遍历击杀监听登记。 */
    public void forEachPlayerKilledListener(Consumer<PlayerKilledListener> action) {
        if (action == null) {
            return;
        }
        for (PlayerKilledListener entry : List.copyOf(playerKilledListeners)) {
            action.accept(entry);
        }
    }

    /** 逐条隔离异常地通知击杀监听器。 */
    public void notifyPlayerKilledListeners(PlayerKilledEvent event) {
        if (event == null) {
            return;
        }
        forEachPlayerKilledListener(entry -> {
            try {
                entry.listener().accept(event);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[vitals] playerKilled listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }
}
