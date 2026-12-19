package com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaFloatingTextComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import java.util.List;

/**
 * 「马提娜」三技能「神罚」，引导 3 秒期间定身并获抗性 II，随后展开半径 25 格的大型魔法阵，持续 7 秒每 0.5 秒对范围内敌人造成 5 点特殊值伤害（共 70 点），技能完全结束后进入 50 秒冷却。
 * <p>脚下像素画魔法阵按 10 片交错绘制且固定不旋转以避免位图残影模糊，上方 3 格的小魔法阵与周身螺旋持续旋转。
 */
public class MatinaJudgmentSkill extends Skill {

    public static final String ID = "matina_skill_judgment";

    private static final int CHANNEL_SECONDS = 3;

    private static final long CHANNEL_TICKS = CHANNEL_SECONDS * 20L;

    private static final int DURATION_SECONDS = 7;

    private static final long DURATION_TICKS = DURATION_SECONDS * 20L;

    private static final double AURA_RADIUS = 25.0d;

    private static final double SKY_CIRCLE_RADIUS = 10.0d;

    private static final double SKY_CIRCLE_HEIGHT = 3.0d;

    private static final double SPIRAL_HEIGHT = 10.0d;

    private static final long FRAME_INTERVAL_TICKS = 1L;

    private static final long TOTAL_TICKS = CHANNEL_TICKS + DURATION_TICKS;

    private static final int DAMAGE_INTERVAL_TICKS = 10;

    private static final int DAMAGE_PER_TICK = 5;

    private static final int TOTAL_SANTE_DAMAGE = 140 / DAMAGE_INTERVAL_TICKS * DAMAGE_PER_TICK;

    private static final int COOLDOWN_TICKS = 1000;

    private static final int ROOT_AMPLIFIER = 255;

    private static final int RESISTANCE_AMPLIFIER = 1;

    private static final int ROOT_DURATION_TICKS = 4;

    private static final double ROOT_MAX_DRIFT = 0.8d;

    /** 脚下像素画魔法阵直径，与技能范围边缘对齐。 */
    private static final double PIXEL_CIRCLE_DIAMETER = AURA_RADIUS * 2d;

    /** 像素画每轮分片数，控制每刻粒子量。 */
    private static final int PIXEL_CIRCLE_SLICES = 10;

    /** 脚下像素画魔法阵相位固定为 0，避免末地烛存活期叠加分片导致画面模糊。 */
    private static final double PIXEL_CIRCLE_PHASE = 0d;

    private static final String PIXEL_CIRCLE_RESOURCE = "/matina_magic_circle.txt";

    private static final int EDGE_POINT_COUNT = 120;

    private static final double PILLAR_HEIGHT = 4.0d;

    private static final int PILLAR_POINTS = 16;

    private static final int IMPACT_PARTICLES = 12;

    private BuffComponent buff;
    private SanTEComponent sante;
    private VitalsComponent vitals;
    private TaskComponent timer;
    private HotbarRenderComponent render;
    // ===== 运行期状态 =====
    private MatinaFloatingTextComponent floatingText;

    private boolean casting;

    private boolean channelDone;

    private long elapsedTicks;

    private Location anchor;

    private double circlePhase;

    private int pixelSlice;

    /** JVM 级懒加载缓存的像素画数据，资源缺失时静默跳过脚下阵面。 */
    private static MatinaRageVfx.PixelArt pixelArt;

    private static boolean pixelArtLoadTried;

    private com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle frameTask;

    private com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle finishTask;

    public MatinaJudgmentSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<MatinaJudgmentSkill> {

        public Specification() {
            super(Component.text("神罚"),
                    List.of(Component.text("引导 3 秒后，在脚下展开 25 格魔法阵"),
                            Component.text("持续 7 秒，对范围内敌人共造成 70 点特殊值伤害"),
                            Component.text("期间自身定身并免疫击退（抗性 II）")),
                    COOLDOWN_TICKS,
                    0,
                    Material.HEART_OF_THE_SEA);
            requires(BuffComponent.class).requires(SanTEComponent.class).requires(VitalsComponent.class)
                    .requires(TaskComponent.class).requires(HotbarRenderComponent.class)
                    .requires(MatinaFloatingTextComponent.class).requires(FactionComponent.class);
        }

        @Override
        public MatinaJudgmentSkill create(String id, ComponentServicesPort services) {
            return new MatinaJudgmentSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        timer = svc().components().get(TaskComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
        floatingText = svc().components().get(MatinaFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        Player caster = svc().self().player();
        if (caster == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        if (casting) {
            return;
        }
        if (floatingText != null) {
            floatingText.onCast(caster);
        }
        casting = true;
        channelDone = false;
        elapsedTicks = 0L;
        circlePhase = 0d;
        pixelSlice = 0;
        anchor = caster.getLocation().clone();

        repaint();

        World world = caster.getWorld();
        if (world != null) {
            world.playSound(caster.getLocation(), Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1.2f, 0.7f);
            world.playSound(caster.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1f, 0.6f);
        }

        frameTask = timer.addScheduleRepeating(this, 1L, FRAME_INTERVAL_TICKS, this::frame);
        finishTask = timer.addScheduleLater(this, TOTAL_TICKS, this::finish);
    }

    /** 推进单刻定身、抗性刷新、阶段特效与伤害跳结算。 */
    private void frame() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            abort();
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            abort();
            return;
        }

        elapsedTicks++;
        if (!channelDone && elapsedTicks >= CHANNEL_TICKS) {
            channelDone = true;
            world.playSound(owner.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.4f, 0.8f);
        }

        applyRoot(owner);

        circlePhase += 0.10d;
        Location ground = owner.getLocation().clone().add(0d, 0.12d, 0d);
        if (channelDone) {
            MatinaRageVfx.PixelArt art = pixelArt();
            if (art != null) {
                MatinaRageVfx.pixelCircle(world, ground, PIXEL_CIRCLE_DIAMETER, PIXEL_CIRCLE_PHASE,
                        pixelSlice, PIXEL_CIRCLE_SLICES, art, MatinaRageVfx.PIXEL_DUST_SIZE);
                pixelSlice = (pixelSlice + 1) % PIXEL_CIRCLE_SLICES;
            }
            MatinaRageVfx.magicCircle(world, ground.clone().add(0d, SKY_CIRCLE_HEIGHT, 0d),
                    SKY_CIRCLE_RADIUS, -circlePhase * 1.5d, 56);
        } else {
            MatinaRageVfx.dustRing(world, ground, AURA_RADIUS, EDGE_POINT_COUNT, circlePhase,
                    MatinaRageVfx.HOLY_WHITE, 1.1f);
        }
        MatinaRageVfx.holySpiralUp(world, owner.getLocation().clone().add(0d, 0.2d, 0d),
                SPIRAL_HEIGHT, 1.1d, circlePhase * 2.4d, 48);

        if (channelDone && elapsedTicks % DAMAGE_INTERVAL_TICKS == 0) {
            applyDamageTick(world, owner);
        }
    }

    /** 施加定身与抗性 II，每刻重刷并拽回越界偏移。 */
    private void applyRoot(Player owner) {
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, ROOT_DURATION_TICKS, ROOT_AMPLIFIER);
            buff.applyPotionEffect(PotionEffectType.RESISTANCE, ROOT_DURATION_TICKS, RESISTANCE_AMPLIFIER);
        }
        Vector velocity = owner.getVelocity();
        owner.setVelocity(new Vector(0d, velocity.getY(), 0d));

        if (anchor != null && anchor.getWorld() == owner.getWorld()
                && anchor.distance(owner.getLocation()) > ROOT_MAX_DRIFT) {
            Location back = anchor.clone();
            back.setYaw(owner.getLocation().getYaw());
            back.setPitch(owner.getLocation().getPitch());
            owner.teleport(back);
        }
    }

    /** 结算一跳半径 25 格内敌人的 5 点特殊值伤害与光柱特效。 */
    private void applyDamageTick(World world, Player owner) {
        if (sante == null) {
            return;
        }
        Location center = owner.getLocation();
        int hit = 0;
        for (Player victim : center.getNearbyPlayers(AURA_RADIUS)) {
            if (victim == null || victim.equals(owner)) {
                continue;
            }
            if (!victim.isOnline() || victim.isDead() || victim.getHealth() <= 0d) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(victim.getUniqueId())) {
                continue;
            }
            sante.decreaseSanTE(victim.getUniqueId(), DAMAGE_PER_TICK);
            world.spawnParticle(org.bukkit.Particle.EXPLOSION, victim.getLocation().clone().add(0d, 1.0d, 0d),
                    1, 0d, 0d, 0d, 0d);
            MatinaRageVfx.purpleRising(world, victim.getLocation().clone(), 1.8d, circlePhase, 10);
            MatinaRageVfx.whitePillar(world, victim.getLocation().clone(), PILLAR_HEIGHT, PILLAR_POINTS);
            hit++;
        }
        if (hit > 0) {
            world.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.1f, 0.7f);
            world.spawnParticle(org.bukkit.Particle.EXPLOSION, center.clone().add(0d, 1.0d, 0d),
                    IMPACT_PARTICLES, 0d, 0d, 0d, 0d);
        }
    }

    /** 正常结束施法，解除定身与抗性并启动 50 秒冷却。 */
    private void finish() {
        detachTasks();
        casting = false;
        channelDone = false;
        elapsedTicks = 0L;
        anchor = null;

        Player owner = svc().self().player();
        if (owner != null) {
            owner.removePotionEffect(PotionEffectType.SLOWNESS);
            owner.removePotionEffect(PotionEffectType.RESISTANCE);
        }
        startCooldown();
        repaint();
        if (owner != null) {
            World world = owner.getWorld();
            if (world != null) {
                world.playSound(owner.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.8f, 1.6f);
            }
        }
    }

    /** 施法被死亡或掉线中断时清理状态，不启动冷却。 */
    private void abort() {
        detachTasks();
        casting = false;
        channelDone = false;
        elapsedTicks = 0L;
        anchor = null;
        repaint();
    }

    private void detachTasks() {
        if (frameTask != null) {
            frameTask.cancel();
            frameTask = null;
        }
        if (finishTask != null) {
            finishTask.cancel();
            finishTask = null;
        }
    }

    private void repaint() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    /** 施法期间为技能物品附加附魔光效提示。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!casting) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    public void stop() {
        detachTasks();
        casting = false;
        channelDone = false;
        elapsedTicks = 0L;
        anchor = null;
        circlePhase = 0d;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    public boolean casting() {
        return casting;
    }

    public boolean channelDone() {
        return channelDone;
    }

    public static int totalSanteDamage() {
        return TOTAL_SANTE_DAMAGE;
    }

    public static double auraRadius() {
        return AURA_RADIUS;
    }

    // ===== 像素画资源加载 =====

    /** 懒加载并缓存像素画资源，两轴同除以最大跨度以保持源画长宽比。 */
    private static synchronized MatinaRageVfx.PixelArt pixelArt() {
        if (pixelArtLoadTried) {
            return pixelArt;
        }
        pixelArtLoadTried = true;
        try (InputStream in = MatinaJudgmentSkill.class.getResourceAsStream(PIXEL_CIRCLE_RESOURCE)) {
            if (in == null) {
                Bukkit.getLogger().warning("[matina] 像素画资源缺失（" + PIXEL_CIRCLE_RESOURCE
                        + "）⇒ 神罚脚下魔法阵不画，其余特效不受影响");
                return null;
            }
            MatinaRageVfx.PixelArt art = parsePixelArt(in);
            if (art == null) {
                Bukkit.getLogger().warning("[matina] 像素画资源为空 ⇒ 神罚脚下魔法阵不画");
                return null;
            }
            pixelArt = art;
            Bukkit.getLogger().info("[matina] 神罚像素画魔法阵已加载：" + art.size() + " 点");
            return pixelArt;
        } catch (Exception failure) {
            Bukkit.getLogger().warning("[matina] 像素画加载失败 ⇒ 神罚脚下魔法阵不画：" + failure);
            return null;
        }
    }

    /** 将像素画输入流解析为归一化 {@link MatinaRageVfx.PixelArt}，每行格式为 {@code <x> <y> <RRGGBB>}。 */
    static MatinaRageVfx.PixelArt parsePixelArt(InputStream in) throws java.io.IOException {
        List<int[]> points = new ArrayList<>();
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;       
                }
                String[] token = line.split("\\s+");
                if (token.length < 3) {
                    continue;
                }
                int px = Integer.parseInt(token[0]);
                int py = Integer.parseInt(token[1]);
                int rgb = Integer.parseInt(token[2], 16);
                points.add(new int[]{px, py, rgb});
                if (px < minX) {
                    minX = px;
                }
                if (px > maxX) {
                    maxX = px;
                }
                if (py < minY) {
                    minY = py;
                }
                if (py > maxY) {
                    maxY = py;
                }
            }
        }
        if (points.isEmpty()) {
            return null;
        }
        double centerX = (minX + maxX) / 2d;
        double centerY = (minY + maxY) / 2d;
        double span = Math.max(1d, Math.max(maxX - minX, maxY - minY));
        float[] localX = new float[points.size()];
        float[] localY = new float[points.size()];
        Color[] colors = new Color[points.size()];
        for (int i = 0; i < points.size(); i++) {
            int[] point = points.get(i);
            localX[i] = (float) ((point[0] - centerX) / span);
            localY[i] = (float) ((point[1] - centerY) / span);
            colors[i] = Color.fromRGB(point[2]);
        }
        return new MatinaRageVfx.PixelArt(localX, localY, colors);
    }
}
