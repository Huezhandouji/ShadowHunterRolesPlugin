package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** 校验「马提娜」大招像素画魔法阵资源解析与等比归一化逻辑（两轴同除以最大边以保持原画比例）。 */
public class MatinaPixelCircleTest {

    private static final String RESOURCE = "/matina_magic_circle.txt";

    private static final int EXPECTED_POINTS = 1029;

    private static InputStream resource() {
        InputStream in = MatinaPixelCircleTest.class.getResourceAsStream(RESOURCE);
        assertNotNull("资源" + RESOURCE + "必须随 jar/测试类路径提供", in);
        return in;
    }

    // ===== 资源解析与比例 =====

    @Test
    public void 资源可解析且点数与源数据包一致() throws Exception {
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(resource());
        assertNotNull("资源必须能解析成像素画", art);
        assertEquals("点数必须等于数据包去重落格后的点数", EXPECTED_POINTS, art.size());
    }

    @Test
    public void 归一化后局部坐标必须落在负零点五到正零点五() throws Exception {
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(resource());
        assertNotNull(art);
        for (int i = 0; i < art.size(); i++) {
            float x = art.localX()[i];
            float y = art.localY()[i];
            assertTrue("第 " + i + " 点 x 越界: " + x, x >= -0.5f && x <= 0.5f);
            assertTrue("第 " + i + " 点 y 越界: " + y, y >= -0.5f && y <= 0.5f);
        }
    }

    /** 两轴同除以最大边后 X 跨度为 1.0、Y 跨度保持原始长宽比。 */
    @Test
    public void 两轴必须同比例归一化_长宽比不能被拉歪() throws Exception {
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(resource());
        assertNotNull(art);
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i < art.size(); i++) {
            minX = Math.min(minX, art.localX()[i]);
            maxX = Math.max(maxX, art.localX()[i]);
            minY = Math.min(minY, art.localY()[i]);
            maxY = Math.max(maxY, art.localY()[i]);
        }
        float spanX = maxX - minX;
        float spanY = maxY - minY;

        assertEquals("x 跨度应恰为 1.0（它是最大边）", 1.0f, spanX, 0.005f);
        assertEquals("y 跨度应是 250/256 = 0.9766（★ 不是 1.0 —— 那说明被各自归一再拉伸了）",
                250f / 256f, spanY, 0.005f);
        assertTrue("★ 两轴跨度必须不同（源画本就是 25.6×25.1 的近方形，不是正方形）",
                Math.abs(spanX - spanY) > 0.01f);
    }

    @Test
    public void 每个点都要有颜色() throws Exception {
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(resource());
        assertNotNull(art);
        for (int i = 0; i < art.size(); i++) {
            assertNotNull("第 " + i + " 点缺颜色", art.colors()[i]);
        }
    }

    // ===== 解析器边界与容错 =====

    /** 4 乘 2 合成画等比归一化后 X 跨度 1.0、Y 跨度 0.5。 */
    @Test
    public void 合成小画_两轴比例按最大边换算() throws Exception {
        String text = String.join("\n",
                "0 0 FF0000",
                "10 0 00FF00",
                "20 0 0000FF",
                "30 0 FFFFFF",
                "0 10 123456",
                "30 10 ABCDEF") + "\n";
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(stream(text));
        assertNotNull(art);
        assertEquals(6, art.size());
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int i = 0; i < art.size(); i++) {
            maxX = Math.max(maxX, art.localX()[i]);
            maxY = Math.max(maxY, art.localY()[i]);
        }
        assertEquals("x 最大边应归一到 +0.5", 0.5f, maxX, 1.0E-4f);
        assertEquals("y 应按同一个比例（10/30）缩小 ⇒ 不被拉伸",
                10f / 30f / 2f, maxY, 1.0E-4f);
    }

    @Test
    public void 注释与空行被忽略_坏行被跳过() throws Exception {
        String text = String.join("\n",
                "# 这是注释",
                "",
                "   ",
                "1 2 FF0000",
                "这是坏行",
                "3 4",
                "5 6 00FF00",
                "# 尾注释") + "\n";
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(stream(text));
        assertNotNull(art);
        assertEquals("只有两行是有效点", 2, art.size());
    }

    @Test
    public void 空资源回null而不是空画() throws Exception {
        assertNull("全注释/空 ⇒ null（调用方据此静默不画）",
                MatinaJudgmentSkill.parsePixelArt(stream("# 只有注释\n\n")));
        assertNull("完全空 ⇒ null", MatinaJudgmentSkill.parsePixelArt(stream("")));
    }

    @Test
    public void 单点画不炸_归一化到零点() throws Exception {
        MatinaRageVfx.PixelArt art = MatinaJudgmentSkill.parsePixelArt(stream("7 7 FF0000\n"));
        assertNotNull(art);
        assertEquals(1, art.size());
        assertEquals("只有一个点 ⇒ 它就落在圆心", 0.0f, art.localX()[0], 1.0E-6f);
        assertEquals(0.0f, art.localY()[0], 1.0E-6f);
    }

    private static InputStream stream(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
