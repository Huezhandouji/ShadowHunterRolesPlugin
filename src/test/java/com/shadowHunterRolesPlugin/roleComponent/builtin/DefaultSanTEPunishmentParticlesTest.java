package com.shadowHunterRolesPlugin.roleComponent.builtin;

import org.bukkit.util.Vector;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 校验默认特殊值归零惩罚的粒子触发间隔、菱形顶点与双菱形反向翻滚参数。 */
public class DefaultSanTEPunishmentParticlesTest {

    /** 菱形闪烁周期为 10 刻。 */
    @Test
    public void diamondFlickerCadenceIsHalfASecond() {
        assertEquals("闪烁周期必须正好 0.5 秒", 10, DefaultSanTEZeroPunishment.FX_PERIOD_TICKS);
        assertEquals("0.5 秒 = 20 / 2 刻", 20 / 2, DefaultSanTEZeroPunishment.FX_PERIOD_TICKS);
    }

    /** 两次图腾爆炸落在同半秒内的不同刻。 */
    @Test
    public void twoTotemBurstsHappenWithinTriggerMoment() {
        assertEquals("需求：触发时 2 次图腾爆炸", 2, DefaultSanTEZeroPunishment.TOTEM_BURST_COUNT);
        assertEquals("第二次爆炸延迟 8 刻 ≈ 0.4 秒", 8, DefaultSanTEZeroPunishment.SECOND_BURST_DELAY_TICKS);
        assertTrue("第二次必须在第一次之后", DefaultSanTEZeroPunishment.SECOND_BURST_DELAY_TICKS > 0);
        assertTrue("两次都在触发后的半秒内，观感上是连续两下",
                DefaultSanTEZeroPunishment.SECOND_BURST_DELAY_TICKS
                        < DefaultSanTEZeroPunishment.FX_PERIOD_TICKS);
    }

    /** 菱形四个顶点分别位于上、右、下、左且对顶点互为相反向量。 */
    @Test
    public void diamondHasFourCardinalVertices() {
        double radius = 2d;
        Vector up = DefaultSanTEZeroPunishment.diamondVertex(0, radius);
        Vector right = DefaultSanTEZeroPunishment.diamondVertex(1, radius);
        Vector down = DefaultSanTEZeroPunishment.diamondVertex(2, radius);
        Vector left = DefaultSanTEZeroPunishment.diamondVertex(3, radius);

        assertEquals("上 = +Y", radius, up.getY(), 1e-9);
        assertEquals("右 = +X", radius, right.getX(), 1e-9);
        assertEquals("下 = -Y", -radius, down.getY(), 1e-9);
        assertEquals("左 = -X", -radius, left.getX(), 1e-9);

        assertEquals("上下对顶点互为相反（X）", 0d, up.getX() + down.getX(), 1e-9);
        assertEquals("上下对顶点互为相反（Y）", 0d, up.getY() + down.getY(), 1e-9);
        assertEquals("左右对顶点互为相反（X）", 0d, right.getX() + left.getX(), 1e-9);
        assertEquals("左右对顶点互为相反（Y）", 0d, right.getY() + left.getY(), 1e-9);
    }

    /** 大小双菱形以相反方向恒定角速度翻滚。 */
    @Test
    public void largeAndSmallDiamondsRollInOppositeDirections() {
        assertTrue("大黑菱形正向翻滚", DefaultSanTEZeroPunishment.bigDiamondSpin(1) > 0);
        assertTrue("小灰菱形反向翻滚", DefaultSanTEZeroPunishment.smallDiamondSpin(1) < 0);

        double bigStep = DefaultSanTEZeroPunishment.bigDiamondSpin(1) - DefaultSanTEZeroPunishment.bigDiamondSpin(0);
        double smallStep = DefaultSanTEZeroPunishment.smallDiamondSpin(1) - DefaultSanTEZeroPunishment.smallDiamondSpin(0);
        assertTrue("大菱形角速度恒定且为正", bigStep > 0);
        assertTrue("小菱形角速度恒定且为负", smallStep < 0);

        for (int frame = 0; frame < 20; frame++) {
            assertTrue("大菱形第 " + frame + " 帧仍正向",
                    DefaultSanTEZeroPunishment.bigDiamondSpin(frame + 1) > DefaultSanTEZeroPunishment.bigDiamondSpin(frame));
            assertTrue("小菱形第 " + frame + " 帧仍反向",
                    DefaultSanTEZeroPunishment.smallDiamondSpin(frame + 1) < DefaultSanTEZeroPunishment.smallDiamondSpin(frame));
        }
    }
}
