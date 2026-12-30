package com.shadowHunterRolesPlugin.roleComponent.custom.lin;

import com.shadowHunterRolesPlugin.roleComponent.custom.lin.mainWeapon.LinIronBloodMainWeapon;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * 「林 · 主武器」三重打击层数 UI 的**纯函数**测试（2026-11-10 需求）。
 *
 * <p>耐久条充当"层数量表"：层数越高，剩余耐久越多；0 层 = 近空条但不会真的碎，
 * 3 层 = 满条（留 1 点已损让原版把条画出来）。
 */
public class LinMainWeaponGaugeTest {

    @Test
    public void zeroStacksIsNearlyEmptyButNotBroken() {
        int empty = LinIronBloodMainWeapon.durabilityDamageForStacks(0);
        int full = LinIronBloodMainWeapon.durabilityDamageForStacks(3);
        assertTrue("0 层不能是 0 已损（会画成满条）", empty > 0);
        assertTrue("0 层与满条应差出两层以上的刻度", empty - full >= 250);
    }

    @Test
    public void stacksRaiseRemainingDurabilityMonotonically() {
        int three = LinIronBloodMainWeapon.durabilityDamageForStacks(3);
        int two = LinIronBloodMainWeapon.durabilityDamageForStacks(2);
        int one = LinIronBloodMainWeapon.durabilityDamageForStacks(1);
        int zero = LinIronBloodMainWeapon.durabilityDamageForStacks(0);
        assertTrue("层数越低，已损耐久应越高（剩余越少）", two > three);
        assertTrue("层数越低，已损耐久应越高（剩余越少）", one > two);
        assertTrue("层数越低，已损耐久应越高（剩余越少）", zero > one);
    }

    @Test
    public void clampsOutsideValidRange() {
        assertEquals("负层数按 0 层算", LinIronBloodMainWeapon.durabilityDamageForStacks(0),
                LinIronBloodMainWeapon.durabilityDamageForStacks(-5));
        assertEquals("超过 3 层按 3 层算", LinIronBloodMainWeapon.durabilityDamageForStacks(3),
                LinIronBloodMainWeapon.durabilityDamageForStacks(99));
    }
}
