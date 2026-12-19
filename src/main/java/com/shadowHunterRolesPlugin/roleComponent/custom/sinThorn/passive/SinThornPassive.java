package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.SinThornVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * 「罪棘」核心被动「召唤者尖牙」，常态每 1.5 秒对 7 格内最近敌人召唤 {@code EvokerFangs}（6 点原版伤害），经 0.3 秒骨白螺旋前摇破土并在 0.3 秒后结算 4 点特殊值伤害与「律法之言」罪罚。
 * <p>「罪恶的辩护」生效期间攻速缩短至 0.5 秒并改为攻击范围内全部敌人。
 */
public class SinThornPassive extends PassiveSkill {

    public static final String ID = "sinThorn_passive_thorn";

    private static final double FANG_RADIUS = 7.0;

    private static final int NORMAL_INTERVAL_TICKS = 30;

    private static final int EMPOWERED_INTERVAL_TICKS = 10;

    private static final int FANG_SANTE_DAMAGE = 4;

    private static final long FANG_WINDUP_TICKS = 6L;

    private static final long FANG_SETTLE_DELAY_TICKS = 6L;

    private static final long SPIRAL_FRAME_INTERVAL_TICKS = 2L;

    private static final int SPIRAL_FRAMES = 3;

    private LawWordPassive lawWord;

    private SanTEComponent sante;

    private TaskComponent timer;

    private int tickCounter = 0;
    private int vfxTick = 0;
    private double crossPhase = 0d;
    private boolean empowered = false;

    public SinThornPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<SinThornPassive> {

        public Specification() {
            super(Component.text("罪棘"),
                    List.of(Component.text("靠近你的敌人（7格内）每1.5秒被召唤者尖牙撕咬，受到6点伤害并损失4点特殊值")));
            requires(TaskComponent.class);
            requires(SanTEComponent.class);
            requires(LawWordPassive.class);
            requires(FactionComponent.class);
        }

        @Override
        public SinThornPassive create(String id, ComponentServicesPort services) {
            return new SinThornPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        lawWord = svc().components().get(LawWordPassive.class);
        timer = svc().components().get(TaskComponent.class);
        sante = svc().components().get(SanTEComponent.class);
    }

    /** 切换「罪恶的辩护」强化态，开启后缩短攻速并改为范围群攻。 */
    public void setEmpowered(boolean value) {
        this.empowered = value;
    }

    @Override
    public void update() {
        Player self = svc().self().player();
        if (self == null || self.isDead() || !self.isOnline()) {
            return;
        }

        if (empowered) {
            vfxTick++;
            if (vfxTick % 2 == 0) {
                crossPhase += 0.12d;
                SinThornVfx.spawnOrbitingPoints(self.getWorld(), self.getLocation(),
                        FANG_RADIUS, crossPhase, 36, 0.30d, Particle.ELECTRIC_SPARK);
            }
        }

        tickCounter++;
        int interval = empowered ? EMPOWERED_INTERVAL_TICKS : NORMAL_INTERVAL_TICKS;
        if (tickCounter < interval) {
            return;
        }
        tickCounter = 0;

        List<Player> targets = hostilesAround(self);
        if (targets.isEmpty()) {
            return;
        }

        if (!empowered) {
            targets = List.of(nearest(self, targets));
        }

        for (Player victim : targets) {
            bite(self, victim);
        }
    }

    /** 执行一次完整撕咬，依次调度前摇螺旋、唤魔者尖牙破土与延时特殊值罪罚结算。 */
    private void bite(Player self, Player victim) {
        final Location at = victim.getLocation().clone();
        final World world = self.getWorld();
        if (world == null) {
            return;
        }

        for (int frame = 1; frame <= SPIRAL_FRAMES; frame++) {
            final int f = frame;
            timer.addScheduleLater(this, f * SPIRAL_FRAME_INTERVAL_TICKS, () -> {
                World w = self.getWorld();
                if (w == null) {
                    return;
                }
                SinThornVfx.spawnSpiral(w, at.clone(), f * 0.9d, 0.65d + f * 0.05d, 1.8d,
                        12, SinThornVfx.BONE_WHITE);
            });
        }

        timer.addScheduleLater(this, FANG_WINDUP_TICKS, () -> {
            World w = self.getWorld();
            if (w == null) {
                return;
            }
            EvokerFangs fang = w.spawn(at.clone(), EvokerFangs.class);
            if (fang != null) {
                fang.setOwner(self);
            }
            SinThornVfx.spawnBurst(w, at.clone(), 18, 0.45d, Particle.CRIT);
            w.playSound(at.clone(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1f, 0.8f);
        });

        timer.addScheduleLater(this, FANG_WINDUP_TICKS + FANG_SETTLE_DELAY_TICKS, () -> {
            Player current = Bukkit.getPlayer(victim.getUniqueId());
            if (current == null || current.isDead() || !current.isOnline() || current.getHealth() <= 0d) {
                return;
            }
            if (sante != null) {
                sante.decreaseSanTE(current.getUniqueId(), FANG_SANTE_DAMAGE);
            }
            if (lawWord != null) {
                lawWord.applyLaw(current.getUniqueId());
            }
        });
    }

    @Override
    public void stop() {
        tickCounter = 0;
        vfxTick = 0;
        crossPhase = 0d;
        empowered = false;
    }

    private List<Player> hostilesAround(Player self) {
        List<Player> result = new ArrayList<>();
        for (Player candidate : self.getLocation().getNearbyPlayers(FANG_RADIUS)) {
            if (candidate == null || candidate.equals(self)) continue;
            if (candidate.isDead() || !candidate.isOnline() || candidate.getHealth() <= 0d) continue;
            if (!svc().components().get(FactionComponent.class).isHostile(candidate)) continue;
            result.add(candidate);
        }
        return result;
    }

    private Player nearest(Player self, List<Player> candidates) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player candidate : candidates) {
            double distance = candidate.getLocation().distanceSquared(self.getLocation());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }
}
