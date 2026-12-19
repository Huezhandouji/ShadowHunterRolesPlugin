package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 校验「特克」主武器 {@link TekTridentMainWeapon#decideCharge} 蓄力状态机阈值、松手触发与防呆超时逻辑。 */
public class TekChargeDecisionTest {

    private static final int CHARGE_TICKS = TekTridentMainWeapon.chargeTicksForTest();
    private static final int GAP = TekTridentMainWeapon.releaseGapTicksForTest();
    private static final int MAX_TICKS = TekTridentMainWeapon.chargeMaxTicksForTest();
    private static final int REFRESH_AT = TekTridentMainWeapon.holdRefreshAtTicksForTest();

    private static TekTridentMainWeapon.ChargeDecision decide(int ticks, boolean armed, boolean released) {
        return TekTridentMainWeapon.decideCharge(ticks, armed, released);
    }

    // ===== 阈值健全性 =====

    @Test
    public void 阈值合理() {
        assertEquals("0.8 秒 = 16 刻", 16, CHARGE_TICKS);
        assertTrue("间隙阈值必须大于客户端重复派发周期(约 4 刻)，否则会误判松手", GAP > 4);
        assertEquals("防呆上限 = 蓄满 + 40 刻", CHARGE_TICKS + 40, MAX_TICKS);
    }

    @Test
    public void 刷新节拍必须小于十刻() {
        assertTrue("HOLD_REFRESH_AT_TICKS 必须 < 10（原版投掷门槛），实际 = " + REFRESH_AT,
                REFRESH_AT < 10);
        assertTrue("刷新节拍还得 > 0，否则每刻刷新没有意义", REFRESH_AT > 0);
    }

    // ===== 松手触发 =====

    @Test
    public void 未蓄满就松手_应作废() {
        assertEquals(TekTridentMainWeapon.ChargeDecision.ABORT,
                decide(6, false, true));
    }

    @Test
    public void 恰好蓄满后松手_应出手() {
        assertEquals(TekTridentMainWeapon.ChargeDecision.FIRE,
                decide(CHARGE_TICKS, true, true));
    }

    @Test
    public void 蓄满后仍按着_应等待而非出手() {
        assertEquals(TekTridentMainWeapon.ChargeDecision.CONTINUE,
                decide(CHARGE_TICKS, true, false));
    }

    @Test
    public void 蓄满但一直不松手_到上限强制出手() {
        assertEquals(TekTridentMainWeapon.ChargeDecision.FIRE,
                decide(MAX_TICKS, true, false));
    }

    @Test
    public void 未满且仍按着_应继续蓄力() {
        assertEquals(TekTridentMainWeapon.ChargeDecision.CONTINUE,
                decide(1, false, false));
        assertEquals(TekTridentMainWeapon.ChargeDecision.CONTINUE,
                decide(CHARGE_TICKS - 1, false, false));
    }

    @Test
    public void 上限之前一帧仍在等待() {
        assertEquals(TekTridentMainWeapon.ChargeDecision.CONTINUE,
                decide(MAX_TICKS - 1, true, false));
    }

    // ===== 收尾与防呆 =====

    @Test
    public void 每条路径都有出口() {
        assertTrue(decide(CHARGE_TICKS, true, true) == TekTridentMainWeapon.ChargeDecision.FIRE);
        assertTrue(decide(MAX_TICKS, true, false) == TekTridentMainWeapon.ChargeDecision.FIRE);
        assertTrue(decide(CHARGE_TICKS - 1, false, true) == TekTridentMainWeapon.ChargeDecision.ABORT);
    }

    @Test
    public void 作废与出手互斥且与是否蓄满一致() {
        for (int ticks = 0; ticks <= MAX_TICKS + 5; ticks++) {
            boolean armed = ticks >= CHARGE_TICKS;
            TekTridentMainWeapon.ChargeDecision d = decide(ticks, armed, true);
            if (armed) {
                assertTrue("ticks=" + ticks + " 蓄满松手应出手", d == TekTridentMainWeapon.ChargeDecision.FIRE);
            } else {
                assertTrue("ticks=" + ticks + " 未满松手应作废", d == TekTridentMainWeapon.ChargeDecision.ABORT);
            }
        }
    }
}
