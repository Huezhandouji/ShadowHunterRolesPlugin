package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** 校验「特克」二技能落岳 {@link TekYueSkill#phaseAfterCast} 两段式阶段迁移表、加速下落步长与抗性 II 等级。 */
public class TekYuePhaseTransitionTest {

    private static TekYueSkill.Phase after(TekYueSkill.Phase current) {
        return TekYueSkill.phaseAfterCast(current);
    }

    @Test
    public void 在地面释放_应当跃起() {
        assertEquals(TekYueSkill.Phase.RISING, after(TekYueSkill.Phase.IDLE));
    }

    @Test
    public void 跃起中再释放_应当转为加速下落() {
        assertEquals("跃起段中途再按 ⇒ 立刻转加速下落（不是重新跃起）",
                TekYueSkill.Phase.FALLING_FAST, after(TekYueSkill.Phase.RISING));
    }

    @Test
    public void 慢速下落中再释放_应当转为加速下落() {
        assertEquals("不加速下落途中再按 ⇒ 切加速",
                TekYueSkill.Phase.FALLING_FAST, after(TekYueSkill.Phase.FALLING_NORMAL));
    }

    @Test
    public void 已在加速下落时再释放_应当没有变化() {
        assertEquals("已经在加速档 ⇒ 再按无效（幂等），返回值必须等于入参",
                TekYueSkill.Phase.FALLING_FAST, after(TekYueSkill.Phase.FALLING_FAST));
    }

    @Test
    public void 全表穷举_只有地面会跃起() {
        int risingCount = 0;
        for (TekYueSkill.Phase current : TekYueSkill.Phase.values()) {
            TekYueSkill.Phase next = after(current);
            if (next == TekYueSkill.Phase.RISING) {
                risingCount++;
                assertEquals("只有 IDLE 能跃起", TekYueSkill.Phase.IDLE, current);
            } else {
                assertEquals("非地面态再释放一律转加速下落",
                        TekYueSkill.Phase.FALLING_FAST, next);
            }
        }
        assertEquals("四个阶段里恰好只有一个入口指向跃起", 1, risingCount);
    }

    @Test
    public void 迁移结果永远落在合法阶段上() {
        for (TekYueSkill.Phase current : TekYueSkill.Phase.values()) {
            TekYueSkill.Phase next = after(current);
            assertTrue("结果不得为 null", next != null);
            assertNotEquals("迁移不得产生 IDLE（冷却/收工才回 IDLE）",
                    TekYueSkill.Phase.IDLE, next);
        }
    }

    // ===== 加速档与抗性等级 =====

    @Test
    public void 加速档必须比原版自由落体更快() {
        double fast = TekYueSkill.fallFastPerTickForTest();
        assertTrue("加速档应当显著快于原版自由落体均速，实际 = " + fast, fast >= 2.0d);
    }

    @Test
    public void 抗性必须是二级() {
        assertEquals("抗性等级必须恰好是 II（增幅 1）", 1, TekYueSkill.resistanceAmplifierForTest());
    }
}
