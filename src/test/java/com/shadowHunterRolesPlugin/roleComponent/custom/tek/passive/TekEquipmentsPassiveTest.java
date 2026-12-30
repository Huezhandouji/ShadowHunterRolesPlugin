package com.shadowHunterRolesPlugin.roleComponent.custom.tek.passive;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import com.shadowHunterRolesPlugin.roleComponent.base.EquipmentPassive;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Set;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * 特克「甲胄」的闸门（2026-11-02 需求：为 tek 加上装甲）。
 *
 * <p>三条判据：
 * <ol>
 *   <li>四件的名字 / 材质 / 保护 III / 绑定诅咒 I 逐字段等于需求值；</li>
 *   <li>颜色：头盔、胸甲 **金色字**；护腿、靴子 **白色字**；</li>
 *   <li>特克角色真的注册了 {@code tek_equipments_passive}（纯叶子组件，漏注册不影响装配 ⇒ 必须单独钉）。</li>
 * </ol>
 */
public class TekEquipmentsPassiveTest {

    /** 加载 {@link RoleLoader} 需要的最小 KeyFactory 桩。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    /** 四件装备：名字、材质、保护 III、名字颜色、统一绑定诅咒 I。 */
    @Test
    public void fourPiecesMatchTheRequirement() {
        assertEquals("tek_equipments_passive", TekEquipmentsPassive.ID);
        assertEquals("角色装备统一绑定诅咒 I", 1, EquipmentPassive.BINDING_CURSE_LEVEL);

        assertEquals("残巾", TekEquipmentsPassive.HELMET_NAME);
        assertEquals("苦叹", TekEquipmentsPassive.CHESTPLATE_NAME);
        assertEquals("白尊", TekEquipmentsPassive.LEGGINGS_NAME);
        assertEquals("净尘", TekEquipmentsPassive.BOOTS_NAME);

        assertEquals(Material.GOLDEN_HELMET, TekEquipmentsPassive.HELMET_MATERIAL);
        assertEquals(Material.GOLDEN_CHESTPLATE, TekEquipmentsPassive.CHESTPLATE_MATERIAL);
        assertEquals(Material.IRON_LEGGINGS, TekEquipmentsPassive.LEGGINGS_MATERIAL);
        assertEquals(Material.IRON_BOOTS, TekEquipmentsPassive.BOOTS_MATERIAL);

        assertEquals("保护 III", 3, TekEquipmentsPassive.PROTECTION_LEVEL);

        TekEquipmentsPassive.EquipPiece[] pieces = {
                TekEquipmentsPassive.helmetPiece(),
                TekEquipmentsPassive.chestplatePiece(),
                TekEquipmentsPassive.leggingsPiece(),
                TekEquipmentsPassive.bootsPiece()
        };
        for (TekEquipmentsPassive.EquipPiece piece : pieces) {
            assertNotNull("装备声明不能为空", piece);
            assertEquals("四件统一保护 III", 3, piece.protectionLevel());
            assertEquals("四件统一绑定诅咒 I", 1, piece.bindingCurseLevel());
        }
    }

    /** 颜色：头盔/胸甲金色字；护腿/靴子白色字。 */
    @Test
    public void helmetAndChestAreGoldOtherPiecesAreWhite() {
        assertEquals("头盔金色字", NamedTextColor.GOLD,
                TekEquipmentsPassive.helmetPiece().nameColor());
        assertEquals("胸甲金色字", NamedTextColor.GOLD,
                TekEquipmentsPassive.chestplatePiece().nameColor());
        assertEquals("护腿白色字", NamedTextColor.WHITE,
                TekEquipmentsPassive.leggingsPiece().nameColor());
        assertEquals("靴子白色字", NamedTextColor.WHITE,
                TekEquipmentsPassive.bootsPiece().nameColor());
    }

    /** 特克角色必须注册该被动（组件是纯叶子，漏注册不会影响装配 ⇒ 必须单独钉）。 */
    @Test
    public void tekRoleRegistersTheEquipmentsPassive() {
        RoleLoader loader = new RoleLoader(Logger.getLogger("TekEquipmentsPassiveTest"));
        RoleLoader.Definition target = null;
        for (RoleLoader.Definition definition : loader.defaultDefinitions()) {
            if ("tek".equals(definition.id())) {
                target = definition;
                break;
            }
        }
        assertNotNull("注册表里必须有 id = tek 的角色", target);

        Role role = target.builder().get().build();
        role.verifyDependencies();
        assertTrue("特克缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());

        Set<String> present = role.getComponents().keySet();
        assertTrue("特克缺组件 " + TekEquipmentsPassive.ID + "，实际 = " + present,
                present.contains(TekEquipmentsPassive.ID));
    }
}
