package com.shadowHunterRolesPlugin.roleComponent.base;

import com.shadowHunterRolesPlugin.platform.KeyFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.IconState;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;

import java.util.ArrayList;
import java.util.List;

/** 近战主武器组件基类，能量消耗固定为 0，冷却态名称不附加剩余秒数。 */
public abstract class MainWeapon extends ActiveComponent {

    /** 返回当前是否允许使用主武器，为 false 时显示禁用状态。 */
    protected abstract boolean canUse();

    private static final String LORE_SEPARATOR = "====================";

    public MainWeapon(String id, ComponentServicesPort services, Specification specification){
        super(id, services, specification);
    }

    /** 近战主武器描述符，能量消耗固定为 0。 */
    public abstract static class Specification<M extends MainWeapon> extends HotbarSpecification<M> {

        protected Specification(Component displayName, List<Component> description, Material icon, int cooldownTicks){
            this(null, displayName, description, icon, cooldownTicks);
        }

        protected Specification(String id, Component displayName, List<Component> description, Material icon,
                                int cooldownTicks){
            super("MainWeapon", id, displayName, description, icon, cooldownTicks, 0);
        }

        @Override
        public abstract M create(String id, ComponentServicesPort services);
    }

    /** 近战命中回调，默认无操作，监听器在派发后会启动冷却。 */
    public void onAttack(AttackSignal signal){
    }

    /** 构建主武器热键栏展示物品并写入 {@link Utils#MAIN_WEAPON_KEY} 识别键。 */
    @Override
    public ItemStack buildItem() {
        String id = getId();
        ItemStack base = baseItem(id);
        ItemMeta baseMeta = base.getItemMeta();
        Material baseMaterial = base.getType();
        Component baseName = baseMeta != null && baseMeta.displayName() != null
                ? baseMeta.displayName() : getDisplayName();
        List<Component> baseLore = baseMeta != null && baseMeta.lore() != null && !baseMeta.lore().isEmpty()
                ? baseMeta.lore() : getDescription();

        IconState state = IconState.of(
                !isCoolingDown(),
                canUse(),
                getEnergyCost(),
                getEnergyCost());

        ItemStack stack = new ItemStack(state.material(baseMaterial));
        ItemMeta meta = stack.getItemMeta();

        List<Component> lore = new ArrayList<>();
        switch (state) {
            case COOLDOWN -> {
                meta.displayName(baseName.color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD));
                lore.add(Component.text("MainWeapon is on cooldown."));
            }
            case DISABLED -> {
                meta.displayName(baseName.color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                        .append(Component.text(" DISABLED")).color(NamedTextColor.RED).decorate(TextDecoration.BOLD));
                lore.add(Component.text("MainWeapon has been disabled."));
            }
            case READY -> {
                meta.displayName(baseName.color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
                lore.add(Component.text("MainWeapon is ready."));
            }
            case ENERGY_LACK -> {
            }
        }

        lore.add(Component.text(LORE_SEPARATOR));
        lore.addAll(baseLore);
        meta.lore(lore);

        meta.getPersistentDataContainer().set(Utils.MAIN_WEAPON_KEY, PersistentDataType.STRING, id);

        stack.setItemMeta(meta);
        return stack;
    }

    public static class Utils{

        public static final NamespacedKey MAIN_WEAPON_KEY = KeyFactory.Registry.of(
                "main_weapon_id"
        );

        public static boolean isMainWeapon(ItemStack item){
            if(item == null || item.getType().isAir()) return false;
            ItemMeta meta = item.getItemMeta();
            if(meta == null) return false;
            return meta.getPersistentDataContainer().has(MAIN_WEAPON_KEY, PersistentDataType.STRING);
        }

        public static String getWeaponId(ItemStack item){
            if(item == null || item.getType().isAir()) return null;
            ItemMeta meta = item.getItemMeta();
            if(meta == null) return null;
        return meta.getPersistentDataContainer().get(MAIN_WEAPON_KEY, PersistentDataType.STRING);
        }

    }

}
