package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import com.shadowHunterRolesPlugin.core.RoleInstance;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.manager.BuffManager;
import com.shadowHunterRolesPlugin.platform.BukkitSchedulerAdapter;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 状态效果组件，管理每实例的插件 buff 记账与原版药水记账。
 * <p>跨玩家方法会转发到目标玩家自身的 buff 组件，目标无角色实例时不施加。
 */
public class BuffComponent extends RoleComponent implements OperationProvider {

    public static final String ID = "buffs";

    private final BuffManager buffManager;

    private final Set<PotionEffectType> appliedPotionTypes = new LinkedHashSet<>();

    public BuffComponent(String id, ComponentServicesPort services) {
        super(id, services);
        this.buffManager = new BuffManager(svc().self().player(), this, new BukkitSchedulerAdapter(
                Bukkit.getPluginManager().getPlugin("ShadowHunterRolesPlugin")));
    }

    public static final class Specification extends RoleComponent.Specification<BuffComponent> {

        public Specification() {
            super("Buff");
        }

        @Override
        public BuffComponent create(String id, ComponentServicesPort services) {
            return new BuffComponent(id, services);
        }
    }

    BuffComponent(String id, ComponentServicesPort services, BuffManager stub) {
        super(id, services);
        this.buffManager = stub;
    }

    public BuffManager manager() {
        return buffManager;
    }

    /** 启动 buff 记账表的每 tick 更新任务。 */
    @Override
    public void start() {
        buffManager.startUpdater();
    }

    /** 移除账本内记录的原版药水效果并清空 buff 记账。 */
    @Override
    public void stop() {
        clearAppliedPotionEffects();
        clearBuffLedger();
    }

    public void clearBuffLedger() {
        buffManager.clearAll();
    }

    /** 返回当前是否允许施放技能。 */
    public boolean canCastSkill() {
        return buffManager.canCastSkill();
    }

    /** 返回当前是否允许使用主武器。 */
    public boolean canUseMainWeapon() {
        return buffManager.canUseMainWeapon();
    }

    /** 给自己施加指定刻数的 buff，状态发生实际变化时返回 true。 */
    public boolean add(BuffType type, int durationTicks) {
        return buffManager.addBuff(type, durationTicks);
    }

    /** 移除自身的指定 buff，同时回收其附带的效果与属性修饰符。 */
    public void remove(BuffType type) {
        if (type == null) {
            return;
        }
        buffManager.removeBuff(type);
    }

    public boolean has(BuffType type) {
        return buffManager.hasBuff(type);
    }

    /** 返回指定 buff 的剩余刻数，无该 buff 时返回 0。 */
    public long remainingTicks(BuffType type) {
        return buffManager.getRemainingTicks(type);
    }

    /** 给自己施加原版药水效果并计入账本。 */
    public boolean applyPotionEffect(PotionEffectType type, int durationTicks, int amplifier) {
        return applyPotionEffect(type.createEffect(durationTicks, amplifier));
    }

    /** 给自己施加带粒子与环境标志位的原版药水效果并计入账本。 */
    public boolean applyPotionEffect(PotionEffectType type, int durationTicks, int amplifier,
                                     boolean ambient, boolean particles) {
        return applyPotionEffect(new PotionEffect(type, durationTicks, amplifier, ambient, particles));
    }

    /** 给自己施加原版药水效果并计入账本，返回平台是否成功应用。 */
    public boolean applyPotionEffect(PotionEffect effect) {
        if (effect == null) {
            return false;
        }
        boolean applied = svc().self().player().addPotionEffect(effect);
        appliedPotionTypes.add(effect.getType());
        return applied;
    }

    public int appliedPotionTypeCount() {
        return appliedPotionTypes.size();
    }

    /** 移除并清空账本中记录的全部原版药水效果。 */
    public int clearAppliedPotionEffects() {
        int removed = appliedPotionTypes.size();
        Player player = svc().self().player();
        for (PotionEffectType type : appliedPotionTypes) {
            player.removePotionEffect(type);
        }
        appliedPotionTypes.clear();
        return removed;
    }

    /** 移除自身的单个原版药水效果并同步移出账本。 */
    public boolean removePotionEffect(PotionEffectType type) {
        if (type == null) {
            return false;
        }
        svc().self().player().removePotionEffect(type);
        return appliedPotionTypes.remove(type);
    }

    /** 清除自身的插件负面 buff 与原版负面药水效果，返回清除条数。 */
    public int clearDebuff() {
        return buffManager.clearDebuffs();
    }

    // ===== 跨玩家操作 =====

    /** 给目标玩家施加 buff，目标无角色实例或被免疫挡下时返回 false。 */
    public boolean addTo(Player target, BuffType type, int durationTicks) {
        BuffComponent other = targetOf(target);
        boolean applied = other != null && other.add(type, durationTicks);
        if (applied) {
            noteHostileStatusApplied(target);
        }
        return applied;
    }

    /** 移除目标玩家的指定 buff，目标无角色实例时返回 false。 */
    public boolean removeFrom(Player target, BuffType type) {
        BuffComponent other = targetOf(target);
        if (other == null || type == null) {
            return false;
        }
        other.remove(type);
        return true;
    }

    /** 查询目标玩家是否处于指定 buff 下。 */
    public boolean hasOn(Player target, BuffType type) {
        BuffComponent other = targetOf(target);
        return other != null && other.has(type);
    }

    /** 查询目标玩家指定 buff 的剩余刻数，无角色实例或无该 buff 时返回 0。 */
    public long remainingTicksOn(Player target, BuffType type) {
        BuffComponent other = targetOf(target);
        return other == null ? 0L : other.remainingTicks(type);
    }

    /** 清除目标玩家的插件负面 buff 与原版负面药水，返回清除条数。 */
    public int clearDebuffOn(Player target) {
        BuffComponent other = targetOf(target);
        return other == null ? 0 : other.clearDebuff();
    }

    /** 给目标玩家施加原版药水效果并记入目标账本。 */
    public boolean applyPotionEffectTo(Player target, PotionEffectType type, int durationTicks, int amplifier) {
        return type != null && applyPotionEffectTo(target, type.createEffect(durationTicks, amplifier));
    }

    /** 给目标玩家施加带粒子与环境标志位的原版药水效果并记入目标账本。 */
    public boolean applyPotionEffectTo(Player target, PotionEffectType type, int durationTicks, int amplifier,
                                       boolean ambient, boolean particles) {
        return type != null && applyPotionEffectTo(target,
                new PotionEffect(type, durationTicks, amplifier, ambient, particles));
    }

    /** 给目标玩家施加原版药水效果并记入目标账本，返回平台是否成功应用。 */
    public boolean applyPotionEffectTo(Player target, PotionEffect effect) {
        BuffComponent other = targetOf(target);
        boolean applied = other != null && other.applyPotionEffect(effect);
        if (applied) {
            noteHostileStatusApplied(target);
        }
        return applied;
    }

    /** 给敌对玩家成功施加状态时刷新双方的战斗状态。 */
    private void noteHostileStatusApplied(Player target) {
        if (target == null) {
            return;
        }
        Player self = svc().self() == null ? null : svc().self().player();
        if (self == null || self.getUniqueId().equals(target.getUniqueId())) {
            return;
        }
        FactionComponent faction = getComponent(FactionComponent.class);
        if (faction == null || !faction.isHostileTo(target.getUniqueId())) {
            return;
        }
        CombatStateComponent.refreshFor(self.getUniqueId());
        CombatStateComponent.refreshFor(target.getUniqueId());
    }

    /** 解析目标玩家自身的 buff 组件，未命中时返回 null。 */
    BuffComponent targetOf(Player target) {
        if (target == null) {
            return null;
        }
        ShadowHunterRolesPlugin plugin = ShadowHunterRolesPlugin.getInstance();
        if (plugin == null) {
            return null;
        }
        RoleInstance instance = plugin.roleInstanceOf(target.getUniqueId());
        if (instance == null) {
            return null;
        }
        RoleComponent component = instance.componentRegistry().getById(ID);
        return component instanceof BuffComponent resolved ? resolved : null;
    }

    /** 按精确名称查找在线玩家，不在线时返回 null。 */
    Player onlinePlayer(String name) {
        return name == null ? null : Bukkit.getPlayerExact(name);
    }

    /**
     * 处理组件操作指令，支持自身与跨玩家的 buff 及药水读写。
     * <p>自身动词包含 {@code can_cast}、{@code can_weapon}、{@code has}、{@code remaining}、{@code add}、{@code count}、{@code clear}、{@code clear_debuff}、{@code effect}、{@code uneffect}。跨玩家动词包含 {@code add_to}、{@code remove_from}、{@code has_on}、{@code remaining_on}、{@code clear_debuff_on}、{@code effect_to}。
     */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) {
            return null;
        }
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return null;
        }
        String verb = tokens[0];
        switch (verb) {
            case "can_cast" -> {
                return tokens.length == 1 ? Boolean.toString(canCastSkill()) : null;
            }
            case "can_weapon" -> {
                return tokens.length == 1 ? Boolean.toString(canUseMainWeapon()) : null;
            }
            case "count" -> {
                return tokens.length == 1 ? Integer.toString(appliedPotionTypeCount()) : null;
            }
            case "clear" -> {
                if (tokens.length != 1) {
                    return null;
                }
                clearAppliedPotionEffects();
                return Integer.toString(appliedPotionTypeCount());
            }
            case "clear_debuff" -> {
                if (tokens.length != 1) {
                    return null;
                }
                return Integer.toString(clearDebuff());
            }
            case "has" -> {
                BuffType type = tokens.length == 2 ? buffTypeOf(tokens[1]) : null;
                return type == null ? null : Boolean.toString(has(type));
            }
            case "remaining" -> {
                BuffType type = tokens.length == 2 ? buffTypeOf(tokens[1]) : null;
                return type == null ? null : Long.toString(remainingTicks(type));
            }
            case "add" -> {
                if (tokens.length != 3) {
                    return null;
                }
                BuffType type = buffTypeOf(tokens[1]);
                int ticks = parseNonNegative(tokens[2]);
                if (type == null || ticks < 0) {
                    return null;
                }
                add(type, ticks);
                return Long.toString(remainingTicks(type));
            }
            case "effect" -> {
                if (tokens.length != 4) {
                    return null;
                }
                PotionEffectType potion = potionTypeOf(tokens[1]);
                int duration = parseNonNegative(tokens[2]);
                int amplifier = parseNonNegative(tokens[3]);
                if (potion == null || duration < 0 || amplifier < 0) {
                    return null;
                }
                return Boolean.toString(applyPotionEffect(potion.createEffect(duration, amplifier)));
            }
            case "uneffect" -> {
                if (tokens.length != 2) {
                    return null;
                }
                PotionEffectType potion = potionTypeOf(tokens[1]);
                return potion == null ? null : Boolean.toString(removePotionEffect(potion));
            }

            case "has_on" -> {
                if (tokens.length != 3) {
                    return null;
                }
                Player target = onlinePlayer(tokens[1]);
                BuffType type = buffTypeOf(tokens[2]);
                return target == null || type == null ? null : Boolean.toString(hasOn(target, type));
            }
            case "remaining_on" -> {
                if (tokens.length != 3) {
                    return null;
                }
                Player target = onlinePlayer(tokens[1]);
                BuffType type = buffTypeOf(tokens[2]);
                return target == null || type == null ? null : Long.toString(remainingTicksOn(target, type));
            }

            case "add_to" -> {
                if (tokens.length != 4) {
                    return null;
                }
                Player target = onlinePlayer(tokens[1]);
                BuffType type = buffTypeOf(tokens[2]);
                int ticks = parseNonNegative(tokens[3]);
                if (target == null || type == null || ticks < 0) {
                    return null;
                }
                BuffComponent other = targetOf(target);
                if (other == null) {
                    return null;
                }
                other.add(type, ticks);
                return Long.toString(other.remainingTicks(type));
            }
            case "remove_from" -> {
                if (tokens.length != 3) {
                    return null;
                }
                Player target = onlinePlayer(tokens[1]);
                BuffType type = buffTypeOf(tokens[2]);
                if (target == null || type == null) {
                    return null;
                }
                BuffComponent other = targetOf(target);
                if (other == null) {
                    return null;
                }
                other.remove(type);
                return Long.toString(other.remainingTicks(type));
            }
            case "clear_debuff_on" -> {
                if (tokens.length != 2) {
                    return null;
                }
                Player target = onlinePlayer(tokens[1]);
                if (target == null) {
                    return null;
                }
                BuffComponent other = targetOf(target);
                if (other == null) {
                    return null;
                }
                return Integer.toString(other.clearDebuff());
            }
            case "effect_to" -> {
                if (tokens.length != 5) {
                    return null;
                }
                Player target = onlinePlayer(tokens[1]);
                PotionEffectType potion = potionTypeOf(tokens[2]);
                int duration = parseNonNegative(tokens[3]);
                int amplifier = parseNonNegative(tokens[4]);
                if (target == null || potion == null || duration < 0 || amplifier < 0) {
                    return null;
                }
                BuffComponent other = targetOf(target);
                if (other == null) {
                    return null;    
                }
                return Boolean.toString(other.applyPotionEffect(potion.createEffect(duration, amplifier)));
            }
            default -> {
                return null;
            }
        }
    }

    private static BuffType buffTypeOf(String token) {
        try {
            return BuffType.valueOf(token);
        } catch (IllegalArgumentException notABuffType) {
            return null;
        }
    }

    /** 通过 Paper 药水注册表按名称解析药水类型，支持省略 {@code minecraft} 命名空间。 */
    private static PotionEffectType potionTypeOf(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        NamespacedKey key = NamespacedKey.fromString(token.toLowerCase(Locale.ROOT));
        if (key == null) {
            return null;
        }
        return RegistryAccess.registryAccess()
                .getRegistry(RegistryKey.MOB_EFFECT)
                .get(key);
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
