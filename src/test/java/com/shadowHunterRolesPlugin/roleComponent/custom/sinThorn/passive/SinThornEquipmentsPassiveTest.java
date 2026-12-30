package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import com.shadowHunterRolesPlugin.roleComponent.base.EquipmentPassive;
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
 * 罪棘「荆棘甲胄」的闸门（2026-10-31 需求：为罪棘增加装甲）。
 *
 * <p>两条判据：
 * <ol>
 *   <li>四件的名字 / 材质 / 附魔等级逐字段等于需求值（离线纯声明，不需要服务器）；</li>
 *   <li>罪棘角色真的注册了 {@code sinThorn_equipments_passive}（漏注册不会让角色装配失败 ⇒ 只能靠本测试变红）。</li>
 * </ol>
 */
public class SinThornEquipmentsPassiveTest {

    /** 加载 {@link RoleLoader} 需要的最小 KeyFactory 桩。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    /** 四件装备：名字、材质、荆棘 III、保护 II，以及统一的绑定诅咒 I。 */
    @Test
    public void fourPiecesMatchTheRequirement() {
        assertEquals("sinThorn_equipments_passive", SinThornEquipmentsPassive.ID);
        assertEquals("角色装备统一绑定诅咒 I", 1, EquipmentPassive.BINDING_CURSE_LEVEL);

        assertEquals("顶罚判决", SinThornEquipmentsPassive.HELMET_NAME);
        assertEquals("无罪！无罪！", SinThornEquipmentsPassive.CHESTPLATE_NAME);
        assertEquals("荆棘白铁", SinThornEquipmentsPassive.LEGGINGS_NAME);
        assertEquals("可叹！可叹！", SinThornEquipmentsPassive.BOOTS_NAME);

        assertEquals(Material.NETHERITE_HELMET, SinThornEquipmentsPassive.HELMET_MATERIAL);
        assertEquals(Material.NETHERITE_CHESTPLATE, SinThornEquipmentsPassive.CHESTPLATE_MATERIAL);
        assertEquals(Material.CHAINMAIL_LEGGINGS, SinThornEquipmentsPassive.LEGGINGS_MATERIAL);
        assertEquals(Material.IRON_BOOTS, SinThornEquipmentsPassive.BOOTS_MATERIAL);

        assertEquals("荆棘 III", 3, SinThornEquipmentsPassive.THORNS_LEVEL);
        assertEquals("保护 III", 3, SinThornEquipmentsPassive.PROTECTION_LEVEL);

        SinThornEquipmentsPassive.EquipPiece[] pieces = {
                SinThornEquipmentsPassive.helmetPiece(),
                SinThornEquipmentsPassive.chestplatePiece(),
                SinThornEquipmentsPassive.leggingsPiece(),
                SinThornEquipmentsPassive.bootsPiece()
        };
        for (SinThornEquipmentsPassive.EquipPiece piece : pieces) {
            assertNotNull("装备声明不能为空", piece);
            assertEquals("四件统一荆棘 III", 3, piece.thornsLevel());
            assertEquals("四件统一保护 III", 3, piece.protectionLevel());
            assertEquals("四件统一绑定诅咒 I", 1, piece.bindingCurseLevel());
        }
    }

    /** 罪棘角色必须注册该被动（组件是纯叶子，漏注册不会影响装配 ⇒ 必须单独钉）。 */
    @Test
    public void sinThornRoleRegistersTheEquipmentsPassive() {
        RoleLoader loader = new RoleLoader(Logger.getLogger("SinThornEquipmentsPassiveTest"));
        RoleLoader.Definition target = null;
        for (RoleLoader.Definition definition : loader.defaultDefinitions()) {
            if ("sin_thorn".equals(definition.id())) {
                target = definition;
                break;
            }
        }
        assertNotNull("注册表里必须有表 id = sinThorn 的角色", target);

        Role role = target.builder().get().build();
        role.verifyDependencies();
        assertTrue("罪棘缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());

        Set<String> present = role.getComponents().keySet();
        assertTrue("罪棘缺组件 " + SinThornEquipmentsPassive.ID + "，实际 = " + present,
                present.contains(SinThornEquipmentsPassive.ID));
    }
}
