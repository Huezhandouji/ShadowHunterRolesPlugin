package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** 热键栏组件的装配期表现规格与带槽位描述符，声明图标、名称、描述、冷却、耗能与必填槽位。 */
public class HotbarSpecification<T extends RoleComponent>
        extends RoleComponent.Specification<T> {

    private final String declaredId;
    private final Component displayName;
    private final List<Component> description;
    private final Material icon;
    private final int cooldownTicks;
    private final int energyCost;

    /** 合法槽位索引上界，覆盖玩家背包 0 到 40 共 41 格。 */
    public static final int MAX_SLOT = 40;

    private Integer slot;

    protected HotbarSpecification(String descriptorLabel, String id, Component displayName, List<Component> description,
                                  Material icon, int cooldownTicks, int energyCost) {
        super(descriptorLabel);
        this.declaredId = id;
        this.displayName = displayName;
        this.description = description == null ? List.of() : List.copyOf(description);
        this.icon = icon;
        this.cooldownTicks = cooldownTicks;
        this.energyCost = energyCost;
    }

    /** 创建热键栏表现规格。 */
    public static <T extends RoleComponent> HotbarSpecification<T> of(String descriptorLabel, String id,
                                                                     Component displayName, List<Component> description,
                                                                     Material icon, int cooldownTicks, int energyCost) {
        return new HotbarSpecification<>(descriptorLabel, id, displayName, description, icon, cooldownTicks, energyCost);
    }

    /** 校验槽位已设置，未设置则抛出异常。 */
    @Override
    protected void validateForFreeze() {
        if (slot == null) {
            throw new IllegalStateException("A hotbar specification of kind " + descriptorLabel()
                    + " must be given a slot (setSlot) before assembly.");
        }
    }

    /** 返回已设置的槽位索引，未设置时返回 null。 */
    public Integer slotOrNull() {
        return slot;
    }

    public final boolean hasSlot() {
        return slot != null;
    }

    public final int slot() {
        if (slot == null) {
            throw new IllegalStateException("Component specification of kind " + descriptorLabel()
                    + " has no slot assigned.");
        }
        return slot;
    }

    /** 在装配期设置槽位索引，须在 0 到 {@value #MAX_SLOT} 范围内，重复修改为不同值或冻结后修改会抛异常。 */
    public final HotbarSpecification<T> setSlot(int slot) {
        ensureMutable();
        if (slot < 0 || slot > MAX_SLOT) {
            throw new IllegalArgumentException("Slot must be between 0 and " + MAX_SLOT + ", got: " + slot);
        }
        if (this.slot != null && this.slot != slot) {
            throw new IllegalStateException("Slot already assigned to " + this.slot + " for kind "
                    + descriptorLabel() + "; refusing to move it to " + slot + ".");
        }
        this.slot = slot;
        return this;
    }

    /** 裸规格不支持直接创建组件，子类必须覆写。 */
    @Override
    public T create(String id, ComponentServicesPort services) {
        throw new UnsupportedOperationException(
                "HotbarSpecification is a presentation/descriptor base and cannot create a component by itself; "
                        + "declare a component-nested Specification and override create(String, ComponentServicesPort).");
    }

    /** 返回组件 id，优先取装配期绑定的注册 id。 */
    public String getId() {
        String bound = boundId();
        return bound != null ? bound : declaredId;
    }

    /** 构建仅含材质、显示名与描述的基础物品底稿。 */
    public ItemStack baseItem(String id) {
        ItemStack stack = new ItemStack(icon);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(displayName);
            meta.lore(description);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public Component getDisplayName() {
        return displayName;
    }

    public List<Component> getDescription() {
        return description;
    }

    public Material getIcon() {
        return icon;
    }

    public int getCooldownTicks() {
        return cooldownTicks;
    }

    public int getEnergyCost() {
        return energyCost;
    }
}
