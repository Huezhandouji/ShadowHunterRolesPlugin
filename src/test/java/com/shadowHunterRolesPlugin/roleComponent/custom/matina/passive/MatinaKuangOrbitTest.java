package com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive;

import org.junit.Test;

import static org.junit.Assert.*;

/** 校验 {@link MatinaKuangPassive} 环绕粒子数量与高度在 30 层封顶的纯函数边界。 */
public class MatinaKuangOrbitTest {

    private static final double EPS = 1e-9;

    // ===== 粒子数量封顶 =====

    @Test
    public void zeroLayersDrawsNothing() {
        assertEquals(0, MatinaKuangPassive.orbitParticleCount(0));
    }

    @Test
    public void negativeLayersDrawsNothing() {
        assertEquals(0, MatinaKuangPassive.orbitParticleCount(-5));
    }

    @Test
    public void oneLayerIsNotEnoughForAParticle() {
        assertEquals(0, MatinaKuangPassive.orbitParticleCount(1));
    }

    @Test
    public void everyTwoLayersAddsOneParticle() {
        for (int layers = 0; layers <= 30; layers++) {
            assertEquals("层数 " + layers + " 应画 " + (layers / 2) + " 颗",
                    layers / 2, MatinaKuangPassive.orbitParticleCount(layers));
        }
    }

    @Test
    public void fullLayerIsThirtyAndGivesFifteenParticles() {
        assertEquals(30, MatinaKuangPassive.orbitFullLayer());
        assertEquals(15, MatinaKuangPassive.orbitMaxParticles());
        assertEquals(15, MatinaKuangPassive.orbitParticleCount(30));
    }

    @Test
    public void particlesAreCappedAfterFullLayer() {
        /** 超过 30 层后环绕粒子数量保持在封顶值不再增长。 */
        int capped = MatinaKuangPassive.orbitMaxParticles();
        for (int layers = 30; layers <= MatinaKuangPassive.KUANG_MAX + 50; layers++) {
            assertEquals("层数 " + layers + " 必须封顶在 " + capped,
                    capped, MatinaKuangPassive.orbitParticleCount(layers));
        }
    }

    @Test
    public void particleCountIsMonotonicNonDecreasing() {
        int prev = 0;
        for (int layers = 0; layers <= MatinaKuangPassive.KUANG_MAX; layers++) {
            int now = MatinaKuangPassive.orbitParticleCount(layers);
            assertTrue("粒子数必须单调不减，层数 = " + layers, now >= prev);
            prev = now;
        }
    }

    // ===== 环绕高度封顶 =====

    @Test
    public void topHeightReachesTwoBlocksAtFullLayer() {
        assertEquals(2.0d, MatinaKuangPassive.orbitTopHeight(30), 1e-6);
    }

    @Test
    public void topHeightStopsGrowingAfterFullLayer() {
        double atFull = MatinaKuangPassive.orbitTopHeight(30);
        for (int layers = 31; layers <= MatinaKuangPassive.KUANG_MAX + 50; layers++) {
            assertEquals("层数 " + layers + " 高度不该再涨",
                    atFull, MatinaKuangPassive.orbitTopHeight(layers), EPS);
        }
    }

    @Test
    public void topHeightIsMonotonicNonDecreasing() {
        double prev = -1d;
        for (int layers = 0; layers <= MatinaKuangPassive.KUANG_MAX; layers++) {
            double now = MatinaKuangPassive.orbitTopHeight(layers);
            assertTrue("高度必须单调不减，层数 = " + layers, now >= prev - EPS);
            prev = now;
        }
    }

    @Test
    public void topHeightIsZeroWhenNoParticles() {
        assertEquals(0d, MatinaKuangPassive.orbitTopHeight(0), EPS);
        assertEquals(0d, MatinaKuangPassive.orbitTopHeight(1), EPS);
        assertEquals(0d, MatinaKuangPassive.orbitTopHeight(-3), EPS);
    }

    @Test
    public void singleParticleSitsAtTheOrigin() {
        assertEquals(1, MatinaKuangPassive.orbitParticleCount(2));
        assertEquals(0d, MatinaKuangPassive.orbitTopHeight(2), EPS);
    }

    @Test
    public void unstubbedFullLayerWouldOvershootBadly() {
        int uncapped = MatinaKuangPassive.KUANG_MAX / 2; 
        int cappedActual = MatinaKuangPassive.orbitParticleCount(MatinaKuangPassive.KUANG_MAX);
        assertTrue("封顶后必须显著少于不封顶", cappedActual < uncapped);
        assertEquals(15, cappedActual);
    }
}
