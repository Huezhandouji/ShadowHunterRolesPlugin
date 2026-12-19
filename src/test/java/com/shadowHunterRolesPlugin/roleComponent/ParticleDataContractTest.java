package com.shadowHunterRolesPlugin.roleComponent;

import org.bukkit.Particle;
import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.assertTrue;

/**
 * 源码级静态检查，扫描 {@code src/main/java} 下全部 {@code spawnParticle} 调用，禁止对需要非空数据类型的粒子遗漏 data 实参。
 * <p>带 data 的重载均将 {@code T data} 置于末位，因此通过检查顶层实参列表的末位是否为裸数字字面量来识别漏传。
 */
public class ParticleDataContractTest {

    private static final String MAIN_SRC = "src/main/java";

    /** 从当前 paper-api 动态读取所有 {@code getDataType()} 非 {@code Void} 的粒子类型。 */
    private static Set<Particle> dataRequiringParticles() {
        return EnumSet.allOf(Particle.class).stream()
                .filter(p -> p.getDataType() != Void.class)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Particle.class)));
    }

    /** 判断粒子所需数据类型是否为数值型，数值型不适用裸数字末位检查。 */
    private static boolean dataIsNumeric(Particle p) {
        Class<?> d = p.getDataType();
        return Number.class.isAssignableFrom(d)
                || d == float.class || d == double.class || d == int.class
                || d == long.class || d == short.class || d == byte.class;
    }

    @Test
    public void everyDataRequiringParticleIsSpawnedWithData() throws IOException {
        Set<Particle> needsData = dataRequiringParticles();

        assertTrue("Particle#getDataType() 未返回任何带数据的粒子，判据已失效，请检查 paper-api 依赖",
                !needsData.isEmpty());

        Path root = Paths.get(MAIN_SRC);
        assertTrue("找不到源码目录：" + root.toAbsolutePath(), Files.isDirectory(root));

        List<String> offenders = new ArrayList<>();
        int[] checked = {0};

        try (Stream<Path> walk = Files.walk(root)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList())) {
                String src = new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8);
                scanFile(file, src, needsData, offenders, checked);
            }
        }

        assertTrue("未扫描到任何 spawnParticle 调用，闸门可能失效", checked[0] > 0);

        assertTrue("以下调用对**需要 data** 的粒子漏传了 data（运行期会抛 "
                        + "\"missing required data class\"，并因故障隔离把整个角色下线）：\n"
                        + String.join("\n", offenders),
                offenders.isEmpty());
    }

    /** 扫描单个源码文件中的全部 {@code spawnParticle} 调用并核对数据实参。 */
    private void scanFile(Path file, String src, Set<Particle> needsData,
                          List<String> offenders, int[] checked) {
        String needle = "spawnParticle";
        int from = 0;
        while (true) {
            int idx = src.indexOf(needle, from);
            if (idx < 0) {
                return;
            }
            from = idx + needle.length();

            int open = idx + needle.length();
            while (open < src.length() && Character.isWhitespace(src.charAt(open))) {
                open++;
            }
            if (open >= src.length() || src.charAt(open) != '(') {
                continue;
            }

            int close = matchingClose(src, open);
            if (close < 0) {
                continue; 
            }
            String call = src.substring(open, close + 1);

            Particle particle = particleOf(call);
            if (particle == null || !needsData.contains(particle)) {
                continue;
            }
            if (dataIsNumeric(particle)) {
                continue;
            }

            List<String> args = splitTopLevelArgs(call);
            if (!locatesWithLocation(args)) {
                continue;
            }
            checked[0]++;

            String last = args.isEmpty() ? "" : args.get(args.size() - 1);
            if (looksNumeric(last)) {
                int line = 1;
                for (int i = 0; i < idx; i++) {
                    if (src.charAt(i) == '\n') {
                        line++;
                    }
                }
                offenders.add(String.format(Locale.ROOT,
                        "  %s:%d  Particle.%s 需要 %s，但末位实参是数字字面量 `%s`（⇒ 命中了无 data 重载）",
                        file, line, particle.name(), particle.getDataType().getSimpleName(), last));
            }
        }
    }

    /** 判断实参文本是否为纯数字字面量。 */
    private boolean looksNumeric(String arg) {
        String t = arg.trim();
        if (t.isEmpty()) {
            return false;
        }
        return t.matches("[+-]?(?:\\d+\\.?\\d*|\\.\\d+)[dDfFlL]?")
                || t.matches("[+-]?0[xX][0-9a-fA-F]+[lL]?");
    }

    /** 判断调用是否采用 {@link org.bukkit.Location} 定位重载。 */
    private boolean locatesWithLocation(List<String> args) {
        if (args.size() < 2) {
            return false;
        }
        return !looksNumeric(args.get(1));
    }

    /** 按顶层逗号拆分实参列表，忽略嵌套括号内的逗号。 */
    private List<String> splitTopLevelArgs(String call) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int start = 1; 
        for (int i = 1; i < call.length() - 1; i++) {
            char c = call.charAt(i);
            if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                out.add(call.substring(start, i));
                start = i + 1;
            }
        }
        if (start < call.length() - 1) {
            out.add(call.substring(start, call.length() - 1));
        }
        return out;
    }

    /** 提取调用中的首个 {@code Particle} 枚举常量。 */
    private Particle particleOf(String call) {
        int p = call.indexOf("Particle.");
        if (p < 0) {
            return null;
        }
        int nameStart = p + "Particle.".length();
        int nameEnd = nameStart;
        while (nameEnd < call.length()) {
            char c = call.charAt(nameEnd);
            if (Character.isLetterOrDigit(c) || c == '_') {
                nameEnd++;
            } else {
                break;
            }
        }
        if (nameEnd == nameStart) {
            return null;
        }
        String name = call.substring(nameStart, nameEnd);
        try {
            return Particle.valueOf(name);
        } catch (IllegalArgumentException notAConstant) {
            return null; 
        }
    }

    /** 查找与左括号配平的右括号下标，同时跟踪花括号与方括号深度。 */
    private int matchingClose(String src, int open) {
        int depth = 0;
        for (int i = open; i < src.length(); i++) {
            char c = src.charAt(i);
            if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }
}
