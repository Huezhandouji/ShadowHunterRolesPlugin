package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 校验「冷识」的 10 个组件 id、五档进化查询面、15 个语音时刻与共鸣组件空态契约。 */
public class LetheRoleContractTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    private static ComponentServicesPort inertServices() {
        return new ComponentServicesPort(null, null, null);
    }

    /** 10 个组件 id 与装配契约逐字一致。 */
    @Test
    public void componentIdsMatchContract() {
        assertEquals("lethe_resonance_component", LetheResonanceComponent.ID);
        assertEquals("lethe_evolution_passive", LetheEvolutionPassive.ID);
        assertEquals("lethe_quiver_component", LetheQuiverComponent.ID);
        assertEquals("lethe_main_weapon", LetheMainWeapon.ID);
        assertEquals("lethe_forget_skill", LetheForgetSkill.ID);
        assertEquals("lethe_summon_skill", LetheSummonSkill.ID);
        assertEquals("lethe_reshape_skill", LetheReshapeSkill.ID);
        assertEquals("lethe_shadows_passive", LetheShadowsPassive.ID);
        assertEquals("lethe_equipments_passive", LetheEquipmentsPassive.ID);
        assertEquals("lethe_floating_text", LetheFloatingTextComponent.ID);
    }

    /** 进化 1 到 5 级按等级翻转对应查询标志与常量。 */
    @Test
    public void evolutionTiersFlipAtExpectedLevels() {
        LetheEvolutionPassive evolution =
                new LetheEvolutionPassive("t_evo", inertServices(), new LetheEvolutionPassive.Specification());

        assertEquals("初始等级", 0, evolution.getCurrentEvolutionLevel());
        assertFalse("0 级无上限加成", evolution.hasSanteMaxBonus());
        assertFalse("0 级无圈上限提升", evolution.hasExtendedResonance());
        assertFalse("0 级无「无憾」", evolution.hasFateRecall());
        assertFalse("0 级无「救赎」", evolution.hasReducedReshapeCooldown());
        assertFalse("0 级无「新生」", evolution.hasNewLifeDrain());

        for (int level = 1; level <= LetheEvolutionPassive.MAX_EVOLUTION_LEVEL; level++) {
            assertEquals("升到第 " + level + " 档", level, evolution.increaseEvolutionLevel());
            assertNotNull("第 " + level + " 档必须有文案", LetheEvolutionPassive.tierTextOf(level));
            assertNotNull("第 " + level + " 档必须有升级消息", LetheEvolutionPassive.evolutionMessage(level));
        }

        assertTrue("1 级：特殊值上限 +50", evolution.hasSanteMaxBonus());
        assertEquals("上限增量固定 50", 50, evolution.santeMaxBonus());
        assertTrue("2 级：圈触发上限 8", evolution.hasExtendedResonance());
        assertEquals("提升后的圈上限固定 8", 8, evolution.extendedResonanceCap());
        assertTrue("3 级：无憾", evolution.hasFateRecall());
        assertTrue("4 级：救赎", evolution.hasReducedReshapeCooldown());
        assertTrue("5 级：新生", evolution.hasNewLifeDrain());

        assertNull("0 档没有文案", LetheEvolutionPassive.tierTextOf(0));
        assertNull("越界档位没有文案", LetheEvolutionPassive.tierTextOf(LetheEvolutionPassive.MAX_EVOLUTION_LEVEL + 1));
        assertNull("越界档位没有升级消息", LetheEvolutionPassive.evolutionMessage(0));
    }

    /** 15 个语音时刻齐全互异且均配有非空台词。 */
    @Test
    public void voiceMomentsCoverContractAndEveryMomentHasLines() {
        assertEquals("契约 §3.3 冻结 15 个时刻", 15, LetheFloatingTextComponent.ALL_MOMENTS.size());
        assertEquals("时刻不得重复", 15, new HashSet<>(LetheFloatingTextComponent.ALL_MOMENTS).size());

        List<String> lines = LetheFloatingTextComponent.allLines();
        assertFalse("台词库不能为空", lines.isEmpty());
        for (String line : lines) {
            assertFalse("台词不得为空白", line == null || line.isBlank());
        }
    }

    /** 共鸣组件初始为空态，纯字段写口可安全调用。 */
    @Test
    public void resonanceStartsCleanAndWritePortsAreSafeWhenEmpty() {
        LetheResonanceComponent resonance = new LetheResonanceComponent(
                "t_ring", inertServices(), new LetheResonanceComponent.Specification());

        assertEquals("初始无标记", 0, resonance.markedArrowCount());
        assertEquals("初始无共鸣圈", 0, resonance.activeRingCount());
        assertTrue("初始无标记点", resonance.markedArrowPoints().isEmpty());
        assertFalse("初始无抬升箭", resonance.hasLiftedArrows());
        assertFalse("初始不在召回", resonance.isRecalling());

        resonance.setRingTriggerCap(8);
        resonance.setRingIntervalTicks(20);
        resonance.suspendRingDamage(true);
        resonance.suspendRingDamage(false);
        resonance.clearAll();
        assertEquals("清理后仍无标记", 0, resonance.markedArrowCount());
        assertEquals("清理后仍无共鸣圈", 0, resonance.activeRingCount());
    }
}
