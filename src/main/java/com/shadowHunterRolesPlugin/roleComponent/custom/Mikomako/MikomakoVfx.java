package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 「梅妻鹤子」的全部粒子画法 —— 纯静态、无状态、无调度。
 *
 * <p>配色铁律：**红**（#FF2020）+ **金**（#FFC83C）为主；黑（#140404）只在「充能攻击落点」出现。
 * 2026-11-20 起：紫退场，满充能不再有背后菱形 —— 常态改**左肩红石标记**，
 * 「0 档狂命」全套转红（斜向闪菱前奏 → 粒子线风暴 → 双层红菱形光环）。所有 {@code DUST} 调用都把
 * {@code DustOptions} 放在**末位实参**（工程闸门 {@code ParticleDataContractTest} 的判据），
 * 需要 data 的粒子一律显式传。
 */
public final class MikomakoVfx {

    /** 主红。 */
    public static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(0xFF, 0x20, 0x20), 1.1f);

    /** 副红（更暗，做拖尾）。 */
    public static final Particle.DustOptions RED_DARK = new Particle.DustOptions(Color.fromRGB(0x9E, 0x0B, 0x0B), 1.0f);

    /** 金。 */
    public static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(0xFF, 0xC8, 0x3C), 1.0f);

    /** 黑（充能攻击落点脉冲）。 */
    public static final Particle.DustOptions BLACK = new Particle.DustOptions(Color.fromRGB(0x14, 0x04, 0x04), 1.2f);

    /** 亮红大颗（狂命粒子线风暴的线头 / 边界环，比主红更大更醒目）。 */
    public static final Particle.DustOptions RED_BRIGHT = new Particle.DustOptions(Color.fromRGB(0xFF, 0x3A, 0x3A), 1.9f);

    /** 白（闪电）。 */
    public static final Particle.DustOptions WHITE = new Particle.DustOptions(Color.fromRGB(0xF2, 0xF6, 0xFF), 0.9f);

    private MikomakoVfx() {
    }

    // ───────── 普攻：准星前的半圆弧剑气 ─────────

    /**
     * 在准星前方划出一道（或两道）半圆弧剑气。
     *
     * <p><b>★★ 2026-10-21 修：弧面必须"正对向前"</b>。旧写法把弧画在
     * {@code (right, up)} 张成的平面里 —— 那个平面**垂直于视线**，于是剑气像一面挡在
     * 脸前的圆盘，而不是"朝前扫出去"。现在改为：弧面由 **视线方向 {@code dir}** 与
     * 面内横向 {@code inPlane = normal × dir} 张成，弧的**顶点沿准星方向鼓出**，
     * 两端落在左右两侧 ⇒ 剑气是"从左手划到右手、朝正前方劈出"的一道弧。
     *
     * @param style 0=横扫（水平面）/ 1=上挑 / 2=下劈 / 3=竖斩（垂直面），每次攻击随机取一种
     */
    public static void slashArc(Player player, int style) {
        if (player == null) {
            return;
        }
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Vector worldUp = new Vector(0, 1, 0);
        Vector right = dir.clone().crossProduct(worldUp);
        if (right.lengthSquared() < 1e-6) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();

        int mode = Math.floorMod(style, 4);
        // 弧面的法线：横扫 = 世界上方；竖斩 = 右方；上挑/下劈 = 绕视线各偏 38°
        Vector normal;
        if (mode == 3) {
            normal = right.clone();
        } else if (mode == 0) {
            normal = worldUp.clone();
        } else {
            normal = rotate(worldUp.clone(), dir, Math.toRadians(mode == 1 ? 38d : -38d));
        }
        Vector inPlane = normal.clone().crossProduct(dir);
        if (inPlane.lengthSquared() < 1e-6) {
            inPlane = right.clone();
        }
        inPlane.normalize();

        // 2026-10-21 需求 3：整体下移 0.35 格 —— 原来正好压在准星上，挡视野
        Location base = eye.clone().add(0d, -0.35d, 0d).add(dir.clone().multiply(1.35d));
        double radius = 1.55d;
        int points = 22;
        for (int i = 0; i <= points; i++) {
            double theta = Math.toRadians(-75d + 150d * i / (double) points);
            Vector offset = dir.clone().multiply(Math.cos(theta) * radius)
                    .add(inPlane.clone().multiply(Math.sin(theta) * radius));
            Location at = base.clone().add(offset);
            Particle.DustOptions options = (i % 2 == 0) ? RED : GOLD;
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, base, 1, 0d, 0d, 0d, 0d);

        // 少量火星向准星前方散开，增加冲击感
        world.spawnParticle(Particle.CRIT, base, 6, 0.35d, 0.35d, 0.35d, 0.05d);
        world.spawnParticle(Particle.END_ROD, base, 2, 0.15d, 0.15d, 0.15d, 0.01d);
    }

    /** 命中敌人：胸口竖菱形（不遮挡视线，尺寸克制）。 */
    public static void hitMarker(Player victim, int phase) {
        if (victim == null || !victim.isOnline()) {
            return;
        }
        diamond(victim, 0.42d, 0.20d, phase, RED, GOLD);
        victim.getWorld().spawnParticle(Particle.ENCHANTED_HIT, victim.getLocation().add(0d, 1.0d, 0d),
                4, 0.16d, 0.24d, 0.16d, 0.02d);
    }

    /** 敌人身上"翻滚的菱形"（圆弧斩命中后 5 刻内的持续表现）。 */
    public static void rollingDiamond(Player victim, int phase) {
        if (victim == null || !victim.isOnline()) {
            return;
        }
        diamond(victim, 0.55d, 0.26d, phase * 3, RED, GOLD);
    }

    // ───────── 充能 ─────────

    /** 每涨一层：周身红色粒子涌现（三层环 + 火星）。 */
    public static void chargeBurst(Player player) {
        Location base = player.getLocation().add(0d, 0.9d, 0d);
        World world = base.getWorld();
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.55d + ring * 0.42d;
            for (int i = 0; i < 14; i++) {
                double angle = Math.toRadians(i * (360d / 14d) + ring * 12d);
                Location at = base.clone().add(Math.cos(angle) * radius, 0.05d * ring, Math.sin(angle) * radius);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        ring == 2 ? GOLD : RED);
            }
        }
        world.spawnParticle(Particle.CRIT, base, 26, 0.55d, 0.75d, 0.55d, 0.12d);
        world.spawnParticle(Particle.END_ROD, base, 6, 0.3d, 0.5d, 0.3d, 0.02d);
    }

    // ───────── 左肩红石标记（2026-11-20 需求）─────────

    /**
     * 常态标记：左肩上的**单颗红石粒子**。SanTE 未归零时常驻（MikomakoChargeComponent
     * 每 10 刻刷 1 颗、粒子余晖 ~1 秒）⇒ 观感始终是"一颗"钉在左肩。
     */
    public static void shoulderSpark(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        player.getWorld().spawnParticle(Particle.DUST, leftShoulder(player), 1, 0d, 0d, 0d, 0d, RED);
    }

    /**
     * 充能中：左肩标记旁**额外 1 颗环绕红石粒子**（暗红，与亮红标记区分）。
     * {@code phase} 每 10 刻 +1 ⇒ 步进 45°，约 0.8 秒绕肩一周。
     */
    public static void shoulderOrbit(Player player, int phase) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Location shoulder = leftShoulder(player);
        double angle = Math.toRadians(phase * 45d);
        Location at = shoulder.clone().add(Math.cos(angle) * 0.22d, Math.sin(angle) * 0.13d,
                Math.sin(angle) * 0.22d);
        player.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, RED_DARK);
    }

    /** 满层额外的那圈黑红光晕（低频）。 */
    public static void fullChargePulse(Player player) {
        Location base = player.getLocation().add(0d, 0.2d, 0d);
        for (int i = 0; i < 18; i++) {
            double angle = Math.toRadians(i * 20d);
            Location at = base.clone().add(Math.cos(angle) * 1.35d, 0d, Math.sin(angle) * 1.35d);
            base.getWorld().spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? BLACK : RED_DARK);
        }
    }

    // ───────── 投掷 ─────────

    /** 飞行中的红金旋转拖尾。 */
    public static void throwTrail(Location location, int phase) {
        World world = location.getWorld();
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(phase * 26d + i * 120d);
            double radius = 0.42d;
            Location at = location.clone().add(Math.cos(angle) * radius, Math.sin(angle) * radius * 0.6d,
                    Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i == 1 ? GOLD : RED);
        }
        if (phase % 3 == 0) {
            world.spawnParticle(Particle.END_ROD, location, 1, 0.06d, 0.06d, 0.06d, 0.0d);
        }
    }

    /** 插在地面/敌人身上时的低频余韵。 */
    public static void stuckPulse(Location location, int phase) {
        World world = location.getWorld();
        double angle = Math.toRadians(phase * 18d);
        for (int i = 0; i < 6; i++) {
            double a = angle + i * Math.PI / 3d;
            Location at = location.clone().add(Math.cos(a) * 0.35d, 0.1d + (i % 2) * 0.25d, Math.sin(a) * 0.35d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : GOLD);
        }
    }

    /** 命中冲击：环 + 竖菱形；充能时追加白色闪电状粒子垂直劈向地面。 */
    public static void impact(Location location, boolean charged) {
        World world = location.getWorld();
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.6d + ring * 0.55d;
            for (int i = 0; i < 16; i++) {
                double angle = Math.toRadians(i * 22.5d + ring * 8d);
                Location at = location.clone().add(Math.cos(angle) * radius, 0.05d, Math.sin(angle) * radius);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, ring == 1 ? GOLD : RED);
            }
        }
        world.spawnParticle(Particle.CRIT, location, 30, 0.5d, 0.4d, 0.5d, 0.2d);
        world.spawnParticle(Particle.EXPLOSION, location, 1);
        if (charged) {
            lightningToGround(location);
        }
    }

    /** 白色闪电：从命中点垂到地面，沿途锯齿抖动。 */
    public static void lightningToGround(Location from) {
        World world = from.getWorld();
        int maxY = 12;
        for (int i = 0; i <= maxY; i++) {
            Location at = from.clone().add((Math.random() - 0.5d) * 0.18d, -i * 0.55d,
                    (Math.random() - 0.5d) * 0.18d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, WHITE);
            if (i % 2 == 0) {
                world.spawnParticle(Particle.ELECTRIC_SPARK, at, 1, 0.04d, 0.04d, 0.04d, 0.0d);
            }
            if (at.getBlock().getType().isSolid()) {
                break;
            }
        }
    }

    /** 拾取：收束光环。 */
    public static void pickup(Location location) {
        World world = location.getWorld();
        for (int i = 0; i < 20; i++) {
            double angle = Math.toRadians(i * 18d);
            double radius = 1.1d - (i % 5) * 0.15d;
            Location at = location.clone().add(Math.cos(angle) * radius, 0.15d + (i % 3) * 0.1d,
                    Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? GOLD : RED);
        }
        world.spawnParticle(Particle.END_ROD, location, 10, 0.3d, 0.4d, 0.3d, 0.02d);
    }

    // ───────── 技能 ─────────

    /** 血腥连斩：突进残影。 */
    public static void dashTrail(Location location) {
        World world = location.getWorld();
        for (int i = 0; i < 10; i++) {
            double angle = Math.toRadians(i * 36d);
            Location at = location.clone().add(Math.cos(angle) * 0.75d, 0.5d + Math.sin(angle) * 0.6d,
                    Math.sin(angle) * 0.75d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : RED_DARK);
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, location.clone().add(0d, 1d, 0d), 1, 0d, 0d, 0d, 0d);
    }

    /**
     * 圆弧斩引导期间的**范围指示环**：固定画在真实半径上（不收缩），红色为主、金点点缀，
     * 带轻微呼吸脉动 ⇒ 一眼能看出"这一刀打多远"。
     */
    public static void channelRange(Location center, double radius, int phase) {
        World world = center.getWorld();
        double pulse = radius + Math.sin(phase * 0.55d) * 0.10d;
        int points = 72;
        for (int i = 0; i < points; i++) {
            double angle = Math.toRadians(i * (360d / points) + phase * 2d);
            Location at = center.clone().add(Math.cos(angle) * pulse, 0.10d, Math.sin(angle) * pulse);
            Particle.DustOptions options = (i % 6 == 0) ? GOLD : RED;
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
        }
        // 外圈虚环，加厚边界
        for (int i = 0; i < 36; i++) {
            double angle = Math.toRadians(i * 10d - phase * 3d);
            Location at = center.clone().add(Math.cos(angle) * (radius + 0.22d), 0.06d,
                    Math.sin(angle) * (radius + 0.22d));
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, RED_DARK);
        }
    }

    /**
     * 圆弧斩出刀的**波浪式剑气**：从左手边开始、向右推进（角度递减），
     * 半径按 {@code sin(3θ + phase)} 起伏 ⇒ 看上去是一圈"波浪"在绕圈。
     */
    public static void shockwaveWave(Location center, Vector forward, double radius,
                                     double startDeg, int phase) {
        World world = center.getWorld();
        Vector flat = forward.clone().setY(0d);
        if (flat.lengthSquared() < 1e-6) {
            flat = new Vector(0, 0, 1);
        }
        flat.normalize();
        Vector left = new Vector(0, 1, 0).crossProduct(flat).normalize();

        for (int layer = 0; layer < 3; layer++) {
            double baseRadius = radius - layer * 0.30d;
            for (int i = 0; i <= 24; i++) {
                double deg = startDeg - i * (70d / 24d);
                double rad = Math.toRadians(deg);
                double wave = Math.sin(rad * 3d + phase * 0.8d + layer * 0.6d) * 0.34d;
                double r = baseRadius + wave;
                Location at = center.clone()
                        .add(flat.clone().multiply(Math.cos(rad) * r))
                        .add(left.clone().multiply(Math.sin(rad) * r))
                        .add(0d, 0.35d + layer * 0.28d, 0d);
                Particle.DustOptions options = (i % 2 == 0) ? RED : GOLD;
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, options);
            }
        }
        world.spawnParticle(Particle.SWEEP_ATTACK, center.clone().add(0d, 1d, 0d), 1, 0d, 0d, 0d, 0d);
    }

    /** 圆弧斩命中单个敌人：胸口红金爆点 + 竖菱形（不挡视线）。 */
    public static void slashHit(Player victim, int phase) {
        if (victim == null || !victim.isOnline()) {
            return;
        }
        World world = victim.getWorld();
        Location at = victim.getLocation().add(0d, 1.0d, 0d);
        for (int i = 0; i < 16; i++) {
            double angle = Math.toRadians(i * 22.5d + phase * 17d);
            Location point = at.clone().add(Math.cos(angle) * 0.65d, Math.sin(angle) * 0.55d,
                    Math.sin(angle) * 0.65d);
            world.spawnParticle(Particle.DUST, point, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : GOLD);
        }
        world.spawnParticle(Particle.CRIT, at, 10, 0.28d, 0.35d, 0.28d, 0.12d);
        world.spawnParticle(Particle.ENCHANTED_HIT, at, 6, 0.22d, 0.30d, 0.22d, 0.03d);
        diamond(victim, 0.55d, 0.24d, phase * 5, RED, GOLD);
    }

    // ───────── 狂命（0 特殊值状态，2026-11-20 重绘）─────────

    /**
     * 狂命引导前奏：鹤子身位**斜向闪现几个大小不一的红色菱形粒子**（每 2 刻一帧，
     * 参数全随机 ⇒ 帧与帧互不重合，天然"闪烁"），随后粒子线风暴才正式扩散。
     */
    public static void windupDiamondFlash(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        World world = player.getWorld();
        Location base = player.getLocation().add(0d, 0.95d, 0d);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int count = 3 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            double height = 0.28d + random.nextDouble() * 0.85d;            // 大小不一
            double width = height * (0.42d + random.nextDouble() * 0.18d);
            Location at = base.clone().add((random.nextDouble() - 0.5d) * 2.6d,
                    (random.nextDouble() - 0.5d) * 1.7d, (random.nextDouble() - 0.5d) * 2.6d);
            double lean = Math.toRadians(25d + random.nextDouble() * 45d);  // 斜：平面倾 25°~70°
            double yawRad = random.nextDouble() * Math.PI * 2d;
            slantedDiamondAt(world, at, height, width, lean, yawRad);
        }
    }

    /**
     * 狂命爆发：**一大堆随机方向的粒子线**斜着从鹤子处向外**闪动扩散** ——
     * 波前略带加速地推进，末端抵达的位置与伤害范围完全一致（每条线的长度都按
     * {@code radius / cos(俯仰)} 取值 ⇒ 终点全部落在范围圆柱面上）。
     *
     * <p>闪动 = 每条线按 {@code (线号, 帧)} 的固定伪随机序列跳帧明灭；力量感 =
     * 起手爆炸 + 白热火星 + 大颗亮红线头 + 少量末地烛电光；最后一帧在伤害边缘
     * 补一圈亮红边界环收束（替代原引导期提示环）。
     *
     * @param lines    一次性方向表（[i] = {dirX, dirY, dirZ, length}，单位向量、长度含俯仰补偿）
     * @param progress 当前推进帧（1..ticks，帧间隔由调用方节拍决定）
     * @param ticks    推进总帧数
     */
    public static void stormFront(Player player, double[][] lines, int progress, int ticks, double radius) {
        if (player == null || !player.isOnline() || lines == null || lines.length == 0) {
            return;
        }
        World world = player.getWorld();
        Location origin = player.getLocation().add(0d, 1.1d, 0d);

        // 起手爆点：爆炸 + 白热火星，先把力量感砸出来
        if (progress == 1) {
            world.spawnParticle(Particle.EXPLOSION, origin, 2, 0.8d, 0.6d, 0.8d, 0.0d);
            world.spawnParticle(Particle.CRIT, origin, 40, 1.3d, 0.9d, 1.3d, 0.28d);
            world.spawnParticle(Particle.FLAME, origin, 26, 1.0d, 0.7d, 1.0d, 0.045d);
        }

        // 波前略带加速（frac^1.35）：起手就快、冲到边缘时全速
        double frac = Math.pow(progress / (double) ticks, 1.35d);
        double step = 0.42d;
        double tailSpan = 3.4d; // 只画波前后方一段，旧段靠粒子余晖自然拖成整条线

        for (int i = 0; i < lines.length; i++) {
            double[] line = lines[i];
            // 闪动：每条线按固定伪随机序列跳帧明灭（末帧全体亮起收束）
            if (progress < ticks && ((i * 7 + progress * 3) % 5) >= 3) {
                continue;
            }
            double frontLen = line[3] * frac;
            double tailLen = Math.max(0d, frontLen - tailSpan * frac);
            for (double s = tailLen; s <= frontLen; s += step) {
                Location at = origin.clone().add(line[0] * s, line[1] * s, line[2] * s);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d,
                        ((int) Math.floor(s / step)) % 2 == 0 ? RED : RED_DARK);
            }
            // 线头亮点：大颗亮红为主、少量末地烛电光
            Location head = origin.clone().add(line[0] * frontLen, line[1] * frontLen, line[2] * frontLen);
            if (i % 3 == 0) {
                world.spawnParticle(Particle.DUST, head, 1, 0d, 0d, 0d, 0d, RED_BRIGHT);
            }
            if (i % 9 == 0) {
                world.spawnParticle(Particle.END_ROD, head, 1, 0d, 0d, 0d, 0.0d);
            }
        }

        // 终点定格：波前恰好抵达伤害边缘 ⇒ 亮红边界环一闪（与结算范围逐格一致）
        if (progress >= ticks) {
            Location ground = player.getLocation();
            for (int j = 0; j < 72; j++) {
                double angle = Math.toRadians(j * 5d);
                Location at = ground.clone().add(Math.cos(angle) * radius, 0.12d, Math.sin(angle) * radius);
                world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, j % 3 == 0 ? RED_BRIGHT : RED);
            }
            world.spawnParticle(Particle.END_ROD, origin, 12, 3.5d, 0.4d, 3.5d, 0.02d);
        }
    }

    /**
     * 狂命持续期（15 秒）：背后的**双层红色竖菱形**沿 Y 轴旋转 —— 外层正红、内层暗红
     * 反向自转。原「满充能」背后的菱形 2026-11-20 移到这里，且改为全红。
     */
    public static void madnessAura(Player player, int phase) {
        if (player == null || !player.isOnline()) {
            return;
        }
        Location back = behind(player, 0.95d).add(0d, 1.05d, 0d);
        diamondAt(back, 1.05d, 0.46d, phase, RED, RED_DARK);
        Location inner = behind(player, 0.72d).add(0d, 1.05d, 0d);
        diamondAt(inner, 0.78d, 0.34d, -phase, RED_DARK, RED);
        back.getWorld().spawnParticle(Particle.FLAME, back, 2, 0.16d, 0.35d, 0.16d, 0.0d);
    }

    /** 圆弧斩充能版收束：一圈金红光环 + 上升的末地烛。 */
    public static void chargedRing(Location center, double radius) {
        World world = center.getWorld();
        for (int i = 0; i < 48; i++) {
            double angle = Math.toRadians(i * 7.5d);
            Location at = center.clone().add(Math.cos(angle) * radius, 0.18d, Math.sin(angle) * radius);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? GOLD : RED);
        }
        world.spawnParticle(Particle.END_ROD, center.clone().add(0d, 1d, 0d), 18,
                radius * 0.55d, 0.5d, radius * 0.55d, 0.02d);
    }

    /** 10 档：技能施加的缓慢环。 */
    public static void controlEcho(Location center) {        World world = center.getWorld();
        for (int i = 0; i < 24; i++) {
            double angle = Math.toRadians(i * 15d);
            Location at = center.clone().add(Math.cos(angle) * 3.2d, 0.1d, Math.sin(angle) * 3.2d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, RED_DARK);
        }
    }

    // ───────── 内部工具 ─────────

    private static void diamond(Player target, double height, double width, int phase,
                                Particle.DustOptions first, Particle.DustOptions second) {
        Location base = target.getLocation().add(0d, 1.0d, 0d);
        float yaw = target.getLocation().getYaw();
        double rad = Math.toRadians(yaw + 90d + phase * 14d);
        Vector right = new Vector(Math.cos(rad), 0d, Math.sin(rad));
        World world = base.getWorld();
        for (int i = 0; i < 12; i++) {
            double t = i / 12d * Math.PI * 2d;
            double x = Math.sin(t) * width;
            double y = Math.cos(t) * height;
            Location at = base.clone().add(right.clone().multiply(x)).add(0d, y, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? first : second);
        }
    }

    private static void diamondAt(Location center, double height, double width, int phase,
                                  Particle.DustOptions first, Particle.DustOptions second) {
        World world = center.getWorld();
        double rad = Math.toRadians(phase * 9d);
        Vector axis = new Vector(Math.cos(rad), 0d, Math.sin(rad));
        for (int i = 0; i < 14; i++) {
            double t = i / 14d * Math.PI * 2d;
            double x = Math.sin(t) * width;
            double y = Math.cos(t) * height;
            Location at = center.clone().add(axis.clone().multiply(x)).add(0d, y, 0d);
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? first : second);
        }
    }

    /** 斜置菱形：竖直参数点绕水平轴倾斜（Rodrigues）⇒ 菱形平面斜立在空中。 */
    private static void slantedDiamondAt(World world, Location center, double height, double width,
                                         double lean, double yawRad) {
        Vector axis = new Vector(Math.cos(yawRad), 0d, Math.sin(yawRad));
        for (int i = 0; i < 10; i++) {
            double t = i / 10d * Math.PI * 2d;
            Vector local = new Vector(Math.sin(t) * width, Math.cos(t) * height, 0d);
            Location at = center.clone().add(rotate(local, axis, lean));
            world.spawnParticle(Particle.DUST, at, 1, 0d, 0d, 0d, 0d, i % 2 == 0 ? RED : RED_DARK);
        }
    }

    /** 左肩位置：视线左偏 90°、离肩轴 0.34 格、高 1.45。 */
    private static Location leftShoulder(Player player) {
        double rad = Math.toRadians(player.getLocation().getYaw());
        Vector left = new Vector(Math.cos(rad), 0d, Math.sin(rad));
        return player.getLocation().clone().add(left.multiply(0.34d)).add(0d, 1.45d, 0d);
    }

    /** 玩家背后 {@code distance} 格（水平）。 */
    private static Location behind(Player player, double distance) {
        Vector backward = player.getLocation().getDirection().setY(0d);
        if (backward.lengthSquared() < 1e-6) {
            backward = new Vector(0, 0, 1);
        }
        backward.normalize().multiply(-distance);
        return player.getLocation().clone().add(backward);
    }

    /** 绕过任意轴旋转向量（Rodrigues）。 */
    private static Vector rotate(Vector v, Vector axis, double angle) {
        Vector k = axis.clone().normalize();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        Vector cross = k.clone().crossProduct(v);
        double dot = k.dot(v);
        return v.clone().multiply(cos).add(cross.multiply(sin)).add(k.clone().multiply(dot * (1d - cos)));
    }
}
