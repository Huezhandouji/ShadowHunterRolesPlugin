package com.shadowHunterRolesPlugin.registry;

import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 校验注册表中每个世界观角色都恰好装配了预期的语音组件。 */
public class RoleVoiceCoverageTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    private static RoleLoader loader() {
        return new RoleLoader(Logger.getLogger("RoleVoiceCoverageTest"));
    }

    private static final Set<String> ALL_VOICE_IDS = Set.of(
            "mikomako_floating_text",
            "red_floating_text",
            "heron_floating_text",
            "matina_floating_text",
            "lethe_floating_text",
            "albert_floating_text",
            "raven_floating_text",
            "resist_floating_text",
            "sayaka_floating_text",
            "role_voice_script"
    );

    private static final Map<String, String> EXPECTED = expectedVoices();

    private static Map<String, String> expectedVoices() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("mikomako", "mikomako_floating_text");
        map.put("red", "red_floating_text");
        map.put("heron", "heron_floating_text");
        map.put("sin_thorn", "role_voice_script");
        map.put("matina", "matina_floating_text");
        map.put("lethe", "lethe_floating_text");
        map.put("tek", "role_voice_script");
        map.put("hunter", "role_voice_script");
        map.put("albert", "albert_floating_text");
        map.put("lin", "role_voice_script");
        map.put("raven", "raven_floating_text");
        map.put("sayaka", "sayaka_floating_text");
        map.put("resist", "resist_floating_text");
        return Map.copyOf(map);
    }

    /** 每个世界观角色恰好挂载一个预期语音组件。 */
    @Test
    public void everyWorldRoleHasExactlyItsExpectedVoiceComponent() {
        int checked = 0;
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            String roleId = definition.id();
            Role role = definition.builder().get().build();
            role.verifyDependencies();
            Set<String> present = role.getComponents().keySet();
            long voiceCount = present.stream().filter(ALL_VOICE_IDS::contains).count();

            if ("self_update_example".equals(roleId)) {
                assertEquals("示例角色不参与语音覆盖（它是组件演示，不是世界观角色），实际 = " + present,
                        0L, voiceCount);
                continue;
            }

            String expected = EXPECTED.get(roleId);
            assertNotNull("注册表出现未登记语音期望的角色：" + roleId
                    + "（在本测试的 EXPECTED 表里补一行，否则「漏挂语音」会静默通过）", expected);
            assertEquals(roleId + " 的语音组件数量应为 1，实际 = " + present, 1L, voiceCount);
            assertTrue(roleId + " 缺语音组件 " + expected + "，实际 = " + present,
                    present.contains(expected));
            checked++;
        }
        assertEquals("注册表里的世界观角色数变了：期望表也要同步", EXPECTED.size(), checked);
    }

    /** 期望表中不包含已移除或改名的角色条目。 */
    @Test
    public void expectedVoiceTableHasNoStaleRole() {
        Set<String> registered = new java.util.HashSet<>();
        for (RoleLoader.Definition definition : loader().defaultDefinitions()) {
            registered.add(definition.id());
        }
        for (String roleId : EXPECTED.keySet()) {
            assertTrue("EXPECTED 里有注册表已不存在的角色：" + roleId, registered.contains(roleId));
        }
        assertFalse("注册表里不应只剩示例角色", registered.isEmpty());
    }
}
