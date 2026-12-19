package com.shadowHunterRolesPlugin.roleComponent.custom.voice;

import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** 校验剧本化语音台词 {@link VoiceScripts} 的六类时刻覆盖、字数上限、去重、阵营语气与世界观关键词约束。 */
public class VoiceScriptsTest {

    private static final int MIN_LINES_PER_ROLE = 14;

    private static final List<String> HUMAN_FRAGMENTS =
            List.of("灯", "名字", "疼", "记得", "想起", "眨眼", "叫");

    private static final List<String> ANTI_HERO_WORDS =
            List.of("账", "证", "枪", "真理", "册", "案", "血", "灯");

    private static final List<String> REQUIRED_MOMENTS = List.of(
            FloatingTextComponent.MOMENT_SPAWN,
            FloatingTextComponent.MOMENT_IDLE,
            FloatingTextComponent.MOMENT_HURT,
            FloatingTextComponent.MOMENT_LOW_HP,
            FloatingTextComponent.MOMENT_KILL,
            ScriptedVoiceComponent.MOMENT_DEATH);

    /** 四个剧本化语音角色 id 与 {@link VoiceScripts#SCRIPTED_ROLE_IDS} 一致。 */
    @Test
    public void scriptedRoleIdsAreTheFourMissingRoles() {
        assertEquals(List.of("lin", "tek", "hunter", "sin_thorn"), VoiceScripts.SCRIPTED_ROLE_IDS);
        for (String roleId : VoiceScripts.SCRIPTED_ROLE_IDS) {
            assertNotNull("缺少角色的台词表：" + roleId, VoiceScripts.scriptFor(roleId));
        }
    }

    /** 每个角色六类时刻齐全、台词非空不超长、无重复且总量达标。 */
    @Test
    public void everyScriptHasCompleteNonRepeatingMoments() {
        for (String roleId : VoiceScripts.SCRIPTED_ROLE_IDS) {
            ScriptedVoiceComponent.Script script = VoiceScripts.scriptFor(roleId);
            Map<String, List<String>> lines = script.lines();
            for (String moment : REQUIRED_MOMENTS) {
                List<String> candidates = lines.get(moment);
                assertNotNull(roleId + " 缺时刻 " + moment, candidates);
                assertFalse(roleId + " 的时刻 " + moment + " 没有台词", candidates.isEmpty());
                for (String line : candidates) {
                    assertNotNull(roleId + " / " + moment + " 有空台词", line);
                    String trimmed = line.trim();
                    assertFalse(roleId + " / " + moment + " 有空白台词", trimmed.isEmpty());
                    assertTrue(roleId + " / " + moment + " 台词超长（悬浮文本上限 "
                                    + TextUtil.MAX_CHARS + "）：" + trimmed,
                            trimmed.length() <= TextUtil.MAX_CHARS);
                }
            }

            Set<String> seen = new HashSet<>();
            int total = 0;
            for (List<String> candidates : lines.values()) {
                for (String line : candidates) {
                    total++;
                    assertTrue(roleId + " 台词重复：" + line, seen.add(line.trim()));
                }
            }
            assertTrue(roleId + " 台词量不足（" + total + " < " + MIN_LINES_PER_ROLE + "）",
                    total >= MIN_LINES_PER_ROLE);
        }
    }

    /** 影都角色台词包含人性残片关键词，猎影人角色台词包含反英雄关键词。 */
    @Test
    public void factionToneIsVisibleInTheLines() {
        assertFactionTone("hunter", true, HUMAN_FRAGMENTS);
        assertFactionTone("sin_thorn", true, HUMAN_FRAGMENTS);
        assertFactionTone("lin", false, ANTI_HERO_WORDS);
        assertFactionTone("tek", false, ANTI_HERO_WORDS);
    }

    private static void assertFactionTone(String roleId, boolean shadowTone, List<String> requiredWords) {
        ScriptedVoiceComponent.Script script = VoiceScripts.scriptFor(roleId);
        assertEquals(roleId + " 的阵营语气开关不对", shadowTone, script.shadowTone());
        List<String> all = new ArrayList<>();
        for (List<String> candidates : script.lines().values()) {
            all.addAll(candidates);
        }
        boolean hit = all.stream().anyMatch(line -> requiredWords.stream().anyMatch(line::contains));
        assertTrue(roleId + " 的台词里缺少阵营关键词 " + requiredWords + "，实际 = " + all, hit);
    }
}
