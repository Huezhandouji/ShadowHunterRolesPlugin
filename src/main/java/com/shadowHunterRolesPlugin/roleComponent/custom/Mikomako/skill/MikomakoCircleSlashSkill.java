package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoChargeComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoMadness;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoSanDrainComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** 三技能「圆弧斩」，引导 0.8 秒获得缓慢与抗性，随后对周围 8 格（40 档 9 格）敌人造成范围伤害、回血与充能追加真伤。 */
public class MikomakoCircleSlashSkill extends Skill {

    public static final String ID = "mikomako_skill_circle_slash";

    public static final int CHANNEL_TICKS = 16;

    public static final int CHANNEL_SLOW_AMPLIFIER = 3;

    public static final int CHANNEL_RESIST_AMPLIFIER = 2;

    public static final double RADIUS = 8d;

    public static final double RADIUS_BONUS = 1d;

    public static final double PHYSICAL = 14d;

    public static final int SANTE_MIN = 4;
    public static final int SANTE_MAX = 6;

    public static final double HEAL_PER_ENEMY = 4d;

    public static final double CHARGE_TRUE = 3d;

    public static final double CHARGE_HEAL_PER_ENEMY = 4d;

    public static final int SWEEP_TICKS = 10;

    public static final double ECHO_RADIUS = 6d;

    private EnergyComponent energy;
    private BuffComponent buff;
    private VitalsComponent vitals;
    private SanTEComponent sante;
    private FactionComponent faction;
    private TaskComponent timers;
    private MikomakoChargeComponent charge;
    private MikomakoSanDrainComponent sanDrain;
    private MikomakoFloatingTextComponent voice;

    private ScheduledHandle channelVfxTask;
    private ScheduledHandle detonateTask;
    private ScheduledHandle sweepTask;

    public MikomakoCircleSlashSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<MikomakoCircleSlashSkill> {

        public Specification() {
            super(
                    Component.text("圆弧斩"),
                    List.of(
                            Component.text("引导 0.8 秒（缓慢 IV + 抗性 III）"),
                            Component.text("周围 8 格：14 物理 + 4~6 特殊值"),
                            Component.text("每命中一名敌人回复 4 生命"),
                            Component.text("消耗 1 层充能：每敌 +3 真伤、+4 回复")
                    ),
                    120,
                    10,
                    Material.MAGMA_CREAM
            );
            requires(EnergyComponent.class).requires(BuffComponent.class).requires(VitalsComponent.class)
                    .requires(SanTEComponent.class).requires(FactionComponent.class)
                    .requires(TaskComponent.class).requires(MikomakoChargeComponent.class)
                    .requires(MikomakoSanDrainComponent.class);
            requiresOptional(MikomakoFloatingTextComponent.class);
        }

        @Override
        public MikomakoCircleSlashSkill create(String id, ComponentServicesPort services) {
            return new MikomakoCircleSlashSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        energy = getComponent(EnergyComponent.class);
        buff = getComponent(BuffComponent.class);
        vitals = getComponent(VitalsComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        timers = getComponent(TaskComponent.class);
        charge = getComponent(MikomakoChargeComponent.class);
        sanDrain = getComponent(MikomakoSanDrainComponent.class);
        voice = getComponent(MikomakoFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        final Player caster = svc().self().player();
        if (caster == null || !buff.canCastSkill()) {
            return;
        }
        if (!energy.tryConsume(getEnergyCost())) {
            return;
        }

        startCooldown();

        buff.applyPotionEffect(PotionEffectType.SLOWNESS, CHANNEL_TICKS + 6, CHANNEL_SLOW_AMPLIFIER, true, false);
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, CHANNEL_TICKS + 6, CHANNEL_RESIST_AMPLIFIER, true, false);
        MikomakoSound.channelStart(caster);
        if (voice != null) {
            voice.sayMoment(caster, MikomakoFloatingTextComponent.MOMENT_SKILL_CIRCLE);
        }

        final double radius = RADIUS
                + (MikomakoMadness.circleReachBonus(sante.current()) ? RADIUS_BONUS : 0d);
        MikomakoVfx.channelRange(caster.getLocation(), radius, 0);
        showChannelText(caster, "圆");

        final int[] phase = {0};
        channelVfxTask = timers.addScheduleRepeating(this, 1L, 2L, () -> {
            Player player = svc().self().player();
            if (player == null || !player.isOnline() || player.isDead()) {
                cancelChannel(player);
                return;
            }
            phase[0]++;
            MikomakoVfx.channelRange(player.getLocation(), radius, phase[0]);
            switch (phase[0]) {
                case 2 -> {
                    showChannelText(player, "圆弧");
                    MikomakoSound.channelTick(player, 1);
                }
                case 4 -> {
                    showChannelText(player, "圆弧~");
                    MikomakoSound.channelTick(player, 2);
                }
                case 6 -> MikomakoSound.channelTick(player, 3);
                default -> {
                }
            }
        });

        detonateTask = timers.addScheduleLater(this, CHANNEL_TICKS, () -> detonate(caster, radius));
    }

    private void detonate(Player caster, double radius) {
        if (channelVfxTask != null) {
            channelVfxTask.cancel();
            channelVfxTask = null;
        }
        if (caster == null || !caster.isOnline() || caster.isDead()) {
            return;
        }

        int san = sante.current();
        Location center = caster.getLocation();
        Vector forward = center.getDirection().setY(0d);
        if (forward.lengthSquared() < 1e-6) {
            forward = new Vector(0, 0, 1);
        }
        forward.normalize();
        List<Player> victims = new ArrayList<>();

        for (Player victim : center.getNearbyPlayers(radius)) {
            if (victim == null || victim.equals(caster) || !faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            victims.add(victim);
            vitals.physicalDamage(victim, caster, PHYSICAL);
            int special = SANTE_MIN + ThreadLocalRandom.current().nextInt(SANTE_MAX - SANTE_MIN + 1);
            sante.decreaseSanTE(victim.getUniqueId(), special);
            MikomakoVfx.slashHit(victim, victims.size());
        }

        if (!victims.isEmpty() && sanDrain != null) {
            sanDrain.onHit();
        }

        double heal = HEAL_PER_ENEMY * victims.size() + MikomakoMadness.healBonus(san) * victims.size();
        int used = victims.isEmpty() ? 0 : charge.consume(1);
        if (used > 0) {
            for (Player victim : victims) {
                vitals.trueDamage(victim, caster, CHARGE_TRUE * used);
            }
            heal += CHARGE_HEAL_PER_ENEMY * victims.size();
            MikomakoVfx.chargeBurst(caster);
        }
        if (heal > 0d) {
            vitals.heal(caster, heal);
        }

        if (MikomakoMadness.controlEcho(san)) {
            applyControlEcho(caster);
        }

        MikomakoSound.channelRelease(caster);
        showSlashTitle(caster);
        MikomakoVfx.impact(center, used > 0);
        playSweep(center, radius, victims, used > 0, forward);
    }

    private void showChannelText(Player player, String text) {
        player.showTitle(Title.title(
                Component.empty(),
                Component.text(text, NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(120))));
    }

    private void showSlashTitle(Player player) {
        player.showTitle(Title.title(
                Component.text("斩！", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.empty(),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(450), Duration.ofMillis(150))));
    }

    private void playSweep(Location center, double radius, List<Player> victims, boolean charged,
                           Vector forward) {
        final int[] step = {0};
        sweepTask = timers.addScheduleRepeating(this, 1L, 1L, () -> {
            step[0]++;
            double angle = 90d - step[0] * (360d / SWEEP_TICKS);
            MikomakoVfx.shockwaveWave(center, forward, radius, angle, step[0]);
            for (Player victim : victims) {
                if (victim != null && victim.isOnline() && !victim.isDead()) {
                    MikomakoVfx.rollingDiamond(victim, step[0]);
                }
            }
            if (step[0] >= SWEEP_TICKS) {
                if (sweepTask != null) {
                    sweepTask.cancel();
                    sweepTask = null;
                }
                if (charged) {
                    MikomakoVfx.chargedRing(center, radius);
                }
            }
        });
    }

    private void applyControlEcho(Player caster) {
        for (Player target : caster.getLocation().getNearbyPlayers(ECHO_RADIUS)) {
            if (target == null || target.equals(caster) || !faction.isHostileTo(target.getUniqueId())) {
                continue;
            }
            buff.applyPotionEffectTo(target, PotionEffectType.SLOWNESS, 20, 0, true, false);
        }
        buff.applyPotionEffect(PotionEffectType.ABSORPTION, 100, 0, true, false);
        MikomakoVfx.controlEcho(caster.getLocation());
    }

    private void cancelChannel(Player player) {
        if (channelVfxTask != null) {
            channelVfxTask.cancel();
            channelVfxTask = null;
        }
        if (detonateTask != null) {
            detonateTask.cancel();
            detonateTask = null;
        }
    }

    @Override
    public void stop() {
        cancelChannel(null);
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy == null ? 0 : energy.current();
    }
}
