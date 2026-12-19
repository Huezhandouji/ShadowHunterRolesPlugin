package com.shadowHunterRolesPlugin.core.util;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/** 校验 {@link TextUtil.Anim} 落地砸字动画的自由落体、压扁回弹、地面查找与总时长纯函数。 */
public class TextAnimGroundSmashTest {

    private static final double EPS = 1e-9;

    // ===== 风格表项 =====

    @Test
    public void groundSmashIsDeclaredAndHasExpectedKinds() {
        TextUtil.Style style = TextUtil.Style.GROUND_SMASH;
        assertEquals(TextUtil.Style.InKind.GROUND_DROP, style.in());
        assertEquals(TextUtil.Style.OutKind.SHRINK_AWAY, style.out());
    }

    @Test
    public void groundSmashIsNotInTheDatapackNumberedTable() {
        assertEquals(36, TextUtil.Style.numberedCount());
        for (int n = 0; n < 36; n++) {
            assertNotEquals("style " + n + " 不该是原创的 GROUND_SMASH",
                    TextUtil.Style.GROUND_SMASH, TextUtil.Style.byDatapackNumber(n));
        }
    }

    // ===== 自由落体 =====

    @Test
    public void fallProgressStartsAtZeroEndsAtOne() {
        assertEquals(0d, TextUtil.Anim.fallProgress(0, 12), EPS);
        assertEquals(1d, TextUtil.Anim.fallProgress(12, 12), EPS);
    }

    @Test
    public void fallProgressAcceleratesNotLinear() {
        double mid = TextUtil.Anim.fallProgress(6, 12);
        assertTrue("中点应显著小于 0.5（重力加速），实际 = " + mid, mid < 0.5d);
        assertEquals(0.25d, mid, 1e-9); 
    }

    @Test
    public void fallProgressClampsAndHandlesBadFrames() {
        assertEquals(0d, TextUtil.Anim.fallProgress(-5, 12), EPS);   
        assertEquals(1d, TextUtil.Anim.fallProgress(99, 12), EPS);   
        assertEquals(1d, TextUtil.Anim.fallProgress(3, 0), EPS);     
        assertEquals(1d, TextUtil.Anim.fallProgress(3, -1), EPS);
    }

    @Test
    public void fallFramesScalesWithHeightButIsCapped() {
        assertEquals(4, TextUtil.Anim.fallFramesFor(0d));       
        assertEquals(6, TextUtil.Anim.fallFramesFor(6d));       
        int capped = TextUtil.Anim.fallFramesFor(TextUtil.Anim.MAX_FALL_HEIGHT);
        assertEquals(capped, TextUtil.Anim.fallFramesFor(1000d));
        assertEquals(capped, TextUtil.Anim.fallFramesFor(Double.MAX_VALUE));
    }

    // ===== 落地压扁与回弹 =====

    @Test
    public void impactScaleYIsSquashedAtQuarterAndBouncesAfter() {
        int frames = TextUtil.Anim.IMPACT_FRAMES;
        assertEquals(1d, TextUtil.Anim.impactScaleY(0, frames), EPS); 

        double squashed = TextUtil.Anim.impactScaleY(Math.round(frames * 0.25f), frames);
        assertEquals("四分之一处应压到谷底", TextUtil.Anim.IMPACT_SQUASH_Y, squashed, 1e-6);

        double peak = 0d;
        for (int f = 0; f <= frames; f++) {
            peak = Math.max(peak, TextUtil.Anim.impactScaleY(f, frames));
        }
        assertTrue("整段必须出现 > 1 的回弹过冲，实际峰值 = " + peak, peak > 1.1d);
        assertTrue("回弹不该超过名义上限 " + TextUtil.Anim.IMPACT_BOUNCE_Y,
                peak <= TextUtil.Anim.IMPACT_BOUNCE_Y + 1e-9);

        assertEquals(1d, TextUtil.Anim.impactScaleY(frames, frames), EPS); 
    }

    @Test
    public void impactScaleXZIsInverseOfY() {
        int frames = TextUtil.Anim.IMPACT_FRAMES;
        double xzSquash = TextUtil.Anim.impactScaleXZ(Math.round(frames * 0.25f), frames);
        assertEquals("压扁谷底时 X/Z 应外扩到名义值", TextUtil.Anim.IMPACT_SQUASH_XZ, xzSquash, 1e-6);
        assertTrue("X/Z 必须外扩（>1），实际 = " + xzSquash, xzSquash > 1d);

        double minXz = Double.MAX_VALUE;
        for (int f = 0; f <= frames; f++) {
            minXz = Math.min(minXz, TextUtil.Anim.impactScaleXZ(f, frames));
        }
        assertTrue("回弹段 X/Z 应低于 1（与 Y 反向），实际最低 = " + minXz, minXz < 1d);

        assertEquals(1d, TextUtil.Anim.impactScaleXZ(0, frames), EPS);
        assertEquals(1d, TextUtil.Anim.impactScaleXZ(frames, frames), EPS);
    }

    @Test
    public void impactScaleNeverGoesNonPositive() {
        int frames = TextUtil.Anim.IMPACT_FRAMES;
        for (int f = 0; f <= frames; f++) {
            assertTrue("Y 缩放必须 > 0（0 会被客户端判为不可见）",
                    TextUtil.Anim.impactScaleY(f, frames) > 0d);
            assertTrue("XZ 缩放必须 > 0",
                    TextUtil.Anim.impactScaleXZ(f, frames) > 0d);
        }
    }

    @Test
    public void impactHandlesZeroFrames() {
        assertEquals(1d, TextUtil.Anim.impactScaleY(3, 0), EPS);
        assertEquals(1d, TextUtil.Anim.impactScaleXZ(3, -1), EPS);
    }

    // ===== 呼吸滞留 =====

    @Test
    public void breatheStartsAtFullAndNeverExceedsOne() {
        assertEquals(1d, TextUtil.Anim.breatheScale(0), EPS);
        for (int f = 0; f < TextUtil.Anim.BREATHE_PERIOD_TICKS * 3; f++) {
            double s = TextUtil.Anim.breatheScale(f);
            assertTrue("呼吸缩放必须 > 0 且 <= 1，f=" + f + " s=" + s, s > 0d && s <= 1d + EPS);
        }
    }

    @Test
    public void breatheTroughsAtHalfPeriod() {
        double trough = TextUtil.Anim.breatheScale(TextUtil.Anim.BREATHE_PERIOD_TICKS / 2);
        assertEquals(1d - TextUtil.Anim.BREATHE_AMPLITUDE, trough, 1e-6);
    }

    @Test
    public void breatheIsPeriodic() {
        int period = TextUtil.Anim.BREATHE_PERIOD_TICKS;
        assertEquals(TextUtil.Anim.breatheScale(0), TextUtil.Anim.breatheScale(period), 1e-6);
        assertEquals(TextUtil.Anim.breatheScale(7), TextUtil.Anim.breatheScale(7 + period), 1e-6);
    }

    // ===== 缩小消失 =====

    @Test
    public void shrinkGoesFromOneToZeroMonotonically() {
        int frames = TextUtil.Anim.SHRINK_OUT_FRAMES;
        assertEquals(1d, TextUtil.Anim.shrinkProgress(0, frames), EPS);
        assertEquals(0d, TextUtil.Anim.shrinkProgress(frames, frames), EPS);

        double prev = Double.MAX_VALUE;
        for (int f = 0; f <= frames; f++) {
            double v = TextUtil.Anim.shrinkProgress(f, frames);
            assertTrue("必须单调不增，f=" + f, v <= prev + EPS);
            prev = v;
        }
    }

    @Test
    public void shrinkIsSlowerThanFadeOut() {
        assertTrue("缩小帧数应 > 淡出帧数",
                TextUtil.Anim.SHRINK_OUT_FRAMES > TextUtil.Anim.OUT_FRAMES);
    }

    @Test
    public void shrinkHandlesZeroFrames() {
        assertEquals(0d, TextUtil.Anim.shrinkProgress(3, 0), EPS);
    }

    // ===== 地面查找 =====

    @Test
    public void groundLevelFindsFirstSolidBelow() {
        int ground = TextUtil.Anim.groundLevelY(70, -64, 70, y -> y == 60);
        assertEquals(60, ground);
    }

    @Test
    public void groundLevelStartsFromNextBlockDown() {
        AtomicInteger probes = new AtomicInteger();
        int ground = TextUtil.Anim.groundLevelY(70, -64, 70, y -> {
            probes.incrementAndGet();
            return y == 70; 
        });
        assertEquals("起点那格必须被跳过 ⇒ 回退到 fallback", 70, ground);
        assertTrue("不该探测起点本身之外的判断次数异常", probes.get() > 0);
    }

    @Test
    public void groundLevelFallsBackWhenNothingSolid() {
        assertEquals(42, TextUtil.Anim.groundLevelY(70, -64, 42, y -> false));
    }

    @Test
    public void groundLevelHandlesDegenerateInputs() {
        assertEquals(7, TextUtil.Anim.groundLevelY(0, 10, 7, y -> true));   
        assertEquals(7, TextUtil.Anim.groundLevelY(10, 10, 7, y -> true));  
        assertEquals(7, TextUtil.Anim.groundLevelY(70, -64, 7, null));      
    }

    @Test
    public void groundLevelRespectsMinHeightFloor() {
        assertEquals(5, TextUtil.Anim.groundLevelY(10, -64, 5, y -> y == -70));
    }

    // ===== 非零落点回归 =====

    @Test
    public void yAtCanDescendBelowZeroToAGroundRest() {
        double drop = 8.5d;
        double rest = -1.5d;
        assertEquals(drop, TextUtil.Anim.yAt(drop, rest, 0, 12), EPS);   
        assertEquals(rest, TextUtil.Anim.yAt(drop, rest, 12, 12), EPS); 
        double mid = TextUtil.Anim.yAt(drop, rest, 6, 12);
        assertTrue("中点应落在 (rest, drop) 之间，实际 = " + mid, mid < drop && mid > rest);
    }

    @Test
    public void fallDistanceAccountsForGroundRest() {
        double drop = 7d;
        double rest = -2d;
        int correct = TextUtil.Anim.fallFramesFor(drop - rest); 
        int wrong = TextUtil.Anim.fallFramesFor(drop);          
        assertTrue("把落点算进去后帧数应更多（掉得更从容）", correct > wrong);
    }

    @Test
    public void fallFramesForNeverGoesBelowFloor() {
        assertEquals(4, TextUtil.Anim.fallFramesFor(0d));
        assertEquals(4, TextUtil.Anim.fallFramesFor(-5d));
    }

    @Test
    public void groundLevelYRestSitsOneAboveTheFloor() {
        java.util.function.IntPredicate floorAt63 = y -> y == 63;
        int floorY = TextUtil.Anim.groundLevelY(100, -64, 100, floorAt63);
        assertEquals(63, floorY);
        assertEquals(64, floorY + 1); 
    }

    @Test
    public void groundLevelYFallsBackWhenNoFloor() {
        java.util.function.IntPredicate nothing = y -> false;
        assertEquals(100, TextUtil.Anim.groundLevelY(100, -64, 100, nothing));
    }

    // ===== 纵坐标插值 =====

    @Test
    public void yAtInterpolatesBetweenStartAndGround() {
        assertEquals(10d, TextUtil.Anim.yAt(10d, 0d, 0, 12), EPS);    
        assertEquals(0d, TextUtil.Anim.yAt(10d, 0d, 12, 12), EPS);    
        double mid = TextUtil.Anim.yAt(10d, 0d, 6, 12);
        assertTrue("加速下落中点应在 5.0 之上，实际 = " + mid, mid > 5d);
    }

    // ===== 总时长与确定性 =====

    @Test
    public void totalTicksOfGroundSmashIsTallerThanPlainDrop() {
        int smash = TextUtil.Anim.totalTicksOf(TextUtil.Style.GROUND_SMASH, 4, 100, 55, 6d);
        int plain = TextUtil.Anim.totalTicksOf(TextUtil.Style.DROP_DOWN_IN, 4, 100, 55, 6d);
        assertTrue("落地砸字含下落+冲击+滞留+缩小，应比普通下落长", smash > plain);
    }

    @Test
    public void totalTicksOfGroundSmashGrowsWithFallHeightThenPlateaus() {
        int low = TextUtil.Anim.totalTicksOf(TextUtil.Style.GROUND_SMASH, 4, 100, 55, 3d);
        int high = TextUtil.Anim.totalTicksOf(TextUtil.Style.GROUND_SMASH, 4, 100, 55, 12d);
        assertTrue("越高掉得越久", high > low);

        int capped = TextUtil.Anim.totalTicksOf(TextUtil.Style.GROUND_SMASH, 4, 100, 55,
                TextUtil.Anim.MAX_FALL_HEIGHT);
        int over = TextUtil.Anim.totalTicksOf(TextUtil.Style.GROUND_SMASH, 4, 100, 55, 9999d);
        assertEquals(capped, over);
    }

    @Test
    public void totalTicksOfNullStyleFallsBackSafely() {
        int t = TextUtil.Anim.totalTicksOf(null, 3, 100, 55, 6d);
        assertTrue(t > 0);
    }

    // ===== 纯函数确定性 =====

    @Test
    public void pureFunctionsAreDeterministic() {
        for (int f = 0; f < 20; f++) {
            assertEquals(TextUtil.Anim.fallProgress(f, 12), TextUtil.Anim.fallProgress(f, 12), 0d);
            assertEquals(TextUtil.Anim.impactScaleY(f, 8), TextUtil.Anim.impactScaleY(f, 8), 0d);
            assertEquals(TextUtil.Anim.breatheScale(f), TextUtil.Anim.breatheScale(f), 0d);
            assertEquals(TextUtil.Anim.shrinkProgress(f, 22), TextUtil.Anim.shrinkProgress(f, 22), 0d);
        }
    }
}
