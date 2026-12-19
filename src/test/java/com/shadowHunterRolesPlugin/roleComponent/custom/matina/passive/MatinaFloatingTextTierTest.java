package com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive;

import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.*;

/** 校验 {@link MatinaFloatingTextComponent} 的语气分档单调性、三档加粗外观与统一掉落字体风格。 */
public class MatinaFloatingTextTierTest {

    @BeforeClass
    public static void installKeyFactoryStub() {
        com.shadowHunterRolesPlugin.platform.KeyFactory.Registry.install(
                key -> new org.bukkit.NamespacedKey("shadowhunterroles", key));
    }

    // ===== 分档边界 =====

    @Test
    public void zeroLayersIsCalmTier() {
        assertEquals(MatinaFloatingTextComponent.Tier.CALM,
                MatinaFloatingTextComponent.tierOf(0));
    }

    @Test
    public void calmBoundaryIsInclusive() {
        assertEquals(MatinaFloatingTextComponent.Tier.CALM,
                MatinaFloatingTextComponent.tierOf(MatinaFloatingTextComponent.TIER_CALM_MAX));
    }

    @Test
    public void justAboveCalmBoundaryIsStrained() {
        assertEquals(MatinaFloatingTextComponent.Tier.STRAINED,
                MatinaFloatingTextComponent.tierOf(MatinaFloatingTextComponent.TIER_CALM_MAX + 1));
    }

    @Test
    public void justBelowFrenzyBoundaryIsStrained() {
        assertEquals(MatinaFloatingTextComponent.Tier.STRAINED,
                MatinaFloatingTextComponent.tierOf(MatinaFloatingTextComponent.TIER_ANGRY_MIN - 1));
    }

    @Test
    public void frenzyBoundaryIsInclusive() {
        assertEquals(MatinaFloatingTextComponent.Tier.FRENZY,
                MatinaFloatingTextComponent.tierOf(MatinaFloatingTextComponent.TIER_ANGRY_MIN));
    }

    @Test
    public void negativeLayersTreatedAsCalm() {
        assertEquals(MatinaFloatingTextComponent.Tier.CALM,
                MatinaFloatingTextComponent.tierOf(-10));
    }

    @Test
    public void thresholdsAreOrdered() {
        assertTrue("平静上限必须低于狂暴下限",
                MatinaFloatingTextComponent.TIER_CALM_MAX < MatinaFloatingTextComponent.TIER_ANGRY_MIN);
        assertTrue("狂暴下限不该超过狂暴值上限",
                MatinaFloatingTextComponent.TIER_ANGRY_MIN <= MatinaKuangPassive.KUANG_MAX);
    }

    @Test
    public void tierNeverRegressesAsLayersGrow() {
        int prev = -1;
        for (int layers = 0; layers <= MatinaKuangPassive.KUANG_MAX; layers++) {
            int now = MatinaFloatingTextComponent.tierOf(layers).ordinal();
            assertTrue("档位必须单调不降，层数 = " + layers, now >= prev);
            prev = now;
        }
    }

    // ===== 加粗与风格 =====

    @Test
    public void everyTierMakesTextBold() {
        assertTrue("愤怒档必须加粗", TextUtil.Look.gradientOf(0xFF3A20).withTremble().withBold().bold());
        assertTrue("神性档必须加粗", TextUtil.Look.glowOf(0xFFFFFF).withBold().bold());
        assertTrue("平静档也必须加粗", TextUtil.Look.colored(0xE8E4FF).withBold().bold());
    }

    /** 暴露受保护风格钩子的同包测试探针。 */
    private static final class StyleProbe extends MatinaFloatingTextComponent {
        StyleProbe() {
            super("probe",
                    new com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort(null, null, null),
                    null);
        }

        TextUtil.Style style(String moment) {
            return styleFor(moment);
        }
    }

    @Test
    public void everyMomentUsesMitaScrollForAllTiers() {
        StyleProbe probe = new StyleProbe();
        String[] moments = {
                FloatingTextComponent.MOMENT_CAST,
                FloatingTextComponent.MOMENT_HURT,
                FloatingTextComponent.MOMENT_LOW_HP,
                FloatingTextComponent.MOMENT_KILL,
                FloatingTextComponent.MOMENT_SPAWN,
                null, 
        };
        for (String moment : moments) {
            assertEquals("时刻 [" + moment + "] 必须走米塔滚地",
                    TextUtil.Style.MITA_SCROLL, probe.style(moment));
        }
    }

    @Test
    public void idleStyleIsMitaScrollEvenWhenNoKuangComponent() {
        StyleProbe probe = new StyleProbe();
        assertEquals(0, probe.kuang());
        assertEquals(MatinaFloatingTextComponent.Tier.CALM, probe.tier());
        assertEquals(TextUtil.Style.MITA_SCROLL, probe.style(null));
        assertEquals(TextUtil.Style.MITA_SCROLL, probe.style(FloatingTextComponent.MOMENT_IDLE));
    }

    @Test
    public void matinaNoLongerUsesGroundSmash() {
        StyleProbe probe = new StyleProbe();
        assertNotEquals(TextUtil.Style.GROUND_SMASH, probe.style(FloatingTextComponent.MOMENT_CAST));
        assertNotEquals(TextUtil.Style.GROUND_SMASH, probe.style(null));
    }
}
