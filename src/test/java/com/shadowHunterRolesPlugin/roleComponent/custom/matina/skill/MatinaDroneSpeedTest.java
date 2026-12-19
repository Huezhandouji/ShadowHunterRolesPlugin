package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** 校验「马提娜」红石无人机派出巡航与辅助跟随两档飞行速度常量及比例关系。 */
public class MatinaDroneSpeedTest {

    private static final double EPS = 1.0E-9d;

    /** 派出巡航速度为每秒 8 格。 */
    @Test
    public void dispatchSpeedIsDoubleTheBaseline() {
        assertEquals("派出速度必须为 8 格/秒（原 4 × 2）",
                8.0d, MatinaRedstoneDroneSkill.SPEED_DISPATCH, EPS);
    }

    /** 附近有人、召回与紧密跟随速度为每秒 16 格。 */
    @Test
    public void assistSpeedIsDoubleTheBaseline() {
        assertEquals("辅助 / 召回速度必须为 16 格/秒（原 8 × 2）",
                16.0d, MatinaRedstoneDroneSkill.SPEED_ASSIST, EPS);
    }

    /** 辅助速度保持为派出速度的两倍。 */
    @Test
    public void assistStaysTwiceTheDispatchSpeed() {
        assertEquals("辅助速度必须永远是派出速度的 2 倍",
                2.0d, MatinaRedstoneDroneSkill.SPEED_ASSIST / MatinaRedstoneDroneSkill.SPEED_DISPATCH, EPS);
    }
}
