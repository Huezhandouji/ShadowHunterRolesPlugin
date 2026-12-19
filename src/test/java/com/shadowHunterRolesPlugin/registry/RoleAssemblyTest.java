package com.shadowHunterRolesPlugin.registry;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.builtin.DefaultSanTEZeroPunishment;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive.LinMartyrPassive;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 对 {@link RoleLoader} 中注册的全部角色执行离线装配与依赖校验，防止角色在运行期静默跳过。 */
public class RoleAssemblyTest {

    /** 离线测试前安装最小 {@code KeyFactory} 桩，避免加载含静态 {@code NamespacedKey} 的组件类时初始化失败。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    private static RoleLoader loader() {
        return new RoleLoader(Logger.getLogger("RoleAssemblyTest"));
    }

    /** 校验注册表内每个角色都能通过装配与依赖校验。 */
    @Test
    public void everyRegisteredRoleAssemblesAndVerifies() {
        List<String> failures = new ArrayList<>();
        List<String> ids = new ArrayList<>();

        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            String id = definition.id();
            ids.add(id);
            try {
                Role role = definition.builder().get().build();
                role.verifyDependencies();
                List<String> missing = role.missingRequiredDependencies();
                if (!missing.isEmpty()) {
                    failures.add(id + " ⇒ 缺必需依赖: " + missing);
                }
            } catch (Throwable failure) {
                failures.add(id + " ⇒ " + failure.getClass().getSimpleName() + ": " + failure.getMessage());
            }
        }

        assertTrue("有角色装配失败（后果 = 进游戏后选不到该角色，只在日志里留一条 SEVERE）:\n"
                + String.join("\n", failures), failures.isEmpty());
        assertTrue("角色定义表不该为空", !ids.isEmpty());
    }

    /** 校验「林」关闭默认特殊值惩罚并完整装配全部专属组件。 */
    @Test
    public void linDisablesDefaultPunishmentAndKeepsMartyr() {
        RoleLoader.Definition lin = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("lin".equals(definition.id())) {
                lin = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"lin\" 的角色", lin != null);
        Role role = lin.builder().get().build();
        role.verifyDependencies();
        java.util.Set<String> present = role.getComponents().keySet();
        assertFalse("林的默认特殊值惩罚必须关闭（punishmentEnabled=false），实际 = " + present,
                present.contains(DefaultSanTEZeroPunishment.ID));
        assertTrue("林自己的殉道惩罚必须仍在，实际 = " + present,
                present.contains(LinMartyrPassive.ID));
        assertTrue("林的殉道者遗装必须仍在，实际 = " + present,
                present.contains("lin_equipments_passive"));
        assertTrue("林的语音组件必须仍在，实际 = " + present,
                present.contains("role_voice_script"));
        int builtIns = builtInComponentCount();
        assertEquals("林 = 内建 " + builtIns + " − 默认惩罚 1 + 8 个角色组件；实际 = " + present,
                builtIns - 1 + 8, role.getComponents().size());
    }

    /** 校验「特克」已注册且六个专属组件齐全。 */
    @Test
    public void tekIsRegisteredWithFiveComponents() {
        RoleLoader.Definition tek = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("tek".equals(definition.id())) {
                tek = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"tek\" 的角色（漏了 ⇒ 进游戏选不到特克）",
                tek != null);

        Role role = tek.builder().get().build();
        role.verifyDependencies();

        assertTrue("特克缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("tekTridentMainWeapon", "tekXiaoSkill", "tekYueSkill",
                "tekTruthThrustSkill", "tekDestinyPassive", "role_voice_script")) {
            assertTrue("特克缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertEquals("特克应有 6 个角色组件（= 内建 " + builtIns + " + 6）；实际 = " + present,
                builtIns + 6, role.getComponents().size());
    }

    /** 校验「绯红渡鸦」已注册且全部专属组件齐全。 */
    @Test
    public void ravenIsRegisteredWithSevenComponents() {
        RoleLoader.Definition raven = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("raven".equals(definition.id())) {
                raven = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"raven\" 的角色（漏了 ⇒ 进游戏选不到渡鸦）",
                raven != null);

        Role role = raven.builder().get().build();
        role.verifyDependencies();

        assertTrue("渡鸦缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("raven_revolver_main_weapon", "raven_sky_strike_skill",
                "raven_death_eye_skill", "raven_somersault_skill",
                "raven_air_mobility_passive", "raven_equipments_passive",
                "raven_floating_text")) {
            assertTrue("渡鸦缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertEquals("渡鸦应有 7 个角色组件（= 内建 " + builtIns + " + 7）；实际 = " + present,
                builtIns + 7, role.getComponents().size());
    }

    /** 通过示例角色反推内建组件数量，避免内建增减导致断言误报。 */
    private static int builtInComponentCount() {
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("self_update_example".equals(definition.id())) {
                return definition.builder().get().build().getComponents().size() - 1;
            }
        }
        throw new AssertionError("注册表里必须有 self_update_example（框架示例角色）");
    }

    /** 校验「芹泽沙耶香」已注册且六个专属组件齐全。 */
    @Test
    public void sayakaIsRegisteredWithSixComponents() {
        RoleLoader.Definition sayaka = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("sayaka".equals(definition.id())) {
                sayaka = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"sayaka\" 的角色（漏了 ⇒ 进游戏选不到芹泽沙耶香）",
                sayaka != null);

        Role role = sayaka.builder().get().build();
        role.verifyDependencies();

        assertTrue("芹泽沙耶香缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("sayaka_gauntlet_passive", "sayaka_blade_main_weapon",
                "sayaka_grenade_skill", "sayaka_flash_slash_skill", "sayaka_blade_storm_skill",
                "sayaka_floating_text")) {
            assertTrue("芹泽沙耶香缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertEquals("芹泽沙耶香应有 6 个角色组件（= 内建 " + builtIns + " + 6）；实际 = " + present,
                builtIns + 6, role.getComponents().size());
    }

    /** 校验「抗争」已注册且全部专属组件齐全。 */
    @Test
    public void resistIsRegisteredWithSevenComponents() {
        RoleLoader.Definition resist = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("resist".equals(definition.id())) {
                resist = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"resist\" 的角色（漏了 ⇒ 进游戏选不到抗争）",
                resist != null);

        Role role = resist.builder().get().build();
        role.verifyDependencies();

        assertTrue("抗争缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("resist_struggle_passive", "resist_main_weapon",
                "resist_roar_skill", "resist_conquest_skill", "resist_rampage_skill",
                "resist_equipments_passive", "resist_floating_text")) {
            assertTrue("抗争缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertEquals("抗争应有 7 个角色组件（= 内建 " + builtIns + " + 7）；实际 = " + present,
                builtIns + 7, role.getComponents().size());
    }

    /** 校验「梅妻鹤子」已注册且全部专属组件齐全。 */
    @Test
    public void mikomakoIsRegisteredWithTenComponents() {
        RoleLoader.Definition mikomako = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("mikomako".equals(definition.id())) {
                mikomako = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"mikomako\" 的角色（漏了 ⇒ 进游戏选不到梅妻鹤子）",
                mikomako != null);

        Role role = mikomako.builder().get().build();
        role.verifyDependencies();

        assertTrue("梅妻鹤子缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("mikomako_charge", "mikomako_throw", "mikomako_san_drain",
                "mikomako_mainWeapon_juejue", "mikomako_skill_unconcern",
                "mikomako_skill_bloody_slash", "mikomako_skill_circle_slash",
                "mikomako_equippments_passive", "mikomako_madness_passive",
                "mikomako_floating_text")) {
            assertTrue("梅妻鹤子缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertFalse("鹤子的默认特殊值惩罚必须关闭（punishmentEnabled=false），实际 = " + present,
                present.contains(DefaultSanTEZeroPunishment.ID));
        assertEquals("梅妻鹤子应有 10 个角色组件（= 内建 " + builtIns
                        + " − 默认惩罚 1 + 10）；实际 = " + present,
                builtIns - 1 + 10, role.getComponents().size());
    }

    /** 校验「冷识」已注册且全部专属组件齐全。 */
    @Test
    public void letheIsRegisteredWithTenComponents() {
        RoleLoader.Definition lethe = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("lethe".equals(definition.id())) {
                lethe = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"lethe\" 的角色（漏了 ⇒ 进游戏选不到冷识）",
                lethe != null);

        Role role = lethe.builder().get().build();
        role.verifyDependencies();

        assertTrue("冷识缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("lethe_resonance_component", "lethe_evolution_passive",
                "lethe_quiver_component", "lethe_main_weapon", "lethe_forget_skill",
                "lethe_summon_skill", "lethe_reshape_skill", "lethe_shadows_passive",
                "lethe_equipments_passive", "lethe_floating_text")) {
            assertTrue("冷识缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertEquals("冷识应有 10 个角色组件（= 内建 " + builtIns + " + 10）；实际 = " + present,
                builtIns + 10, role.getComponents().size());
    }

    /** 校验「红」已注册且全部专属组件齐全。 */
    @Test
    public void redIsRegisteredWithEightComponents() {
        RoleLoader.Definition red = null;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            if ("red".equals(definition.id())) {
                red = definition;
                break;
            }
        }
        assertTrue("defaultDefinitions() 里必须有 id = \"red\" 的角色（漏了 ⇒ 进游戏选不到红）",
                red != null);

        Role role = red.builder().get().build();
        role.verifyDependencies();

        assertTrue("红缺必需依赖: " + role.missingRequiredDependencies(),
                role.missingRequiredDependencies().isEmpty());
        java.util.Set<String> present = role.getComponents().keySet();
        for (String id : List.of("red_bleed_passive", "red_evolution_passive",
                "red_sanctified_blade_main_weapon", "red_deeply_sorrow_skill",
                "red_evil_shock_skill", "red_solitary_arrogance_skill",
                "red_equipments_passive", "red_floating_text")) {
            assertTrue("红缺组件 " + id + "，实际 = " + present, present.contains(id));
        }
        int builtIns = builtInComponentCount();
        assertEquals("红应有 8 个角色组件（= 内建 " + builtIns + " + 8）；实际 = " + present,
                builtIns + 8, role.getComponents().size());
    }

    /** 校验注册表中不存在重复角色 id。 */
    @Test
    public void roleIdsAreUnique() {
        List<String> seen = new ArrayList<>();
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            assertTrue("角色 id 重复: " + definition.id(), !seen.contains(definition.id()));
            seen.add(definition.id());
        }
    }

    /** 校验角色 id 统一为小写字母、数字加下划线：外部插件与配置按原样匹配，区分大小写。 */
    @Test
    public void roleIdsAreLowerSnakeCase() {
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            assertTrue("角色 id 必须是小写字母、数字加下划线: " + definition.id(),
                    definition.id().matches("[a-z][a-z0-9]*(_[a-z0-9]+)*"));
        }
    }

    /** 校验定义表的 id 与构造器建出的角色 id 一致：两处各写一份，注册表以构造器的为准。 */
    @Test
    public void definitionIdMatchesTheBuiltRole() {
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            assertEquals("定义表的 id 与构造器的角色 id 不一致: " + definition.id(),
                    definition.id(), definition.builder().get().build().getId());
        }
    }
}
