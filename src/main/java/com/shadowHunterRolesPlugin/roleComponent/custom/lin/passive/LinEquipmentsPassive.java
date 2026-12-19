package com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive;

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

/** 「林」被动装备「殉道者的遗装」，发放四件带绑定诅咒 I 与灰色加粗名称的专属护甲，停用时清空四个护甲槽。 */
public class LinEquipmentsPassive extends PassiveSkill {

    public static final String ID = "lin_equipments_passive";

    public static final String HELMET_NAME = "殉道之人";

    public static final String CHESTPLATE_NAME = "苦痛之人";

    public static final String LEGGINGS_NAME = "不幸之人";

    public static final String BOOTS_NAME = "命定之人";

    private static final int HELMET_PROTECTION_LEVEL = 2;

    private static final int CHESTPLATE_PROTECTION_LEVEL = 2;

    private static final int LEGGINGS_PROTECTION_LEVEL = 1;

    private static final int BOOTS_PROTECTION_LEVEL = 1;

    private static final int BOOTS_SOUL_SPEED_LEVEL = 3;

    private static final int BOOTS_FEATHER_FALLING_LEVEL = 5;

    private static final int BINDING_CURSE_LEVEL = 1;

    private static final Color LEATHER_COLOR = Color.BLACK;

    private static final NamedTextColor NAME_COLOR = NamedTextColor.GRAY;

    public LinEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<LinEquipmentsPassive> {

        public Specification() {
            super(Component.text("殉道者的遗装"),
                    List.of(
                            Component.text("殉道之人 · 黑色皮革帽（保护 II / 绑定诅咒 I）"),
                            Component.text("苦痛之人 · 黑色皮革胸甲（保护 II / 绑定诅咒 I）"),
                            Component.text("不幸之人 · 下界合金护腿（保护 I / 绑定诅咒 I）"),
                            Component.text("命定之人 · 下界合金靴（保护 I / 灵魂急行 III / 摔落保护 V / 绑定诅咒 I）")
                    ));
        }

        @Override
        public LinEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new LinEquipmentsPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        player.getInventory().setHelmet(build(Material.LEATHER_HELMET, HELMET_NAME,
                LEATHER_COLOR, Enchantment.PROTECTION, HELMET_PROTECTION_LEVEL));
        player.getInventory().setChestplate(build(Material.LEATHER_CHESTPLATE, CHESTPLATE_NAME,
                LEATHER_COLOR, Enchantment.PROTECTION, CHESTPLATE_PROTECTION_LEVEL));
        player.getInventory().setLeggings(build(Material.NETHERITE_LEGGINGS, LEGGINGS_NAME,
                null, Enchantment.PROTECTION, LEGGINGS_PROTECTION_LEVEL));
        ItemStack boots = build(Material.NETHERITE_BOOTS, BOOTS_NAME,
                null, Enchantment.PROTECTION, BOOTS_PROTECTION_LEVEL);
        addBootsEnchants(boots);
        player.getInventory().setBoots(boots);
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

    /** 构建单件护甲物品，附加灰色加粗去斜体名称、皮革染色、保护附魔与绑定诅咒 I。 */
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

    /** 为靴子附加灵魂急行 III 与摔落保护 V。 */
    private static void addBootsEnchants(ItemStack boots) {
        ItemMeta meta = boots.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.addEnchant(Enchantment.SOUL_SPEED, BOOTS_SOUL_SPEED_LEVEL, true);
        meta.addEnchant(Enchantment.FEATHER_FALLING, BOOTS_FEATHER_FALLING_LEVEL, true);
        boots.setItemMeta(meta);
    }

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
