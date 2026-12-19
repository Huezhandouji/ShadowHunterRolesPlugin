package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.platform.FactionManager;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 阵营组件，持有实例当前阵营与模板默认阵营，并在生命周期内向 {@link FactionManager} 注册与注销。
 * <p>外部读写与敌对查询统一经 {@link OperationProvider} 暴露。
 */
public class FactionComponent extends RoleComponent implements OperationProvider {

    public static final String ID = "faction";

    private final Faction declared;

    private Faction current;

    public FactionComponent(String id, ComponentServicesPort services, Faction declared) {
        super(id, services);
        if (declared == null) {
            throw new NullPointerException("declared faction");
        }
        this.declared = declared;
        this.current = declared;
        FactionManager.register(this);
    }

    @Override
    public void stop() {
        FactionManager.unregister(this);
    }

    public UUID ownerId() {
        return svc().self().id();
    }

    /** 返回当前阵营。 */
    public Faction faction() {
        return current;
    }

    /** 返回角色模板声明的默认阵营。 */
    public Faction declared() {
        return declared;
    }

    /** 设置当前阵营，入参为 null 时抛异常。 */
    public void set(Faction faction) {
        if (faction == null) {
            throw new NullPointerException("faction cannot be null");
        }
        this.current = faction;
    }

    /** 将当前阵营复位为模板默认阵营。 */
    public void reset() {
        this.current = declared;
    }

    /** 判断本实例是否视目标玩家为敌对，未选角色或无阵营视为敌对。 */
    public boolean isHostileTo(UUID target) {
        return target != null && FactionManager.isHostile(faction(), target);
    }

    /** 非对称判断 {@code first} 是否视 {@code second} 为敌对。 */
    public boolean isHostile(UUID first, UUID second) {
        return first != null && second != null && FactionManager.isHostile(first, second);
    }

    /** 判断本实例是否视目标玩家为敌对。 */
    public boolean isHostile(Player victim) {
        return victim != null && isHostileTo(victim.getUniqueId());
    }

    /** 判断半径内是否存在敌对在线玩家，创造与旁观玩家不计入。 */
    public boolean hasEnemyInRange(double radius) {
        Location loc = svc().self() == null || svc().self().player() == null
                ? null : svc().self().player().getLocation();
        if (loc == null || loc.getWorld() == null) {
            return false;
        }

        for (Player p : loc.getNearbyPlayers(radius)) {
            if (p == null) {
                continue;
            }
            if (isHostileTo(p.getUniqueId())) {
                return true;
            }
        }
        return false;
    }

    // ===== 操作面 =====

    /** 处理组件操作指令，支持 {@code faction}、{@code declared}、{@code hostile}、{@code enemy_in_range}、{@code set} 与 {@code reset}。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) return null;
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) return null;   
        switch (tokens[0]) {
            case "faction" -> {
                if (tokens.length != 1) return null;                  
                return current.name();
            }
            case "declared" -> {
                if (tokens.length != 1) return null;
                return declared.name();
            }
            case "hostile" -> {
                if (tokens.length != 2) return null;                  
                UUID target = parseUuid(tokens[1]);
                return target == null ? null : Boolean.toString(isHostileTo(target));
            }
            case "enemy_in_range" -> {
                if (tokens.length != 2) return null;
                double radius = parseNonNegativeRadius(tokens[1]);
                return radius < 0 ? null : Boolean.toString(hasEnemyInRange(radius));
            }
            case "set" -> {
                if (tokens.length != 2) return null;
                Faction target = parseFaction(tokens[1]);
                if (target == null) return null;                      
                set(target);
                return current.name();                                
            }
            case "reset" -> {
                if (tokens.length != 1) return null;
                reset();
                return current.name();
            }
            default -> {
                return null;                                          
            }
        }
    }

    private static double parseNonNegativeRadius(String token) {
        try {
            double value = Double.parseDouble(token);
            return value >= 0 && !Double.isInfinite(value) ? value : -1;
        } catch (NumberFormatException notANumber) {
            return -1;
        }
    }

    private static Faction parseFaction(String token) {
        for (Faction candidate : Faction.values()) {
            if (candidate.name().equals(token)) {
                return candidate;
            }
        }
        return null;
    }

    private static UUID parseUuid(String token) {
        try {
            return UUID.fromString(token);
        } catch (IllegalArgumentException notAUuid) {
            return null;
        }
    }

    /** 阵营组件装配描述符，每个角色需独立创建实例。 */
    public static final class Specification extends RoleComponent.Specification<FactionComponent> {

        private static final Map<String, Faction> DECLARED_BY_ID = new ConcurrentHashMap<>();

        private final Faction declared;

        public Specification(Faction declared) {
            super("Faction");
            this.declared = declared != null ? declared : Faction.UNKNOWN;
        }

        @Override
        protected void validateForFreeze() {
            record(boundId(), declared);
        }

        @Override
        public FactionComponent create(String id, ComponentServicesPort services) {
            record(id, declared);
            return new FactionComponent(id, services, declared);
        }

        static void record(String id, Faction declared) {
            if (id != null) {
                DECLARED_BY_ID.put(id, declared);
            }
        }

        public static Faction declaredOf(String componentId) {
            return DECLARED_BY_ID.get(componentId);
        }
    }
}
