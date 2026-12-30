package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.EquipmentPassive;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * 罪棘（{@code sinThorn}）的被动：**荆棘甲胄** —— 进场发放四件专属护甲。
 *
 * <h2>四件（槽位 → 材质 → 附魔，逐条对齐 2026-10-31 需求）</h2>
 * <ul>
 *   <li><b>顶罚判决</b> · 下界合金头盔（{@link Material#NETHERITE_HELMET}）· 荆棘 III + 保护 III；</li>
 *   <li><b>无罪！无罪！</b> · 下界合金胸甲（{@link Material#NETHERITE_CHESTPLATE}）· 荆棘 III + 保护 III；</li>
 *   <li><b>荆棘白铁</b> · 锁链护腿（{@link Material#CHAINMAIL_LEGGINGS}）· 荆棘 III + 保护 III；</li>
 *   <li><b>可叹！可叹！</b> · 铁靴子（{@link Material#IRON_BOOTS}）· 荆棘 III + 保护 III。</li>
 * </ul>
 *
 * <h2>★ 统一约定：绑定诅咒 I（2026-10-31 用户裁定）</h2>
 * 「以后做角色装备都统一加上」——本组件继承 {@link EquipmentPassive}，
 * 四件装备由 {@link EquipmentPassive#equipmentPiece} 统一造出，因此**都带绑定诅咒 I**；
 * 等级与写入点只在 {@link EquipmentPassive#BINDING_CURSE_LEVEL} / {@code applyBindingCurse} 一处。
 *
 * <h2>★ 名字样式（需求：「灰色大正字」）</h2>
 * 「大正字」在本工程既有口径 = {@link TextDecoration#BOLD}（物品名没有字号维度的合法表达）；
 * 「不倾斜」显式 {@code ITALIC false}（原版物品名默认斜体）。
 * 因此四件统一 {@code GRAY + BOLD + ITALIC=false}，与 {@code LinEquipmentsPassive} 同规。
 *
 * <h2>★ 生命周期（与既有装备被动同规）</h2>
 * {@code start()} 覆盖四个护甲槽、{@code stop()} 直接清四个槽（发几件收几件）；
 * 已知代价：玩家原本穿在这四槽里的装备会被覆盖并随后清掉 —— 这是「进场即换装」的既有口径。
 */
public class SinThornEquipmentsPassive extends EquipmentPassive {

    /** 本组件的登记 id。 */
    public static final String ID = "sinThorn_equipments_passive";

    // ───────── 四件装备的名字（需求逐字）─────────

    /** 头盔名。 */
    public static final String HELMET_NAME = "顶罚判决";

    /** 胸甲名。 */
    public static final String CHESTPLATE_NAME = "无罪！无罪！";

    /** 护腿名。 */
    public static final String LEGGINGS_NAME = "荆棘白铁";

    /** 靴子名。 */
    public static final String BOOTS_NAME = "可叹！可叹！";

    // ───────── 四件装备的材质（需求逐字）─────────

    /** 头盔材质：下界合金头盔。 */
    public static final Material HELMET_MATERIAL = Material.NETHERITE_HELMET;

    /** 胸甲材质：下界合金胸甲。 */
    public static final Material CHESTPLATE_MATERIAL = Material.NETHERITE_CHESTPLATE;

    /** 护腿材质：锁链护腿。 */
    public static final Material LEGGINGS_MATERIAL = Material.CHAINMAIL_LEGGINGS;

    /** 靴子材质：铁靴子。 */
    public static final Material BOOTS_MATERIAL = Material.IRON_BOOTS;

    // ───────── 附魔等级（四件相同：荆棘 III / 保护 III）─────────

    /** 荆棘等级（III）。 */
    public static final int THORNS_LEVEL = 3;

    /** 保护等级（III；2026-11-02 全角色护甲保护 +1）。 */
    public static final int PROTECTION_LEVEL = 3;

    /** 四件共用的名字颜色（需求：「灰色」）。 */
    private static final NamedTextColor NAME_COLOR = NamedTextColor.GRAY;

    public SinThornEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 一件装备的纯声明（材质 / 名字 / 两条附魔等级 / 绑定诅咒等级）：供离线测试逐字段钉住需求值。 */
    public record EquipPiece(Material material, String name, int thornsLevel, int protectionLevel,
                             int bindingCurseLevel) {
    }

    /** 头盔的纯声明。 */
    public static EquipPiece helmetPiece() {
        return new EquipPiece(HELMET_MATERIAL, HELMET_NAME, THORNS_LEVEL, PROTECTION_LEVEL,
                BINDING_CURSE_LEVEL);
    }

    /** 胸甲的纯声明。 */
    public static EquipPiece chestplatePiece() {
        return new EquipPiece(CHESTPLATE_MATERIAL, CHESTPLATE_NAME, THORNS_LEVEL, PROTECTION_LEVEL,
                BINDING_CURSE_LEVEL);
    }

    /** 护腿的纯声明。 */
    public static EquipPiece leggingsPiece() {
        return new EquipPiece(LEGGINGS_MATERIAL, LEGGINGS_NAME, THORNS_LEVEL, PROTECTION_LEVEL,
                BINDING_CURSE_LEVEL);
    }

    /** 靴子的纯声明。 */
    public static EquipPiece bootsPiece() {
        return new EquipPiece(BOOTS_MATERIAL, BOOTS_NAME, THORNS_LEVEL, PROTECTION_LEVEL,
                BINDING_CURSE_LEVEL);
    }

    /** 被动描述符：四行 = 四件装备各一行。 */
    public static final class Specification extends PassiveSkill.Specification<SinThornEquipmentsPassive> {

        public Specification() {
            super(Component.text("荆棘甲胄"),
                    List.of(
                            Component.text("顶罚判决 · 下界合金头盔（荆棘 III / 保护 III）"),
                            Component.text("无罪！无罪！ · 下界合金胸甲（荆棘 III / 保护 III）"),
                            Component.text("荆棘白铁 · 锁链护腿（荆棘 III / 保护 III）"),
                            Component.text("可叹！可叹！ · 铁靴子（荆棘 III / 保护 III）"),
                            Component.text("四件统一附带绑定诅咒 I（穿上即脱不掉）")
                    ));
        }

        @Override
        public SinThornEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new SinThornEquipmentsPassive(id, services, this);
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
        player.getInventory().setHelmet(build(HELMET_MATERIAL, HELMET_NAME));
        player.getInventory().setChestplate(build(CHESTPLATE_MATERIAL, CHESTPLATE_NAME));
        player.getInventory().setLeggings(build(LEGGINGS_MATERIAL, LEGGINGS_NAME));
        player.getInventory().setBoots(build(BOOTS_MATERIAL, BOOTS_NAME));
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
     * 造一件装备：灰色 + 加粗 + 去斜体的显示名，荆棘 III + 保护 III；
     * **绑定诅咒 I 由 {@link EquipmentPassive#equipmentPiece} 统一补**（单一写入点）。
     */
    private static ItemStack build(Material material, String name) {
        Component displayName = Component.text(name, NAME_COLOR, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false);
        return equipmentPiece(material, displayName, meta -> {
            meta.addEnchant(Enchantment.THORNS, THORNS_LEVEL, true);
            meta.addEnchant(Enchantment.PROTECTION, PROTECTION_LEVEL, true);
        });
    }

    /** 本实例的玩家（离线 / 服务集未绑定或玩家为空时回 {@code null}）。 */
    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
