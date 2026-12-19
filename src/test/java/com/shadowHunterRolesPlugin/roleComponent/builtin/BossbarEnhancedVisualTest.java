package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** 校验 BOSS 条增强视觉渲染纯函数，覆盖影都与猎影人的标题文本、箭头渐变流动、惩罚乱码与进度计算。 */
public class BossbarEnhancedVisualTest {

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static int count(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    private static boolean hasColor(Component component, TextColor expected) {
        if (expected.equals(component.color())) {
            return true;
        }
        for (Component child : component.children()) {
            if (hasColor(child, expected)) {
                return true;
            }
        }
        return false;
    }

    /** 影都与猎影人均启用增强画法，未知阵营保留默认画法。 */
    @Test
    public void enhancedVisualsCoverBothFactions() {
        assertTrue("影都必须启用增强视觉", BossbarRoleAttributesDisplayComponent.enhancedFor(Faction.SHADOW));
        assertTrue("猎影人必须启用增强视觉", BossbarRoleAttributesDisplayComponent.enhancedFor(Faction.HUNTER));
        assertFalse("未识别阵营仍走旧画法", BossbarRoleAttributesDisplayComponent.enhancedFor(Faction.UNKNOWN));
        assertFalse("null 阵营不得启用", BossbarRoleAttributesDisplayComponent.enhancedFor(null));
    }

    /** 正常态标题由两侧箭头、属性名与数值组成。 */
    @Test
    public void normalTitleShowsArrowsAndTeValueOnly() {
        Component title = BossbarRoleAttributesDisplayComponent.enhancedTitle(74, 100, 0, Faction.SHADOW);
        String text = plain(title);

        assertEquals("第 0 帧的完整标题必须逐字正确", ">>>>>> TE 74/100 <<<<<<", text);
        assertFalse("没有分段格条，不能出现方括号: " + text, text.contains("["));
        assertFalse("没有分段格条，不能出现实心格: " + text, text.contains("█"));
        assertFalse("没有分段格条，不能出现灰色空格: " + text, text.contains("░"));
        assertEquals("左右箭头各 6 个", 6, count(text, ">"));
        assertEquals("左右箭头各 6 个", 6, count(text, "<"));
        assertTrue("SHADOW 的 TE 标题必须是亮黄色", hasColor(title, NamedTextColor.YELLOW));
    }

    /** 影都箭头底色随 TE 比例由亮紫线性过渡到深灰。 */
    @Test
    public void teArrowsFadeFromPurpleToGray() {
        assertEquals("满 TE 箭头 = 亮紫", "#FF55FF",
                BossbarRoleAttributesDisplayComponent.teArrowColor(1f).asHexString());
        assertEquals("TE 归零箭头 = 深灰", "#555555",
                BossbarRoleAttributesDisplayComponent.teArrowColor(0f).asHexString());

        int previousRed = -1;
        for (float teRatio : new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}) {
            int rgb = Integer.parseInt(
                    BossbarRoleAttributesDisplayComponent.teArrowColor(teRatio).asHexString().substring(1), 16);
            int red = (rgb >> 16) & 0xFF;
            int green = (rgb >> 8) & 0xFF;
            int blue = rgb & 0xFF;
            assertEquals("绿通道固定 85（只抬红/蓝）", 85, green);
            assertEquals("红蓝通道同步", red, blue);
            assertTrue("红通道必须随 TE 单调增（ratio=" + teRatio + "）", red > previousRed);
            previousRed = red;
        }
        assertTrue("满 TE 标题必须含亮紫箭头",
                hasColor(BossbarRoleAttributesDisplayComponent.enhancedTitle(100, 100, 0, Faction.SHADOW),
                        NamedTextColor.LIGHT_PURPLE));
        assertFalse("TE 降到 74/100 时箭头不该还是纯亮紫（应已开始变灰）",
                hasColor(BossbarRoleAttributesDisplayComponent.enhancedTitle(74, 100, 0, Faction.SHADOW),
                        NamedTextColor.LIGHT_PURPLE));
    }

    /** 双阵营正常态属性标题均使用亮黄色。 */
    @Test
    public void titleAttributeColorsFollowFactionScheme() {
        assertEquals("SHADOW 的 TE 标题色 = 亮黄", "#FFFF55",
                BossbarRoleAttributesDisplayComponent.attributeTitleColor(Faction.SHADOW).asHexString());
        assertEquals("HUNTER 的 SAN 标题色 = 亮黄", "#FFFF55",
                BossbarRoleAttributesDisplayComponent.attributeTitleColor(Faction.HUNTER).asHexString());
        assertEquals("SHADOW 显示 TE", "TE", BossbarRoleAttributesDisplayComponent.attributeLabel(Faction.SHADOW));
        assertEquals("HUNTER 显示 SAN", "SAN", BossbarRoleAttributesDisplayComponent.attributeLabel(Faction.HUNTER));

        String shadow = plain(BossbarRoleAttributesDisplayComponent.enhancedTitle(50, 100, 0, Faction.SHADOW));
        assertTrue("SHADOW 标题写 TE: " + shadow, shadow.contains("TE 50/100"));
        assertTrue("SHADOW 的 TE 是亮黄",
                hasColor(BossbarRoleAttributesDisplayComponent.enhancedTitle(50, 100, 0, Faction.SHADOW),
                        NamedTextColor.YELLOW));

        Component hunterTitle = BossbarRoleAttributesDisplayComponent.hunterEnhancedTitle(50, 100, 40, 100, 0);
        assertTrue("HUNTER 标题写 SAN: " + plain(hunterTitle), plain(hunterTitle).contains("SAN 50/100"));
        assertTrue("HUNTER 的 SAN 是亮黄", hasColor(hunterTitle, NamedTextColor.YELLOW));
        assertTrue("HUNTER 标题保留能量值", plain(hunterTitle).contains("ENERGY 40/100"));
    }

    /** 猎影人金色箭头数量随 SAN 递减并在满值与归零处符合边界。 */
    @Test
    public void hunterArrowCountShrinksWithSan() {
        assertEquals("满 SAN = 5 个箭头", 5, BossbarRoleAttributesDisplayComponent.hunterArrowCount(1f));
        assertEquals("约 74% = 4 个", 4, BossbarRoleAttributesDisplayComponent.hunterArrowCount(0.74f));
        assertEquals("50% = 3 个（四舍五入）", 3, BossbarRoleAttributesDisplayComponent.hunterArrowCount(0.5f));
        assertEquals("33% = 2 个", 2, BossbarRoleAttributesDisplayComponent.hunterArrowCount(0.33f));
        assertEquals("SAN 归零 = 0 个", 0, BossbarRoleAttributesDisplayComponent.hunterArrowCount(0f));
        int previous = Integer.MAX_VALUE;
        for (float ratio : new float[]{1f, 0.8f, 0.6f, 0.4f, 0.2f, 0f}) {
            int count = BossbarRoleAttributesDisplayComponent.hunterArrowCount(ratio);
            assertTrue("箭头数量必须随 SAN 单调不增（ratio=" + ratio + "）", count <= previous);
            previous = count;
        }
    }

    /** 猎影人标题包含金色箭头、白色涌动、亮黄 SAN 与 ENERGY 段。 */
    @Test
    public void hunterTitleShowsGoldenArrowsSanAndEnergy() {
        Component title = BossbarRoleAttributesDisplayComponent.hunterEnhancedTitle(100, 100, 40, 100, 0);
        String text = plain(title);
        assertEquals("满 SAN 的完整标题必须逐字正确", ">>>>> SAN 100/100 || ENERGY 40/100 <<<<<", text);
        assertEquals("左侧金色箭头 5 个", 5, count(text, ">"));
        assertEquals("右侧金色箭头 5 个", 5, count(text, "<"));
        assertTrue("箭头底色必须是金色", hasColor(title, NamedTextColor.GOLD));
        assertTrue("必须有一格白色涌动高亮", hasColor(title, NamedTextColor.WHITE));
        assertTrue("SAN 标题必须是亮黄色", hasColor(title, NamedTextColor.YELLOW));
        assertTrue("SAN 之后必须保留能量值", text.contains("ENERGY 40/100"));
        assertTrue("能量值沿用绿色", hasColor(title, NamedTextColor.GREEN));

        String half = plain(BossbarRoleAttributesDisplayComponent.hunterEnhancedTitle(50, 100, 40, 100, 0));
        assertEquals("SAN 降到 50% 时箭头减到 3 个", 3, count(half, ">"));
        assertEquals("右侧同步减到 3 个", 3, count(half, "<"));
    }

    /** 猎影人 SAN 归零时不进入乱码惩罚态，仅隐藏箭头。 */
    @Test
    public void hunterSanZeroKeepsNumbersAndHasNoArrows() {
        Component title = BossbarRoleAttributesDisplayComponent.hunterEnhancedTitle(0, 100, 40, 100, 0);
        String text = plain(title);
        assertEquals("SAN 归零 = 没有箭头", 0, count(text, ">"));
        assertEquals("SAN 归零 = 没有箭头", 0, count(text, "<"));
        assertTrue("仍显示 SAN 数值: " + text, text.contains("SAN 0/100"));
        assertTrue("仍显示能量值: " + text, text.contains("ENERGY 40/100"));
        assertFalse("猎影人不进入乱码态", containsGarble(text));
        assertFalse("不出现 TE 乱码单词", text.contains("TE "));
    }

    /** 猎影人箭头流动时仅改变高亮颜色，不改变纯文本与箭头数量。 */
    @Test
    public void hunterArrowsFlowButKeepText() {
        Component frame0 = BossbarRoleAttributesDisplayComponent.hunterEnhancedTitle(74, 100, 40, 100, 0);
        Component frame1 = BossbarRoleAttributesDisplayComponent.hunterEnhancedTitle(74, 100, 40, 100, 1);
        assertNotEquals("相邻两帧必须不同（白色高亮在动）", frame0.toString(), frame1.toString());
        assertEquals("纯文本不变、只有颜色在动", plain(frame0), plain(frame1));
        assertEquals("箭头数量不随动画变化", 4, count(plain(frame0), ">"));
    }

    /** 影都流动箭头按固定节拍切换颜色帧。 */
    @Test
    public void flowingArrowsAnimateEveryFrame() {
        Component frame0 = BossbarRoleAttributesDisplayComponent.enhancedTitle(74, 100, 0, Faction.SHADOW);
        Component frame1 = BossbarRoleAttributesDisplayComponent.enhancedTitle(74, 100, 1, Faction.SHADOW);
        assertNotEquals("相邻两帧的标题必须不同（高亮位置在动）", frame0.toString(), frame1.toString());
        assertEquals("箭头字符数不随动画变化", 6, count(plain(frame0), ">"));
        assertEquals("箭头字符数不随动画变化", 6, count(plain(frame0), "<"));
        assertEquals("纯文本不变、只有颜色在动", plain(frame0), plain(frame1));
    }

    /** 惩罚态渲染金黄乱码与移动的属性标签并隐藏数值。 */
    @Test
    public void punishmentTitleIsGoldenGarbleWithMovingTe() {
        Component frame0 = BossbarRoleAttributesDisplayComponent.enhancedTitle(0, 100, 0, Faction.SHADOW);
        Component frame1 = BossbarRoleAttributesDisplayComponent.enhancedTitle(0, 100, 1, Faction.SHADOW);
        String text0 = plain(frame0);

        assertTrue("惩罚态仍要有箭头", text0.contains(">>>>>>") && text0.contains("<<<<<<"));
        assertTrue("惩罚态必须出现 TE 单词: " + text0, text0.contains("TE"));
        assertTrue("惩罚态必须是金黄色", hasColor(frame0, NamedTextColor.GOLD));
        assertFalse("惩罚态不再显示 TE 数值: " + text0, text0.contains("0/100"));
        assertTrue("惩罚态必须有乱码字符", containsGarble(text0));
        assertNotEquals("乱码每帧都在变", frame0.toString(), frame1.toString());
        assertEquals("同一帧渲染必须稳定（确定性伪随机）",
                frame0.toString(),
                BossbarRoleAttributesDisplayComponent.enhancedTitle(0, 100, 0, Faction.SHADOW).toString());
    }

    private static boolean containsGarble(String text) {
        for (char glyph : BossbarRoleAttributesDisplayComponent.GARBLE_POOL.toCharArray()) {
            if (text.indexOf(glyph) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** BOSS 条进度等于特殊值比例并夹取在 0 到 1 之间。 */
    @Test
    public void bossbarProgressFollowsTeRatio() {
        assertEquals(1.0f, BossbarRoleAttributesDisplayComponent.ratio(100, 100), 0.0001f);
        assertEquals(0.5f, BossbarRoleAttributesDisplayComponent.ratio(50, 100), 0.0001f);
        assertEquals(0.0f, BossbarRoleAttributesDisplayComponent.ratio(0, 100), 0.0001f);
        assertEquals("负值夹到 0", 0.0f, BossbarRoleAttributesDisplayComponent.ratio(-5, 100), 0.0001f);
        assertEquals("超过上限夹到 1", 1.0f, BossbarRoleAttributesDisplayComponent.ratio(150, 100), 0.0001f);
        assertEquals("上限非法时回 0", 0.0f, BossbarRoleAttributesDisplayComponent.ratio(50, 0), 0.0001f);
    }
}
