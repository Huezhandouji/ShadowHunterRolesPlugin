package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** 冷识三技能「重塑」，引导 1.25 秒期间禁用其他技能并暂停共鸣圈伤害，随后立方体坠落造成范围伤害与 3 秒浮空，进化后获得冷却减半与吸血反哺。 */
public class LetheReshapeSkill extends Skill {

    public static final String ID = "lethe_reshape_skill";

    // ===== 数值常量 =====

    private static final int BASE_COOLDOWN_TICKS = 1300;

    private static final int BASE_COOLDOWN_SECONDS = BASE_COOLDOWN_TICKS / 20;

    private static final int CHANNEL_TICKS = 25;

    private static final int SLOWNESS_SAFETY_TICKS = 10;

    private static final int CHANNEL_SLOWNESS_AMPLIFIER = 2;

    private static final int FALL_TICKS = 5;

    private static final int CUBE_ANIMATION_TICKS = 40;

    private static final int CUBE_FALL_STEP = (CUBE_ANIMATION_TICKS - CHANNEL_TICKS) / FALL_TICKS;

    private static final double MAIN_RADIUS = 15d;

    private static final double MARK_RADIUS = 10d;

    private static final double SOUL_DAMAGE = 5d;

    private static final int SANTE_DAMAGE = 15;

    private static final double FLOAT_HEIGHT = 10d;

    private static final int FLOAT_TICKS = 60;

    private static final int FALL_PROTECTION_TICKS = 100;

    private static final int DRAIN_INTERVAL_TICKS = 5;

    private static final int RING_FEEDBACK_INTERVAL_TICKS = 10;

    private static final double DRAIN_HEAL = 1d;

    private static final int DRAIN_SANTE = 1;

    private static final double RING_RADIUS = 3.0d;

    // ===== 状态与协作组件 =====

    private enum Phase {
        IDLE,
        CHANNEL,
        FALL,
        EFFECT
    }

    private record Levitated(Player victim, World world, double baseY) {
    }

    private Phase phase = Phase.IDLE;

    private int phaseTicks;

    private int cubeAnimationTick;

    private Location impactCenter;

    private final List<Levitated> levitated = new ArrayList<>();

    private boolean channelSlownessApplied;

    private LetheResonanceComponent resonance;
    private BuffComponent buff;
    private VitalsComponent vitals;
    private SanTEComponent sante;
    private FactionComponent faction;
    private LetheEvolutionPassive evolution;
    private HotbarRenderComponent render;
    private LetheFloatingTextComponent voice;

    public LetheReshapeSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<LetheReshapeSkill> {

        public Specification() {
            super(Component.text("重塑"),
                    List.of(
                            Component.text("引导1.25秒（缓慢III、其它技能禁用、共鸣圈被动伤害暂停）"),
                            Component.text("巨大的蓝色立方体在冷识位置落下爆开：r=" + (int) MAIN_RADIUS
                                    + " 敌人受" + (int) SOUL_DAMAGE + "灵魂(TRUE)+" + SANTE_DAMAGE + "特殊值"),
                            Component.text("每个标记箭位置再爆一次：r=" + (int) MARK_RADIUS + "，同样伤害"),
                            Component.text("受击者立刻向上浮空" + (int) FLOAT_HEIGHT + "格，持续"
                                    + (FLOAT_TICKS / 20) + "秒"),
                            Component.text("进化[5]「新生」：浮空目标每0.25秒为冷识回1生命+1特殊值"),
                            Component.text("CD " + BASE_COOLDOWN_SECONDS + "s（进化[4]「救赎」后减半）")
                    ),
                    BASE_COOLDOWN_TICKS,
                    0,
                    Material.BLUE_ICE);
            requires(LetheResonanceComponent.class)
                    .requires(BuffComponent.class)
                    .requires(VitalsComponent.class)
                    .requires(SanTEComponent.class)
                    .requires(FactionComponent.class)
                    .requires(LetheEvolutionPassive.class)
                    .requires(HotbarRenderComponent.class)
                    .requires(LetheFloatingTextComponent.class);
        }

        @Override
        public LetheReshapeSkill create(String id, ComponentServicesPort services) {
            return new LetheReshapeSkill(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        resonance = svc().components().get(LetheResonanceComponent.class);
        buff = svc().components().get(BuffComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        faction = svc().components().get(FactionComponent.class);
        evolution = getComponent(LetheEvolutionPassive.class);
        render = svc().components().get(HotbarRenderComponent.class);
        voice = svc().components().get(LetheFloatingTextComponent.class);
    }

    @Override
    public void stop() {
        releaseChannelResources();
        levitated.clear();
        phase = Phase.IDLE;
        phaseTicks = 0;
        impactCenter = null;
        resonance = null;
        buff = null;
        vitals = null;
        sante = null;
        faction = null;
        evolution = null;
        render = null;
        voice = null;
    }

    // ===== 施放与四段状态机 =====

    @Override
    public void onCast(CastSignal signal) {
        if (signal.trigger() != CastTrigger.RIGHT_CLICK) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        if (!canUse()) {
            return;
        }
        if (phase != Phase.IDLE) {
            return;
        }
        Player self = selfPlayer();
        if (self == null) {
            return;
        }
        beginChannel(self);
    }

    @Override
    public void update() {
        if (phase == Phase.IDLE) {
            return;   
        }
        Player self = selfPlayer();
        if (self == null || !self.isOnline() || self.isDead()) {
            abort();
            return;
        }
        switch (phase) {
            case CHANNEL -> tickChannel(self);
            case FALL -> tickFall();
            case EFFECT -> tickEffect(self);
            default -> {
            }
        }
    }

    private void beginChannel(Player self) {
        phase = Phase.CHANNEL;
        phaseTicks = 0;
        cubeAnimationTick = 0;
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS,
                    CHANNEL_TICKS + SLOWNESS_SAFETY_TICKS, CHANNEL_SLOWNESS_AMPLIFIER);
            channelSlownessApplied = true;   
        }
        if (resonance != null) {
            resonance.suspendRingDamage(true);
        }
        LetheSound.reshapeChannel(self.getWorld(), self.getLocation());
        say(self, LetheFloatingTextComponent.MOMENT_RESHAPE_CHANNEL);
        repaint();
    }

    private void tickChannel(Player self) {
        LetheVfx.reshapeCubeFall(self.getWorld(), self.getLocation(), phaseTicks);
        LetheVfx.reshapeAura(self.getWorld(), self.getLocation(), phaseTicks);
        phaseTicks++;
        if (!canUse()) {
            interruptChannel();
            return;
        }
        if (phaseTicks >= CHANNEL_TICKS) {
            beginFall(self);
        }
    }

    private void beginFall(Player self) {
        phase = Phase.FALL;
        phaseTicks = 0;
        cubeAnimationTick = CHANNEL_TICKS;   
        impactCenter = self.getLocation().clone();
        releaseChannelResources();
        repaint();
    }

    private void tickFall() {
        if (impactCenter == null || impactCenter.getWorld() == null) {
            abort();
            return;
        }
        cubeAnimationTick = Math.min(CUBE_ANIMATION_TICKS, cubeAnimationTick + CUBE_FALL_STEP);
        LetheVfx.reshapeCubeFall(impactCenter.getWorld(), impactCenter, cubeAnimationTick);
        phaseTicks++;
        if (phaseTicks >= FALL_TICKS) {
            impact();
        }
    }

    private void impact() {
        Player self = selfPlayer();
        if (self == null || impactCenter == null || impactCenter.getWorld() == null) {
            abort();
            return;
        }
        World world = impactCenter.getWorld();
        LetheVfx.reshapeImpact(world, impactCenter);
        LetheSound.reshapeImpact(world, impactCenter);
        say(self, LetheFloatingTextComponent.MOMENT_RESHAPE_IMPACT);

        LinkedHashSet<Player> hit = new LinkedHashSet<>(hostilesNear(impactCenter, MAIN_RADIUS));
        for (Location point : markedPoints()) {
            LetheVfx.reshapeMarkExplosion(point.getWorld(), point);
            hit.addAll(hostilesNear(point, MARK_RADIUS));
        }

        int shardIndex = 0;
        for (Player victim : hit) {
            if (victim.isDead() || !victim.isOnline()) {
                continue;
            }
            if (vitals != null) {
                vitals.trueDamage(victim, self, SOUL_DAMAGE);
            }
            if (sante != null) {
                sante.decreaseSanTE(victim.getUniqueId(), SANTE_DAMAGE);
            }
            LetheVfx.reshapeShard(victim.getWorld(), victim.getLocation(), shardIndex++);
            if (victim.isDead() || !victim.isOnline()) {
                continue;   
            }
            levitated.add(new Levitated(victim, victim.getWorld(), victim.getLocation().getY()));
            LetheVfx.reshapeFloat(victim.getWorld(), victim.getLocation());
        }

        startCooldown(cooldownTicks());
        phase = Phase.EFFECT;
        phaseTicks = 0;
        repaint();
    }

    private void tickEffect(Player self) {
        phaseTicks++;
        double progress = Math.min(1d, phaseTicks / (double) FLOAT_TICKS);
        for (int i = levitated.size() - 1; i >= 0; i--) {
            Levitated entry = levitated.get(i);
            Player victim = entry.victim();
            if (victim == null || !victim.isOnline() || victim.isDead()
                    || victim.getWorld() == null || !victim.getWorld().equals(entry.world())) {
                levitated.remove(i);   
                continue;
            }
            Location current = victim.getLocation();
            double targetY = entry.baseY() + FLOAT_HEIGHT * progress;
            victim.teleport(new Location(current.getWorld(), current.getX(), targetY, current.getZ(),
                    current.getYaw(), current.getPitch()));
            victim.setFallDistance(0f);   
        }

        if (evolution != null && evolution.hasNewLifeDrain()) {
            boolean selfAlive = !self.isDead() && self.isOnline();
            if (selfAlive && phaseTicks % DRAIN_INTERVAL_TICKS == 0) {
                drainLevitated();
            }
            if (selfAlive && phaseTicks % RING_FEEDBACK_INTERVAL_TICKS == 0) {
                drainRingVictims();
            }
        }

        if (phaseTicks >= FLOAT_TICKS) {
            finishEffect();
        }
    }

    private void finishEffect() {
        for (Levitated entry : levitated) {
            Player victim = entry.victim();
            if (victim == null || !victim.isOnline() || victim.isDead() || victim.getWorld() == null) {
                continue;
            }
            LetheSound.reshapeFloat(victim.getWorld(), victim.getLocation());
            if (buff != null) {
                buff.applyPotionEffectTo(victim, PotionEffectType.SLOW_FALLING, FALL_PROTECTION_TICKS, 0);
            }
        }
        levitated.clear();
        phase = Phase.IDLE;
        phaseTicks = 0;
        impactCenter = null;
        repaint();
    }

    private void drainLevitated() {
        for (Levitated entry : levitated) {
            Player victim = entry.victim();
            if (victim == null || !victim.isOnline() || victim.isDead()) {
                continue;
            }
            if (vitals != null) {
                vitals.heal(DRAIN_HEAL);
            }
            if (sante != null) {
                sante.increase(DRAIN_SANTE);
            }
            LetheVfx.damageSoul(victim.getWorld(), victim.getLocation());
        }
    }

    private void drainRingVictims() {
        List<Location> points = markedPoints();
        if (points.isEmpty()) {
            return;
        }
        for (Levitated entry : levitated) {
            Player victim = entry.victim();
            if (victim == null || !victim.isOnline() || victim.isDead()) {
                continue;
            }
            if (!withinAnyPoint(victim.getLocation(), points, RING_RADIUS)) {
                continue;
            }
            if (vitals != null) {
                vitals.heal(DRAIN_HEAL);
            }
            if (sante != null) {
                sante.increase(DRAIN_SANTE);
            }
            LetheVfx.damageSante(victim.getWorld(), victim.getLocation());
        }
    }

    private void interruptChannel() {
        releaseChannelResources();
        phase = Phase.IDLE;
        phaseTicks = 0;
        impactCenter = null;
        repaint();
    }

    private void abort() {
        releaseChannelResources();
        levitated.clear();
        phase = Phase.IDLE;
        phaseTicks = 0;
        impactCenter = null;
    }

    private void releaseChannelResources() {
        if (channelSlownessApplied) {
            channelSlownessApplied = false;
            if (buff != null) {
                buff.removePotionEffect(PotionEffectType.SLOWNESS);
            }
        }
        if (resonance != null) {
            resonance.suspendRingDamage(false);
        }
    }

    // ===== 冷却与索敌 =====

    private int cooldownTicks() {
        if (evolution != null && evolution.hasReducedReshapeCooldown()) {
            return BASE_COOLDOWN_TICKS / 2;
        }
        return BASE_COOLDOWN_TICKS;
    }

    private List<Player> hostilesNear(Location center, double radius) {
        List<Player> result = new ArrayList<>();
        World world = center == null ? null : center.getWorld();
        if (world == null || faction == null) {
            return result;
        }
        Player self = selfPlayer();
        double radiusSquared = radius * radius;
        for (Entity entity : world.getNearbyEntities(center, radius, radius, radius)) {
            if (!(entity instanceof Player candidate)) {
                continue;
            }
            if (candidate.isDead() || !candidate.isOnline() || candidate.equals(self)) {
                continue;
            }
            if (!world.equals(candidate.getWorld())) {
                continue;
            }
            if (candidate.getLocation().distanceSquared(center) > radiusSquared) {
                continue;
            }
            if (!faction.isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            result.add(candidate);
        }
        return result;
    }

    private List<Location> markedPoints() {
        if (resonance == null) {
            return List.of();
        }
        List<Location> points = resonance.markedArrowPoints();
        if (points == null || points.isEmpty()) {
            return List.of();
        }
        return points.stream()
                .filter(point -> point != null && point.getWorld() != null)
                .toList();
    }

    private boolean withinAnyPoint(Location at, List<Location> points, double radius) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        double radiusSquared = radius * radius;
        for (Location point : points) {
            if (!at.getWorld().equals(point.getWorld())) {
                continue;
            }
            if (at.distanceSquared(point) <= radiusSquared) {
                return true;
            }
        }
        return false;
    }

    // ===== 基类契约与工具 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }

    private void repaint() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    private void say(Player self, String moment) {
        if (voice != null && self != null) {
            voice.say(self, moment, null);
        }
    }

    // ===== 对外读口 =====

    public boolean isChanneling() {
        return phase == Phase.CHANNEL;
    }

    public boolean isEffectActive() {
        return phase == Phase.EFFECT;
    }

    public int levitatedCount() {
        return levitated.size();
    }
}
