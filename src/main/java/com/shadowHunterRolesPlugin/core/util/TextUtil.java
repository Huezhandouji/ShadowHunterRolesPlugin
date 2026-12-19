package com.shadowHunterRolesPlugin.core.util;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 风格悬浮文本工具，提供不依赖数据包的实体文字动画与限流对象池。
 * <p>池内同时最多 {@link Pool#MAX_SEGMENTS} 段，单段最多 {@link #MAX_CHARS} 字，全局最小发射间隔 {@link Pool#MIN_GAP_TICKS} 刻，调用方在组件 {@code update()} 中每刻推进并在 {@code stop()} 时关闭。
 */
public final class TextUtil {

    private TextUtil() {
    }

    // ===== 动画风格表 =====

    /** 悬浮文本的出现与消失动画风格。 */
    public enum Style {

        POP_SCALE(InKind.SCALE_UP, OutKind.FADE),
        POP_STRETCH_X(InKind.SCALE_X_UP, OutKind.FADE),
        POP_STRETCH_Y(InKind.SCALE_Y_UP, OutKind.FADE),
        SHRINK_IN(InKind.SCALE_DOWN, OutKind.FADE),
        SQUASH_X_IN(InKind.SCALE_X_DOWN, OutKind.FADE),
        SQUASH_Y_IN(InKind.SCALE_Y_DOWN, OutKind.FADE),
        RANDOM_SCALE_IN(InKind.SCALE_RANDOM, OutKind.FADE),
        RANDOM_STRETCH_IN(InKind.SCALE_RANDOM, OutKind.FADE),
        RANDOM_SQUASH_IN(InKind.SCALE_RANDOM, OutKind.FADE),
        PULSE_X_IN(InKind.SCALE_X_PULSE, OutKind.FADE),
        PULSE_Y_IN(InKind.SCALE_Y_PULSE, OutKind.FADE),

        DROP_DOWN_IN(InKind.TRANSLATE_DOWN, OutKind.FADE),
        FLOAT_UP_IN(InKind.TRANSLATE_UP, OutKind.FADE),
        RANDOM_SLIDE_IN(InKind.TRANSLATE_RANDOM_V, OutKind.FADE),

        FORWARD_IN(InKind.TRANSLATE_FORWARD, OutKind.FADE),
        SLIDE_LEFT_IN(InKind.TRANSLATE_LEFT, OutKind.FADE),

        FLIP_LEFT_IN(InKind.ROTATE_Y_NEG, OutKind.FADE),
        FLIP_RIGHT_IN(InKind.ROTATE_Y_POS, OutKind.FADE),
        FLIP_RANDOM_Y_IN(InKind.ROTATE_Y_RANDOM, OutKind.FADE),
        FLIP_UP_IN(InKind.ROTATE_X_NEG, OutKind.FADE),
        FLIP_DOWN_IN(InKind.ROTATE_X_POS, OutKind.FADE),
        FLIP_RANDOM_X_IN(InKind.ROTATE_X_RANDOM, OutKind.FADE),

        SPIN_LEFT_IN(InKind.ROTATE_Z_NEG, OutKind.FADE),
        SPIN_RIGHT_IN(InKind.ROTATE_Z_POS, OutKind.FADE),
        SPIN_RANDOM_IN(InKind.ROTATE_Z_RANDOM, OutKind.FADE),

        DECODE_IN(InKind.OBFUSCATE_DECODE, OutKind.FADE),
        OBFUSCATE_OUT(InKind.NONE, OutKind.OBFUSCATE),
        DECODE_IN_OBFUSCATE_OUT(InKind.OBFUSCATE_DECODE, OutKind.OBFUSCATE),

        CENTER_IN_CENTER_OUT(InKind.CENTER_TYPEWRITER, OutKind.CENTER_DIFFUSE_FADE),
        CENTER_FADE_IN_CENTER_OUT(InKind.CENTER_DIFFUSE_FADE, OutKind.CENTER_TYPEWRITER),
        CENTER_FADE_IN_CENTER_FADE_OUT(InKind.CENTER_DIFFUSE_FADE, OutKind.CENTER_DIFFUSE_FADE),
        RANDOM_FADE_IN_CENTER_OUT(InKind.RANDOM_FADE, OutKind.CENTER_TYPEWRITER),
        CENTER_IN_RANDOM_OUT(InKind.CENTER_TYPEWRITER, OutKind.RANDOM_FADE),
        RANDOM_FADE_IN_RANDOM_OUT(InKind.RANDOM_FADE, OutKind.RANDOM_FADE),
        RANDOM_FADE_IN_CENTER_FADE_OUT(InKind.RANDOM_FADE, OutKind.CENTER_DIFFUSE_FADE),
        CENTER_FADE_IN_RANDOM_OUT(InKind.CENTER_DIFFUSE_FADE, OutKind.RANDOM_FADE),

        /** 整行纯淡入淡出。 */
        PLAIN_FADE(InKind.RANDOM_FADE, OutKind.FADE),

        /** 打字机出现后退格消失。 */
        TYPEWRITER_BACKSPACE(InKind.TYPEWRITER, OutKind.BACKSPACE),

        /** 打字机出现后双向退格消失。 */
        TYPEWRITER_BACKSPACE_BOTH(InKind.TYPEWRITER, OutKind.BACKSPACE_BOTH),

        /** 打字机出现后自然淡出。 */
        TYPEWRITER_FADE(InKind.TYPEWRITER, OutKind.FADE),

        /** 整段缓慢放大出现。 */
        GROW_SLOW(InKind.SCALE_UP_SLOW, OutKind.FADE),

        /** 整行自上方滑下出现。 */
        WHOLE_SLIDE_DOWN(InKind.WHOLE_SLIDE_DOWN, OutKind.FADE),

        /** 整行自中心向外扩散出现。 */
        WHOLE_CENTER_DIFFUSE(InKind.WHOLE_CENTER_DIFFUSE, OutKind.FADE),

        /**
         * 落地砸字，文字受重力加速坠向地面，触地压扁回弹后呼吸滞留并缓慢缩小消失。
         * <p>需配合 {@link TextUtil#spawnOnGround} 提供地面高度，普通生成会退化为原地压扁回弹。
         */
        GROUND_SMASH(InKind.GROUND_DROP, OutKind.SHRINK_AWAY),

        /**
         * 先原地正常显示，消失阶段再从基准点竖直坠向地面并弹跳翻滚至平躺淡出。
         * <p>需配合 {@link TextUtil#spawnOnGround} 提供地面高度，普通生成会退化为原地滚落。
         */
        MITA_SCROLL(InKind.MITA_ROLL, OutKind.FADE),
        ;

        /** 出现阶段的动画类别。 */
        public enum InKind {
            NONE,
            SCALE_UP, SCALE_X_UP, SCALE_Y_UP,
            SCALE_DOWN, SCALE_X_DOWN, SCALE_Y_DOWN,
            SCALE_RANDOM, SCALE_X_PULSE, SCALE_Y_PULSE,
            TRANSLATE_DOWN, TRANSLATE_UP, TRANSLATE_RANDOM_V, TRANSLATE_FORWARD, TRANSLATE_LEFT,
            ROTATE_Y_NEG, ROTATE_Y_POS, ROTATE_Y_RANDOM,
            ROTATE_X_NEG, ROTATE_X_POS, ROTATE_X_RANDOM,
            ROTATE_Z_NEG, ROTATE_Z_POS, ROTATE_Z_RANDOM,
            OBFUSCATE_DECODE,
            CENTER_TYPEWRITER, CENTER_DIFFUSE_FADE, RANDOM_FADE,
            /** 消失阶段按自由落体与弹跳轨迹滚落。 */
            MITA_ROLL,
            TYPEWRITER,
            SCALE_UP_SLOW,
            WHOLE_SLIDE_DOWN, WHOLE_CENTER_DIFFUSE,
            /** 受重力坠向目标地面。 */
            GROUND_DROP
        }

        /** 消失阶段的动画类别。 */
        public enum OutKind {
            FADE,
            OBFUSCATE,
            BACKSPACE,
            BACKSPACE_BOTH,
            CENTER_DIFFUSE_FADE,
            CENTER_TYPEWRITER,
            RANDOM_FADE,
            /** 缩小至零后消失。 */
            SHRINK_AWAY
        }

        private final InKind in;
        private final OutKind out;

        Style(InKind in, OutKind out) {
            this.in = in;
            this.out = out;
        }

        public InKind in() {
            return in;
        }

        public OutKind out() {
            return out;
        }

        public boolean centerStaggered() {
            return in == InKind.CENTER_TYPEWRITER
                    || in == InKind.CENTER_DIFFUSE_FADE
                    || in == InKind.WHOLE_CENTER_DIFFUSE
                    || out == OutKind.CENTER_DIFFUSE_FADE
                    || out == OutKind.CENTER_TYPEWRITER;
        }

        public boolean randomStaggered() {
            return in == InKind.SCALE_RANDOM
                    || in == InKind.TRANSLATE_RANDOM_V
                    || in == InKind.ROTATE_Y_RANDOM
                    || in == InKind.ROTATE_X_RANDOM
                    || in == InKind.ROTATE_Z_RANDOM
                    || in == InKind.RANDOM_FADE
                    || out == OutKind.RANDOM_FADE;
        }

        public boolean staggeredIn() {
            return in != InKind.NONE;
        }

        /** 按数据包编号 0 到 35 查找样式，越界时回退到 {@link #POP_SCALE}。 */
        public static Style byDatapackNumber(int styleNumber) {
            Style[] table = NUMBERED;
            if (styleNumber < 0 || styleNumber >= table.length) {
                return POP_SCALE;
            }
            return table[styleNumber];
        }

        private static final Style[] NUMBERED = {
                POP_SCALE, POP_STRETCH_X, POP_STRETCH_Y,
                SHRINK_IN, SQUASH_X_IN, SQUASH_Y_IN,
                RANDOM_SCALE_IN, RANDOM_STRETCH_IN, RANDOM_SQUASH_IN,
                PULSE_X_IN, PULSE_Y_IN,
                DROP_DOWN_IN, FLOAT_UP_IN, RANDOM_SLIDE_IN,
                FORWARD_IN, SLIDE_LEFT_IN,
                FLIP_LEFT_IN, FLIP_RIGHT_IN, FLIP_RANDOM_Y_IN, FLIP_UP_IN, FLIP_DOWN_IN, FLIP_RANDOM_X_IN,
                SPIN_LEFT_IN, SPIN_RIGHT_IN, SPIN_RANDOM_IN,
                DECODE_IN, OBFUSCATE_OUT, DECODE_IN_OBFUSCATE_OUT,
                CENTER_IN_CENTER_OUT, CENTER_FADE_IN_CENTER_OUT, CENTER_FADE_IN_CENTER_FADE_OUT,
                RANDOM_FADE_IN_CENTER_OUT, CENTER_IN_RANDOM_OUT, RANDOM_FADE_IN_RANDOM_OUT,
                RANDOM_FADE_IN_CENTER_FADE_OUT, CENTER_FADE_IN_RANDOM_OUT
        };

        public static int numberedCount() {
            return NUMBERED.length;
        }
    }

    // ===== 插值计算 =====

    /** 悬浮文本动画的纯数学插值核心，不依赖 Bukkit，所有方法对非法入参均返回安全值。 */
    public static final class Anim {

        private Anim() {
        }

        /** 单字基准间距，按整体缩放倍率放大。 */
        public static final double CHAR_PITCH_BASE = 0.228d;

        /** 速度基准值，逐字间隔按 {@code 3 * 100 / speed} 计算。 */
        public static final int SPEED_BASE = 100;

        public static final int SPEED_BASE_TICKS = 3;

        public static final int DEFAULT_STAY_TICKS = 55;

        public static final int IN_FRAMES_MAX = 20;

        public static final int OUT_FRAMES = 15;

        public static final int FALL_FRAMES = 12;

        public static final int IMPACT_FRAMES = 8;

        public static final int SHRINK_OUT_FRAMES = 22;

        public static final double IMPACT_SQUASH_Y = 0.55d;

        public static final double IMPACT_SQUASH_XZ = 1.22d;

        public static final double IMPACT_BOUNCE_Y = 1.18d;

        public static final double IMPACT_BOUNCE_XZ = 0.88d;

        public static final double BREATHE_AMPLITUDE = 0.03d;

        public static final int BREATHE_PERIOD_TICKS = 40;

        public static final double TREMBLE_AMPLITUDE = 0.035d;

        public static final int TREMBLE_STEP_FRAMES = 1;

        /** 最大下落高度上限，避免高空生成导致动画过长。 */
        public static final double MAX_FALL_HEIGHT = 24d;

        /** 滚落初速度下限，用于制造同排字符下落时的轻微参差。 */
        public static final double SCROLL_LIFT_MIN = 0.02d;

        public static final double SCROLL_LIFT_MAX = 0.10d;

        public static final double SCROLL_GRAVITY = 0.045d;

        /** 每次触地反弹后的竖直速度衰减系数。 */
        public static final double SCROLL_BOUNCE_DAMPING = 0.42d;

        /** 触地反弹速度低于该阈值时进入静止贴地状态。 */
        public static final double SCROLL_REST_VELOCITY = 0.06d;

        /** 下落弹跳期间单字横向漂移速度上限，静止后锁死。 */
        public static final double SCROLL_DRIFT_MAX = 0.55d;

        /** 每次触地后的横向漂移衰减系数。 */
        public static final double SCROLL_DRIFT_DAMPING = 0.35d;

        /** 落地躺倒俯仰角的每字随机浮动幅度。 */
        public static final float SCROLL_LIE_JITTER = 24f;

        /** 落地后绕 Y 轴的每字随机偏航幅度。 */
        public static final float SCROLL_LIE_YAW_JITTER = 30f;

        /** 空中下落阶段额外翻滚圈数上限。 */
        public static final int SCROLL_TUMBLE_MAX_TURNS = 2;

        /** 落地平躺时的基准俯仰角。 */
        public static final float SCROLL_LIE_PITCH = -88f;

        /** 滚落静止后的停留刻数，随后线性淡出。 */
        public static final int SCROLL_REST_TICKS = 30;

        public static final int SCROLL_FADE_FRAMES = 15;

        // ===== 时间与错峰 =====

        /** 计算逐字启动间隔刻数，至少为 1 刻。 */
        public static int staggerTicks(int speed) {
            int effective = speed <= 0 ? SPEED_BASE : speed;
            int ticks = (int) Math.floor(SPEED_BASE_TICKS * (double) SPEED_BASE / effective);
            return Math.max(1, ticks);
        }

        /** 估算动画总刻数，包含错峰、出现、滞留与消失阶段。 */
        public static int totalTicks(int charCount, int speed, int stayTicks, int inFrames, boolean hasOut) {
            int count = Math.max(1, charCount);
            int stay = stayTicks < 0 ? DEFAULT_STAY_TICKS : stayTicks;
            int in = Math.max(1, inFrames);
            int out = hasOut ? OUT_FRAMES : 0;
            return (count - 1) * staggerTicks(speed) + in + stay + out;
        }

        /** 按风格计算动画总刻数，落地与滚落样式会计入下落阶段时长。 */
        public static int totalTicksOf(Style style, int charCount, int speed,
                                       int stayTicks, double fallHeight) {
            Style eff = style == null ? Style.PLAIN_FADE : style;
            int count = Math.max(1, charCount);
            int stay = stayTicks < 0 ? DEFAULT_STAY_TICKS : stayTicks;
            int stagger = (count - 1) * staggerTicks(speed);

            if (eff == Style.GROUND_SMASH) {
                return stagger + fallFramesFor(fallHeight) + IMPACT_FRAMES
                        + stay + SHRINK_OUT_FRAMES;
            }
            if (eff == Style.MITA_SCROLL) {
                int in = 8;
                return stagger + in + stay + scrollRollTicksFor(fallHeight);
            }
            int in = eff.in() == Style.InKind.NONE ? 1 : 8;
            int out = eff.out() == Style.OutKind.SHRINK_AWAY
                    ? SHRINK_OUT_FRAMES
                    : (eff.out() == Style.OutKind.FADE || eff.out() == Style.OutKind.OBFUSCATE
                            ? OUT_FRAMES : 0);
            return stagger + in + stay + out;
        }

        /** 按下落高度计算下落帧数，受 {@link #MAX_FALL_HEIGHT} 封顶。 */
        public static int fallFramesFor(double fallHeight) {
            double h = Math.max(0d, Math.min(fallHeight, MAX_FALL_HEIGHT));
            return (int) Math.max(4d, Math.round(h));
        }

        /** 计算第 {@code index} 个字符的启动刻数，支持顺序、中心扩散与确定性随机三种错峰方式。 */
        public static int startTickOf(int index, int count, Style style, int speed, long seed) {
            int total = Math.max(1, count);
            int safeIndex = (index < 0 || index >= total) ? 0 : index;
            int step = staggerTicks(speed);

            if (style != null && style.centerStaggered()) {
                double center = (total - 1) / 2d;
                int distance = (int) Math.round(Math.abs(safeIndex - center));
                return distance * step;
            }
            if (style != null && style.randomStaggered()) {
                return Math.floorMod(mix(safeIndex, seed), total) * step;
            }
            return safeIndex * step;
        }

        private static int mix(int index, long seed) {
            long x = index * 0x9E3779B97F4A7C15L ^ seed * 0xC2B2AE3D27D4EB4FL;
            x ^= (x >>> 29);
            x *= 0xBF58476D1CE4E5B9L;
            x ^= (x >>> 32);
            return (int) (x & 0x7FFFFFFFL);
        }

        /** 计算出现阶段 0 到 1 的过冲缓动进度。 */
        public static double inProgress(int frame, int frames) {
            if (frames <= 1) {
                return 1d;
            }
            double t = frame / (double) (frames - 1);
            if (t <= 0d) {
                return 0d;
            }
            if (t >= 1d) {
                return 1d;
            }
            double s = 1.70158d * 1.033d;
            double p = t - 1d;
            return 1d + (s + 1d) * p * p * p + s * p * p;
        }

        /** 计算消失阶段 1 到 0 的线性衰减进度。 */
        public static double outProgress(int frame, int frames) {
            if (frames <= 0) {
                return 0d;
            }
            double t = frame / (double) frames;
            if (t <= 0d) {
                return 1d;
            }
            if (t >= 1d) {
                return 0d;
            }
            return 1d - t;
        }

        /** 计算字符在整行中的归一化中心距离，中心为 0，两端为 1。 */
        public static double centerWeight(int index, int count) {
            if (count <= 1) {
                return 0d;
            }
            double center = (count - 1) / 2d;
            double maxDistance = Math.max(center, 1d);
            double w = Math.abs(index - center) / maxDistance;
            return clamp01(w);
        }

        // ===== 落地与滚落曲线 =====

        /** 计算自由落体 0 到 1 的加速下落进度。 */
        public static double fallProgress(int frame, int frames) {
            if (frames <= 0) {
                return 1d;
            }
            double t = clamp01(frame / (double) frames);
            return t * t;
        }

        /** 计算落地冲击阶段的 Y 轴缩放曲线，依次完成压扁、回弹过冲与复原。 */
        public static double impactScaleY(int frame, int frames) {
            if (frames <= 0) {
                return 1d;
            }
            double t = clamp01(frame / (double) frames);
            if (t <= 0.25d) {
                double s = t / 0.25d;
                return 1d - (1d - IMPACT_SQUASH_Y) * (2d * s - s * s);
            }
            if (t <= 0.60d) {
                double s = (t - 0.25d) / 0.35d;
                double eased = s * (2d - s);
                return IMPACT_SQUASH_Y + (IMPACT_BOUNCE_Y - IMPACT_SQUASH_Y) * eased;
            }
            double s = (t - 0.60d) / 0.40d;
            double eased = s * (2d - s);
            return IMPACT_BOUNCE_Y + (1d - IMPACT_BOUNCE_Y) * eased;
        }

        /** 计算落地冲击阶段的 X/Z 轴反向缩放，与 Y 轴配合保持体积感。 */
        public static double impactScaleXZ(int frame, int frames) {
            if (frames <= 0) {
                return 1d;
            }
            double t = clamp01(frame / (double) frames);
            if (t <= 0.25d) {
                double s = t / 0.25d;
                return 1d + (IMPACT_SQUASH_XZ - 1d) * (2d * s - s * s);
            }
            if (t <= 0.60d) {
                double s = (t - 0.25d) / 0.35d;
                double eased = s * (2d - s);
                return IMPACT_SQUASH_XZ + (IMPACT_BOUNCE_XZ - IMPACT_SQUASH_XZ) * eased;
            }
            double s = (t - 0.60d) / 0.40d;
            double eased = s * (2d - s);
            return IMPACT_BOUNCE_XZ + (1d - IMPACT_BOUNCE_XZ) * eased;
        }

        /** 计算滞留期的平滑呼吸缩放系数。 */
        public static double breatheScale(int stayFrame) {
            if (BREATHE_PERIOD_TICKS <= 0) {
                return 1d;
            }
            double phase = (stayFrame % BREATHE_PERIOD_TICKS) / (double) BREATHE_PERIOD_TICKS;
            double wave = (1d - Math.cos(phase * Math.PI * 2d)) / 2d; 
            return 1d - BREATHE_AMPLITUDE * wave;
        }

        /** 计算消失阶段的 smoothstep 缓慢缩小进度。 */
        public static double shrinkProgress(int frame, int frames) {
            if (frames <= 0) {
                return 0d;
            }
            double t = clamp01(frame / (double) frames);
            double eased = t * t * (3d - 2d * t); 
            return 1d - eased;
        }

        /** 按帧、轴与种子生成确定性伪随机颤抖偏移，范围在 {@code [-amplitude, +amplitude]} 内。 */
        public static double trembleOffset(int frame, int axis, long seed, double amplitude) {
            if (amplitude <= 0d) {
                return 0d;
            }
            int step = TREMBLE_STEP_FRAMES <= 0 ? 1 : TREMBLE_STEP_FRAMES;
            int slot = frame / step; 
            double unit = unitOf(slot, axis + 11, seed); 
            return (unit * 2d - 1d) * amplitude;         
        }

        /** 按字符下标在亮红到暗红之间线性插值，返回 ARGB 颜色。 */
        public static int angryRedAt(int index, int count) {
            double t = count <= 1 ? 0d : clamp01(index / (double) (count - 1));
            int r = (int) Math.round(255 + (128 - 255) * t);
            int g = (int) Math.round(72 + (16 - 72) * t);
            int b = (int) Math.round(40 + (16 - 40) * t);
            return argb(255, r, g, b);
        }

        public static int argb(int a, int r, int g, int b) {
            return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
        }

        /** 将基色按字符下标向暗端线性压暗，返回 ARGB 颜色。 */
        public static int shadeToward(int index, int count, int argb, double darken) {
            double t = count <= 1 ? 0d : clamp01(index / (double) (count - 1));
            double keep = 1d - clamp01(darken) * t;
            int r = (int) Math.round(((argb >> 16) & 0xFF) * keep);
            int g = (int) Math.round(((argb >> 8) & 0xFF) * keep);
            int b = (int) Math.round((argb & 0xFF) * keep);
            return argb(255, r, g, b);
        }

        /** 从 {@code fromY - 1} 向下查找首个实心方块高度，未命中时返回 {@code fallbackY}。 */
        public static int groundLevelY(int fromY, int minY, int fallbackY,
                                       java.util.function.IntPredicate solid) {
            if (solid == null || fromY <= minY) {
                return fallbackY;
            }
            for (int y = fromY - 1; y >= minY; y--) {
                if (solid.test(y)) {
                    return y;
                }
            }
            return fallbackY;
        }

        /** 计算下落过程中指定帧的 Y 坐标。 */
        public static double yAt(double startY, double groundY, int frame, int frames) {
            double p = fallProgress(frame, frames);
            return startY + (groundY - startY) * p;
        }

        // ===== 滚落物理 =====

        /**
         * 兼容保留接口，当前样式为纯竖直下落，恒返回 0。
         * @deprecated 不再使用水平初速度
         */
        @Deprecated
        public static double scrollSpeedOf(int index, long seed) {
            return 0d;
        }

        /** 计算单字竖直初速度，用于制造同排字符的下落参差。 */
        public static double scrollLiftOf(int index, long seed) {
            double u = unitOf(Math.max(0, index), 2, seed);
            return SCROLL_LIFT_MIN + (SCROLL_LIFT_MAX - SCROLL_LIFT_MIN) * u;
        }

        /** 计算单字下落弹跳期间的横向漂移初速度。 */
        public static double scrollDriftOf(int index, long seed) {
            double u = unitOf(Math.max(0, index), 5, seed);
            return SCROLL_DRIFT_MAX * 0.16d * u;
        }

        /** 计算单字横向漂移方向角，范围在 {@code [0, 2π)} 内。 */
        public static double scrollDriftAngleOf(int index, long seed) {
            return unitOf(Math.max(0, index), 6, seed) * Math.PI * 2d;
        }

        /** 计算单字落地平躺时的固定俯仰角。 */
        public static float scrollLiePitchOf(int index, long seed) {
            double u = unitOf(Math.max(0, index), 7, seed) * 2d - 1d;  
            return SCROLL_LIE_PITCH + (float) (u * SCROLL_LIE_JITTER);
        }

        /** 计算单字落地后的固定偏航角。 */
        public static float scrollLieYawOf(int index, long seed) {
            double u = unitOf(Math.max(0, index), 8, seed) * 2d - 1d;  
            return (float) (u * SCROLL_LIE_YAW_JITTER);
        }

        /** 计算单字空中下落阶段的额外翻滚圈数。 */
        public static int scrollTurnsOf(int index, long seed) {
            double u = unitOf(Math.max(0, index), 9, seed);
            return (int) Math.round(u * SCROLL_TUMBLE_MAX_TURNS);
        }

        /**
         * 兼容保留接口，当前样式为纯竖直下落，恒返回 0。
         * @deprecated 不再使用水平方向角
         */
        @Deprecated
        public static double scrollAngleOf(int index, long seed) {
            return 0d;
        }

        /** 迭代积分单字在 0 到 {@code frame} 刻内的弹跳、漂移与翻滚轨迹，返回 {@code [x, z, y, pitch, yaw, restingAt]}。 */
        public static double[] scrollTrackAt(int index, long seed, int frame,
                                             double startY, double groundY, double liftVy,
                                             int maxFrames) {
            int idx = Math.max(0, index);
            double driftSpeed = scrollDriftOf(idx, seed);
            double driftAngle = scrollDriftAngleOf(idx, seed);
            double vx = Math.cos(driftAngle) * driftSpeed;
            double vz = Math.sin(driftAngle) * driftSpeed;

            double vy = liftVy;
            double y = startY;
            double x = 0d;
            double z = 0d;
            int f = Math.max(0, Math.min(frame, Math.max(1, maxFrames)));
            boolean resting = false;
            int restingAt = -1;

            double drop = Math.max(1e-6d, startY - groundY);
            int turns = scrollTurnsOf(idx, seed);
            int fallFrames = Math.max(1, (int) Math.ceil(
                    Math.sqrt(2d * drop / Math.max(1e-6d, SCROLL_GRAVITY))));

            for (int i = 0; i < f; i++) {
                if (resting) {
                    continue;
                }
                vy -= SCROLL_GRAVITY;
                y += vy;
                x += vx;
                z += vz;
                if (y <= groundY) {
                    y = groundY;
                    vy = -vy * SCROLL_BOUNCE_DAMPING;
                    vx *= SCROLL_DRIFT_DAMPING;
                    vz *= SCROLL_DRIFT_DAMPING;
                    if (Math.abs(vy) < SCROLL_REST_VELOCITY) {
                        vy = 0d;
                        vx = 0d;
                        vz = 0d;
                        resting = true;
                        restingAt = i + 1;
                    }
                }
            }

            float liePitch = scrollLiePitchOf(idx, seed);
            float lieYaw = scrollLieYawOf(idx, seed);
            double pitch;
            double yaw;
            if (resting || y <= groundY + 1e-6d) {
                pitch = liePitch;
                yaw = lieYaw;
            } else {
                double progress = Math.max(0d, Math.min(1d, f / (double) fallFrames));
                double tumble = -turns * 360d * (1d - progress);
                pitch = liePitch + tumble;
                yaw = lieYaw * progress;
            }
            return new double[]{x, z, y, pitch, yaw, restingAt};
        }

        /** 兼容旧签名，等价于从 {@code groundDrop} 下落到 {@code y = 0}。 */
        public static double[] scrollStateAt(int index, long seed, int frame,
                                             double groundDrop, int maxFrames) {
            return scrollTrackAt(index, seed, frame, Math.max(0d, groundDrop), 0d,
                    scrollLiftOf(index, seed), maxFrames);
        }

        /** 计算滚落阶段的总时长上界，用于动画总时长估算与兜底回收。 */
        public static int scrollRollTicksFor(double fallDistance) {
            double h = clampScrollFall(fallDistance);
            double g = Math.max(1e-6d, SCROLL_GRAVITY);
            double fall = Math.sqrt(2d * h / g);
            double bounce = fall * 2d * SCROLL_BOUNCE_DAMPING
                    / Math.max(1e-6d, 1d - SCROLL_BOUNCE_DAMPING);
            int motion = (int) Math.ceil(fall + bounce) + 12;
            return Math.max(12, motion) + SCROLL_REST_TICKS + SCROLL_FADE_FRAMES;
        }

        /** 将下落距离限制在 {@link #MAX_FALL_HEIGHT} 内，使渲染与时长预算口径一致。 */
        public static double clampScrollFall(double fallDistance) {
            return Math.max(0d, Math.min(fallDistance, MAX_FALL_HEIGHT));
        }

        /**
         * 兼容保留接口，当前样式为纯竖直下落，恒返回 0。
         * @deprecated 不再使用水平速度查询
         */
        @Deprecated
        public static double scrollVelocityX(int index, long seed, int frame) {
            return 0d;
        }

        /** 计算滚落静止后的线性淡出不透明度，从 1 降至 0。 */
        public static double scrollFadeOpacity(int restFrame) {
            int f = Math.max(0, restFrame);
            if (f >= SCROLL_FADE_FRAMES) {
                return 0d;
            }
            return 1d - f / (double) SCROLL_FADE_FRAMES;
        }

        /** 计算指定轴的缩放分量，结果不低于 0.01 以防展示实体被客户端剔除。 */
        public static double scale(Style.InKind kind, double p, int axis, int index, long seed) {
            double progress = clamp01(p);
            double base = switch (kind) {
                case SCALE_UP, SCALE_DOWN, SCALE_RANDOM, SCALE_UP_SLOW, WHOLE_CENTER_DIFFUSE -> progress;
                case SCALE_X_UP, SCALE_X_DOWN, SCALE_X_PULSE -> axis == 0 ? progress : 1d;
                case SCALE_Y_UP, SCALE_Y_DOWN, SCALE_Y_PULSE -> axis == 1 ? progress : 1d;
                default -> 1d;
            };
            if (kind == Style.InKind.SCALE_RANDOM) {
                double jitter = 0.35d + 0.65d * unitOf(index, axis, seed);
                base = progress + (1d - progress) * jitter * (1d - progress);
            }
            if (axis == 2 && kind != Style.InKind.SCALE_UP
                    && kind != Style.InKind.SCALE_DOWN
                    && kind != Style.InKind.SCALE_RANDOM
                    && kind != Style.InKind.SCALE_UP_SLOW
                    && kind != Style.InKind.WHOLE_CENTER_DIFFUSE) {
                return 1d;
            }
            return Math.max(0.01d, base);
        }

        /** 计算指定轴的位移分量。 */
        public static double translation(Style.InKind kind, double p, int axis, int index, long seed) {
            double progress = clamp01(p);
            double remaining = 1d - progress; 

            return switch (kind) {
                case TRANSLATE_DOWN -> axis == 1 ? 1.5d * remaining : 0d;
                case TRANSLATE_UP -> axis == 1 ? -1.5d * remaining : 0d;
                case TRANSLATE_RANDOM_V -> axis == 1
                        ? (unitOf(index, 0, seed) < 0.5d ? 1.5d : -1.5d) * remaining
                        : 0d;
                case TRANSLATE_FORWARD -> axis == 2 ? 1.2d * remaining : 0d;
                case TRANSLATE_LEFT -> axis == 0 ? -1.2d * remaining : 0d;
                case WHOLE_SLIDE_DOWN -> axis == 1 ? 2.0d * remaining : 0d;
                case CENTER_DIFFUSE_FADE, WHOLE_CENTER_DIFFUSE -> 0d;
                case GROUND_DROP -> 0d;
                default -> 0d;
            };
        }

        /** 计算绕指定轴的旋转角度。 */
        public static double rotationDegrees(Style.InKind kind, double p, int axis, int index, long seed) {
            double remaining = 1d - clamp01(p);
            return switch (kind) {
                case ROTATE_Y_NEG -> axis == 1 ? -90d * remaining : 0d;
                case ROTATE_Y_POS -> axis == 1 ? 90d * remaining : 0d;
                case ROTATE_Y_RANDOM -> axis == 1
                        ? (unitOf(index, 0, seed) < 0.5d ? -90d : 90d) * remaining
                        : 0d;
                case ROTATE_X_NEG -> axis == 0 ? -90d * remaining : 0d;
                case ROTATE_X_POS -> axis == 0 ? 90d * remaining : 0d;
                case ROTATE_X_RANDOM -> axis == 0
                        ? (unitOf(index, 0, seed) < 0.5d ? -90d : 90d) * remaining
                        : 0d;
                case ROTATE_Z_NEG -> axis == 2 ? -180d * remaining : 0d;
                case ROTATE_Z_POS -> axis == 2 ? 180d * remaining : 0d;
                case ROTATE_Z_RANDOM -> axis == 2
                        ? (unitOf(index, 0, seed) < 0.5d ? -180d : 180d) * remaining
                        : 0d;
                default -> 0d;
            };
        }

        /** 将 0 到 1 的进度映射为展示实体使用的 0 到 255 透明度。 */
        public static int opacity(double progress) {
            int value = (int) Math.round(clamp01(progress) * 255d);
            return Math.max(0, Math.min(255, value));
        }

        public static double clamp01(double value) {
            if (Double.isNaN(value)) {
                return 0d;
            }
            if (value < 0d) {
                return 0d;
            }
            if (value > 1d) {
                return 1d;
            }
            return value;
        }

        public static double unitOf(int index, int axis, long seed) {
            int h = mix(index * 31 + axis, seed);
            return (h & 0x7FFFFFFFL) / (double) 0x7FFFFFFFL;
        }
    }

    // ===== 实体载体与文本池 =====

    /** 单段文本允许的最大字符数。 */
    public static final int MAX_CHARS = 24;

    public static final double CHAR_PITCH = Anim.CHAR_PITCH_BASE;

    private static final float VIEW_RANGE = 8f;

    /** 悬浮文本外观配置，封装颜色、渐变、泛光、颤抖与加粗选项。 */
    public record Look(int colorArgb, boolean gradient, boolean glow, int glowArgb,
                       boolean tremble, boolean bold) {

        public static final Look PLAIN = new Look(0, false, false, 0, false, false);

        public static final Look ANGRY = new Look(0, false, false, 0, true, false);

        public static final Look HOLY = new Look(0, false, true, 0, false, false);

        public static final Look ANGRY_BOLD = new Look(0, false, false, 0, true, true);

        public static final Look HOLY_BOLD = new Look(0, false, true, 0, false, true);

        public static Look glowing(int argb) {
            return new Look(argb, false, true, 0, false, false);
        }

        public static Look glowOf(int argb) {
            return glowing(argb);
        }

        public static Look colored(int argb) {
            return new Look(argb, false, false, 0, false, false);
        }

        public static Look gradient(int argb) {
            return new Look(argb, true, false, 0, false, false);
        }

        public static Look gradientOf(int argb) {
            return gradient(argb);
        }

        public Look(int colorArgb, boolean gradient, boolean glow, int glowArgb, boolean tremble) {
            this(colorArgb, gradient, glow, glowArgb, tremble, false);
        }

        public Look withTremble() {
            return new Look(colorArgb, gradient, glow, glowArgb, true, bold);
        }

        public Look withGlow() {
            return new Look(colorArgb, gradient, true, glowArgb, tremble, bold);
        }

        public Look withGradient() {
            return new Look(colorArgb, true, glow, glowArgb, tremble, bold);
        }

        public Look withBold() {
            return new Look(colorArgb, gradient, glow, glowArgb, tremble, true);
        }

        public Look withColor(int argb) {
            return new Look(argb, gradient, glow, glowArgb, tremble, bold);
        }

        public int effectiveGlowArgb() {
            return glowArgb != 0 ? glowArgb : colorArgb;
        }
    }

    /** 单段悬浮文本的运行期句柄，持有全部字符展示实体并按刻更新变换，所有方法均须在主线程调用。 */
    public static final class Instance {

        private final String text;
        private final Style style;
        private final long seed;
        private final int speed;
        private final int stayTicks;
        private final float scale;
        private final int inFrames;

        private final int[] startTicks;

        private final float groundDrop;

        private final float[] groundRestPerChar;

        private final Look look;

        private final List<TextDisplay> chars = new ArrayList<>();

        private int tick;

        private boolean finished;

        private Instance(String text, Style style, long seed, int speed,
                         int stayTicks, float scale, int inFrames,
                         int[] startTicks, float groundDrop, float[] groundRestPerChar,
                         Look look) {
            this.text = text;
            this.style = style;
            this.seed = seed;
            this.speed = speed;
            this.stayTicks = stayTicks;
            this.scale = scale;
            this.inFrames = inFrames;
            this.startTicks = startTicks;
            this.groundDrop = groundDrop;
            this.groundRestPerChar = groundRestPerChar;
            this.look = look == null ? Look.PLAIN : look;
        }

        public Look look() {
            return look;
        }

        public int charCount() {
            return chars.size();
        }

        public boolean isFinished() {
            return finished;
        }

        public int entityCount() {
            return chars.size();
        }

        public int totalTicks() {
            return Anim.totalTicksOf(style, chars.size(), speed, stayTicks, maxFallDistance());
        }

        private float maxFallDistance() {
            if (style == Style.MITA_SCROLL) {
                float max = 0f;
                if (groundRestPerChar != null) {
                    for (int i = 0; i < groundRestPerChar.length; i++) {
                        max = Math.max(max, Math.abs(groundRestPerChar[i]));
                    }
                }
                return (float) Anim.clampScrollFall(max);
            }
            if (style != Style.GROUND_SMASH) {
                return 0f;
            }
            float max = Math.max(0f, groundDrop);
            if (groundRestPerChar != null) {
                for (int i = 0; i < groundRestPerChar.length; i++) {
                    max = Math.max(max, groundDrop + groundRestPerChar[i]);
                }
            }
            return Math.max(0f, max);
        }
    }

    /** 在指定位置生成一段悬浮文本，须在主线程调用。 */
    public static Instance spawn(Location origin, float facing, String rawText,
                                 Style style, int speed, int stay, float scale) {
        return spawnInternal(origin, facing, rawText, style, speed, stay, scale, 0f,
                null, null, Look.PLAIN);
    }

    /** 在指定位置生成带外观配置的悬浮文本。 */
    public static Instance spawn(Location origin, float facing, String rawText,
                                 Style style, int speed, int stay, float scale, Look look) {
        return spawnInternal(origin, facing, rawText, style, speed, stay, scale, 0f,
                null, null, look);
    }

    /** 生成会落向真实地面的悬浮文本，按字符位置向下查找实心地面高度，须在主线程调用。 */
    public static Instance spawnOnGround(Location origin, float facing, String rawText,
                                         Style style, int speed, int stay, float scale,
                                         double groundOffset) {
        return spawnOnGround(origin, facing, rawText, style, speed, stay, scale, groundOffset, Look.PLAIN);
    }

    /** 生成带外观配置的地面落点悬浮文本。 */
    public static Instance spawnOnGround(Location origin, float facing, String rawText,
                                         Style style, int speed, int stay, float scale,
                                         double groundOffset, Look look) {
        if (origin == null || origin.getWorld() == null) {
            return null;
        }
        World world = origin.getWorld();
        double offset = groundOffset <= 0d ? 4d : groundOffset;
        double capped = Math.min(offset, Anim.MAX_FALL_HEIGHT);

        boolean raisedSpawn = style == Style.GROUND_SMASH;
        double spawnY = raisedSpawn ? origin.getY() + capped : origin.getY();
        int startY = (int) Math.floor(spawnY);
        int minY = world.getMinHeight();

        String[] probe = splitGlyphs(rawText == null ? "" : rawText);
        int count = Math.min(Math.max(1, probe.length), MAX_CHARS);
        float[] drops = new float[count];
        float[] rests = new float[count];
        for (int i = 0; i < count; i++) {
            int bx = (int) Math.floor(origin.getX());
            int bz = (int) Math.floor(origin.getZ());
            int floorY = Anim.groundLevelY(startY, minY, startY,
                    y -> world.getBlockAt(bx, y, bz).isSolid());
            double restAbs = (floorY == startY) ? (origin.getY()) : (floorY + 1d);
            rests[i] = (float) (restAbs - origin.getY());
            drops[i] = (float) Math.max(0d, spawnY - restAbs);
        }
        return spawnInternal(origin, facing, rawText, style, speed, stay, scale,
                (float) capped, drops, rests, look);
    }

    private static Instance spawnInternal(Location origin, float facing, String rawText,
                                          Style style, int speed, int stay, float scale,
                                          float groundOffset, float[] groundDrops,
                                          float[] groundRests, Look look) {
        if (origin == null || origin.getWorld() == null) {
            return null;
        }
        World world = origin.getWorld();
        String text = rawText == null ? "" : rawText;
        if (text.isBlank()) {
            return null;
        }
        String[] glyphs = splitGlyphs(text);
        if (glyphs.length == 0) {
            return null;
        }
        if (glyphs.length > MAX_CHARS) {
            String[] trimmed = new String[MAX_CHARS];
            System.arraycopy(glyphs, 0, trimmed, 0, MAX_CHARS);
            glyphs = trimmed;
        }

        Style effStyle = style == null ? Style.PLAIN_FADE : style;
        int effSpeed = speed <= 0 ? Anim.SPEED_BASE : speed;
        int effStay = stay < 0 ? Anim.DEFAULT_STAY_TICKS : stay;
        float effScale = scale <= 0f ? 1f : scale;
        int inFrames = inFramesOf(effStyle);

        long seed = text.hashCode() * 31L + glyphs.length;
        int[] starts = new int[glyphs.length];
        for (int i = 0; i < glyphs.length; i++) {
            starts[i] = Anim.startTickOf(i, glyphs.length, effStyle, effSpeed, seed);
        }

        float drop = effStyle == Style.GROUND_SMASH ? groundOffset : 0f;
        float[] rests = (effStyle == Style.GROUND_SMASH || effStyle == Style.MITA_SCROLL)
                ? groundRests : null;
        Look effLook = look == null ? Look.PLAIN : look;

        Instance instance = new Instance(text, effStyle, seed, effSpeed, effStay, effScale,
                inFrames, starts, drop, rests, effLook);

        double pitch = CHAR_PITCH * effScale;
        double centerOffset = (glyphs.length - 1) / 2d * pitch;
        double yawRad = Math.toRadians(facing);
        double rightX = Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        try {
            final int glyphCount = glyphs.length;
            for (int i = 0; i < glyphCount; i++) {
                double spawnY = drop > 0f ? drop : 0d;
                Location at = origin.clone().add(
                        rightX * (i * pitch - centerOffset),
                        spawnY,
                        rightZ * (i * pitch - centerOffset));
                final String glyph = glyphs[i];
                final int glyphIndex = i;

                TextDisplay display = world.spawn(at, TextDisplay.class, entity -> {
                    applyTextAppearance(entity, glyph, glyphIndex, glyphCount, effLook);
                    entity.setBillboard(billboardFor(false));
                    entity.setAlignment(TextDisplay.TextAlignment.CENTER);
                    entity.setDefaultBackground(false);
                    entity.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
                    entity.setSeeThrough(true);
                    entity.setShadowed(false);
                    entity.setViewRange(VIEW_RANGE);
                    entity.setInterpolationDuration(0);
                    entity.setTeleportDuration(0);
                    entity.setTextOpacity((byte) 0);
                });
                display.setRotation(facing, 0f);
                instance.chars.add(display);
            }
        } catch (Throwable failure) {
            retire(instance);
            return null;
        }
        return instance;
    }

    /** 将外观配置写入单个字符展示实体，按基色、渐变、泛光与加粗依次叠加。 */
    private static void applyTextAppearance(TextDisplay display, String glyph,
                                            int index, int count, Look look) {
        int rgb = 0xFFFFFF; 

        if (look.gradient()) {
            rgb = look.colorArgb() != 0
                    ? Anim.shadeToward(index, count, look.colorArgb(), 0.45d)
                    : Anim.angryRedAt(index, count);
        } else if (look.colorArgb() != 0) {
            rgb = look.colorArgb();
        }

        net.kyori.adventure.text.Component charComponent =
                net.kyori.adventure.text.Component.text(glyph)
                        .color(net.kyori.adventure.text.format.TextColor.color(rgb & 0xFFFFFF));

        if (look.glow()) {
            int glowRgb = look.effectiveGlowArgb() != 0
                    ? (look.effectiveGlowArgb() & 0xFFFFFF)
                    : 0xFFFFFF;
            charComponent = charComponent
                    .color(net.kyori.adventure.text.format.TextColor.color(glowRgb))
                    .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true);
        } else if (look.bold()) {
            charComponent = charComponent
                    .decoration(net.kyori.adventure.text.format.TextDecoration.BOLD, true);
        }
        display.text(charComponent);
    }

    /** 推进一帧动画，仍在播放时返回 true，全部结束后返回 false。 */
    public static boolean advance(Instance instance) {
        if (instance == null) {
            return false;
        }
        if (instance.finished) {
            return false;
        }
        if (instance.chars.isEmpty()) {
            instance.finished = true;
            return false;
        }

        Style style = instance.style;
        int count = instance.chars.size();
        int tick = instance.tick;
        int inFrames = instance.inFrames;

        boolean anyAlive = false;
        for (int i = 0; i < count; i++) {
            TextDisplay display = instance.chars.get(i);
            if (display == null || !display.isValid()) {
                continue;
            }
            int start = i < instance.startTicks.length ? instance.startTicks[i] : i;
            int local = tick - start;

            if (local < 0) {
                display.setTextOpacity((byte) 0);
                anyAlive = true;
                continue;
            }

            if (style == Style.GROUND_SMASH) {
                if (advanceGroundSmash(display, instance, i, local)) {
                    anyAlive = true;
                }
                continue;
            }

            if (style == Style.MITA_SCROLL) {
                if (advanceMitaScroll(display, instance, i, local)) {
                    anyAlive = true;
                }
                continue;
            }

            double opacity;
            if (local < inFrames) {
                opacity = inProgressOpacity(style, local, inFrames, i, count, instance.seed);
            } else if (local < inFrames + instance.stayTicks) {
                opacity = 1d;
            } else {
                int outFrame = local - inFrames - instance.stayTicks;
                if (style.out() == Style.OutKind.SHRINK_AWAY) {
                    double sp = Anim.shrinkProgress(outFrame, Anim.SHRINK_OUT_FRAMES);
                    applyFrame(display, instance, local, inFrames, i, count,
                            sp, instance.scale);
                    if (outFrame < Anim.SHRINK_OUT_FRAMES) {
                        anyAlive = true;
                    }
                    continue;
                }
                if (outFrame >= Anim.OUT_FRAMES) {
                    display.setTextOpacity((byte) 0);
                    continue;
                }
                opacity = Anim.outProgress(outFrame, Anim.OUT_FRAMES);
            }

            applyFrame(display, instance, local, inFrames, i, count,
                    opacity, instance.scale);
            anyAlive = true;
        }

        instance.tick = tick + 1;
        if (!anyAlive || tick > instance.totalTicks()) {
            instance.finished = true;
        }
        return !instance.finished;
    }

    /** 推进落地砸字样式的单字状态，依次经历下落、压扁回弹、呼吸滞留与缩小消失。 */
    private static boolean advanceGroundSmash(TextDisplay display, Instance instance, int index, int local) {
        float drop = instance.groundDrop;
        float rest = 0f;
        if (instance.groundRestPerChar != null && index < instance.groundRestPerChar.length) {
            rest = instance.groundRestPerChar[index];
        }
        int fallFrames = Anim.fallFramesFor(rest + drop);

        if (local < fallFrames) {
            double y = Anim.yAt(drop, rest, local, fallFrames);
            applyGroundFrame(display, instance, index, 1d, 1d, (float) y);
            return true;
        }

        int afterFall = local - fallFrames;

        if (afterFall < Anim.IMPACT_FRAMES) {
            double sy = Anim.impactScaleY(afterFall, Anim.IMPACT_FRAMES);
            double sxz = Anim.impactScaleXZ(afterFall, Anim.IMPACT_FRAMES);
            applyGroundFrame(display, instance, index, sy, sxz, rest);
            return true;
        }

        int afterImpact = afterFall - Anim.IMPACT_FRAMES;

        if (afterImpact < instance.stayTicks) {
            double breathe = Anim.breatheScale(afterImpact);
            applyGroundFrame(display, instance, index, breathe, breathe, rest);
            return true;
        }

        int afterStay = afterImpact - instance.stayTicks;

        if (afterStay < Anim.SHRINK_OUT_FRAMES) {
            double sp = Anim.shrinkProgress(afterStay, Anim.SHRINK_OUT_FRAMES);
            applyGroundFrame(display, instance, index, sp, sp, rest);
            return true;
        }
        display.setTextOpacity((byte) 0);
        return false;
    }

    private static void applyGroundFrame(TextDisplay display, Instance instance,
                                         int index, double sy, double sxz, float yOffset) {
        float base = instance.scale;
        Vector3f scaleVec = new Vector3f(
                (float) (sxz * base),
                (float) (sy * base),
                (float) (sxz * base));

        float tx = 0f;
        float tz = 0f;
        if (instance.look.tremble()) {
            int frame = instance.tick;
            double amp = Anim.TREMBLE_AMPLITUDE * base;
            long perCharSeed = instance.seed + index * 7919L;
            tx = (float) Anim.trembleOffset(frame, 0, perCharSeed, amp);
            tz = (float) Anim.trembleOffset(frame, 2, perCharSeed, amp);
        }

        display.setTransformation(new Transformation(
                new Vector3f(tx, yOffset, tz),
                new Quaternionf(),
                scaleVec,
                new Quaternionf()));
        display.setTextOpacity((byte) 255);
    }

    /** 推进滚落样式的单字状态，先原地显示与滞留，随后下落弹跳翻滚并在触地后固定朝向淡出。 */
    private static boolean advanceMitaScroll(TextDisplay display, Instance instance, int index, int local) {
        int count = instance.chars.size();
        int inFrames = Math.max(0, instance.inFrames);
        int stayEnd = inFrames + Math.max(0, instance.stayTicks);

        if (local < stayEnd) {
            double opacity = inFrames <= 0 ? 1d
                    : Math.max(0d, Math.min(1d, local / (double) inFrames));
            applyFrame(display, instance, local, inFrames, index, count, opacity, instance.scale);
            return true;
        }

        int rollFrame = local - stayEnd;
        float rest = groundRestOf(instance, index);            
        rest = (float) -Anim.clampScrollFall(Math.abs(rest));
        int rollTotal = Anim.scrollRollTicksFor(Math.abs(rest));
        if (rollFrame > rollTotal) {
            display.setTextOpacity((byte) 0);
            return false;
        }

        double[] state = Anim.scrollTrackAt(index, instance.seed, rollFrame,
                0d, rest, Anim.scrollLiftOf(index, instance.seed), rollTotal + 1);
        float x = (float) state[0];
        float z = (float) state[1];
        float y = (float) state[2];
        float pitch = (float) state[3];
        float yaw = (float) state[4];
        int restingAt = (int) state[5];

        if (restingAt >= 0) {
            pinToGround(display);
        }

        double opacity = 1d;
        if (restingAt >= 0) {
            int sinceRest = rollFrame - restingAt;
            if (sinceRest > Anim.SCROLL_REST_TICKS) {
                opacity = Anim.scrollFadeOpacity(sinceRest - Anim.SCROLL_REST_TICKS);
                if (opacity <= 0d) {
                    display.setTextOpacity((byte) 0);
                    return false;
                }
            }
        }

        float base = instance.scale;
        Vector3f scaleVec = new Vector3f(base, base, base);

        Quaternionf rot = new Quaternionf()
                .rotateY((float) Math.toRadians(yaw))
                .rotateX((float) Math.toRadians(pitch));

        Vector3f translationVec = new Vector3f(x, y, z);
        if (instance.look.tremble()) {
            double amp = Anim.TREMBLE_AMPLITUDE * base;
            long perCharSeed = instance.seed + index * 7919L;
            translationVec = new Vector3f(
                    x + (float) Anim.trembleOffset(instance.tick, 0, perCharSeed, amp),
                    y + (float) Anim.trembleOffset(instance.tick, 1, perCharSeed, amp),
                    z + (float) Anim.trembleOffset(instance.tick, 2, perCharSeed, amp));
        }

        display.setTransformation(new Transformation(
                translationVec,
                rot,
                scaleVec,
                new Quaternionf()));
        display.setTextOpacity((byte) Math.max(0, Math.min(255, (int) Math.round(opacity * 255))));
        return true;
    }

    /** 将触地字符的 Billboard 切换为 {@link Display.Billboard#FIXED}，防止其继续随玩家视角转动。 */
    private static void pinToGround(TextDisplay display) {
        try {
            Display.Billboard wanted = billboardFor(true);
            if (display.getBillboard() != wanted) {
                display.setBillboard(wanted);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 返回滚落样式在空中或静止阶段应使用的 Billboard 模式。 */
    public static Display.Billboard billboardFor(boolean resting) {
        return resting ? Display.Billboard.FIXED : Display.Billboard.CENTER;
    }

    private static float groundRestOf(Instance instance, int index) {
        if (instance.groundRestPerChar != null && index < instance.groundRestPerChar.length) {
            return instance.groundRestPerChar[index];
        }
        return 0f;
    }

    public static void retire(Instance instance) {
        if (instance == null) {
            return;
        }
        for (TextDisplay display : instance.chars) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        instance.chars.clear();
        instance.finished = true;
    }

    private static void applyFrame(TextDisplay display, Instance instance, int local, int inFrames,
                                   int index, int count, double opacity, float baseScale) {
        Style style = instance.style;
        long seed = instance.seed;
        Style.InKind in = style.in();

        double p;
        if (local < inFrames) {
            p = Anim.inProgress(local, inFrames);
        } else {
            p = 1d;
        }

        double sx = Anim.scale(in, p, 0, index, seed);
        double sy = Anim.scale(in, p, 1, index, seed);
        double sz = Anim.scale(in, p, 2, index, seed);

        Vector3f scaleVec = new Vector3f(
                (float) (sx * baseScale),
                (float) (sy * baseScale),
                (float) (sz * baseScale));

        float tx = (float) Anim.translation(in, p, 0, index, seed);
        float ty = (float) Anim.translation(in, p, 1, index, seed);
        float tz = (float) Anim.translation(in, p, 2, index, seed);

        if (instance.look.tremble()) {
            double amp = Anim.TREMBLE_AMPLITUDE * baseScale;
            long perCharSeed = seed + index * 7919L;
            tx += (float) Anim.trembleOffset(local, 0, perCharSeed, amp);
            ty += (float) Anim.trembleOffset(local, 1, perCharSeed, amp);
            tz += (float) Anim.trembleOffset(local, 2, perCharSeed, amp);
        }
        Vector3f translationVec = new Vector3f(tx, ty, tz);

        double rotX = Math.toRadians(Anim.rotationDegrees(in, p, 0, index, seed));
        double rotY = Math.toRadians(Anim.rotationDegrees(in, p, 1, index, seed));
        double rotZ = Math.toRadians(Anim.rotationDegrees(in, p, 2, index, seed));
        Quaternionf leftRotation = new Quaternionf().rotateXYZ((float) rotX, (float) rotY, (float) rotZ);

        display.setTransformation(new Transformation(
                translationVec,
                leftRotation,
                scaleVec,
                new Quaternionf()));

        display.setTextOpacity((byte) Anim.opacity(opacity));

        applyObfuscation(display, style, in, local, inFrames);
    }

    private static void applyObfuscation(TextDisplay display, Style style,
                                         Style.InKind in, int local, int inFrames) {
        if (in == Style.InKind.OBFUSCATE_DECODE && local < inFrames) {
            boolean obfuscated = local < inFrames / 2;
            setObfuscated(display, obfuscated);
            return;
        }
        if (style.out() == Style.OutKind.OBFUSCATE) {
            setObfuscated(display, false);
        }
    }

    private static void setObfuscated(TextDisplay display, boolean obfuscated) {
        String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                .plainText().serialize(display.text());
        if (obfuscated) {
            display.text(net.kyori.adventure.text.Component.text(plain)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.OBFUSCATED, true));
        } else {
            display.text(net.kyori.adventure.text.Component.text(plain));
        }
    }

    static String[] splitGlyphs(String text) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ' ') {
                continue; 
            }
            out.add(String.valueOf(c));
        }
        return out.toArray(new String[0]);
    }

    static int inFramesOf(Style style) {
        Style.InKind in = style.in();
        if (in == Style.InKind.NONE) {
            return 1;
        }
        if (in == Style.InKind.WHOLE_SLIDE_DOWN
                || in == Style.InKind.WHOLE_CENTER_DIFFUSE
                || in == Style.InKind.SCALE_UP_SLOW) {
            return 16;
        }
        if (in == Style.InKind.GROUND_DROP) {
            return Anim.FALL_FRAMES; 
        }
        return 8;
    }

    static int outFramesOf(Style style) {
        return style.out() == Style.OutKind.SHRINK_AWAY
                ? Anim.SHRINK_OUT_FRAMES
                : Anim.OUT_FRAMES;
    }

    private static double inProgressOpacity(Style style, int local, int inFrames,
                                            int index, int count, long seed) {
        double p = Anim.inProgress(local, inFrames);
        Style.InKind in = style.in();
        if (in == Style.InKind.CENTER_DIFFUSE_FADE || in == Style.InKind.RANDOM_FADE
                || in == Style.InKind.WHOLE_CENTER_DIFFUSE) {
            double w = style.centerStaggered()
                    ? Anim.centerWeight(index, count)
                    : Anim.unitOf(index, 7, seed);
            double adjusted = p - (1d - p) * w;
            return Anim.clamp01(adjusted);
        }
        return 1d;
    }

    public static boolean isFloatingGlyph(Entity entity) {
        return entity instanceof TextDisplay;
    }

    // ===== 预设风格与文本池 =====

    public static final Style STYLE_CALM = Style.PLAIN_FADE;

    public static final Style STYLE_EMPHASIS = Style.POP_SCALE;

    public static final Style STYLE_GLITCH = Style.DECODE_IN_OBFUSCATE_OUT;

    public static final Style STYLE_WHISPER = Style.FLOAT_UP_IN;

    public static final Style STYLE_DECREE = Style.DROP_DOWN_IN;

    public static final Style STYLE_BURST = Style.CENTER_FADE_IN_CENTER_FADE_OUT;

    public static final Style STYLE_MONOLOGUE = Style.TYPEWRITER_FADE;

    public static final Style STYLE_GROUND_SMASH = Style.GROUND_SMASH;

    public static final Style STYLE_MITA_SCROLL = Style.MITA_SCROLL;

    public static final Style STYLE_TEXT_ROLL = Style.MITA_SCROLL;

    // ===== 摆位与文本池 =====

    /** 在玩家周围的水平圆环内随机采样一个文本生成位置，并避免落入方块内部。 */
    public static Location rollAround(Player owner, double radiusMin, double radiusMax,
                                      double heightMin, double heightMax, Random random) {
        if (owner == null) {
            return null;
        }
        World world = owner.getWorld();
        if (world == null) {
            return null;
        }
        Random rng = random == null ? new Random() : random;

        double rMin = Math.max(0d, radiusMin);
        double rMax = Math.max(rMin, radiusMax);
        double radius = rMin + (rMax - rMin) * rng.nextDouble();

        double angle = rng.nextDouble() * Math.PI * 2d;
        double dx = Math.cos(angle) * radius;
        double dz = Math.sin(angle) * radius;

        double hMin = heightMin;
        double hMax = Math.max(hMin, heightMax);
        double dy = hMin + (hMax - hMin) * rng.nextDouble();

        Location base = owner.getLocation();
        Location at = base.clone().add(dx, dy, dz);

        Location ground = base.clone();
        ground.setY(base.getY());
        return at.getY() < ground.getY() - 1d ? ground : at;
    }

    /** 生成相对玩家朝向略带随机偏转的文本行朝向角。 */
    public static float facingFor(Player owner, Random random) {
        if (owner == null) {
            return 0f;
        }
        float yaw = owner.getLocation().getYaw();
        Random rng = random == null ? new Random() : random;
        float jitter = (rng.nextFloat() - 0.5f) * 70f;
        return yaw + jitter;
    }

    public static Pool newPool(Object ownerToken) {
        return new Pool(ownerToken);
    }

    /**
     * 悬浮文本对象池，负责段生命周期推进、段数与字数封顶、发射节流以及连续台词排队。
     * <p>本类不注册调度任务，由调用方在主线程每刻调用 {@link #tick()} 推进。
     */
    public static final class Pool {

        /** 池内允许同时存活的最大文本段数。 */
        public static final int MAX_SEGMENTS = 5;

        public static final int MAX_CHARS_PER_SEGMENT = TextUtil.MAX_CHARS;

        /** 两次发射之间的最小全局间隔刻数。 */
        public static final int MIN_GAP_TICKS = 7;

        private final Object ownerToken;
        private final List<Instance> live = new ArrayList<>();
        private final Map<String, Integer> lastEmitTickByMoment = new ConcurrentHashMap<>();

        private final Random random = new Random();

        private int currentTick;
        private int lastEmitTick = Integer.MIN_VALUE;

        private Pool(Object ownerToken) {
            this.ownerToken = ownerToken;
        }

        public Random randomOf() {
            return random;
        }

        public int nextInt(int bound) {
            return random.nextInt(bound);
        }

        public boolean emit(Player owner, String moment, String text, Style style,
                            double radiusMin, double radiusMax, double heightMin, double heightMax,
                            int speed, int stay, float scale, Random random) {
            return emitInternal(owner, moment, text, style, Look.PLAIN, 0d,
                    radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale, random);
        }

        public boolean emit(Player owner, String moment, String text, Style style, Look look,
                            double radiusMin, double radiusMax, double heightMin, double heightMax,
                            int speed, int stay, float scale, Random random) {
            return emitInternal(owner, moment, text, style, look, 0d,
                    radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale, random);
        }

        public boolean emitOnGround(Player owner, String moment, String text, Style style,
                                    double groundOffset,
                                    double radiusMin, double radiusMax,
                                    double heightMin, double heightMax,
                                    int speed, int stay, float scale, Random random) {
            return emitInternal(owner, moment, text, style, Look.PLAIN,
                    groundOffset <= 0d ? 4d : groundOffset,
                    radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale, random);
        }

        public boolean emitOnGround(Player owner, String moment, String text, Style style, Look look,
                                    double groundOffset,
                                    double radiusMin, double radiusMax,
                                    double heightMin, double heightMax,
                                    int speed, int stay, float scale, Random random) {
            return emitInternal(owner, moment, text, style, look,
                    groundOffset <= 0d ? 4d : groundOffset,
                    radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale, random);
        }

        private boolean emitInternal(Player owner, String moment, String text, Style style,
                                     Look look, double groundOffset,
                                     double radiusMin, double radiusMax,
                                     double heightMin, double heightMax,
                                     int speed, int stay, float scale, Random random) {
            return emitInternal(owner, moment, text, style, look, groundOffset,
                    radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale, random, false);
        }

        /** 发射一条悬浮文本，{@code force} 为 true 时跳过同刻与最小间隔节流，供连续台词队列使用。 */
        private boolean emitInternal(Player owner, String moment, String text, Style style,
                                     Look look, double groundOffset,
                                     double radiusMin, double radiusMax,
                                     double heightMin, double heightMax,
                                     int speed, int stay, float scale, Random random,
                                     boolean force) {
            if (owner == null || text == null || text.isBlank()) {
                return false;
            }
            if (!force && !canEmit(moment)) {
                return false;
            }
            reapDeadOnly();
            if (live.size() >= MAX_SEGMENTS) {
                return false;
            }
            Location at = rollAround(owner, radiusMin, radiusMax, heightMin, heightMax, random);
            if (at == null) {
                return false;
            }
            float facing = facingFor(owner, random);
            Instance instance = groundOffset > 0d
                    ? spawnOnGround(at, facing, text, style, speed, stay, scale, groundOffset, look)
                    : spawn(at, facing, text, style, speed, stay, scale, look);
            if (instance == null) {
                return false;
            }
            live.add(instance);
            markEmitted(moment);
            return true;
        }

        /** 检查同触发键与全局最小间隔是否允许发射。 */
        private boolean canEmit(String moment) {
            if (lastEmitTick != Integer.MIN_VALUE
                    && currentTick - lastEmitTick < MIN_GAP_TICKS) {
                return false;
            }
            String key = moment == null ? "default" : moment;
            Integer last = lastEmitTickByMoment.get(key);
            return last == null || currentTick - last >= MIN_GAP_TICKS;
        }

        private void markEmitted(String moment) {
            lastEmitTick = currentTick;
            lastEmitTickByMoment.put(moment == null ? "default" : moment, currentTick);
        }

        public void tick() {
            currentTick++;
            drainQueue();
            advanceAll();
            reapDeadOnly();
        }

        // ===== 连续台词队列 =====

        private static final class Pending {
            final Player owner;
            final String moment;
            final String text;
            final Style style;
            final Look look;
            final double groundOffset;
            final int speed;
            final int dueTick;
            final int gapToNext;

            Pending(Player owner, String moment, String text, Style style, Look look,
                    double groundOffset, int speed, int dueTick, int gapToNext) {
                this.owner = owner;
                this.moment = moment;
                this.text = text;
                this.style = style;
                this.look = look;
                this.groundOffset = groundOffset;
                this.speed = speed;
                this.dueTick = dueTick;
                this.gapToNext = gapToNext;
            }
        }

        private final List<Pending> queue = new ArrayList<>();

        /** 将多句台词按指定间隔加入播放队列，返回实际入队的非空句数。 */
        public int enqueue(Player owner, String moment, List<String> lines, Style style,
                           Look look, double groundOffset, int speed, int gapTicks) {
            if (owner == null || lines == null || lines.isEmpty()) {
                return 0;
            }
            boolean needsGround = style == Style.GROUND_SMASH || style == Style.MITA_SCROLL;
            double effectiveOffset = needsGround
                    ? (groundOffset <= 0d ? 4d : groundOffset)
                    : groundOffset;
            int effSpeed = speed <= 0 ? Anim.SPEED_BASE : speed;
            int gap = gapTicks <= 0 ? SEQUENCE_GAP_TICKS : gapTicks;
            int queued = 0;
            int cursor = currentTick; 
            for (String line : lines) {
                if (line == null || line.isBlank()) {
                    continue;
                }
                queue.add(new Pending(owner, moment, line, style, look,
                        effectiveOffset, effSpeed, cursor, gap));
                cursor += gap;
                queued++;
            }
            return queued;
        }

        private void drainQueue() {
            if (queue.isEmpty()) {
                return;
            }
            for (int i = queue.size() - 1; i >= 0; i--) {
                Pending pending = queue.get(i);
                if (currentTick < pending.dueTick) {
                    continue;
                }
                queue.remove(i);
                if (pending.owner == null || !pending.owner.isOnline() || pending.owner.isDead()) {
                    continue; 
                }
                emitInternal(pending.owner, pending.moment, pending.text, pending.style,
                        pending.look, pending.groundOffset, 1.2d, 2.6d, 1.1d, 2.2d,
                        pending.speed, -1, 1f, randomOf(), true);
            }
        }

        public int pendingCount() {
            return queue.size();
        }

        private void advanceAll() {
            for (Instance instance : live) {
                TextUtil.advance(instance);
            }
        }

        private void reapDeadOnly() {
            for (int i = live.size() - 1; i >= 0; i--) {
                Instance instance = live.get(i);
                if (instance.isFinished()) {
                    retire(instance);
                    live.remove(i);
                }
            }
        }

        public void close() {
            for (Instance instance : live) {
                retire(instance);
            }
            live.clear();
            queue.clear();
            lastEmitTickByMoment.clear();
            lastEmitTick = Integer.MIN_VALUE;
        }

        public int liveSegmentCount() {
            return live.size();
        }

        public int liveEntityCount() {
            int sum = 0;
            for (Instance instance : live) {
                sum += instance.entityCount();
            }
            return sum;
        }

        public Object ownerToken() {
            return ownerToken;
        }
    }

    // ===== 静态门面 =====

    /** 使用默认摆位与节奏参数发射一条悬浮文本。 */
    public static boolean emit(Pool pool, Player owner, String moment, String text, Style style) {
        return emit(pool, owner, moment, text, style, 1.2d, 2.6d, 1.1d, 2.2d,
                Anim.SPEED_BASE, -1, 1.0f);
    }

    /** 使用默认摆位与自定义缩放、速度发射一条悬浮文本。 */
    public static boolean emit(Pool pool, Player owner, String moment, String text, Style style, float scale) {
        return emit(pool, owner, moment, text, style, 1.2d, 2.6d, 1.1d, 2.2d,
                Anim.SPEED_BASE, -1, scale);
    }

    /** 使用完整自定义参数发射一条悬浮文本。 */
    public static boolean emit(Pool pool, Player owner, String moment, String text, Style style,
                               double radiusMin, double radiusMax, double heightMin, double heightMax,
                               int speed, int stay, float scale) {
        return emit(pool, owner, moment, text, style, Look.PLAIN,
                radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale);
    }

    /** 使用完整自定义参数与外观配置发射一条悬浮文本。 */
    public static boolean emit(Pool pool, Player owner, String moment, String text, Style style,
                               Look look,
                               double radiusMin, double radiusMax, double heightMin, double heightMax,
                               int speed, int stay, float scale) {
        if (pool == null) {
            return false;
        }
        return pool.emit(owner, moment, text, style, look,
                radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale,
                pool.randomOf());
    }

    /** 按间隔排队播放多句连续台词，由对象池每刻自动推进。 */
    public static int emitSequence(Pool pool, Player owner, String moment,
                                   List<String> lines, Style style, Look look, int gapTicks) {
        return emitSequence(pool, owner, moment, lines, style, look, 0d, 0, gapTicks);
    }

    /** 按间隔排队播放支持地面落点与自定义速度的多句连续台词。 */
    public static int emitSequence(Pool pool, Player owner, String moment,
                                   List<String> lines, Style style, Look look,
                                   double groundOffset, int speed, int gapTicks) {
        if (pool == null) {
            return 0;
        }
        return pool.enqueue(owner, moment, lines, style, look, groundOffset, speed, gapTicks);
    }

    public static int maxConcurrentSegments() {
        return Pool.MAX_SEGMENTS;
    }

    public static final int SEQUENCE_GAP_TICKS = 4;

    /** 在玩家周围采样位置并生成一段地面落点悬浮文本。 */
    public static boolean emitOnGround(Pool pool, Player owner, String moment, String text, Style style,
                                       double groundOffset,
                                       double radiusMin, double radiusMax,
                                       double heightMin, double heightMax,
                                       int speed, int stay, float scale) {
        return emitOnGround(pool, owner, moment, text, style, Look.PLAIN, groundOffset,
                radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale);
    }

    /** 在玩家周围采样位置并生成带外观配置的地面落点悬浮文本。 */
    public static boolean emitOnGround(Pool pool, Player owner, String moment, String text, Style style,
                                       Look look, double groundOffset,
                                       double radiusMin, double radiusMax,
                                       double heightMin, double heightMax,
                                       int speed, int stay, float scale) {
        if (pool == null) {
            return false;
        }
        return pool.emitOnGround(owner, moment, text, style, look, groundOffset,
                radiusMin, radiusMax, heightMin, heightMax, speed, stay, scale,
                pool.randomOf());
    }

    /** 推进对象池一帧，池为 null 时无操作。 */
    public static void tick(Pool pool) {
        if (pool != null) {
            pool.tick();
        }
    }

    /** 关闭并清空对象池，池为 null 时无操作。 */
    public static void close(Pool pool) {
        if (pool != null) {
            pool.close();
        }
    }

    /** 从候选文本列表中随机选取一条，列表为空时返回 null。 */
    public static String pick(List<String> candidates, Random random) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        if (random == null) {
            return candidates.get(0);
        }
        return candidates.get(random.nextInt(candidates.size()));
    }

    /** 按触发时刻分组的不可变台词条目表。 */
    public static final class Lexicon {

        private final Map<String, List<String>> byMoment;

        private Lexicon(Map<String, List<String>> byMoment) {
            this.byMoment = byMoment;
        }

        public static Lexicon of(Map<String, List<String>> byMoment) {
            Map<String, List<String>> copy = new ConcurrentHashMap<>();
            if (byMoment != null) {
                byMoment.forEach((k, v) -> copy.put(k, v == null ? List.of() : List.copyOf(v)));
            }
            return new Lexicon(copy);
        }

        public List<String> candidates(String moment) {
            List<String> list = byMoment.get(moment == null ? "default" : moment);
            return list == null ? List.of() : list;
        }

        public String pick(String moment, Random random) {
            return TextUtil.pick(candidates(moment), random);
        }

        public Set<String> moments() {
            return Set.copyOf(byMoment.keySet());
        }

        public Lexicon withFallbackFrom(Supplier<Lexicon> fallback) {
            if (fallback == null) {
                return this;
            }
            Lexicon other = fallback.get();
            if (other == null) {
                return this;
            }
            Map<String, List<String>> merged = new ConcurrentHashMap<>(other.byMoment);
            merged.putAll(this.byMoment);
            return new Lexicon(merged);
        }
    }

    public static Lexicon lexiconOf(Object... pairs) {
        if (pairs == null || pairs.length % 2 != 0) {
            return Lexicon.of(Map.of());
        }
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            String key = String.valueOf(pairs[i]);
            List<String> values = new ArrayList<>();
            Object raw = pairs[i + 1];
            if (raw instanceof String[] array) {
                values.addAll(List.of(array));
            } else if (raw instanceof List<?> list) {
                for (Object item : list) {
                    if (item != null) {
                        values.add(String.valueOf(item));
                    }
                }
            } else if (raw != null) {
                values.add(String.valueOf(raw));
            }
            map.put(key, values);
        }
        return Lexicon.of(map);
    }

    public static double horizontalDistance(Location a, Location b) {
        if (a == null || b == null) {
            return Double.MAX_VALUE;
        }
        Vector va = a.toVector();
        Vector vb = b.toVector();
        va.setY(0);
        vb.setY(0);
        return va.distance(vb);
    }

    public static boolean isGlyphEntity(Entity entity) {
        return isFloatingGlyph(entity);
    }
}
