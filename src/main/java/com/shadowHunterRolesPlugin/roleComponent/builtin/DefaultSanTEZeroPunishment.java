package com.shadowHunterRolesPlugin.roleComponent.builtin;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.builtin.Buff;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;

import com.shadowHunterRolesPlugin.core.*;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.time.Duration;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;

/**
 * 默认 SanTE 归零惩罚被动。
 * <p>SanTE 降至阈值后进入惩罚状态，施加眩晕、周期真实伤害与粒子特效，期间不锁死 SanTE 数值，眩晕结束时解除状态并将 SanTE 一次性回满。
 */
public class DefaultSanTEZeroPunishment extends PassiveSkill {

    public static final String ID = "default_san_te_zero_punishment";

    public static final int FX_PERIOD_TICKS = 10;

    public static final int TOTEM_BURST_COUNT = 2;

    public static final int SECOND_BURST_DELAY_TICKS = 8;

    private TaskComponent timer;
    private VitalsComponent vitals;
    private BuffComponent buff;
    private SanTEComponent sante;

    private SanTEComponent.Listener santeListener;

    public DefaultSanTEZeroPunishment(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 归零惩罚被动描述符，支持自定义眩晕时长、伤害跳数与每跳最大生命百分比真伤。 */
    public static final class Specification extends PassiveSkill.Specification<DefaultSanTEZeroPunishment> {

        public static final int DEFAULT_STUN_TICKS = 100;
        public static final int DEFAULT_BEATS = 3;
        public static final double DEFAULT_DAMAGE_PER_BEAT_PERCENT = 10d;

        private int stunTicks = DEFAULT_STUN_TICKS;
        private int beats = DEFAULT_BEATS;
        private double damagePerBeatPercentOfMaxHealth = DEFAULT_DAMAGE_PER_BEAT_PERCENT;

        public Specification(){
            super(null, null);
            requires(TaskComponent.class).requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(FactionComponent.class);
            requiresOptional(SanTEComponent.class);
        }

        /** 设置眩晕时长，默认 100 刻。 */
        public Specification setStunTicks(int stunTicks) {
            this.stunTicks = Math.max(1, stunTicks);
            return this;
        }

        /** 设置惩罚跳数，默认 3 跳。 */
        public Specification setBeats(int beats) {
            this.beats = Math.max(1, beats);
            return this;
        }

        /** 设置每跳真实伤害占最大生命的百分比，默认 10%。 */
        public Specification setDamagePerBeatPercentOfMaxHealth(double percent) {
            this.damagePerBeatPercentOfMaxHealth = Math.max(0d, percent);
            return this;
        }

        public int stunTicks() {
            return stunTicks;
        }

        public int beats() {
            return beats;
        }

        public double damagePerBeatPercentOfMaxHealth() {
            return damagePerBeatPercentOfMaxHealth;
        }

        @Override
        public DefaultSanTEZeroPunishment create(String id, ComponentServicesPort services){
            return new DefaultSanTEZeroPunishment(id, services, this);
        }
    }

    private ScheduledHandle punishmentTask;
    private ScheduledHandle punishmentRestoreTask;
    private ScheduledHandle punishmentFxTask;
    private ScheduledHandle punishmentSecondBurstTask;

    @Override
    public void start() {
        timer = svc().components().get(TaskComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        if (sante != null) {
            santeListener = sante.addListener(this, this::onSanTEChange);
        }
    }

    private boolean inSanTEPunishment = false;

    /** 判断当前值是否触发惩罚阈值。 */
    public static boolean triggersPunishment(int threshold, int current) {
        return current <= threshold;
    }

    /** 监听 SanTE 变化并在首次降至阈值时启动惩罚流程。 */
    public void onSanTEChange(SanTEComponent.Change change) {
        int now = change.current();
        if (sante == null) return;
        if(inSanTEPunishment) return;
        if(!sante.punishmentEnabled()) return;
        int threshold = sante.punishmentThreshold();
        if(!triggersPunishment(threshold, now)) return;
        Faction faction = svc().components().get(FactionComponent.class).faction();

        Specification config = (Specification) specification();
        int stunTicks = config.stunTicks();
        int beats = Math.max(1, config.beats());
        double damagePerBeatPercent = Math.max(0d, config.damagePerBeatPercentOfMaxHealth());

        cancelPunishmentTask();

        inSanTEPunishment = true;

        startPunishmentParticleTasks();

        punishmentTask = timer.addScheduleRepeating(this, 0L, 40L, new Runnable() {

                    int count = 0;
                    Player player = svc().self().player();

                    @Override
                    public void run() {
                        if (punishmentTask == null || punishmentTask.isCancelled()) {
                            inSanTEPunishment = false;
                            cancelParticleTasks();
                            return;
                        }
                        if (!player.isOnline() || player.isDead()) {
                            punishmentTask.cancel();
                            inSanTEPunishment = false;
                            cancelParticleTasks();
                            return;
                        }

                        if (count >= beats) {
                            punishmentTask.cancel();
                            inSanTEPunishment = false;
                            cancelParticleTasks();
                            return;
                        }
                        count += 1;

                        Location loc = player.getLocation();

                        if (count == 1) {
                            buff.add(BuffType.STUN, stunTicks);

                            punishmentRestoreTask = timer.addScheduleLater(DefaultSanTEZeroPunishment.this,
                                    (long) stunTicks, () -> {
                                if (!inSanTEPunishment) return;
                                inSanTEPunishment = false;
                                cancelParticleTasks();
                                sante.set(sante.max());
                            });
                            player.playSound(loc, Sound.ITEM_TOTEM_USE, 1f, 1f);

                            Location particleLoc = loc.clone().add(0, 1, 0);
                            particleLoc.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, particleLoc, 30, 0.5d, 0.5d, 0.5d);
                            particleLoc.getWorld().spawnParticle(Particle.SCULK_SOUL, particleLoc, 30, 0.5d, 0.5d, 0.5d);

                            long titleMillis = stunTicks * 50L;
                            Title title = Title.title(
                                    Component.empty(),
                                    Component.empty()
                            );
                            if (faction == Faction.HUNTER) {
                                title = Title.title(
                                        Component.text("⊠恐惧正在注视着你⊠", NamedTextColor.LIGHT_PURPLE),
                                        Component.empty(),
                                        Title.Times.times(
                                                Duration.ZERO,
                                                Duration.ofMillis(titleMillis),
                                                Duration.ZERO
                                        )
                                );
                            } else if (faction == Faction.SHADOW) {
                                title = Title.title(
                                        Component.text("⊠痛苦摸上脊背⊠", NamedTextColor.YELLOW),
                                        Component.empty(),
                                        Title.Times.times(
                                                Duration.ZERO,
                                                Duration.ofMillis(titleMillis),
                                                Duration.ZERO
                                        )
                                );
                            }

                            player.showTitle(title);

                        }

                        if (count != 1) {
                            player.playSound(player.getLocation(), Sound.ENTITY_WITHER_HURT, 1f, 0.1f);
                            Location particleLoc = loc.clone().add(0, 1, 0);
                            particleLoc.getWorld().spawnParticle(Particle.SCULK_SOUL, particleLoc, 30, 0.5d, 0.5d, 0.5d);
                        }
                        double maxHealth = player.getAttribute(Attribute.MAX_HEALTH) != null
                                ? player.getAttribute(Attribute.MAX_HEALTH).getValue() : 20d;
                        vitals.trueDamage(player, null, maxHealth * damagePerBeatPercent / 100d);
                    }
                });
    }

    // ===== 惩罚特效 =====

    /** 启动惩罚期的两次图腾粒子爆发与周期翻滚菱形粒子任务。 */
    private void startPunishmentParticleTasks() {
        Player owner = svc().self().player();
        if (owner == null) {
            return;
        }
        totemBurst(owner.getWorld(), owner.getLocation());
        punishmentSecondBurstTask = timer.addScheduleLater(this, (long) SECOND_BURST_DELAY_TICKS, () -> {
            if (!inSanTEPunishment) return;
            Player now = svc().self().player();
            if (now == null || !now.isOnline() || now.isDead()) return;
            totemBurst(now.getWorld(), now.getLocation());
        });
        int[] frame = {0};
        punishmentFxTask = timer.addScheduleRepeating(this, 0L, FX_PERIOD_TICKS, () -> {
            if (!inSanTEPunishment) {
                cancelParticleTasks();
                return;
            }
            Player now = svc().self().player();
            if (now == null || !now.isOnline() || now.isDead()) {
                cancelParticleTasks();
                return;
            }
            frame[0]++;
            spawnRollingDiamonds(now, frame[0]);
        });
    }

    private void cancelParticleTasks() {
        if (punishmentFxTask != null) {
            punishmentFxTask.cancel();
            punishmentFxTask = null;
        }
        if (punishmentSecondBurstTask != null) {
            punishmentSecondBurstTask.cancel();
            punishmentSecondBurstTask = null;
        }
    }

    /** 生成单次两层扩散的不死图腾粒子爆发。 */
    private static void totemBurst(World world, Location at) {
        if (world == null || at == null) {
            return;
        }
        Location center = at.clone().add(0d, 1.0d, 0d);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 80, 0.9d, 1.0d, 0.9d, 0.08d);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 40, 0.35d, 0.5d, 0.35d, 0.02d);
        world.spawnParticle(Particle.END_ROD, center, 16, 1.2d, 1.2d, 1.2d, 0.05d);
    }

    /** 生成一对反向翻滚的大小菱形粒子。 */
    private static void spawnRollingDiamonds(Player player, int frame) {
        if (player == null) {
            return;
        }
        World world = player.getWorld();
        if (world == null) {
            return;
        }
        Location center = player.getLocation().add(0d, 1.15d, 0d);
        spawnDiamond(world, center, 1.65d, 2.2f, Color.fromRGB(18, 18, 18),
                bigDiamondSpin(frame), 0.35d, 6);
        spawnDiamond(world, center.clone().add(0d, 0.1d, 0d), 0.85d, 0.95f, Color.fromRGB(150, 150, 150),
                smallDiamondSpin(frame), -0.35d, 4);
    }

    /** 绕中心按指定旋转与倾角绘制单个菱形粒子。 */
    private static void spawnDiamond(World world, Location center, double radius, float size, Color color,
                                     double spin, double tilt, int edgePoints) {
        Particle.DustOptions dust = new Particle.DustOptions(color, size);
        double cosSpin = Math.cos(spin);
        double sinSpin = Math.sin(spin);
        double cosTilt = Math.cos(tilt);
        double sinTilt = Math.sin(tilt);
        for (int edge = 0; edge < 4; edge++) {
            Vector from = diamondVertex(edge, radius);
            Vector to = diamondVertex((edge + 1) % 4, radius);
            for (int i = 0; i < edgePoints; i++) {
                double t = i / (double) edgePoints;
                Vector point = from.clone().multiply(1d - t).add(to.clone().multiply(t));
                double x = point.getX() * cosSpin - point.getZ() * sinSpin;
                double z = point.getX() * sinSpin + point.getZ() * cosSpin;
                double y = point.getY() * cosTilt - z * sinTilt;
                double z2 = point.getY() * sinTilt + z * cosTilt;
                world.spawnParticle(Particle.DUST, center.clone().add(x, y, z2), 1, 0d, 0d, 0d, 0d, dust);
            }
        }
    }

    static Vector diamondVertex(int index, double radius) {
        return switch (index) {
            case 0 -> new Vector(0d, radius, 0d);
            case 1 -> new Vector(radius, 0d, 0d);
            case 2 -> new Vector(0d, -radius, 0d);
            default -> new Vector(-radius, 0d, 0d);
        };
    }

    static double bigDiamondSpin(int frame) {
        return frame * 0.30d;
    }

    static double smallDiamondSpin(int frame) {
        return -frame * 0.45d;
    }

    private void cancelPunishmentTask(){
        if(punishmentTask != null){
            punishmentTask.cancel();
            punishmentTask = null;
        }
        if(punishmentRestoreTask != null){
            punishmentRestoreTask.cancel();
            punishmentRestoreTask = null;
        }
        cancelParticleTasks();
    }

    /** 停止惩罚任务、粒子任务并复位状态标记与监听。 */
    @Override
    public void stop() {
        cancelPunishmentTask();
        inSanTEPunishment = false;
        if (sante != null && santeListener != null) {
            sante.removeListener(santeListener);
            santeListener = null;
        }
    }
}
