package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.registry.RoleLoader;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.util.Vector;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Set;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 新角色「震颤 Tremble」的装配 / 数值常量测试（2026-11-11 需求）。 */
public class TrembleRoleTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    @Test
    public void roleIsRegisteredWithAllComponents() {
        RoleLoader loader = new RoleLoader(Logger.getLogger("TrembleRoleTest"));
        RoleLoader.Definition definition = null;
        for (RoleLoader.Definition candidate : loader.defaultDefinitions()) {
            if ("tremble".equals(candidate.id())) {
                definition = candidate;
                break;
            }
        }
        assertNotNull("defaultDefinitions() 里必须有 id = \"Tremble\" 的角色", definition);

        Role role = definition.builder().get().build();
        role.verifyDependencies();
        assertEquals(Faction.SHADOW, role.getDefaultFaction());
        assertEquals(Material.NETHERITE_SHOVEL, role.getIcon());
        assertEquals("震颤", PlainTextComponentSerializer.plainText().serialize(role.getDisplayName()));

        Set<String> ids = role.getComponents().keySet();
        for (String id : Set.of(
                "tremble_state",
                "tremble_main_weapon",
                "tremble_howl",
                "tremble_charge",
                "tremble_crystal",
                "tremble_chill",
                "tremble_quake",
                "tremble_equipments",
                "role_voice_script")) {
            assertTrue("震颤缺少组件 " + id + "，实际 = " + ids, ids.contains(id));
        }
    }

    @Test
    public void damageRatiosMatchBaseTenAndFive() {
        assertEquals(0.2d, TrembleTremor.BASE_RATIO, 1.0E-9d);
        assertEquals("2 点爆炸伤害 = 基础 10 × 0.2", 2.0d,
                AttackPower.resolveNormal(AttackPower.Kind.EXPLOSION, TrembleTremor.BASE_RATIO,
                        0d, 0d, 1d, 1d, 0d), 1.0E-9d);
        assertEquals("强结晶期间震颤 +1", 3.0d,
                AttackPower.resolveNormal(AttackPower.Kind.EXPLOSION,
                        TrembleTremor.BASE_RATIO + TrembleStateComponent.CRYSTAL_TREMBLE_BONUS_RATIO,
                        0d, 0d, 1d, 1d, 0d), 1.0E-9d);
        assertEquals(5.0d, AttackPower.BASE_SPECIAL, 1.0E-9d);
    }

    @Test
    public void roleDescriptionMentionsUpdatedAttackCooldown() {
        RoleLoader loader = new RoleLoader(Logger.getLogger("TrembleRoleTest"));
        Role role = null;
        for (RoleLoader.Definition candidate : loader.defaultDefinitions()) {
            if ("tremble".equals(candidate.id())) {
                role = candidate.builder().get().build();
                break;
            }
        }
        assertNotNull(role);
        String description = role.getDescription().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize)
                .collect(java.util.stream.Collectors.joining("\n"));
        assertTrue("角色总览应写明 0.7 秒攻击 CD，实际 = " + description,
                description.contains("CD 0.7 秒"));
        assertFalse("角色总览不应残留 0.4 秒攻击 CD",
                description.contains("CD 0.4 秒"));
    }

    @Test
    public void equipmentsMatchTheRequirement() {
        TrembleEquipmentsPassive.EquipPiece helmet = TrembleEquipmentsPassive.helmetPiece();
        assertEquals(Material.WITHER_SKELETON_SKULL, helmet.material());
        assertEquals("枯槁头颅", helmet.name());

        TrembleEquipmentsPassive.EquipPiece chestplate = TrembleEquipmentsPassive.chestplatePiece();
        assertEquals(Material.NETHERITE_CHESTPLATE, chestplate.material());
        assertEquals("震荡碎片", chestplate.name());

        TrembleEquipmentsPassive.EquipPiece leggings = TrembleEquipmentsPassive.leggingsPiece();
        assertEquals(Material.LEATHER_LEGGINGS, leggings.material());
        assertEquals("覆甲薄膜", leggings.name());

        TrembleEquipmentsPassive.EquipPiece boots = TrembleEquipmentsPassive.bootsPiece();
        assertEquals(Material.NETHERITE_BOOTS, boots.material());
        assertEquals("颅开尽裂", boots.name());

        for (TrembleEquipmentsPassive.EquipPiece piece : Set.of(helmet, chestplate, leggings, boots)) {
            assertEquals("保护 I", 1, piece.protectionLevel());
            assertEquals("弹射物保护 II", 2, piece.projectileProtectionLevel());
            assertEquals("爆炸保护 II", 2, piece.blastProtectionLevel());
            assertEquals("绑定诅咒 I", 1, piece.bindingCurseLevel());
        }
        assertEquals("青色字", NamedTextColor.AQUA, TrembleEquipmentsPassive.NAME_COLOR);
        assertEquals("暗青色皮革", Color.fromRGB(0x2E, 0x8B, 0x8B),
                TrembleEquipmentsPassive.LEGGINGS_COLOR);
    }

    @Test
    public void howlConeGeometryMatchesTheParticleCone() {
        Location mouth = new Location(null, 0d, 64d, 0d);
        Vector facing = new Vector(0d, 0d, 1d);
        assertTrue("正前方 6 格应在锥内",
                TrembleVfx.inHowlCone(mouth, facing, new Location(null, 0d, 64d, 6d), 12d, 3d));
        assertTrue("前向 5 格处半宽 1.7 ⇒ 横向 1.6 仍在内",
                TrembleVfx.inHowlCone(mouth, facing, new Location(null, 1.6d, 64d, 5d), 12d, 3d));
        assertFalse("前向 5 格处横向 2.0 已超出半宽",
                TrembleVfx.inHowlCone(mouth, facing, new Location(null, 2d, 64d, 5d), 12d, 3d));
        assertFalse("背后不在锥内",
                TrembleVfx.inHowlCone(mouth, facing, new Location(null, 0d, 64d, -1d), 12d, 3d));
        assertFalse("超出 12 格射程",
                TrembleVfx.inHowlCone(mouth, facing, new Location(null, 0d, 64d, 13d), 12d, 3d));
        assertFalse("高度超出容差",
                TrembleVfx.inHowlCone(mouth, facing, new Location(null, 0d, 70d, 6d), 12d, 3d));
    }

    @Test
    public void requirementConstantsArePinned() {
        assertEquals("主武器攻击 CD 0.7 秒", 14, TrembleMainWeapon.ATTACK_COOLDOWN_TICKS);
        assertEquals("延迟震颤 0.3 秒", 6, TrembleMainWeapon.DELAYED_TREMOR_TICKS);
        assertEquals("地震默认 4 格", 4, TrembleStateComponent.DEFAULT_QUAKE_DISTANCE);
        assertEquals("哭嚎引导 0.8 秒", 16, TrembleHowlSkill.CHANNEL_TICKS);
        assertEquals("哭嚎持续 2 秒", 40, TrembleHowlSkill.HOWL_TICKS);
        assertEquals("哭嚎半径 12", 12.0d, TrembleHowlSkill.RADIUS, 1.0E-9d);
        assertEquals("哭嚎 CD 20 秒", 400, TrembleHowlSkill.COOLDOWN_TICKS);
        assertEquals("锥内缓慢 3", 2, TrembleHowlSkill.CONE_SLOWNESS_AMPLIFIER);
        assertEquals("锥外伤害 0.4 秒一跳 = 每 2 跳结算一次", 2, TrembleHowlSkill.OUTSIDE_HOP_DIVISOR);
        assertEquals("猛冲最长 20 格", 20.0d, TrembleChargeSkill.MAX_DISTANCE, 1.0E-9d);
        assertEquals("猛冲每秒 15 格 = 每刻 0.75", 0.75d, TrembleChargeSkill.STEP, 1.0E-9d);
        assertEquals("猛冲触碰 r2", 2.0d, TrembleChargeSkill.TOUCH_RADIUS, 1.0E-9d);
        assertEquals("猛冲撞击 r3", 3.0d, TrembleChargeSkill.IMPACT_RADIUS, 1.0E-9d);
        assertEquals("猛冲 CD 15 秒", 300, TrembleChargeSkill.COOLDOWN_TICKS);
        assertEquals("强结晶场 20 秒", 400, TrembleCrystalSkill.FIELD_TICKS);
        assertEquals("强结晶半径 15", 15.0d, TrembleCrystalSkill.RADIUS, 1.0E-9d);
        assertEquals("强结晶 CD 60 秒", 1200, TrembleCrystalSkill.COOLDOWN_TICKS);
        assertEquals("强结晶护甲 -15%", -0.15d, TrembleCrystalSkill.ARMOR_RATIO, 1.0E-9d);
        assertEquals("破甲 +15%", 0.15d, TrembleChargeSkill.ARMOR_BREAK_AMOUNT, 1.0E-9d);
        assertEquals("范围圈留存 0.3 秒 = 6 刻", 6, TrembleVfx.TREMOR_MARK_TICKS);
        assertEquals("范围圈边界 = 震颤判定半径（视觉与伤害逐字一致）",
                TrembleTremor.RADIUS, 5.0d, 1.0E-9d);
    }

    @Test
    public void rangeMarkGuardsNullsOffline() {
        // 离线（world 为 null / 半径非正）：必须静默返回，不画、不排任务、不抛
        TrembleVfx.tremorRangeMark(null, null, 5.0d);
        TrembleVfx.tremorRangeMark(null, new Location(null, 0d, 64d, 0d), 5.0d);
        TrembleVfx.tremorRangeMark(null, new Location(null, 0d, 64d, 0d), 0d);
    }
}
