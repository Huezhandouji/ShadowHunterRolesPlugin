package com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.EquipmentPassive;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar.HotbarSpecification;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.SeekItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ColorableArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** 寻我的行装。原版染色皮甲与金锻纹，不占用快捷栏。 */
public final class SeekEquipmentsPassive extends EquipmentPassive {
    public static final String ID = "seek_equipments_passive";
    private static final NamespacedKey KIT = KeyFactory.Registry.of("seek_equipment");

    private record Piece(EquipmentSlot slot, Material material, String name,
                         int dye, TrimPattern pattern, String inscription) {}

    // 锻纹注册表只在服务器就绪后读取，角色定义本身可以独立加载。
    private static List<Piece> outfit() {
        return List.of(
                new Piece(EquipmentSlot.HEAD, Material.LEATHER_HELMET, "寻影兜帽",
                        0x302A38, TrimPattern.SENTRY, "金线压低帽檐，藏住了目光。"),
                new Piece(EquipmentSlot.CHEST, Material.LEATHER_CHESTPLATE, "白昼短衣",
                        0xF5E5D1, TrimPattern.SPIRE, "胸前的一点金，指向心口。"),
                new Piece(EquipmentSlot.LEGS, Material.LEATHER_LEGGINGS, "夜行护腿",
                        0x342F3C, TrimPattern.DUNE, "束紧腰带，衣摆掠过剑锋。"),
                new Piece(EquipmentSlot.FEET, Material.LEATHER_BOOTS, "逐光长靴",
                        0x221E2B, TrimPattern.COAST, "身影已远，金光还留在原地。"));
    }

    public static final class Specification extends PassiveSkill.Specification<SeekEquipmentsPassive> {
        public Specification() {
            super(Component.text("寻我的行装"), List.of(
                    Component.text("寻影兜帽 · 白昼短衣 · 夜行护腿 · 逐光长靴"),
                    Component.text("金纹皮甲自动穿入空置的护甲栏，离开角色时收回。")));
        }

        @Override
        public SeekEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new SeekEquipmentsPassive(id, services, this);
        }
    }

    public SeekEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    @Override
    public void start() {
        Player player = svc().self() == null ? null : svc().self().player();
        if (player == null) return;
        PlayerInventory inventory = player.getInventory();
        for (Piece piece : outfit()) {
            ItemStack current = inventory.getItem(piece.slot());
            if (current == null || current.getType().isAir()) {
                inventory.setItem(piece.slot(), build(piece));
            }
        }
    }

    @Override
    public void stop() {
        Player player = svc().self() == null ? null : svc().self().player();
        if (player == null) return;
        PlayerInventory inventory = player.getInventory();
        // 创造模式或其他插件可能将绑定装备移至背包或副手，回收仅凭本角色的标记。
        for (int slot = 0; slot <= HotbarSpecification.MAX_SLOT; slot++) {
            ItemStack current = inventory.getItem(slot);
            if (current != null && !current.getType().isAir()
                    && current.getPersistentDataContainer().has(KIT, PersistentDataType.BYTE)) {
                inventory.setItem(slot, null);
            }
        }
    }

    private static ItemStack build(Piece piece) {
        return equipmentPiece(piece.material(), SeekItems.title(piece.name()), meta -> {
            ColorableArmorMeta armor = (ColorableArmorMeta) meta;
            armor.setColor(Color.fromRGB(piece.dye()));
            armor.setTrim(new ArmorTrim(TrimMaterial.GOLD, piece.pattern()));
            armor.setUnbreakable(true);
            // 绑定由 equipmentPiece 统一施加。死亡时掉落列表可能早于角色回收生成。
            armor.addEnchant(Enchantment.VANISHING_CURSE, 1, true);
            armor.setEnchantmentGlintOverride(false);
            armor.addItemFlags(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ARMOR_TRIM,
                    ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_UNBREAKABLE);
            armor.getPersistentDataContainer().set(KIT, PersistentDataType.BYTE, (byte) 1);
            armor.lore(List.of(SeekItems.heading("影  ·  寻我的行装"),
                    SeekItems.line(piece.inscription()), SeekItems.note("角色绑定  ·  死亡消失")));
        });
    }
}
