package com.shadowHunterRolesPlugin.platform;

import com.shadowHunterRolesPlugin.core.Faction;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验 {@link FactionRelation} 的阵营敌对真值表与对称性。 */
public class FactionRelationTest {

    /** 有角色与无角色双向均判定为敌对。 */
    @Test
    public void aRolelessPlayerIsHostileToARoleHolder() {
        assertTrue("有角色者应把没角色者当敌人",
                FactionRelation.isHostileTo(Faction.SHADOW, Faction.UNKNOWN));
        assertTrue("没角色者也应把有角色者当敌人",
                FactionRelation.isHostileTo(Faction.UNKNOWN, Faction.SHADOW));
        assertTrue("两 UUID 口径：一方没角色 ⇒ 敌对",
                FactionRelation.isHostile(Faction.SHADOW, Faction.UNKNOWN));
        assertTrue("两 UUID 口径：反向同样敌对（对称）",
                FactionRelation.isHostile(Faction.UNKNOWN, Faction.SHADOW));
    }

    /** 双方均无角色时仍判定为敌对。 */
    @Test
    public void twoRolelessPlayersAreHostile() {
        assertTrue(FactionRelation.isHostile(Faction.UNKNOWN, Faction.UNKNOWN));
        assertTrue(FactionRelation.isHostileTo(Faction.UNKNOWN, Faction.UNKNOWN));
    }

    /** 不同阵营判定为敌对。 */
    @Test
    public void differentFactionsAreHostile() {
        assertTrue("SHADOW vs HUNTER 应敌对", FactionRelation.isHostile(Faction.SHADOW, Faction.HUNTER));
        assertTrue("HUNTER vs SHADOW 应敌对", FactionRelation.isHostile(Faction.HUNTER, Faction.SHADOW));
        assertTrue("自身相对口径同样敌对",
                FactionRelation.isHostileTo(Faction.SHADOW, Faction.HUNTER));
    }

    /** 同阵营判定为不敌对。 */
    @Test
    public void sameFactionIsNotHostile() {
        assertFalse(FactionRelation.isHostile(Faction.SHADOW, Faction.SHADOW));
        assertFalse(FactionRelation.isHostile(Faction.HUNTER, Faction.HUNTER));
        assertFalse(FactionRelation.isHostileTo(Faction.HUNTER, Faction.HUNTER));
    }

    // ===== 阵营归属与对称性 =====

    /** {@code UNKNOWN} 与 {@code null} 视为无阵营。 */
    @Test
    public void hasFactionTreatsUnknownAndNullAsFactionless() {
        assertTrue("SHADOW 是有阵营", FactionRelation.hasFaction(Faction.SHADOW));
        assertTrue("HUNTER 是有阵营", FactionRelation.hasFaction(Faction.HUNTER));
        assertFalse("UNKNOWN 就是「没有阵营」（含组件缺失那一档）", FactionRelation.hasFaction(Faction.UNKNOWN));
        assertFalse("null 视为没有阵营", FactionRelation.hasFaction(null));
    }

    /** {@code null} 阵营按无阵营处理并判定为敌对。 */
    @Test
    public void nullFactionIsTreatedAsFactionless() {
        assertTrue(FactionRelation.isHostile(null, Faction.SHADOW));
        assertTrue(FactionRelation.isHostile(Faction.SHADOW, null));
        assertTrue(FactionRelation.isHostileTo(Faction.SHADOW, null));
        assertTrue(FactionRelation.isHostileTo(null, null));
    }

    /** 两 UUID 敌对判定在全部阵营组合下满足对称性。 */
    @Test
    public void twoUuidVerdictIsSymmetricForEveryCombination() {
        Faction[] all = {Faction.SHADOW, Faction.HUNTER, Faction.UNKNOWN};
        for (Faction a : all) {
            for (Faction b : all) {
                assertEquals("对称性破了：" + a + " / " + b,
                        FactionRelation.isHostile(a, b), FactionRelation.isHostile(b, a));
            }
        }
    }

    /** 校验完整 3 乘 3 敌对真值表，仅同阵营返回 false。 */
    @Test
    public void fullTruthTableForTwoUuidVerdict() {
        boolean[][] expected = {
                {   false,  true,   true  },   
                {   true,   false,  true  },   
                {   true,   true,   true  },   
        };
        Faction[] order = {Faction.SHADOW, Faction.HUNTER, Faction.UNKNOWN};
        for (int i = 0; i < order.length; i++) {
            for (int j = 0; j < order.length; j++) {
                assertEquals("真值表不符：" + order[i] + " → " + order[j],
                        expected[i][j], FactionRelation.isHostile(order[i], order[j]));
                assertEquals("自身相对口径必须与两 UUID 口径同值：" + order[i] + " → " + order[j],
                        expected[i][j], FactionRelation.isHostileTo(order[i], order[j]));
            }
        }
    }
}
