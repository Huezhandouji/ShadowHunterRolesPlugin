package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.EquipmentPassive;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.List;

/**
 * 震颤（{@code Tremble}）的被动：**枯骨行装** —— 进场发放四件专属护甲。
 *
 * <h2>四件（槽位 → 材质 → 附魔，逐条对齐 2026-11-14 需求）</h2>
 * <ul>
 *   <li><b>枯槁头颅</b> · 凋零骷髅头（{@link Material#WITHER_SKELETON_SKULL}）；</li>
 *   <li><b>震荡碎片</b> · 下界合金胸甲（{@link Material#NETHERITE_CHESTPLATE}）；</li>
 *   <li><b>覆甲薄膜</b> · 暗青色皮革护腿（{@link Material#LEATHER_LEGGINGS} + 染色）；</li>
 *   <li><b>颅开尽裂</b> · 下界合金靴子（{@link Material#NETHERITE_BOOTS}）。</li>
 * </ul>
 *
 * <p>四件统一：保护 I + 弹射物保护 II + 爆炸保护 II + 绑定诅咒 I（诅咒由
 * {@link EquipmentPassive#equipmentPiece} 统一补，单一写入点）。
 *
 * <h2>★ 名字样式（需求：「青色字」）</h2>
 * Adventure 的 {@link NamedTextColor#AQUA} 在中文客户端即「青色」；显式 {@code ITALIC false}
 * （原版物品名默认斜体）。
 *
 * <h2>★ 生命周期（与既有装备被动同规）</h2>
 * {@code start()} 覆盖四个护甲槽、{@code stop()} 直接清四个槽（发几件收几件）。
 */
public class TrembleEquipmentsPassive extends EquipmentPassive {

    /** 本组件的登记 id。 */
    public static final String ID = "tremble_equipments";

    // ───────── 四件装备的名字（需求逐字）─────────

    /** 头盔名。 */
    public static final String HELMET_NAME = "枯槁头颅";

    /** 胸甲名。 */
    public static final String CHESTPLATE_NAME = "震荡碎片";

    /** 护腿名。 */
    public static final String LEGGINGS_NAME = "覆甲薄膜";

    /** 靴子名。 */
    public static final String BOOTS_NAME = "颅开尽裂";

    // ───────── 四件装备的材质（需求逐字）─────────

    /** 头盔材质：凋零骷髅头（可戴在头盔槽）。 */
    public static final Material HELMET_MATERIAL = Material.WITHER_SKELETON_SKULL;

    /** 胸甲材质：下界合金胸甲。 */
    public static final Material CHESTPLATE_MATERIAL = Material.NETHERITE_CHESTPLATE;

    /** 护腿材质：皮革护腿（染色成暗青色）。 */
    public static final Material LEGGINGS_MATERIAL = Material.LEATHER_LEGGINGS;

    /** 靴子材质：下界合金靴子。 */
    public static final Material BOOTS_MATERIAL = Material.NETHERITE_BOOTS;

    // ───────── 附魔等级（四件相同）─────────

    /** 保护等级（需求 I）。 */
    public static final int PROTECTION_LEVEL = 1;

    /** 弹射物保护等级（需求 II）。 */
    public static final int PROJECTILE_PROTECTION_LEVEL = 2;

    /** 爆炸保护等级（需求 II）。 */
    public static final int BLAST_PROTECTION_LEVEL = 2;

    /** 四件共用的名字颜色（需求：「青色字」）。 */
    public static final NamedTextColor NAME_COLOR = NamedTextColor.AQUA;

    /** 皮革护腿的染色（需求：「暗青色」；与赫伦装备同 RGB）。 */
    public static final Color LEGGINGS_COLOR = Color.fromRGB(0x2E, 0x8B, 0x8B);

    public TrembleEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 一件装备的纯声明（材质 / 名字 / 三条附魔等级 / 绑定诅咒等级）：供离线测试逐字段钉住需求值。 */
    public record EquipPiece(Material material, String name, int protectionLevel,
                             int projectileProtectionLevel, int blastProtectionLevel,
                             int bindingCurseLevel) {
    }

    /** 头盔的纯声明。 */
    public static EquipPiece helmetPiece() {
        return new EquipPiece(HELMET_MATERIAL, HELMET_NAME, PROTECTION_LEVEL,
                PROJECTILE_PROTECTION_LEVEL, BLAST_PROTECTION_LEVEL, BINDING_CURSE_LEVEL);
    }

    /** 胸甲的纯声明。 */
    public static EquipPiece chestplatePiece() {
        return new EquipPiece(CHESTPLATE_MATERIAL, CHESTPLATE_NAME, PROTECTION_LEVEL,
                PROJECTILE_PROTECTION_LEVEL, BLAST_PROTECTION_LEVEL, BINDING_CURSE_LEVEL);
    }

    /** 护腿的纯声明。 */
    public static EquipPiece leggingsPiece() {
        return new EquipPiece(LEGGINGS_MATERIAL, LEGGINGS_NAME, PROTECTION_LEVEL,
                PROJECTILE_PROTECTION_LEVEL, BLAST_PROTECTION_LEVEL, BINDING_CURSE_LEVEL);
    }

    /** 靴子的纯声明。 */
    public static EquipPiece bootsPiece() {
        return new EquipPiece(BOOTS_MATERIAL, BOOTS_NAME, PROTECTION_LEVEL,
                PROJECTILE_PROTECTION_LEVEL, BLAST_PROTECTION_LEVEL, BINDING_CURSE_LEVEL);
    }

    /** 被动描述符：四行 = 四件装备各一行。 */
    public static final class Specification extends PassiveSkill.Specification<TrembleEquipmentsPassive> {

        public Specification() {
            super(Component.text("枯骨行装"),
                    List.of(
                            Component.text("枯槁头颅 · 凋零骷髅头（保护 I / 弹射物保护 II / 爆炸保护 II）"),
                            Component.text("震荡碎片 · 下界合金胸甲（保护 I / 弹射物保护 II / 爆炸保护 II）"),
                            Component.text("覆甲薄膜 · 暗青色皮革护腿（保护 I / 弹射物保护 II / 爆炸保护 II）"),
                            Component.text("颅开尽裂 · 下界合金靴子（保护 I / 弹射物保护 II / 爆炸保护 II）"),
                            Component.text("四件统一附带绑定诅咒 I（穿上即脱不掉）")
                    ));
        }

        @Override
        public TrembleEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new TrembleEquipmentsPassive(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    /** 开始生效：穿上四件（顺序：头盔 → 胸甲 → 护腿 → 靴子，与槽位自上而下一致）。 */
    @Override
    public void start() {
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        player.getInventory().setHelmet(build(helmetPiece(), null));
        player.getInventory().setChestplate(build(chestplatePiece(), null));
        player.getInventory().setLeggings(build(leggingsPiece(), LEGGINGS_COLOR));
        player.getInventory().setBoots(build(bootsPiece(), null));
    }

    /** 停止生效：发几件收几件（只清本组件发的四个护甲槽，不碰背包与热键栏）。 */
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

    // ───────── 装备发放 ─────────

    /**
     * 造一件装备：青色 + 去斜体的显示名，保护 I / 弹射物保护 II / 爆炸保护 II；
     * **绑定诅咒 I 由 {@link EquipmentPassive#equipmentPiece} 统一补**（单一写入点）。
     *
     * @param leatherColor 皮革染色（非皮革件传 {@code null}）
     */
    private static ItemStack build(EquipPiece piece, Color leatherColor) {
        Component displayName = Component.text(piece.name(), NAME_COLOR)
                .decoration(TextDecoration.ITALIC, false);
        return equipmentPiece(piece.material(), displayName, meta -> {
            meta.addEnchant(Enchantment.PROTECTION, piece.protectionLevel(), true);
            meta.addEnchant(Enchantment.PROJECTILE_PROTECTION, piece.projectileProtectionLevel(), true);
            meta.addEnchant(Enchantment.BLAST_PROTECTION, piece.blastProtectionLevel(), true);
            if (leatherColor != null && meta instanceof LeatherArmorMeta leather) {
                leather.setColor(leatherColor);
            }
        });
    }

    /** 本实例的玩家（离线 / 服务集未绑定或玩家为空时回 {@code null}）。 */
    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
