package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 音澜：**双持左轮**（海晶砂粒模型，2 号位）。
 *
 * <ul>
 *   <li>左右各 6 发；名字里显示 `左 x/6 右 y/6`（画法/材质交回基类，本类只声明计数文本）</li>
 *   <li>左键 = **左枪**，右键 = **右枪**；两条键**同刻都按下** ⇒ 齐射（{@link #flushInput()}）</li>
 *   <li>Q = 双手换弹（模拟"丢掉整把枪换弹匣"）</li>
 *   <li>每把枪射击间隔 0.15 秒；子弹 50 格/秒，6 弹射物 + 3~5 特殊值 + 0.5 击退</li>
 *   <li>换弹 1.6 秒 / 每把 15 能量；打空自动换弹；换弹进度显示在物品名的弹药词缀里</li>
 *   <li>子弹从**左右手**分别射出，向准星微微聚拢</li>
 * </ul>
 *
 * <h2>★ 为什么物品材质必须是「右键没有使用动作」的</h2>
 * 物品材质曾用 {@code SNOWBALL}（雪球）。雪球是**可右键使用**的物品 ⇒ 客户端 {@code startUseItem()}
 * 在 {@code useItem} 成功后会自己 {@code swing(hand)}，即**额外发一个挥臂包**；
 * 服务端于是把一次右键翻译成 `RIGHT_CLICK + LEFT_CLICK` 两个触发器 ⇒ 按右键会同时开两把枪，
 * 而"只开右枪"根本无法表达。
 * <p>换成 {@link Material#PRISMARINE_CRYSTALS}（右键无使用动作）后，客户端不再补发挥臂包：
 * 左键只来 {@code LEFT_CLICK}、右键只来 {@code RIGHT_CLICK}、双手同按则两个都来 —
 * 三个需求一次到位。**不要再把材质改回雪球 / 鸡蛋 / 末影珍珠这类投掷物。**
 */
public class HeronRevolverSkill extends Skill {

    public static final String ID = "cangluBlueIceRevolverSkill";

    public static final int MAX_AMMO = 6;
    public static final int RELOAD_ENERGY = 15;
    public static final int RELOAD_TICKS = 32;
    public static final int FIRE_INTERVAL_TICKS = 3;
    /** 子弹倍率：旧伤害 6 ⇒ 6/10。 */
    public static final double BULLET_DAMAGE_RATIO = 0.6d;
    /** 子弹伤害类型：弹射物（吃护甲 + 弹射物保护，死亡信息也是弹射物口径）。 */
    public static final AttackPower.Kind BULLET_DAMAGE_KIND = AttackPower.Kind.PROJECTILE;
    /** 特殊值区间（需求：3~5）；倍率 0.6~1.0，按 0.2 步长对应旧整数 roll。 */
    public static final int SANTE_MIN = 3;
    public static final int SANTE_MAX = 5;
    private static final double SPECIAL_RATIO_MIN = 0.6d;
    private static final double SPECIAL_RATIO_MAX = 1.0d;
    public static final double BULLET_KNOCKBACK = 0.5d;
    public static final double SPEED_PER_TICK = 2.5d;
    public static final int BULLET_LIFE_TICKS = 20;
    /**
     * 单发命中半径（格）—— 到目标**身体竖直轴**的距离，不是到胸口那一个点的距离。
     * <p>0.65 → 0.90：左右两枪的枪口本来就横向错开 {@link #SIDE_OFFSET}（向准星 40 格处聚拢），
     * 敌人正好站在准星上（= 两发弹道中间）时，细半径会让两发都从两侧擦过去 ⇒ 表现为"打不到"。
     */
    public static final double HIT_RADIUS = 0.9d;
    public static final double SIDE_OFFSET = 0.38d;
    /** 身体轴取样高度（脚底向上）：0.2 ~ 1.8 覆盖站/蹲/跳的各种姿势。 */
    private static final double BODY_LOW = 0.2d;
    private static final double BODY_HIGH = 1.8d;
    /** 弹道线段上的取样层数（线段 ≤ {@link #SPEED_PER_TICK} 格，8 层误差 < 0.2 格）。 */
    private static final int BODY_SAMPLES = 8;

    private static final int[] EMPTY = {0, 0};

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private FactionComponent faction;
    private BuffComponent buff;
    private HotbarRenderComponent render;
    private HeronTraumaPassive trauma;
    private HeronHookSkill hook;

    private final int[] ammo = {MAX_AMMO, MAX_AMMO};
    private final int[] fireCooldown = {0, 0};
    private final int[] reloadLeft = {0, 0};
    private final boolean[] reloading = {false, false};
    private final List<Bullet> bullets = new ArrayList<>();
    private boolean pendingLeft;
    private boolean pendingRight;

    /** 上一帧名字里的换弹点数（0 = 未换弹）；只在跳格时重绘。 */
    private int lastReloadDots;

    public HeronRevolverSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符。 */
    public static final class Specification extends Skill.Specification<HeronRevolverSkill> {

        public Specification() {
            super(
                    Component.text("音澜"),
                    List.of(
                            Component.text("双持左轮：左右各 6 发，左键左枪 / 右键右枪"),
                            Component.text("左右键同刻按下：两把枪一起开火"),
                            Component.text("单发 ")
                                    .append(AttackPower.damageText("6 弹射物",
                                            BULLET_DAMAGE_KIND, BULLET_DAMAGE_RATIO))
                                    .append(Component.text(" + "))
                                    .append(AttackPower.damageText("3~5 特殊值", Kind.SPECIAL,
                                            SPECIAL_RATIO_MIN, SPECIAL_RATIO_MAX))
                                    .append(Component.text(" + 0.5 击退")),
                            Component.text("换弹 1.6 秒、每把 15 能量；打空自动换弹"),
                            Component.text("Q：双手换弹")
                    ),
                    1,
                    0,
                    //★ 不能改用雪球/鸡蛋/末影珍珠：可右键使用的物品会让客户端补发挥臂包，
                    //  一次右键变成 RIGHT_CLICK + LEFT_CLICK（见类 javadoc）
                    Material.PRISMARINE_CRYSTALS
            );
            requires(VitalsComponent.class).requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(FactionComponent.class).requires(BuffComponent.class)
                    .requires(HeronTraumaPassive.class);
            requiresOptional(HotbarRenderComponent.class);
            requires(HeronHookSkill.class);
        }

        @Override
        public HeronRevolverSkill create(String id, ComponentServicesPort services) {
            return new HeronRevolverSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        energy = getComponent(EnergyComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        buff = getComponent(BuffComponent.class);
        trauma = getComponent(HeronTraumaPassive.class);
        hook = getComponent(HeronHookSkill.class);
        render = getComponent(HotbarRenderComponent.class);
    }

    @Override
    public void stop() {
        bullets.clear();
        java.util.Arrays.fill(ammo, MAX_AMMO);
        java.util.Arrays.fill(reloading, false);
    }

    @Override
    public void onCast(CastSignal signal) {
        if (!canUse()) {
            return;
        }
        Player player = svc().self().player();
        if (player == null) {
            return;
        }
        switch (signal.trigger()) {
            //★ 左键 = 左枪，右键 = 右枪：两条键各记一个 pending，**同刻都按下才齐射**（见 flushInput）。
            //  这里不再有"潜行右键 = 换弹"的分支 —— 那会让蹲着打架时右枪永远打不出去（需求：右键必须开火）；
            //  换弹统一走 Q（DROP）。
            case LEFT_CLICK -> pendingLeft = true;
            case RIGHT_CLICK -> pendingRight = true;
            case DROP -> {
                reload(player, 0);
                reload(player, 1);
            }
        }
    }

    /**
     * 每刻统一结算按键：**左键只开左枪，右键只开右枪；同刻都按下才齐射**。
     * 把开火推迟到 tick 末尾，避免"同一次点击派发多个触发器"被当成双发。
     */
    private void flushInput() {
        Player player = svc().self().player();
        if (player == null) {
            pendingLeft = false;
            pendingRight = false;
            return;
        }
        if (pendingLeft) {
            fire(player, 0);
        }
        if (pendingRight) {
            fire(player, 1);
        }
        pendingLeft = false;
        pendingRight = false;
    }

    // ───────── 开火 ─────────

    private void fire(Player player, int hand) {
        //勾爪附着期间只能使用右枪
        if (hand == 0 && hook != null && hook.isAttached()) {
            return;
        }
        if (reloading[hand] || fireCooldown[hand] > 0) {
            return;
        }
        if (ammo[hand] <= 0) {
            reload(player, hand);
            return;
        }
        ammo[hand]--;
        fireCooldown[hand] = FIRE_INTERVAL_TICKS;

        Vector look = player.getEyeLocation().getDirection().normalize();
        Vector right = look.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1e-6) {
            right = new Vector(1, 0, 0);
        }
        right.normalize();
        //hand 0 = 左手 ⇒ 屏幕左侧（-right），hand 1 = 右手 ⇒ 右侧
        double side = hand == 0 ? -SIDE_OFFSET : SIDE_OFFSET;
        Location origin = player.getEyeLocation().add(right.clone().multiply(side))
                .add(look.clone().multiply(0.4d));
        // 微微向准星聚拢：目标点取视线上 40 格处
        Location aim = player.getEyeLocation().add(look.clone().multiply(40d));
        Vector dir = aim.toVector().subtract(origin.toVector()).normalize();

        bullets.add(new Bullet(origin.clone(), dir, player.getUniqueId()));

        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_HURT,
                0.55f, 2.5f);
        player.getWorld().spawnParticle(Particle.DUST, origin, 6, 0.05d, 0.05d, 0.05d, 0d,
                new Particle.DustOptions(Color.fromRGB(150, 220, 255), 0.9f));
        syncItem();
        if (ammo[hand] <= 0) {
            reload(player, hand);
        }
    }

    private void reload(Player player, int hand) {
        if (reloading[hand] || ammo[hand] >= MAX_AMMO) {
            return;
        }
        if (energy == null || !energy.tryConsume(RELOAD_ENERGY)) {
            return;
        }
        reloading[hand] = true;
        reloadLeft[hand] = RELOAD_TICKS;
        lastReloadDots = 0;          // 强制下一次逐刻刷出第一个点
        syncItem();
    }

    // ───────── 逐刻 ─────────

    @Override
    public void update() {
        flushInput();
        Player player = svc().self().player();
        if (player == null || !player.isOnline()) {
            return;
        }
        for (int hand = 0; hand < 2; hand++) {
            if (fireCooldown[hand] > 0) {
                fireCooldown[hand]--;
            }
            if (!reloading[hand]) {
                continue;
            }
            if (--reloadLeft[hand] <= 0) {
                reloading[hand] = false;
                ammo[hand] = MAX_AMMO;
                syncItem();
            }
        }
        syncReloadDisplay();
        tickBullets(player);
    }

    /**
     * **换弹进度只走物品名**（2026-11-14 需求：subtitle 的换弹条挪进名字里的弹药词缀）。
     * <p>名字里的进度是 1~4 个点（{@code 换弹中....}），点数量变化时才重绘 —— 逐刻刷 1 格物品，
     * 但只在真的跳了一格时发。
     */
    private void syncReloadDisplay() {
        int dots = reloadProgressDots();
        if (dots != lastReloadDots) {
            lastReloadDots = dots;
            syncItem();
        }
    }

    /** 换弹进度（1~4 个点；0 = 不在换弹）。两把同时换弹取**慢的那把**。 */
    private int reloadProgressDots() {
        boolean left = reloading[0];
        boolean right = reloading[1];
        if (!left && !right) {
            return 0;
        }
        int doneLeft = left ? reloadDoneQuarters(reloadLeft[0]) : Integer.MAX_VALUE;
        int doneRight = right ? reloadDoneQuarters(reloadLeft[1]) : Integer.MAX_VALUE;
        return Math.max(1, Math.min(doneLeft, doneRight));
    }

    /** 已换比例折成 0~4 个点（32 刻 ⇒ 每 8 刻一格）。 */
    private static int reloadDoneQuarters(int left) {
        int done = (RELOAD_TICKS - Math.max(0, Math.min(RELOAD_TICKS, left))) * 4 / RELOAD_TICKS;
        return Math.max(0, Math.min(4, done));
    }

    private void tickBullets(Player shooter) {
        if (bullets.isEmpty()) {
            return;
        }
        List<Bullet> dead = new ArrayList<>();
        for (Bullet bullet : bullets) {
            if (++bullet.life > BULLET_LIFE_TICKS) {
                dead.add(bullet);
                continue;
            }
            Location from = bullet.pos.clone();
            Location next = from.clone().add(bullet.dir.clone().multiply(SPEED_PER_TICK));
            RayTraceResult blockHit = from.getWorld().rayTraceBlocks(from, bullet.dir, SPEED_PER_TICK,
                    FluidCollisionMode.NEVER, true);
            Player victim = firstHostileAlong(shooter, from, next);
            if (victim != null) {
                hit(shooter, victim, next);
                dead.add(bullet);
                continue;
            }
            if (blockHit != null) {
                from.getWorld().spawnParticle(Particle.DUST, blockHit.getHitPosition().toLocation(from.getWorld()),
                        5, 0.05d, 0.05d, 0.05d, 0d, new Particle.DustOptions(Color.fromRGB(110, 190, 250), 0.8f));
                dead.add(bullet);
                continue;
            }
            bullet.pos = next;
            from.getWorld().spawnParticle(Particle.DUST, next, 2, 0.02d, 0.02d, 0.02d, 0d,
                    new Particle.DustOptions(Color.fromRGB(170, 230, 255), 0.7f));
        }
        bullets.removeAll(dead);
    }

    /**
     * 本刻弹道（{@code from → to}）上第一个敌对目标。
     *
     * <p>两处判定都必须对：
     * <ul>
     *   <li><b>搜索球</b>：以**线段中点**为心、半径 = 半长 + {@link #HIT_RADIUS} + 1.2。
     *       旧实现以 {@code from} 为心、固定 2.2 格 —— 而一帧要走 {@link #SPEED_PER_TICK} 格，
     *       目标正好落在弹道**末端**时到 {@code from} 的距离可能 > 2.2，于是"看着穿过去了却没伤害"。
     *       这是"概率性打不到"的主要来源。</li>
     *   <li><b>命中体</b>：到目标**身体竖直轴**（脚上 {@value #BODY_LOW} ~ {@value #BODY_HIGH}）的最近距离，
     *       不是到"脚上 0.9 格"那一个点的距离（蹲下、跳跃、半砖上都会偏）。</li>
     * </ul>
     */
    private Player firstHostileAlong(Player shooter, Location from, Location to) {
        Vector seg = to.toVector().subtract(from.toVector());
        double len = seg.length();
        if (len < 1e-6) {
            return null;
        }
        Location mid = from.clone().add(seg.clone().multiply(0.5d));
        double searchRadius = len * 0.5d + HIT_RADIUS + 1.2d;
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : mid.getNearbyPlayers(searchRadius)) {
            if (candidate == null || candidate.equals(shooter) || !faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            double distance = distanceToBody(from, seg, candidate);
            //取最近的那个：命中结算给最先被打到的人，而不是遍历顺序里的第一个
            if (distance <= HIT_RADIUS && distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** 弹道线段到"目标身体竖直轴"的最近距离（分层取样；线段 ≤ 2.5 格 ⇒ 误差 < 0.2 格）。 */
    private static double distanceToBody(Location from, Vector seg, Player target) {
        Location feet = target.getLocation();
        double low = feet.getY() + BODY_LOW;
        double high = feet.getY() + BODY_HIGH;
        double best = Double.MAX_VALUE;
        for (int i = 0; i <= BODY_SAMPLES; i++) {
            Vector point = from.toVector().add(seg.clone().multiply(i / (double) BODY_SAMPLES));
            //把该点的 y 夹到身体轴区间内 ⇒ 等价于"点到竖直线段"的距离
            double y = Math.clamp(point.getY(), low, high);
            Vector onAxis = new Vector(feet.getX(), y, feet.getZ());
            best = Math.min(best, point.distance(onAxis));
        }
        return best;
    }

    private void hit(Player shooter, Player victim, Location at) {
        vitals.projectileDamage(victim, shooter,
                AttackPower.projectile(shooter, BULLET_DAMAGE_RATIO), BULLET_KNOCKBACK);
        int specialRoll = ThreadLocalRandom.current().nextInt(SANTE_MAX - SANTE_MIN + 1);
        sante.decreaseSanTE(victim.getUniqueId(),
                AttackPower.special(shooter, SPECIAL_RATIO_MIN + specialRoll * 0.2d));
        if (trauma != null) {
            trauma.requestAddStackCount(1);
        }
        at.getWorld().spawnParticle(Particle.DUST, at, 10, 0.15d, 0.15d, 0.15d, 0d,
                new Particle.DustOptions(Color.fromRGB(150, 220, 255), 1.1f));
        at.getWorld().spawnParticle(Particle.CRIT, at, 6, 0.1d, 0.1d, 0.1d, 0.05d);
    }

    // ───────── 物品 ─────────

    /**
     * 名字里的弹药词缀（2026-11-14，用户二次确认后的口径）：
     * <ul>
     *   <li>平常 ⇒ **原来的写法** {@code 左 5/6 右 3/6}（两把枪各自成对显示，不改成纯数字）；</li>
     *   <li>其中一把在换弹 ⇒ 那一把的 {@code x/6} 换成 {@code 左换弹中..}（点的数量 = 进度，取代原 subtitle 进度条）；</li>
     *   <li>两把都空 ⇒ 红色 {@code NO AMMO}（材质同时换结构空位）；</li>
     *   <li>两把同时换弹 ⇒ 屏障 + {@link #disabledLabel()} 的 {@code 换弹中....}（词缀不再重复左右）。</li>
     * </ul>
     * <p>★ "子弹最多的那把的数量"不在这里 —— 那个数字走**物品栏角标**（{@link #displayStackAmount()}）。
     */
    @Override
    protected String countText() {
        if (reloading[0] && reloading[1]) {
            return null;                     // 屏障分支只留一个「换弹中....」
        }
        if (!reloading[0] && !reloading[1] && Math.max(ammo[0], ammo[1]) <= 0) {
            return "NO AMMO";
        }
        return ammoText(0) + " " + ammoText(1);
    }

    /** 单把枪的词缀：换弹中 ⇒ {@code 左换弹中..}；否则 {@code 左 5/6}。 */
    private String ammoText(int hand) {
        String side = hand == 0 ? "左" : "右";
        if (reloading[hand]) {
            return side + "换弹中" + ".".repeat(Math.max(1, reloadProgressDots()));
        }
        return side + " " + ammo[hand] + "/" + MAX_AMMO;
    }

    /**
     * **物品栏角标 = 两把枪里子弹更多那把的数量**（2026-11-14 需求：这个数字显示在物品栏里，
     * 不写进名字）。两把都空时回落 1（ItemStack 不允许 0），此时材质是结构空位、名字是红 {@code NO AMMO}。
     */
    @Override
    protected int displayStackAmount() {
        return Math.max(1, Math.max(ammo[0], ammo[1]));
    }

    @Override
    protected int displayCount() {
        return Math.max(ammo[0], ammo[1]);
    }

    @Override
    protected int displayMax() {
        return MAX_AMMO;
    }

    /** 两把都空 ⇒ 红字 {@code NO AMMO}；其余（含换弹词缀）用白。 */
    @Override
    protected NamedTextColor countColor() {
        return Math.max(ammo[0], ammo[1]) <= 0 && !reloading[0] && !reloading[1]
                ? NamedTextColor.RED : NamedTextColor.WHITE;
    }

    /** 两把枪同时在换弹才画屏障；屏障上的字用「换弹中....」，其余情况仍是默认 DISABLE。 */
    @Override
    protected String disabledLabel() {
        return reloading[0] && reloading[1]
                ? "换弹中" + ".".repeat(Math.max(1, reloadProgressDots())) : null;
    }

    /** 两把都空 ⇒ 结构空位（NO AMMO）；否则海晶砂粒。 */
    @Override
    protected Material stackMaterial(Material baseMaterial) {
        return Math.max(ammo[0], ammo[1]) <= 0 ? Material.STRUCTURE_VOID : Material.PRISMARINE_CRYSTALS;
    }

    /** 保留原「音澜」的青蓝色加粗名（默认就绪态是阵营绿）。 */
    @Override
    protected Component readyName(Component rawName) {
        return rawName.color(NamedTextColor.AQUA).decorate(TextDecoration.BOLD);
    }

    private void syncItem() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    /**
     * 闸门：硬禁（眩晕/沉默）不放行；**两把枪同时在换弹也不放行**（此刻确实没有能开火的枪 ⇒
     * 屏障「换弹中....」是真实状态，符合"画法 = 闸门"）。
     * <p>单把换弹仍放行 —— 另一把枪还能打（左右独立换弹是原需求）。
     */
    @Override
    protected boolean canUse() {
        if (reloading[0] && reloading[1]) {
            return false;
        }
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return 0;
    }

    /** 单发子弹。 */
    private static final class Bullet {
        private Location pos;
        private final Vector dir;
        private final java.util.UUID owner;
        private int life;

        private Bullet(Location pos, Vector dir, java.util.UUID owner) {
            this.pos = pos;
            this.dir = dir;
            this.owner = owner;
        }
    }
}
