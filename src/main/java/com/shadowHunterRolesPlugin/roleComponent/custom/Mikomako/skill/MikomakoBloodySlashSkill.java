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
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** 二技能「血腥连斩」，0.2 秒内逐刻传送突进 10 格并结算沿途伤害，消耗充能可追加真伤与回血，命中敌人返还 6 秒冷却。 */
public class MikomakoBloodySlashSkill extends Skill {

    public static final String ID = "mikomako_skill_bloody_slash";

    public static final double DASH_DISTANCE = 10d;

    public static final int DASH_TICKS = 4;

    public static final double STEP = DASH_DISTANCE / DASH_TICKS;

    public static final double HIT_RADIUS = 2d;

    public static final double PHYSICAL = 12d;

    public static final int SANTE_MIN = 4;
    public static final int SANTE_MAX = 6;

    public static final double CHARGE_TRUE = 3d;

    public static final double CHARGE_HEAL = 3d;

    public static final int COOLDOWN_REFUND_TICKS = 120;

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

    private ScheduledHandle dashTask;
    private final Set<UUID> hitOnce = new HashSet<>();

    public MikomakoBloodySlashSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<MikomakoBloodySlashSkill> {

        public Specification() {
            super(
                    Component.text("血腥连斩"),
                    List.of(
                            Component.text("0.2 秒突进 10 格"),
                            Component.text("沿途 r=2：12 物理 + 4~6 特殊值"),
                            Component.text("消耗 1 层充能：+3 真伤，回复 3 生命"),
                            Component.text("命中敌人则 CD 缩短 6 秒")
                    ),
                    160,
                    5,
                    Material.GOLD_INGOT
            );
            requires(EnergyComponent.class).requires(BuffComponent.class).requires(VitalsComponent.class)
                    .requires(SanTEComponent.class).requires(FactionComponent.class)
                    .requires(TaskComponent.class).requires(MikomakoChargeComponent.class)
                    .requires(MikomakoSanDrainComponent.class);
            requiresOptional(MikomakoFloatingTextComponent.class);
        }

        @Override
        public MikomakoBloodySlashSkill create(String id, ComponentServicesPort services) {
            return new MikomakoBloodySlashSkill(id, services, this);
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
        Player caster = svc().self().player();
        if (caster == null || !buff.canCastSkill()) {
            return;
        }
        if (!energy.tryConsume(getEnergyCost())) {
            return;
        }

        hitOnce.clear();
        startCooldown();

        final Location start = caster.getLocation().clone();
        final Vector dir = start.getDirection().setY(0d).normalize();
        final int[] tick = {0};

        MikomakoSound.dash(caster);
        if (voice != null) {
            voice.sayMoment(caster, MikomakoFloatingTextComponent.MOMENT_SKILL_BLOODY);
        }

        dashTask = timers.addScheduleRepeating(this, 1L, 1L, () -> {
            Player player = svc().self().player();
            if (player == null || !player.isOnline() || player.isDead()) {
                finishDash(caster);
                return;
            }
            tick[0]++;
            Location next = start.clone().add(dir.clone().multiply(STEP * tick[0]));
            if (isBlocked(next)) {
                finishDash(caster);
                return;
            }
            player.teleport(next);
            player.setFallDistance(0f);
            MikomakoVfx.dashTrail(next);
            damageAround(player, next);
            if (tick[0] >= DASH_TICKS) {
                finishDash(caster);
            }
        });
    }

    private boolean isBlocked(Location location) {
        return location.getBlock().getType().isSolid()
                || location.clone().add(0d, 1d, 0d).getBlock().getType().isSolid();
    }

    private void damageAround(Player caster, Location center) {
        int san = sante.current();
        for (Player victim : center.getNearbyPlayers(HIT_RADIUS)) {
            if (victim == null || victim.equals(caster) || !faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            if (!hitOnce.add(victim.getUniqueId())) {
                continue;
            }
            vitals.physicalDamage(victim, caster, PHYSICAL);
            int special = SANTE_MIN + ThreadLocalRandom.current().nextInt(SANTE_MAX - SANTE_MIN + 1);
            sante.decreaseSanTE(victim.getUniqueId(), special);
            MikomakoVfx.hitMarker(victim, victim.getTicksLived());
        }
        MikomakoSound.hit(caster);
    }

    private void finishDash(Player caster) {
        if (dashTask != null) {
            dashTask.cancel();
            dashTask = null;
        }
        if (!hitOnce.isEmpty()) {
            int san = sante.current();
            if (sanDrain != null) {
                sanDrain.onHit();
            }
            int used = charge.consume(1);
            if (used > 0) {
                for (UUID id : hitOnce) {
                    Player victim = org.bukkit.Bukkit.getPlayer(id);
                    if (victim != null && victim.isOnline() && !victim.isDead()) {
                        vitals.trueDamage(victim, caster, CHARGE_TRUE * used);
                    }
                }
                vitals.heal(caster, CHARGE_HEAL + MikomakoMadness.healBonus(san));
                MikomakoVfx.chargeBurst(caster);
            }
            if (MikomakoMadness.controlEcho(san)) {
                applyControlEcho(caster);
            }
            startCooldown(Math.max(0, getCooldownTicks() - COOLDOWN_REFUND_TICKS));
            MikomakoSound.chargedHit(caster);
        }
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

    @Override
    public void stop() {
        if (dashTask != null) {
            dashTask.cancel();
            dashTask = null;
        }
        hitOnce.clear();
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
