package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** 能量组件，持有当前能量与上限，提供增减、试扣、跨实例操作与变更监听订阅。 */
public class EnergyComponent extends RoleComponent implements OperationProvider {

    public static final String ID = "energy";
    public static final int ENERGY_MAX = 100;

    /** 能量变更载荷，包含变更前、变更后与上限值。 */
    public record Change(int previous, int current, int max) {
    }

    /** 能量变更监听登记。 */
    public record Listener(RoleComponent owner, Consumer<Change> listener) {
    }

    private final List<Listener> listeners = new ArrayList<>();

    private final int max;

    private int current;

    public EnergyComponent(String id, ComponentServicesPort services, int max, Consumer<Change> listener) {
        super(id, services);
        this.max = Math.max(0, max);
        if (listener != null) {
            listeners.add(new Listener(this, listener));
        }
        this.current = this.max;
    }

    /** 能量组件装配描述符，创建时向热键栏渲染组件订阅重绘。 */
    public static final class Specification extends RoleComponent.Specification<EnergyComponent> {

        public Specification() {
            super("Energy");
        }

        @Override
        public EnergyComponent create(String id, ComponentServicesPort services) {
            return new EnergyComponent(id, services, ENERGY_MAX, change -> {
                RoleComponent render = services.components().getById(HotbarRenderComponent.ID);
                if (render instanceof HotbarRenderComponent hotbar) {
                    hotbar.markDirty();
                }
            });
        }
    }

    /** 注册能量变更监听器，同一订阅者与回调重复注册时幂等，返回句柄供按引用移除。 */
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

    /** 按引用移除能量变更监听器。 */
    public boolean removeListener(Listener entry) {
        return entry != null && listeners.remove(entry);
    }

    public int listenerCount() {
        return listeners.size();
    }

    /** 基于快照遍历监听登记，供外部逐条故障隔离派发。 */
    public void forEachListener(Consumer<Listener> action) {
        if (action == null) {
            return;
        }
        for (Listener entry : List.copyOf(listeners)) {
            action.accept(entry);
        }
    }

    /** 按注册顺序直接通知全部能量监听器。 */
    public void notifyListeners(Change change) {
        if (change == null) {
            return;
        }
        forEachListener(entry -> entry.listener().accept(change));
    }

    public int current() {
        return current;
    }

    public int max() {
        return max;
    }

    /** 设置当前能量并夹在合法区间内，随后通知监听器。 */
    public void set(int value) {
        int previous = current;
        current = Math.clamp(value, 0, max);
        notifyListeners(new Change(previous, current, max));
    }

    /** 尝试消耗指定能量，能量不足时不扣减并返回 false。 */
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

    public void increase(int amount) {
        set(current + amount);
    }

    public void decrease(int amount) {
        set(current - amount);
    }

    // ===== 跨实例操作 =====

    /** 按 UUID 给目标玩家增加能量，返回经上限截断后的实际增加量。 */
    public int increaseEnergy(UUID target, int amount) {
        EnergyComponent other = energyOf(target);
        if (other == null || other == this || amount <= 0) {
            return 0;
        }
        int before = other.current();
        other.set(before + amount);
        return other.current() - before;
    }

    /** 按 UUID 减少目标玩家能量，返回经 0 下限截断后的实际减少量。 */
    public int decreaseEnergy(UUID target, int amount) {
        EnergyComponent other = energyOf(target);
        if (other == null || other == this || amount <= 0) {
            return 0;
        }
        int before = other.current();
        other.set(before - amount);
        return before - other.current();
    }

    /** 当目标当前能量不低于 {@code minimumRequired} 时扣减能量，否则不扣并返回 0。 */
    public int decreaseAtMost(UUID target, int amount, int minimumRequired) {
        EnergyComponent other = energyOf(target);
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

    private static EnergyComponent energyOf(UUID target) {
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
        return component instanceof EnergyComponent energy ? energy : null;
    }

    // ===== 操作面 =====

    /** 处理组件操作指令，支持 {@code current}、{@code add}、{@code consume} 与 {@code set}，返回操作后的能量值，未识别时返回 null。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) return null;
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) return null;   
        switch (tokens[0]) {
            case "current" -> {
                if (tokens.length != 1) return null;                     
                return Integer.toString(current);                        
            }
            case "add", "consume", "set" -> {
                if (tokens.length != 2) return null;                     
                int amount = parseNonNegative(tokens[1]);
                if (amount < 0) return null;                             
                switch (tokens[0]) {
                    case "add" -> increase(amount);
                    case "consume" -> tryConsume(amount);
                    default -> set(amount);
                }
                return Integer.toString(current);                        
            }
            default -> {
                return null;                                             
            }
        }
    }

    private static int parseNonNegative(String token) {
        try {
            int value = Integer.parseInt(token);
            return value >= 0 ? value : -1;
        } catch (NumberFormatException notANumber) {
            return -1;
        }
    }
}
