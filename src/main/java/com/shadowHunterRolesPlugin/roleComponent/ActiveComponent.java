package com.shadowHunterRolesPlugin.roleComponent;

import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 主动组件基类，统一承载热键栏表现规格、每实例冷却状态与施放、攻击入口。 */
public abstract class ActiveComponent extends RoleComponent {

    /** 热键栏触发来源。 */
    public enum CastTrigger {
        RIGHT_CLICK,
        LEFT_CLICK,
        DROP
    }

    /** 施放信号。 */
    public record CastSignal(CastTrigger trigger) {
    }

    /** 近战攻击信号，封装受击玩家。 */
    public record AttackSignal(Player victim) {
    }

    private final HotbarSpecification<?> specification;

    /** 冷却到期刻，0 表示无冷却。 */
    private int cooldownUntilTick = 0;

    /** 在装配期向热键栏渲染组件登记槽位，随后调用子类 {@link #onAwake()} 钩子。 */
    @Override
    public final void awake() {
        HotbarRenderComponent render = findComponent(HotbarRenderComponent.class);
        if (render != null) {
            HotbarSpecification<?> slotSpec = specification();
            render.registerSlot(this, slotSpec == null ? null : slotSpec.slotOrNull());
        }
        onAwake();
    }

    /** 子类装配期初始化钩子，在槽位登记后调用，不得改动玩家可见状态。 */
    protected void onAwake() {
    }

    protected ActiveComponent(String id, ComponentServicesPort services, HotbarSpecification<?> specification) {
        super(id, services);
        this.specification = specification;
    }

    public final HotbarSpecification<?> specification() {
        return specification;
    }

    /** 构建当前时刻的热键栏展示物品，不得直接修改玩家背包。 */
    public abstract ItemStack buildItem();

    /** 返回外观是否随运行期状态每刻变化，为 true 时框架在冷却等状态下会每刻重绘。 */
    public boolean dependsOnLiveState() {
        return false;
    }

    public Component getDisplayName() {
        return specification().getDisplayName();
    }

    public List<Component> getDescription() {
        return specification().getDescription();
    }

    public int getCooldownTicks() {
        return specification().getCooldownTicks();
    }

    public int getEnergyCost() {
        return specification().getEnergyCost();
    }

    public ItemStack baseItem(String id) {
        return specification().baseItem(id);
    }

    /** 按声明冷却时长启动或重置冷却，声明时长不大于 0 时返回 false。 */
    public boolean startCooldown() {
        return startCooldown(getCooldownTicks());
    }

    /** 按指定刻数启动或重置冷却，刻数不大于 0 时返回 false。 */
    public boolean startCooldown(int ticks) {
        if (ticks <= 0) {
            cooldownUntilTick = 0;
            return false;
        }
        cooldownUntilTick = org.bukkit.Bukkit.getCurrentTick() + ticks;
        return true;
    }

    public void stopCooldown() {
        cooldownUntilTick = 0;
    }

    public boolean isCoolingDown() {
        return org.bukkit.Bukkit.getCurrentTick() < cooldownUntilTick;
    }

    public int remainingCooldownTicks() {
        return Math.max(0, cooldownUntilTick - org.bukkit.Bukkit.getCurrentTick());
    }

    /** 按描述符声明的槽位向热键栏提交展示物品并返回槽位句柄，渲染组件缺失或物品为 null 时返回 null。 */
    protected final HotbarRenderComponent.HotbarItemHandle submitToHotbar(ItemStack item) {
        if (item == null || !specification().hasSlot()) {
            return null;
        }
        RoleComponent found = svc().components().getById(HotbarRenderComponent.ID);
        if (!(found instanceof HotbarRenderComponent render)) {
            return null;
        }
        return render.submit(specification().slot(), getId(), item);
    }

    /** 右键或快捷键施放入口，默认无操作。 */
    public void onCast(CastSignal signal) {
    }

    /** 近战攻击命中入口，默认无操作。 */
    public void onAttack(AttackSignal signal) {
    }

}
