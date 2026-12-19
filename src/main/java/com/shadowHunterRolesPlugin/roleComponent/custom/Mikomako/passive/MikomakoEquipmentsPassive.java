package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** 梅妻鹤子的被动装备组件，发放带 PDC 归属标记的四件护甲并在停用时只回收带标记装备。 */
public class MikomakoEquipmentsPassive extends PassiveSkill {

    public static final String ID = "mikomako_equippments_passive";

    private static final NamespacedKey GEAR_KEY = KeyFactory.Registry.of("mikomako_gear");

    public MikomakoEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<MikomakoEquipmentsPassive> {

        public Specification() {
            super(Component.text("四梅装"),
                    List.of(
                            Component.text("☯独苍梅☯ 铁头盔（保护 I）"),
                            Component.text("☯鹤羽披☯ 灰白皮革胸甲（保护 II）"),
                            Component.text("☯血凝恨☯ 深红皮革护腿（保护 I / 火保 I）"),
                            Component.text("☯踏百川☯ 下界合金靴（保护 I / 摔落 III / 灵魂疾行 III）")
                    ));
        }

        @Override
        public MikomakoEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new MikomakoEquipmentsPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        Player player = svc().self().player();
        if (player == null) {
            return;
        }

        ItemStack helmet = base(Material.IRON_HELMET, "☯独苍梅☯", NamedTextColor.WHITE, null);
        helmet = with(helmet, Enchantment.PROTECTION, 1);

        ItemStack chest = base(Material.LEATHER_CHESTPLATE, "☯鹤羽披☯", NamedTextColor.WHITE,
                Color.fromRGB(0xE8, 0xE8, 0xE8));
        chest = with(chest, Enchantment.PROTECTION, 2);

        ItemStack legs = base(Material.LEATHER_LEGGINGS, "☯血凝恨☯", NamedTextColor.DARK_RED,
                Color.fromRGB(0x8B, 0x00, 0x00));
        legs = with(legs, Enchantment.PROTECTION, 1);
        legs = with(legs, Enchantment.FIRE_PROTECTION, 1);

        ItemStack boots = base(Material.NETHERITE_BOOTS, "☯踏百川☯", NamedTextColor.AQUA, null);
        boots = with(boots, Enchantment.PROTECTION, 1);
        boots = with(boots, Enchantment.FEATHER_FALLING, 3);
        boots = with(boots, Enchantment.SOUL_SPEED, 3);

        player.getInventory().setHelmet(helmet);
        player.getInventory().setChestplate(chest);
        player.getInventory().setLeggings(legs);
        player.getInventory().setBoots(boots);
    }

    @Override
    public void stop() {
        Player player = svc().self().player();
        if (player == null) {
            return;
        }
        if (ours(player.getInventory().getHelmet())) {
            player.getInventory().setHelmet(null);
        }
        if (ours(player.getInventory().getChestplate())) {
            player.getInventory().setChestplate(null);
        }
        if (ours(player.getInventory().getLeggings())) {
            player.getInventory().setLeggings(null);
        }
        if (ours(player.getInventory().getBoots())) {
            player.getInventory().setBoots(null);
        }
    }

    private boolean ours(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(GEAR_KEY, PersistentDataType.BYTE);
    }

    private static ItemStack base(Material material, String name, NamedTextColor color, Color leatherColor) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(Component.text(name, color).decoration(TextDecoration.ITALIC, false));
        if (leatherColor != null && meta instanceof LeatherArmorMeta leather) {
            leather.setColor(leatherColor);
        }
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(GEAR_KEY, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack with(ItemStack stack, Enchantment enchantment, int level) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.addEnchant(enchantment, level, true);
        stack.setItemMeta(meta);
        return stack;
    }
}
