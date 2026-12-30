package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/**
 * 锁住《技能 CD 冷却制作标准》里"文本长什么样"的部分：
 * 秒数封顶、X/X、LACK 词条、DISABLE、加速 >>>&lt;&lt;&lt; 与涌动相位。
 */
public class HotbarTextTest {

    private static final Component NAME = Component.text("技能");

    @Test
    public void secondsAreClampedToTwoIntegerDigitsAndOneDecimal() {
        assertEquals("0.0s", HotbarText.seconds(0));
        assertEquals("1.0s", HotbarText.seconds(20));
        assertEquals("1.5s", HotbarText.seconds(30));
        assertEquals("99.9s", HotbarText.seconds(1998));
        assertEquals("超过 99.9 秒显示 99.9s", "99.9s", HotbarText.seconds(2000));
        assertEquals("超过 99.9 秒显示 99.9s", "99.9s", HotbarText.seconds(100000));
    }

    @Test
    public void lackWordHasNoSpaceOrBracketsAndIsUppercased() {
        assertEquals("ENERGYLACK", HotbarText.lackWord("energy"));
        assertEquals("TRUTHLACK", HotbarText.lackWord("truth"));
        assertEquals("ENERGYLACK", HotbarText.lackWord(null));
        assertEquals("ENERGYLACK", HotbarText.lackWord("  "));
        assertFalse("不能出现空格", HotbarText.lackWord("energy").contains(" "));
        assertFalse("不能出现括号", HotbarText.lackWord("truth").contains("("));
    }

    @Test
    public void countIsRenderedBeforeCooldown() {
        Component withCount = HotbarText.withCount(NAME, "2/3", NamedTextColor.AQUA);
        Component combined = HotbarText.withCooldown(withCount, 20, NamedTextColor.GREEN, false, 0L);
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(combined);
        assertTrue("计数应在名字后", plain.startsWith("技能 2/3"));
        assertTrue("CD 应在计数之后", plain.endsWith("1.0s"));
    }

    @Test
    public void resourceLackTurnsNameGrayAndAppendsItalicUppercaseWord() {
        Component result = HotbarText.withResourceLack(NAME, "truth");
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(result);
        assertEquals("技能 TRUTHLACK", plain);
        assertEquals("技能名整体变灰", NamedTextColor.GRAY, result.color());
        assertTrue("资源词条必须斜体", hasItalicSuffix(result));
    }

    @Test
    public void energyLackUsesEnergyWord() {
        Component result = HotbarText.energyLack(NAME);
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(result);
        assertEquals("技能 ENERGYLACK", plain);
    }

    @Test
    public void disabledIsItalicBrightRedBarrierText() {
        Component result = HotbarText.disabled(NAME);
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(result);
        assertEquals("技能 DISABLE", plain);
        assertEquals(NamedTextColor.RED, result.color());
        assertTrue("DISABLE 必须斜体", hasItalicSuffix(result));
    }

    @Test
    public void acceleratedTextShowsArrowsAndFlickersWithTickPhase() {
        Component tick0 = HotbarText.acceleratedText(20, 0);
        Component tick1 = HotbarText.acceleratedText(20, 1);
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(tick0);
        assertEquals(">>>1.0s<<<", plain);
        assertNotEquals("涌动：不同 tick 相位颜色应不同", tick0.color(), tick1.color());
        assertEquals("0 相位应为橙色", NamedTextColor.GOLD, tick0.color());
    }

    @Test
    public void channellingNameHasRotatingMarkerAndLabel() {
        String f0 = plain(HotbarText.channelling(NAME, null, null, 0L));
        String f1 = plain(HotbarText.channelling(NAME, null, null, 2L));
        String f2 = plain(HotbarText.channelling(NAME, null, null, 4L));
        assertEquals("▶ 技能 · 引导中", f0);
        assertEquals("▼ 技能 · 引导中", f1);
        assertEquals("◀ 技能 · 引导中", f2);
        assertEquals("同一帧内（每 2 刻一帧）应稳定", f0,
                plain(HotbarText.channelling(NAME, null, null, 1L)));
        assertEquals("引导态名字青色", NamedTextColor.AQUA, HotbarText.CHANNEL_AQUA);
    }

    @Test
    public void channellingLoreBarMovesEveryTwoTicks() {
        assertEquals("引导中 ■□□□□□□□", plain(HotbarText.channellingLore(0L)));
        assertEquals("引导中 □■□□□□□□", plain(HotbarText.channellingLore(2L)));
        assertEquals("引导中 □□□□□□□■", plain(HotbarText.channellingLore(14L)));
        assertEquals("循环回第一格", "引导中 ■□□□□□□□", plain(HotbarText.channellingLore(16L)));
    }

    @Test
    public void activeNameIsGoldWithStatusAndCountdown() {
        String text = plain(HotbarText.active(NAME, null, null, "派出", 200, 0L));
        assertEquals("◆ 技能 派出 · 使用中 10.0s", text);
        assertFalse("使用态不再沿用「引导中」", text.contains("引导中"));
    }

    @Test
    public void activeNameOmitsSecondsForOpenEndedSkills() {
        assertEquals("◆ 技能 · 使用中", plain(HotbarText.active(NAME, null, null, null, -1, 0L)));
    }

    @Test
    public void activeMarkerPulsesEveryTwoTicks() {
        Component f0 = HotbarText.active(NAME, null, null, null, 20, 0L);
        Component f2 = HotbarText.active(NAME, null, null, null, 20, 2L);
        assertEquals("0 相位应为金色", NamedTextColor.GOLD, f0.color());
        assertEquals("2 相位应为亮黄", NamedTextColor.YELLOW, f2.color());
        assertEquals("同一帧内应稳定", plain(f0),
                plain(HotbarText.active(NAME, null, null, null, 20, 1L)));
    }

    @Test
    public void activeLoreBarMovesEveryTwoTicks() {
        assertEquals("使用中 ■□□□□□□□", plain(HotbarText.activeLore(0L)));
        assertEquals("使用中 □■□□□□□□", plain(HotbarText.activeLore(2L)));
    }

    @Test
    public void disabledLabelCanCarryAConcreteReason() {
        assertEquals("技能 换弹中....", plain(HotbarText.disabled(NAME, "换弹中....")));
        assertEquals("空白标签回落 DISABLE", "技能 DISABLE", plain(HotbarText.disabled(NAME, " ")));
    }

    private static String plain(Component component) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(component);
    }

    private static boolean hasItalicSuffix(Component component) {
        if (component.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE) {
            return true;
        }
        for (Component child : component.children()) {
            if (hasItalicSuffix(child)) {
                return true;
            }
        }
        return false;
    }
}
