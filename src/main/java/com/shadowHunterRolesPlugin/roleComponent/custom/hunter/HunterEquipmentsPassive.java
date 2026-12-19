package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.List;

/**
 * 猎手的被动「影都之壳」，生效期间给玩家穿上四件专属护甲，停止时清空这四个槽。
 * 头盔和靴子保护 I，胸甲爆炸保护 V，暗紫色皮革护腿弹射物保护 III，四件都带绑定诅咒 I，
 * 名字亮紫加粗不倾斜。玩家原先穿在这四个槽里的装备会被覆盖并随之删除。
 */
public class HunterEquipmentsPassive extends PassiveSkill {

    public static final String ID = "hunter_equipments_passive";

    public static final String HELMET_NAME = "黑色甲壳";

    public static final String CHESTPLATE_NAME = "腹部肢体";

    public static final String LEGGINGS_NAME = "肌腱隔膜";

    public static final String BOOTS_NAME = "锐利末端";

    private static final int HELMET_PROTECTION_LEVEL = 1;

    private static final int CHESTPLATE_BLAST_PROTECTION_LEVEL = 5;

    private static final int LEGGINGS_PROJECTILE_PROTECTION_LEVEL = 3;

    private static final int BOOTS_PROTECTION_LEVEL = 1;

    private static final int BINDING_CURSE_LEVEL = 1;

    private static final Color LEGGINGS_LEATHER_COLOR = Color.fromRGB(78, 24, 112);

    private static final TextColor NAME_COLOR = TextColor.color(0xFF55FF);

    public HunterEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 被动不占栏位，描述四行对应四件装备。 */
    public static final class Specification extends PassiveSkill.Specification<HunterEquipmentsPassive> {

        public Specification() {
            super(Component.text("影都之壳"),
                    List.of(
                            Component.text("黑色甲壳 · 下界合金头盔（保护 I / 绑定诅咒 I）"),
                            Component.text("腹部肢体 · 下界合金胸甲（爆炸保护 V / 绑定诅咒 I）"),
                            Component.text("肌腱隔膜 · 暗紫色皮革护腿（弹射物保护 III / 绑定诅咒 I）"),
                            Component.text("锐利末端 · 下界合金靴（保护 I / 绑定诅咒 I）")
                    ));
        }

        @Override
        public HunterEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new HunterEquipmentsPassive(id, services, this);
        }
    }

    /** 开始生效，穿上四件装备，会覆盖玩家原先穿在这四个槽里的东西。 */
    @Override
    public void start() {
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        player.getInventory().setHelmet(build(Material.NETHERITE_HELMET, HELMET_NAME, null,
                Enchantment.PROTECTION, HELMET_PROTECTION_LEVEL));
        player.getInventory().setChestplate(build(Material.NETHERITE_CHESTPLATE, CHESTPLATE_NAME, null,
                Enchantment.BLAST_PROTECTION, CHESTPLATE_BLAST_PROTECTION_LEVEL));
        player.getInventory().setLeggings(build(Material.LEATHER_LEGGINGS, LEGGINGS_NAME, LEGGINGS_LEATHER_COLOR,
                Enchantment.PROJECTILE_PROTECTION, LEGGINGS_PROJECTILE_PROTECTION_LEVEL));
        player.getInventory().setBoots(build(Material.NETHERITE_BOOTS, BOOTS_NAME, null,
                Enchantment.PROTECTION, BOOTS_PROTECTION_LEVEL));
    }

    /** 停止生效，清空四个槽，不碰背包与热键栏。 */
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

    /**
     * 造一件装备，名字亮紫加粗不倾斜，附魔等级不受原版上限截断，并带绑定诅咒 I。
     * 只有皮革甲染色，取不到 meta 时原样返回。
     */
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

    /** 本实例的玩家，离线或服务集未绑定时返回 {@code null}。 */
    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
