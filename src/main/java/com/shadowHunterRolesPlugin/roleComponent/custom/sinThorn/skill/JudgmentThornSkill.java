package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.SinThornVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import java.util.List;

/** 「罪棘」三技能「审判孤刺」，引导 2 秒期间定身并获得抗性 II、附魔光效与范围特效，引导结束后对 20 格内敌人造成 12 点无护甲伤害（血量低于 20 直接处决）并生成尖牙特效，随后进入 40 秒冷却。 */
public class JudgmentThornSkill extends Skill {

    public static final String ID = "sinThorn_skill_judgment";

    private static final long CHANNEL_TICKS = 40L;

    private static final long CHANNEL_FRAME_INTERVAL_TICKS = 2L;

    private static final double JUDGMENT_RADIUS = 20.0;

    private static final double JUDGMENT_DAMAGE = 12.0;

    private static final double EXECUTE_HEALTH_THRESHOLD = 20.0;

    private static final double EXECUTE_OVERKILL = 1000d;

    private static final int ROOT_SLOWNESS_AMPLIFIER = 255;

    private static final int RESISTANCE_AMPLIFIER = 1;

    private static final double ROOT_MAX_DRIFT = 0.8d;

    private static final double EDGE_PHASE_PER_FRAME = 1.0d;

    private static final int TARGET_EXPLOSION_INTERVAL_TICKS = 10;

    private static final double PURPLE_COLUMN_HEIGHT = 4.0d;
    private static final double PURPLE_COLUMN_RADIUS = 0.6d;

    private BuffComponent buff;
    private VitalsComponent vitals;
    private TaskComponent timer;

    private ScheduledHandle castTask;

    private ScheduledHandle channelVfxTask;

    private Location anchor;

    private double edgePhase = 0d;

    private int channelTicks = 0;

    /** 引导中标志，冷却推迟到引导结束启动，用于阻挡重复施放。 */
    private boolean channeling = false;

    private HotbarRenderComponent render;

    public JudgmentThornSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<JudgmentThornSkill> {

        public Specification() {
            super(Component.text("审判孤刺"),
                    List.of(Component.text("引导2秒后，对20格内所有敌人刺出：12点魔法伤害；若其血量低于20则直接秒杀")),
                    800,
                    0,
                    Material.AMETHYST_SHARD);
            requires(BuffComponent.class).requires(VitalsComponent.class).requires(TaskComponent.class)
                    .requires(HotbarRenderComponent.class)
                    .requires(FactionComponent.class);
        }

        @Override
        public JudgmentThornSkill create(String id, ComponentServicesPort services) {
            return new JudgmentThornSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        timer = svc().components().get(TaskComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
    }

    private void repaint() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    @Override
    public void onCast(CastSignal signal) {
        Player caster = svc().self().player();

        if (!buff.canCastSkill()) {
            return;
        }

        if (channeling) {
            return;
        }
        channeling = true;

        repaint();

        anchor = caster.getLocation().clone();
        edgePhase = 0d;
        channelTicks = 0;

        caster.getWorld().playSound(caster.getLocation().clone(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 0.6f);

        channelVfxTask = timer.addScheduleRepeating(this, CHANNEL_FRAME_INTERVAL_TICKS,
                CHANNEL_FRAME_INTERVAL_TICKS, this::channelFrame);

        castTask = timer.addScheduleLater(this, CHANNEL_TICKS, this::release);

    }

    /** 推进单帧引导定身、抗性 II 与范围及敌方引导粒子。 */
    private void channelFrame() {
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            stopChannelVfx();
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        int shortDuration = (int) CHANNEL_FRAME_INTERVAL_TICKS + 4;
        buff.applyPotionEffect(PotionEffectType.SLOWNESS, shortDuration, ROOT_SLOWNESS_AMPLIFIER);
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, shortDuration, RESISTANCE_AMPLIFIER);

        Vector velocity = owner.getVelocity();
        owner.setVelocity(new Vector(0d, velocity.getY(), 0d));

        if (anchor != null && anchor.getWorld() == world
                && anchor.distance(owner.getLocation()) > ROOT_MAX_DRIFT) {
            Location back = anchor.clone();
            back.setYaw(owner.getLocation().getYaw());
            back.setPitch(owner.getLocation().getPitch());
            owner.teleport(back);
        }

        edgePhase += EDGE_PHASE_PER_FRAME;
        channelTicks += (int) CHANNEL_FRAME_INTERVAL_TICKS;
        Location center = owner.getLocation();

        for (int i = 0; i < 4; i++) {
            double angle = i * (Math.PI / 2d);
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            SinThornVfx.spawnCross(world, center.clone().add(dx * 1.7d, 1.0d, dz * 1.7d),
                    dx, dz, 0.95d, 5, Particle.END_ROD);
        }

        SinThornVfx.spawnOrbitingExplosions(world, center, JUDGMENT_RADIUS, edgePhase, 12, 0.6d);

        boolean explosionFrame = channelTicks % TARGET_EXPLOSION_INTERVAL_TICKS == 0;

        for (Player victim : center.getNearbyPlayers(JUDGMENT_RADIUS)) {
            if (victim == null || victim.equals(owner)) continue;
            if (victim.isDead() || !victim.isOnline() || victim.getHealth() <= 0d) continue;
            if (!svc().components().get(FactionComponent.class).isHostile(victim)) continue;

            Location base = victim.getLocation();

            if (explosionFrame) {
                world.spawnParticle(Particle.EXPLOSION, base.clone().add(0, 1, 0), 1, 0, 0, 0, 0);
            }

            SinThornVfx.spawnPurpleHelix(world, base, edgePhase * 1.7d,
                    PURPLE_COLUMN_HEIGHT, PURPLE_COLUMN_RADIUS, 20);
        }
    }

    /** 引导结束释放大招，清除定身与光效、启动冷却并结算伤害、处决与尖牙特效。 */
    private void release() {
        stopChannelVfx();
        channeling = false;
        repaint();   

        if (svc().self().player() != null) {
            buff.removePotionEffect(PotionEffectType.SLOWNESS);
            buff.removePotionEffect(PotionEffectType.RESISTANCE);
        }

        startCooldown();

        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Location center = owner.getLocation();
        float yaw = (float) Math.toRadians(center.getYaw());

        SinThornVfx.spawnFangShape(world, center.clone(), yaw, 3.2d);

        for (Player victim : center.getNearbyPlayers(JUDGMENT_RADIUS)) {
            if (victim == null || victim.equals(owner)) continue;
            if (victim.isDead() || !victim.isOnline() || victim.getHealth() <= 0d) continue;
            if (!svc().components().get(FactionComponent.class).isHostile(victim)) continue;

            double healthBefore = victim.getHealth();
            if (healthBefore < EXECUTE_HEALTH_THRESHOLD) {
                vitals.trueDamage(victim, owner, healthBefore + EXECUTE_OVERKILL);
            } else {
                vitals.trueDamage(victim, owner, JUDGMENT_DAMAGE);
            }

            SinThornVfx.spawnFangShape(world, victim.getLocation().clone(),
                    (float) Math.toRadians(victim.getLocation().getYaw()), 1.2d);
        }

        world.playSound(center, Sound.ENTITY_WITHER_DEATH, 1f, 1.4f);
    }

    private void stopChannelVfx() {
        if (channelVfxTask != null) {
            channelVfxTask.cancel();
            channelVfxTask = null;
        }
    }

    /** 引导期间为技能物品附加附魔光效提示。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!channeling) {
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
        stopChannelVfx();
        if (castTask != null) {
            castTask.cancel();
            castTask = null;
        }
        anchor = null;
        channeling = false;
    }

    @Override
    protected boolean canUse() {
        return buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }
}
