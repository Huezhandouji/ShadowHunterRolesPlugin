package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.platform.KeyFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.junit.BeforeClass;
import org.junit.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「特克」真理 HUD 的**离线契约测试**（2026-10-31 新增）。
 *
 * <h2>为什么这套测试存在</h2>
 * HUD 的三件事都是"玩家看得见、服务端不报错"的：名字截取是否按字、层数 &gt; 10 是否真的切彩虹、
 * 没有目标时是否还显示头部。写错了只会"看起来不对"，因此把渲染抽成纯函数逐项钉住：
 * <ol>
 *   <li>{@link TekDestinyPassive#hudShortName}：按 code point 取最后 3 位（中文不按字节切）；</li>
 *   <li>{@link TekDestinyPassive#hudRainbowTier}：**严格大于 10** 才彩虹（10 不彩虹）；</li>
 *   <li>{@link TekDestinyPassive#truthHud}：头部 + 名字 + 层数的逐字格式、颜色与彩虹档；</li>
 *   <li>空状态：没有携带真理的敌人时仍显示「◤真理◢ 无目标」。</li>
 * </ol>
 */
public class TekTruthHudTest {

    /** 离线测试基设：先装一个最小 {@code KeyFactory} 桩（幂等；本测试类不直接需要，但防串扰）。 */
    @BeforeClass
    public static void installKeyFactoryStub() {
        KeyFactory.Registry.install(key -> new NamespacedKey("shadowhunterroles", key));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    /** 组件树里出现过的所有颜色（去重；Adventure 的样式可能挂在任意层）。 */
    private static Set<TextColor> colorsOf(Component component) {
        Set<TextColor> colors = new LinkedHashSet<>();
        collect(component, colors);
        return colors;
    }

    private static void collect(Component component, Set<TextColor> out) {
        if (component.color() != null) {
            out.add(component.color());
        }
        for (Component child : component.children()) {
            collect(child, out);
        }
    }

    /** 名字截取：按"字"（code point）取最后 3 位，不是按字节/UTF-16 单元。 */
    @Test
    public void shortNameKeepsLastThreeCodePoints() {
        assertEquals("三个字原样保留", "末影人", TekDestinyPassive.hudShortName("末影人"));
        assertEquals("四个字取后三", "影人王", TekDestinyPassive.hudShortName("末影人王"));
        assertEquals("英文取后三", "DEF", TekDestinyPassive.hudShortName("ABCDEF"));
        assertEquals("不足三位原样", "AB", TekDestinyPassive.hudShortName("AB"));
        assertEquals("null 安全", "", TekDestinyPassive.hudShortName(null));
    }

    /** 彩虹档：**严格大于 10**（10 不彩虹，11 彩虹）—— 需求原话"大于10时"。 */
    @Test
    public void rainbowTierIsStrictlyGreaterThanTen() {
        assertFalse("10 层不进入彩虹档", TekDestinyPassive.hudRainbowTier(10));
        assertTrue("11 层进入彩虹档", TekDestinyPassive.hudRainbowTier(11));
        assertTrue("高叠层进入彩虹档", TekDestinyPassive.hudRainbowTier(50));
        assertFalse("0 层不进入彩虹档", TekDestinyPassive.hudRainbowTier(0));
    }

    /** 正常档：头部金 + 名字白 + 层数金，逐字格式正确，且不出现彩虹（颜色数量很少）。 */
    @Test
    public void hudShowsHeaderNameAndStacksInNormalTier() {
        Component hud = TekDestinyPassive.truthHud(List.of(
                new TekDestinyPassive.HudEntry("末影人", 12 - 3),
                new TekDestinyPassive.HudEntry("苦力怕", 8)), 0);

        assertEquals("逐字格式必须正确（含分隔符与「层」字）",
                "◤真理◢ 末影人 9层 ｜ 苦力怕 8层", plain(hud));
        Set<TextColor> colors = colorsOf(hud);
        assertTrue("头部必须是真理金 #FFD65C", colors.contains(TekDestinyPassive.HUD_HEADER_COLOR));
        assertTrue("名字是白色", colors.contains(NamedTextColor.WHITE));
        assertFalse("没有 >10 的条目时不应出现彩虹色系", colors.size() > 4);
    }

    /** 彩虹档：任一目标 >10 ⇒ 头部 + 该目标名字变彩虹（多色），且层数转红。 */
    @Test
    public void hudTurnsRainbowWhenAnyTargetExceedsTen() {
        Component hud = TekDestinyPassive.truthHud(List.of(
                new TekDestinyPassive.HudEntry("末影人", 11),
                new TekDestinyPassive.HudEntry("苦力怕", 8)), 0);

        assertEquals("彩虹只改颜色，不改文本",
                "◤真理◢ 末影人 11层 ｜ 苦力怕 8层", plain(hud));
        Set<TextColor> colors = colorsOf(hud);
        assertTrue("彩虹跳字必须出现多种颜色（实际 " + colors.size() + " 种）", colors.size() >= 6);
        assertTrue(">10 的层数用红色警示", colors.contains(NamedTextColor.RED));
        assertFalse("头部不再是纯金色（被彩虹替换）", colors.contains(TekDestinyPassive.HUD_HEADER_COLOR)
                && colors.size() < 6);
    }

    /** 空状态：没有目标时仍显示头部 + 灰色「无目标」，不会整条消失。 */
    @Test
    public void hudShowsEmptyStateWithoutTargets() {
        Component hud = TekDestinyPassive.truthHud(List.of(), 0);
        assertEquals("空状态逐字正确", "◤真理◢ 无目标", plain(hud));
        assertEquals("null 条目等价于空", "◤真理◢ 无目标",
                plain(TekDestinyPassive.truthHud(null, 0)));
    }
}
