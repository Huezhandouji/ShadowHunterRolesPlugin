package com.shadowHunterRolesPlugin.roleComponent.custom.red;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 「红」的流血被动组件，管理流血层数账本（基础上限 15、每秒结算 1 层直接伤害）、15 格内「饮血」回复与每 3 次命中触发的「何足挂齿」。
 * <p>各技能在 {@code start()} 中注册减冷却回调，避免与技能形成双向依赖环。
 */
public class RedBleedPassive extends PassiveSkill {

    public static final String ID = "red_bleed_passive";

    public static final int BASE_MAX_BLEED = 15;

    public static final int BASE_SETTLE_PER_SECOND = 1;

    public static final int SETTLE_INTERVAL_TICKS = 20;

    public static final double DRINK_RADIUS = 15d;

    public static final int HIT_STREAK = 3;

    public static final int FRUGAL_SANTE = 16;

    public static final double FRUGAL_HEAL = 4d;

    public static final int FRUGAL_CD_REFUND = 20;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private RedEvolutionPassive evolution;

    private final Map<UUID, Integer> bleed = new HashMap<>();
    private final Map<UUID, Integer> resolveRequests = new HashMap<>();
    private final List<Runnable> cooldownReducers = new ArrayList<>();

    private int secondTimer;
    private int hitCount;

    public RedBleedPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<RedBleedPassive> {

        public Specification() {
            super(Component.text("流血 / 饮血 / 何足挂齿"),
                    List.of(
                            Component.text("命中挂 5 层流血（上限 15，进化后 20）"),
                            Component.text("每秒结算 1 层，每层 1 点直接伤害"),
                            Component.text("15 格内每个流血敌人：每秒回 1 生命 + 1 特殊值"),
                            Component.text("每 3 次命中：回 16 特殊值 + 4 生命，技能 CD -1 秒")
                    ));
            requires(VitalsComponent.class).requires(SanTEComponent.class).requires(RedEvolutionPassive.class);
        }

        @Override
        public RedBleedPassive create(String id, ComponentServicesPort services) {
            return new RedBleedPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = getComponent(VitalsComponent.class);
        sante = getComponent(SanTEComponent.class);
        evolution = getComponent(RedEvolutionPassive.class);
    }

    @Override
    public void stop() {
        bleed.clear();
        resolveRequests.clear();
        cooldownReducers.clear();
        hitCount = 0;
    }

    // ===== 读写与回调入口 =====

    public void applyStacks(UUID victimId, int amount) {
        if (victimId == null || amount <= 0) {
            return;
        }
        int current = bleed.getOrDefault(victimId, 0);
        bleed.put(victimId, Math.clamp(current + amount, 0, cap()));
    }

    public int stacksOf(UUID victimId) {
        return victimId == null ? 0 : bleed.getOrDefault(victimId, 0);
    }

    public void requestResolve(UUID victimId, int stacks) {
        if (victimId != null && stacks > 0) {
            resolveRequests.put(victimId, stacks);
        }
    }

    public void settleAll(Player caster, int stacks) {
        if (caster == null || stacks <= 0) {
            return;
        }
        for (UUID id : new ArrayList<>(bleed.keySet())) {
            Player victim = Bukkit.getPlayer(id);
            if (canReceiveBleed(victim)) {
                settle(victim, caster, stacks);
            }
        }
    }

    public int bleedingNear(Player caster, double radius) {
        if (caster == null) {
            return 0;
        }
        int count = 0;
        for (Player candidate : caster.getLocation().getNearbyPlayers(radius)) {
            if (candidate != null && !candidate.equals(caster) && canReceiveBleed(candidate)
                    && stacksOf(candidate.getUniqueId()) > 0) {
                count++;
            }
        }
        return count;
    }

    public void registerCooldownReducer(Runnable reducer) {
        if (reducer != null) {
            cooldownReducers.add(reducer);
        }
    }

    public void unregisterCooldownReducer(Runnable reducer) {
        cooldownReducers.remove(reducer);
    }

    /** 记录一次普攻或技能命中（单次动作无论命中几人只计 1 次），每满 3 次触发「何足挂齿」。 */
    public void onPlayerHit(Player caster) {
        if (caster == null) {
            return;
        }
        hitCount++;
        if (hitCount < HIT_STREAK) {
            return;
        }
        hitCount = 0;

        int santeGain = FRUGAL_SANTE + (evolution == null ? 0 : evolution.frugalSanTEBonus());
        double heal = FRUGAL_HEAL + (evolution == null ? 0d : evolution.frugalHealBonus());
        sante.increase(santeGain);
        vitals.heal(caster, heal);
        for (Runnable reducer : new ArrayList<>(cooldownReducers)) {
            reducer.run();
        }
        if (evolution != null && evolution.frugalSettleStacks() > 0) {
            settleAll(caster, evolution.frugalSettleStacks());
        }
        RedFx.heal(caster);
    }

    // ===== 每秒推进 =====

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null || !player.isOnline()) {
            return;
        }
        purge();
        drainRequests(player);

        if (++secondTimer < SETTLE_INTERVAL_TICKS) {
            return;
        }
        secondTimer = 0;

        settleSecond(player);
        drink(player);
    }

    private void settleSecond(Player caster) {
        int perSecond = BASE_SETTLE_PER_SECOND + (evolution == null ? 0 : evolution.extraSettlePerSecond());
        for (UUID id : new ArrayList<>(bleed.keySet())) {
            Player victim = Bukkit.getPlayer(id);
            if (!canReceiveBleed(victim)) {
                bleed.remove(id);
                continue;
            }
            settle(victim, caster, perSecond);
        }
    }

    private void drink(Player caster) {
        int times = 1 + (evolution == null ? 0 : evolution.extraDrinkTimes());
        for (int i = 0; i < times; i++) {
            int count = bleedingNear(caster, DRINK_RADIUS);
            if (count <= 0) {
                return;
            }
            vitals.heal(caster, count);
            sante.increase(count);
        }
    }

    // ===== 内部结算 =====

    private void drainRequests(Player caster) {
        if (resolveRequests.isEmpty()) {
            return;
        }
        List<UUID> handled = new ArrayList<>(resolveRequests.keySet());
        for (UUID id : handled) {
            Integer amount = resolveRequests.remove(id);
            Player victim = Bukkit.getPlayer(id);
            if (victim != null && amount != null) {
                settle(victim, caster, amount);
            }
        }
    }

    private void settle(Player victim, Player caster, int amount) {
        UUID id = victim.getUniqueId();
        int current = bleed.getOrDefault(id, 0);
        if (current <= 0 || amount <= 0) {
            return;
        }
        int settled = Math.min(amount, current);
        int left = current - settled;
        if (left <= 0) {
            bleed.remove(id);
        } else {
            bleed.put(id, left);
        }
        vitals.physicalDamage(victim, caster, settled, 0d);
        RedFx.bleedTick(victim);
    }

    private void purge() {
        if (bleed.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(bleed.keySet())) {
            Integer value = bleed.get(id);
            if (value == null || value <= 0 || !canReceiveBleed(Bukkit.getPlayer(id))) {
                bleed.remove(id);
            }
        }
    }

    private int cap() {
        return evolution == null ? BASE_MAX_BLEED : evolution.bleedCap();
    }

    public static boolean canReceiveBleed(Player victim) {
        return victim != null && victim.isOnline() && !victim.isDead() && victim.getHealth() > 0d;
    }
}
