package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 存储状态机（S3/S4）的离线穷举：
 * 未满回复、转好扣费 +1、资源不足停滞冻结、资源恢复继续、满则停、释放消费存量。
 */
public class ChargeStateTest {

    /** 虚假能量：记录扣除次数与余额。 */
    private static final class FakeEnergy implements ChargeState.EnergyPort {
        private int value;
        private int consumed;

        private FakeEnergy(int value) {
            this.value = value;
        }

        @Override
        public int current() {
            return value;
        }

        @Override
        public boolean tryConsume(int amount) {
            if (value < amount) {
                return false;
            }
            value -= amount;
            consumed += amount;
            return true;
        }
    }

    @Test
    public void startsFulledAndDoesNotTickWhenFull() {
        ChargeState state = new ChargeState(2, 3, 6, true);
        FakeEnergy energy = new FakeEnergy(100);
        assertEquals(2, state.charges());
        state.tick(energy.current(), energy);
        assertEquals("满仓不计时、不扣费", 2, state.charges());
        assertEquals(0, energy.consumed);
        assertEquals(0, state.refillRemaining());
    }

    @Test
    public void refillConsumesResourceAndAddsOneCharge() {
        ChargeState state = new ChargeState(2, 3, 6, false);
        FakeEnergy energy = new FakeEnergy(100);
        state.tick(energy.current(), energy);
        state.tick(energy.current(), energy);
        state.tick(energy.current(), energy);
        assertEquals("3 刻后应回 1 个", 1, state.charges());
        assertEquals(6, energy.consumed);
        assertEquals("下一个回复期从头算", 3, state.refillRemaining());
    }

    @Test
    public void insufficientResourceFreezesRemaining() {
        ChargeState state = new ChargeState(2, 5, 6, false);
        FakeEnergy energy = new FakeEnergy(100);
        state.tick(energy.current(), energy);
        state.tick(energy.current(), energy);
        int frozen = state.refillRemaining();
        energy.value = 0;
        for (int i = 0; i < 10; i++) {
            state.tick(energy.current(), energy);
        }
        assertTrue(state.stalled());
        assertEquals("停滞期间 CD 不得前进", frozen, state.refillRemaining());
        assertEquals("停滞期间不得扣费", 0, energy.consumed);
        assertEquals(0, state.charges());
    }

    @Test
    public void resumesFromFrozenRemainingAfterResourceReturns() {
        ChargeState state = new ChargeState(2, 5, 6, false);
        FakeEnergy energy = new FakeEnergy(0);
        state.tick(energy.current(), energy);
        int frozen = state.refillRemaining();
        assertTrue(state.stalled());
        energy.value = 100;
        state.tick(energy.current(), energy);
        assertFalse(state.stalled());
        assertEquals("恢复后从冻结值继续（不得重置整轮）", frozen - 1, state.refillRemaining());
    }

    @Test
    public void tryConsumeChargeOnlyWhenAvailable() {
        ChargeState state = new ChargeState(1, 5, 6, true);
        assertTrue(state.tryConsumeCharge());
        assertEquals(0, state.charges());
        assertFalse(state.tryConsumeCharge());
        assertFalse(state.hasCharge());
    }

    @Test
    public void consumingFromFullStartsFullRefillCycle() {
        ChargeState state = new ChargeState(2, 4, 6, true);
        assertTrue(state.tryConsumeCharge());
        assertEquals("用掉一个后从完整周期起算", 4, state.refillRemaining());
    }

    @Test
    public void stalledAtZeroIsRetriedNextTickWhenResourceArrives() {
        ChargeState state = new ChargeState(1, 1, 6, false);
        FakeEnergy energy = new FakeEnergy(0);
        state.tick(energy.current(), energy);
        assertTrue(state.stalled());
        energy.value = 6;
        state.tick(energy.current(), energy);
        assertFalse(state.stalled());
        assertEquals("到点扣费成功即 +1", 1, state.charges());
        assertEquals(6, energy.consumed);
    }
}
