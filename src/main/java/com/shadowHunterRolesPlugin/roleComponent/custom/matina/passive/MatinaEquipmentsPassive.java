package com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.List;

/** 「马提娜」被动装备「狂躁牧师的圣装」，发放四件带保护、绑定诅咒 I 与白色加粗名称的专属护甲，停用时清空四个护甲槽。 */
public class MatinaEquipmentsPassive extends PassiveSkill {

    public static final String ID = "matina_equipments_passive";

    public static final String HELMET_NAME = "十字军修女头巾";

    public static final String CHESTPLATE_NAME = "唤以迢迢天命的装甲";

    public static final String LEGGINGS_NAME = "经常脏的红色装甲隔离布";

    public static final String BOOTS_NAME = "年复一年的白色旧军鞋";

    private static final int HELMET_PROTECTION_LEVEL = 1;

    private static final int CHESTPLATE_PROTECTION_LEVEL = 1;

    private static final int LEGGINGS_PROTECTION_LEVEL = 1;

    private static final int BOOTS_PROTECTION_LEVEL = 2;

    private static final int BINDING_CURSE_LEVEL = 1;

    private static final Color LEGGINGS_LEATHER_COLOR = Color.RED;

    private static final NamedTextColor NAME_COLOR = NamedTextColor.WHITE;

    public MatinaEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<MatinaEquipmentsPassive> {

        public Specification() {
            super(Component.text("狂躁牧师的圣装"),
                    List.of(
                            Component.text("十字军修女头巾 · 锁链头盔（保护 I / 绑定诅咒 I）"),
                            Component.text("唤以迢迢天命的装甲 · 铁胸甲（保护 I / 绑定诅咒 I）"),
                            Component.text("经常脏的红色装甲隔离布 · 红色皮革裤（保护 I / 绑定诅咒 I）"),
                            Component.text("年复一年的白色旧军鞋 · 铁靴（保护 II / 绑定诅咒 I）")
                    ));
        }

        @Override
        public MatinaEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new MatinaEquipmentsPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        player.getInventory().setHelmet(build(Material.CHAINMAIL_HELMET, HELMET_NAME,
                null, Enchantment.PROTECTION, HELMET_PROTECTION_LEVEL));
        player.getInventory().setChestplate(build(Material.IRON_CHESTPLATE, CHESTPLATE_NAME,
                null, Enchantment.PROTECTION, CHESTPLATE_PROTECTION_LEVEL));
        player.getInventory().setLeggings(build(Material.LEATHER_LEGGINGS, LEGGINGS_NAME,
                LEGGINGS_LEATHER_COLOR, Enchantment.PROTECTION, LEGGINGS_PROTECTION_LEVEL));
        player.getInventory().setBoots(build(Material.IRON_BOOTS, BOOTS_NAME,
                null, Enchantment.PROTECTION, BOOTS_PROTECTION_LEVEL));
    }

    @Override
    public void stop() {
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        player.getInventory().setHelmet(null);
        player.getInventory().setChestplate(null);
        player.getInventory().setLeggings(null);
        player.getInventory().setBoots(null);
    }

    // ===== 装备构建 =====

    /** 构建单件护甲物品，附加白色加粗去斜体名称、皮革染色、保护附魔与绑定诅咒 I。 */
    private static ItemStack build(Material material, String name, Color leatherColor,
                                   Enchantment protection, int protectionLevel) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(Component.text(name, NAME_COLOR, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(protection, protectionLevel, true);
        meta.addEnchant(Enchantment.BINDING_CURSE, BINDING_CURSE_LEVEL, true);
        if (leatherColor != null && meta instanceof LeatherArmorMeta leather) {
            leather.setColor(leatherColor);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
