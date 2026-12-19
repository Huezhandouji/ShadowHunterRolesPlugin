package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** 「特克」的彩虹跳字工具，按字符位置与流动相位将纯文本逐字染成彩虹色，需由调用方每刻推进相位重绘。 */
public final class TekRainbow {

    private TekRainbow() {
    }

    public static final int PHASE_CYCLE = 64;

    /** 将底稿纯文本逐字染为随 {@code phase} 流动的彩虹色，空格保持不着色。 */
    public static Component animated(Component base, int phase) {
        if (base == null) {
            return Component.empty();
        }
        String text = PlainTextComponentSerializer.plainText().serialize(base);
        if (text.isEmpty()) {
            return Component.empty();
        }
        Component out = Component.empty();
        int total = text.length();
        for (int i = 0; i < total; i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                out = out.append(Component.text(" "));
                continue;
            }
            out = out.append(Component.text(String.valueOf(c))
                    .color(TextColor.color(rgbOf(hueFor(i, total, phase)))));
        }
        return out.decorate(TextDecoration.BOLD);
    }

    /** 计算第 {@code index} 个字符在给定相位下的归一化色相（{@code [0, 1)}）。 */
    static float hueFor(int index, int total, int phase) {
        int span = Math.max(1, total);
        int idx = Math.floorMod(index, span);
        float spanPart = idx / (float) span;
        float phasePart = Math.floorMod(phase, PHASE_CYCLE) / (float) PHASE_CYCLE;
        float hue = spanPart + phasePart;
        return hue - (float) Math.floor(hue);
    }

    /** 将归一化色相转换为满饱和度与亮度的 24 位 RGB 整数。 */
    static int rgbOf(float hue) {
        float h = hue - (float) Math.floor(hue);
        float sector = h * 6f;
        int i = (int) sector;
        float f = sector - i;
        float q = 1f - f;

        float r;
        float g;
        float b;
        switch (i % 6) {
            case 0 -> { r = 1f; g = f; b = 0f; }
            case 1 -> { r = q; g = 1f; b = 0f; }
            case 2 -> { r = 0f; g = 1f; b = f; }
            case 3 -> { r = 0f; g = q; b = 1f; }
            case 4 -> { r = f; g = 0f; b = 1f; }
            default -> { r = 1f; g = 0f; b = q; }
        }
        return (channel(r) << 16) | (channel(g) << 8) | channel(b);
    }

    private static int channel(float value) {
        int v = Math.round(value * 255f);
        return Math.max(0, Math.min(255, v));
    }
}
