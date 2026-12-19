package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.util.List;

/** 冷识的五档进化被动，随击杀升级逐步解锁特殊值上限加 50、共鸣圈上限 8、无憾还原、救赎冷却减半与新生吸血反哺。 */
public class LetheEvolutionPassive extends EvolutionPassive {

    public static final String ID = "lethe_evolution_passive";

    // ===== 档位常量 =====

    private static final int TIER_CHANT = 1;

    private static final int TIER_RESONANCE = 2;

    private static final int TIER_FATE = 3;

    private static final int TIER_REDEMPTION = 4;

    private static final int TIER_NEW_LIFE = 5;

    public static final int MAX_EVOLUTION_LEVEL = TIER_NEW_LIFE;

    // ===== 档位数值与文案 =====

    public static final int SANTE_MAX_BONUS = 50;

    public static final int EXTENDED_RESONANCE_CAP = 8;

    private static final int BASE_RING_TRIGGER_CAP = 5;

    private record Tier(int level, String text) {
    }

    private static final List<Tier> TIERS = List.of(
            new Tier(TIER_CHANT, "『吟唱』特殊值上限提高50点"),
            new Tier(TIER_RESONANCE, "『共鸣』共鸣圈的触发上限提升至8"),
            new Tier(TIER_FATE, "『无憾』遗忘会记录目标, 并在归还时还原其血量与特殊值"),
            new Tier(TIER_REDEMPTION, "『救赎』重塑的冷却时间减半"),
            new Tier(TIER_NEW_LIFE, "『新生』重塑获得吸血, 共鸣圈内的敌人会反哺冷识")
    );

    public static String tierTextOf(int level) {
        for (Tier tier : TIERS) {
            if (tier.level() == level) {
                return tier.level() + "-" + tier.text();
            }
        }
        return null;
    }

    // ===== 升级消息 =====

    private static final String EVOLUTION_TAG = "[进化]";

    private static final TextColor EVOLUTION_TAG_COLOR = NamedTextColor.LIGHT_PURPLE;

    private static final TextColor EVOLUTION_BODY_COLOR = NamedTextColor.WHITE;

    public static Component evolutionMessage(int level) {
        String tierText = tierTextOf(level);
        if (tierText == null) {
            return null;
        }
        return Component.text(EVOLUTION_TAG, EVOLUTION_TAG_COLOR)
                .decoration(TextDecoration.BOLD, true)
                .append(Component.text(tierText, EVOLUTION_BODY_COLOR)
                        .decoration(TextDecoration.BOLD, false));
    }

    // ===== 实例状态 =====

    private SanTEComponent sante;

    private LetheResonanceComponent resonance;

    private LetheFloatingTextComponent voice;

    private EvolutionLevelUpListener levelUpEntry;

    public LetheEvolutionPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends EvolutionPassive.Specification<LetheEvolutionPassive> {

        public Specification() {
            super(Component.text("进化"),
                    List.of(
                            Component.text(tierTextOf(TIER_CHANT)),
                            Component.text(tierTextOf(TIER_RESONANCE)),
                            Component.text(tierTextOf(TIER_FATE)),
                            Component.text(tierTextOf(TIER_REDEMPTION)),
                            Component.text(tierTextOf(TIER_NEW_LIFE))
                    ));
            requires(SanTEComponent.class)
                    .requires(LetheFloatingTextComponent.class)
                    .requiresOptional(LetheResonanceComponent.class);
        }

        @Override
        public LetheEvolutionPassive create(String id, ComponentServicesPort services) {
            return new LetheEvolutionPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    protected void onStart() {
        sante = svc().components().get(SanTEComponent.class);
        voice = getComponent(LetheFloatingTextComponent.class);
        resonance = findComponent(LetheResonanceComponent.class);
        levelUpEntry = addEvolutionLevelUpListener(this, this::onLevelUp);
        syncTierEffects();
    }

    @Override
    public void stop() {
        super.stop();
        if (sante != null) {
            sante.setMax(SanTEComponent.SANTE_MAX);
        }
        if (resonance != null) {
            resonance.setRingTriggerCap(BASE_RING_TRIGGER_CAP);
        }
        sante = null;
        resonance = null;
        voice = null;
        levelUpEntry = null;
    }

    @Override
    protected void onPlayerKilled(VitalsComponent.PlayerKilledEvent event) {
        if (getCurrentEvolutionLevel() >= MAX_EVOLUTION_LEVEL) {
            return;
        }
        super.onPlayerKilled(event);
    }

    // ===== 升级同步 =====

    private void onLevelUp(LevelUp levelUp) {
        syncTierEffects();
        announce(levelUp.current());
        playLevelUpFeedback();
    }

    private void syncTierEffects() {
        syncSanteMax();
        syncRingTriggerCap();
    }

    private void syncSanteMax() {
        if (sante == null) {
            return;
        }
        int targetMax = SanTEComponent.SANTE_MAX + (hasSanteMaxBonus() ? santeMaxBonus() : 0);
        if (sante.max() == targetMax) {
            return;
        }
        sante.setMax(targetMax);
    }

    private void syncRingTriggerCap() {
        LetheResonanceComponent ring = resonanceOrLate();
        if (ring == null) {
            return;
        }
        ring.setRingTriggerCap(hasExtendedResonance() ? extendedResonanceCap() : BASE_RING_TRIGGER_CAP);
    }

    private LetheResonanceComponent resonanceOrLate() {
        if (resonance == null) {
            resonance = findComponent(LetheResonanceComponent.class);
        }
        return resonance;
    }

    private void announce(int level) {
        Player player = selfPlayer();
        Component message = evolutionMessage(level);
        if (player == null || message == null) {
            return;
        }
        player.sendMessage(message);
    }

    private void playLevelUpFeedback() {
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        LetheVfx.evolutionFlash(player.getWorld(), player.getLocation());
        LetheSound.evolutionLevelUp(player.getWorld(), player.getLocation());
        if (voice != null) {
            voice.say(player, LetheFloatingTextComponent.MOMENT_EVOLVE, null);
        }
    }

    private Player selfPlayer() {
        SelfPort self = svc().self();
        return self == null ? null : self.player();
    }

    // ===== 档位查询 =====

    private boolean hasReached(int tier) {
        return getCurrentEvolutionLevel() >= tier;
    }

    public boolean hasSanteMaxBonus() {
        return hasReached(TIER_CHANT);
    }

    public int santeMaxBonus() {
        return SANTE_MAX_BONUS;
    }

    public boolean hasExtendedResonance() {
        return hasReached(TIER_RESONANCE);
    }

    public int extendedResonanceCap() {
        return EXTENDED_RESONANCE_CAP;
    }

    public boolean hasFateRecall() {
        return hasReached(TIER_FATE);
    }

    public boolean hasReducedReshapeCooldown() {
        return hasReached(TIER_REDEMPTION);
    }

    public boolean hasNewLifeDrain() {
        return hasReached(TIER_NEW_LIFE);
    }
}
