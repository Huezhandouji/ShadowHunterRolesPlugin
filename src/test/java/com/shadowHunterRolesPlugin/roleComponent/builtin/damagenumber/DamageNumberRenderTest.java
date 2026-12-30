package com.shadowHunterRolesPlugin.roleComponent.builtin.damagenumber;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「伤害数字」时间线的离线闸门（纯函数 {@link DamageNumberRender#frameAt(int, int)}）。
 *
 * <h2>为什么值得钉</h2>
 * 用户对观感的原话是"太慢、太不明显、消失也不好"。这三件事在代码里分别对应
 * **弹出刻数**、**过冲倍数**、**消失曲线** —— 全是数字，改错不报错、只是"看起来不对劲"。
 * 因此这里把口径写成断言：0.1 秒弹出、0.75 秒收尾、消失期透明度单调归零。
 *
 * <p>断言里**硬编码刻数**（而不是引用 {@code IN_TICKS} 等常量）：常量一旦被改慢，闸门必须红。
 */
public class DamageNumberRenderTest {

    /** 伤害数字的停留刻数（与 {@code DamageNumberComponent#DAMAGE_HOLD_TICKS} 同值）。 */
    private static final int HOLD = 6;

    @Test
    public void 生成瞬间全透明_不会先闪一格全尺寸() {
        DamageNumberRender.Frame birth = DamageNumberRender.frameAt(0, HOLD);
        assertEquals("起始缩到一半", 0.50f, birth.scale(), 1e-6);
        assertEquals("全透明（否则会凭空出现再弹一下）", 0, birth.opacity());
        assertTrue(birth.alive());
    }

    @Test
    public void 弹出_一刻到位且只需两刻插值() {
        DamageNumberRender.Frame pop = DamageNumberRender.frameAt(1, HOLD);
        assertEquals("过冲倍数", 1.18f, pop.scale(), 1e-6);
        assertTrue("必须过冲（> 1）才叫蹦出来", pop.scale() > 1f);
        assertEquals("满透明度", 255, pop.opacity());
        assertEquals("插值刻数（0.1 秒内到位；超过 2 就是太慢）", 2, pop.interpTicks());
        assertTrue(pop.alive());
    }

    @Test
    public void 回弹_四刻落回一倍() {
        assertEquals("第 4 刻必须给出 1.0 的目标", 1f,
                DamageNumberRender.frameAt(4, HOLD).scale(), 1e-6);
    }

    @Test
    public void 停留期不改状态_不逐刻重发数据包() {
        for (int age = 5; age <= 11; age++) {
            DamageNumberRender.Frame frame = DamageNumberRender.frameAt(age, HOLD);
            assertEquals("age=" + age + " 不该改缩放", 0f, frame.scale(), 1e-6);
            assertEquals("age=" + age + " 必须保持满透明度", 255, frame.opacity());
            assertTrue("age=" + age + " 必须还活着", frame.alive());
        }
    }

    @Test
    public void 总时长_十五刻结束() {
        assertTrue("第 14 刻还在（最后一步淡出）", DamageNumberRender.frameAt(14, HOLD).alive());
        assertFalse("第 15 刻必须移除（整条 0.75 秒）", DamageNumberRender.frameAt(15, HOLD).alive());
    }

    @Test
    public void 消失_透明度单调归零且同时放大() {
        int fadeStart = 12;
        int previousOpacity = 256;
        float previousScale = 0f;
        for (int age = fadeStart; age < fadeStart + 3; age++) {
            DamageNumberRender.Frame frame = DamageNumberRender.frameAt(age, HOLD);
            assertTrue("age=" + age + " 透明度必须下降", frame.opacity() < previousOpacity);
            assertTrue("age=" + age + " 必须边淡边放大", frame.scale() > previousScale);
            previousOpacity = frame.opacity();
            previousScale = frame.scale();
        }
        assertEquals("最后一刻透明度必须归零（否则原地留一层灰）", 0, previousOpacity);
    }

    @Test
    public void 停留可配_零停留时九刻收尾() {
        assertTrue(DamageNumberRender.frameAt(8, 0).alive());
        assertFalse(DamageNumberRender.frameAt(9, 0).alive());
    }
}
