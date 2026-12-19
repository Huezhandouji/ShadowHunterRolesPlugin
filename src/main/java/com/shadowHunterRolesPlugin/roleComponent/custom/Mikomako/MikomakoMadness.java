package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

/** 被动「须狂命」的 SanTE 档位阈值判定表，档位向下累计生效。 */
public final class MikomakoMadness {

    public static final int SANTE_MAX = 100;

    public static final int TIER_CD_BOOST = 90;

    public static final int TIER_SPEED = 90;

    public static final int TIER_ATTACK = 80;

    public static final int TIER_ENERGY = 70;

    public static final int TIER_RESIST = 60;

    public static final int TIER_BLOOD = 50;

    public static final int TIER_REACH = 40;

    public static final int TIER_CRIT = 30;

    public static final int TIER_DOUBLE_CHARGE = 20;

    public static final int TIER_CONTROL = 10;

    public static final int TIER_BURST = 0;

    private MikomakoMadness() {
    }

    public static boolean cdBoost(int san) {
        return san >= TIER_CD_BOOST;
    }

    public static boolean speed(int san) {
        return san <= TIER_SPEED;
    }

    public static boolean attackBonus(int san) {
        return san <= TIER_ATTACK;
    }

    public static boolean energyRegen(int san) {
        return san <= TIER_ENERGY;
    }

    public static boolean resistance(int san) {
        return san <= TIER_RESIST;
    }

    public static boolean bloodDrain(int san) {
        return san <= TIER_BLOOD;
    }

    public static int healBonus(int san) {
        return san <= TIER_BLOOD ? 2 : 0;
    }

    public static boolean circleReachBonus(int san) {
        return san <= TIER_REACH;
    }

    public static boolean pullChance(int san) {
        return san <= TIER_REACH;
    }

    public static boolean critChance(int san) {
        return san <= TIER_CRIT;
    }

    public static boolean doubleCharge(int san) {
        return san <= TIER_DOUBLE_CHARGE;
    }

    public static boolean controlEcho(int san) {
        return san <= TIER_CONTROL;
    }
}
