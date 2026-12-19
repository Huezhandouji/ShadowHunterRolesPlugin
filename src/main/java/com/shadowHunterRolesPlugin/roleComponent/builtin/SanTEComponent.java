package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * SanTE 属性组件，持有当前值、上下限与惩罚阈值配置，提供变更订阅、跨实例增减与操作面。
 * <p>通过实现 {@link RoleInstance.ChangeListenerSource} 将订阅者交由实例边界统一隔离派发。
 */
public class SanTEComponent extends RoleComponent implements OperationProvider, RoleInstance.ChangeListenerSource {

    public static final String ID = "sante";

    public static final int SANTE_MAX = 100;

    public static final int SANTE_MIN = -999;

    public static final int SANTE_PUNISHMENT_THRESHOLD = 0;

    /** 角色级 SanTE 不可变配置，定义上限、下限、惩罚阈值与默认惩罚开关。 */
    public record Configuration(int max, int min, int punishmentThreshold, boolean punishmentEnabled) {

        public static final Configuration DEFAULT =
                new Configuration(SANTE_MAX, SANTE_MIN, SANTE_PUNISHMENT_THRESHOLD, true);

        public Configuration {
            max = Math.max(0, max);
            min = Math.min(min, max);
            punishmentThreshold = Math.clamp(punishmentThreshold, min, max);
        }

        public Configuration withMax(int value) {
            return new Configuration(value, min, punishmentThreshold, punishmentEnabled);
        }

        public Configuration withMin(int value) {
            return new Configuration(max, value, punishmentThreshold, punishmentEnabled);
        }

        public Configuration withPunishmentThreshold(int value) {
            return new Configuration(max, min, value, punishmentEnabled);
        }

        public Configuration withPunishmentEnabled(boolean value) {
            return new Configuration(max, min, punishmentThreshold, value);
        }

        /** 返回实际生效的下界，取 {@code min} 与 {@code max} 的较小值。 */
        public int effectiveFloor() {
            return Math.min(min, max);
        }
    }

    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger("ShadowHunterRoles.sante");

    /** SanTE 变更载荷，包含变更前与变更后数值。 */
    public record Change(int previous, int current) {
    }

    /** SanTE 变更监听登记。 */
    public record Listener(RoleComponent owner, Consumer<Change> listener) {
    }

    private final List<Listener> listeners = new ArrayList<>();

    /** 注册 SanTE 变更监听器，返回句柄供按引用移除。 */
    public Listener addListener(RoleComponent owner, Consumer<Change> listener) {
        if (owner == null || listener == null) {
            return null;
        }
        Listener entry = new Listener(owner, listener);
        if (!listeners.contains(entry)) {
            listeners.add(entry);
        }
        return entry;
    }

    /** 按引用移除 SanTE 变更监听器。 */
    public boolean removeListener(Listener entry) {
        return entry != null && listeners.remove(entry);
    }

    public int listenerCount() {
        return listeners.size();
    }

    /** 基于快照遍历监听登记。 */
    public void forEachListener(Consumer<Listener> action) {
        if (action == null) {
            return;
        }
        for (Listener entry : List.copyOf(listeners)) {
            action.accept(entry);
        }
    }

    /** 将订阅者监听登记交由实例派发边界逐条隔离调用。 */
    @Override
    public void forEachChangeListener(int previous, int current, Consumer<RoleInstance.ChangeDelivery> delivery) {
        if (delivery == null) {
            return;
        }
        Change change = new Change(previous, current);
        forEachListener(entry -> {
            if (entry.owner() == this) {
                return;     
            }
            delivery.accept(new RoleInstance.ChangeDelivery(entry.owner(), () -> entry.listener().accept(change)));
        });
    }

    /** 逐条隔离异常地通知全部监听器。 */
    public void notifyListeners(Change change) {
        if (change == null) {
            return;
        }
        forEachListener(entry -> {
            try {
                entry.listener().accept(change);
            } catch (RuntimeException listenerFailure) {
                LOG.warning("[sante] listener failed (owner=" + entry.owner().getId() + "): "
                        + listenerFailure);
            }
        });
    }

    /** 当前 SanTE 上限，可通过 {@link #setMax(int)} 在运行期调整。 */
    private int max;

    private final int min;

    private final int punishmentThreshold;

    private final boolean punishmentEnabled;

    private int current;

    public SanTEComponent(String id, ComponentServicesPort services) {
        this(id, services, Configuration.DEFAULT);
    }

    public SanTEComponent(String id, ComponentServicesPort services, int max) {
        this(id, services, Configuration.DEFAULT.withMax(max));
    }

    public SanTEComponent(String id, ComponentServicesPort services, Configuration configuration) {
        super(id, services);
        Configuration config = configuration == null ? Configuration.DEFAULT : configuration;
        this.max = config.max();
        this.min = config.min();
        this.punishmentThreshold = config.punishmentThreshold();
        this.punishmentEnabled = config.punishmentEnabled();
        this.current = this.max;
    }

    private int clampFloor() {
        return Math.min(min, max);
    }

    private int clamp(int value) {
        return Math.clamp(value, clampFloor(), max);
    }

    /** SanTE 组件装配描述符，支持按角色自定义上下限、惩罚阈值与默认惩罚开关。 */
    public static final class Specification extends RoleComponent.Specification<SanTEComponent> {

        private Configuration configuration = Configuration.DEFAULT;

        public Specification() {
            super("SanTE");
        }

        public Specification(Configuration configuration) {
            this();
            if (configuration != null) {
                this.configuration = configuration;
            }
        }

        public Specification setMax(int max) {
            configuration = configuration.withMax(max);
            return this;
        }

        public Specification setMin(int min) {
            configuration = configuration.withMin(min);
            return this;
        }

        public Specification setPunishmentThreshold(int punishmentThreshold) {
            configuration = configuration.withPunishmentThreshold(punishmentThreshold);
            return this;
        }

        public Specification setPunishmentEnabled(boolean punishmentEnabled) {
            configuration = configuration.withPunishmentEnabled(punishmentEnabled);
            return this;
        }

        public Configuration configuration() {
            return configuration;
        }

        @Override
        public SanTEComponent create(String id, ComponentServicesPort services) {
            return new SanTEComponent(id, services, configuration);
        }
    }

    public int current() {
        return current;
    }

    public int max() {
        return max;
    }

    public int min() {
        return min;
    }

    public int punishmentThreshold() {
        return punishmentThreshold;
    }

    public boolean punishmentEnabled() {
        return punishmentEnabled;
    }

    public int floor() {
        return clampFloor();
    }

    /** 调整 SanTE 上限并将当前值夹回新范围，仅当前值变化时派发通知。 */
    public void setMax(int newMax) {
        int previous = current;
        this.max = Math.max(0, newMax);
        current = clamp(current);
        if (current != previous) {
            notifyListeners(new Change(previous, current));
        }
    }

    /** 设置当前 SanTE 并夹在合法区间内，随后通知监听器。 */
    public void set(int value) {
        int previous = current;
        current = clamp(value);
        notifyListeners(new Change(previous, current));
    }

    /** 增加 SanTE 并按上限截断。 */
    public void increase(int amount) {
        set(current + amount);
    }

    /** 减少 SanTE 并按有效下界截断。 */
    public void decrease(int amount) {
        set(current - amount);
    }

    // ===== 跨实例操作 =====

    /** 按 UUID 给目标玩家增加 SanTE，返回实际增加量。 */
    public int increaseSanTE(UUID target, int amount) {
        SanTEComponent other = of(target);
        if (other == null || other == this || amount <= 0) {
            return 0;
        }
        int before = other.current();
        other.set(before + amount);
        return other.current() - before;
    }

    /** 按 UUID 减少目标玩家 SanTE，返回实际减少量。 */
    public int decreaseSanTE(UUID target, int amount) {
        SanTEComponent other = of(target);
        if (other == null || other == this || amount <= 0) {
            return 0;
        }
        int before = other.current();
        other.set(before - amount);
        return before - other.current();
    }

    /** 当目标当前 SanTE 不低于 {@code minimumRequired} 时扣减，否则不扣并返回 0。 */
    public int decreaseSanTEAtMost(UUID target, int amount, int minimumRequired) {
        SanTEComponent other = of(target);
        if (other == null || other == this || amount <= 0) {
            return 0;
        }
        if (minimumRequired > 0 && other.current() < minimumRequired) {
            return 0;
        }
        int before = other.current();
        other.set(before - amount);
        return before - other.current();
    }

    private static SanTEComponent of(UUID target) {
        if (target == null) {
            return null;
        }
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) {
            return null;
        }
        RoleInstance instance = plugin.roleInstanceOf(target);
        if (instance == null) {
            return null;
        }
        RoleComponent component = instance.componentRegistry().getById(ID);
        return component instanceof SanTEComponent sante ? sante : null;
    }

    /** 尝试消耗指定 SanTE，不足时不扣减并返回 false。 */
    public boolean tryConsume(int amount) {
        if (amount <= 0) {
            return true;
        }
        if (current < amount) {
            return false;
        }
        set(current - amount);
        return true;
    }

    /** 处理组件操作指令，支持 {@code current}、{@code max}、{@code min}、{@code threshold}、{@code floor}、{@code set}、{@code gain} 与 {@code decrease}。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) return null;
        String text = payload.trim();
        if (text.isEmpty()) return null;
        String[] parts = text.split(" ");
        String verb = parts[0];
        if (verb.isEmpty()) return null;
        if (verb.equals("current")) return parts.length == 1 ? Integer.toString(current()) : null;
        if (verb.equals("max")) return parts.length == 1 ? Integer.toString(max()) : null;
        if (verb.equals("min")) return parts.length == 1 ? Integer.toString(min()) : null;
        if (verb.equals("threshold")) return parts.length == 1 ? Integer.toString(punishmentThreshold()) : null;
        if (verb.equals("floor")) return parts.length == 1 ? Integer.toString(floor()) : null;
        if (!verb.equals("set") && !verb.equals("gain") && !verb.equals("decrease")) return null;
        if (parts.length != 2) return null;
        int amount;
        try {
            amount = Integer.parseInt(parts[1]);
        } catch (NumberFormatException ex) {
            return null;
        }
        if (!verb.equals("set") && amount < 0) return null;
        switch (verb) {
            case "set" -> set(amount);
            case "gain" -> increase(amount);
            default -> decrease(amount);
        }
        return Integer.toString(current());
    }
}
