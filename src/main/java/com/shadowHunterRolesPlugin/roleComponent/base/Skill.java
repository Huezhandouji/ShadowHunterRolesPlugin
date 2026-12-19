package com.shadowHunterRolesPlugin.roleComponent.base;

import com.shadowHunterRolesPlugin.platform.KeyFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.IconState;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;

import java.util.ArrayList;
import java.util.List;

/** 主动技能组件基类，提供默认热键栏物品构建逻辑，冷却态名称附带剩余秒数。 */
public abstract class Skill extends ActiveComponent {

    /** 返回当前是否允许施放技能，为 false 时显示禁用状态。 */
    protected abstract boolean canUse();

    /** 返回当前能量值，用于与声明耗能比较以判断是否显示能量不足。 */
    protected abstract int currentEnergy();

    private static final String LORE_SEPARATOR = "====================";

    public Skill(String id, ComponentServicesPort services, Specification specification){
        super(id, services, specification);
    }

    /** 主动技能描述符，声明冷却、耗能与热键栏槽位。 */
    public abstract static class Specification<S extends Skill> extends HotbarSpecification<S> {

        protected Specification(Component displayName, List<Component> description, int cooldownTicks,
                                int energyCost, Material icon){
            this(null, displayName, description, cooldownTicks, energyCost, icon);
        }

        protected Specification(String id, Component displayName, List<Component> description, int cooldownTicks,
                                int energyCost, Material icon){
            super("Skill", id, displayName, description, icon, cooldownTicks, energyCost);
        }

        @Override
        public abstract S create(String id, ComponentServicesPort services);
    }

    /** 技能冷却名称含剩余秒数，默认需要每刻刷新。 */
    @Override
    public boolean dependsOnLiveState() {
        return true;
    }

    /** 构建技能热键栏展示物品并写入 {@link #identifyKey()} 识别键。 */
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
                currentEnergy(),
                getEnergyCost());

        ItemStack stack = new ItemStack(state.material(baseMaterial));
        ItemMeta meta = stack.getItemMeta();

        List<Component> lore = new ArrayList<>();
        switch (state) {
            case COOLDOWN -> {
                meta.displayName(baseName.color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD)
                        .append(Component.text(" " + String.format("%.1f", remainingCooldownTicks() / 20f) + "s")
                                .color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD)));
                lore.add(Component.text("Skill is on cooldown."));
            }
            case DISABLED -> {
                meta.displayName(baseName.color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                        .append(Component.text(" DISABLED")).color(NamedTextColor.RED).decorate(TextDecoration.BOLD));
                lore.add(Component.text("Skill has been disabled."));
            }
            case ENERGY_LACK -> meta.displayName(baseName.color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD)
                    .append(Component.text(" ENERGY LACK")).color(NamedTextColor.GRAY).decorate(TextDecoration.BOLD));
            case READY -> {
                meta.displayName(baseName.color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
                lore.add(Component.text("Skill is ready."));
            }
        }

        lore.add(Component.text(LORE_SEPARATOR));
        lore.addAll(baseLore);
        meta.lore(lore);

        meta.getPersistentDataContainer().set(identifyKey(), PersistentDataType.STRING, id);

        stack.setItemMeta(meta);
        return stack;
    }

    /** 返回写入物品 PDC 的识别键，默认为 {@link Utils#SKILL_KEY}，弓弩子类覆写为专属键。 */
    protected NamespacedKey identifyKey() {
        return Utils.SKILL_KEY;
    }

    public static class Utils{

        public static final NamespacedKey SKILL_KEY = KeyFactory.Registry.of(
                "skill_id"
        );

        public static boolean isSkillItem(ItemStack item){
            if(item == null || item.getType().isAir()) return false;
            ItemMeta meta = item.getItemMeta();
            if(meta == null) return false;

            return meta.getPersistentDataContainer().has(SKILL_KEY, PersistentDataType.STRING);
        }

        public static String getSkillId(ItemStack item){
            if(item == null || item.getType().isAir()) return null;
            ItemMeta meta = item.getItemMeta();
            if(meta == null) return null;

            PersistentDataContainer container = meta.getPersistentDataContainer();
            if(!container.has(SKILL_KEY, PersistentDataType.STRING)) return null;
            return container.get(SKILL_KEY, PersistentDataType.STRING);
        }

    }

}
