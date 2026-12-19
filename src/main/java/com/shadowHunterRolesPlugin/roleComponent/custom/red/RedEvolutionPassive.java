package com.shadowHunterRolesPlugin.roleComponent.custom.red;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

import java.util.List;

/** 「红」的四档进化被动，依次解锁流血上限提升至 20、何足挂齿强化并追加全体 4 层流血、最大生命加 10 与每秒额外 1 层流血及饮血双倍触发。 */
public class RedEvolutionPassive extends EvolutionPassive {

    public static final String ID = "red_evolution_passive";

    public static final NamespacedKey HEALTH_BONUS_KEY = KeyFactory.Registry.of("red_health_bonus");

    public static final int MAX_EVOLUTION_LEVEL = 4;

    private static final int TIER_CRIMSON = 3;

    public static final double CRIMSON_MAX_HEALTH_BONUS = 10d;

    public static final int DEEP_BLEED_CAP = 20;

    private VitalsComponent vitals;
    private EvolutionLevelUpListener levelUpEntry;
    private boolean healthApplied;

    public RedEvolutionPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends EvolutionPassive.Specification<RedEvolutionPassive> {

        public Specification() {
            super(Component.text("红 · 进化"),
                    List.of(
                            Component.text("1-『深沉』流血层数上限增加到 20"),
                            Component.text("2-『彷徨』何足挂齿 +4 特殊值 / +2 生命，并结算所有流血敌人 4 层"),
                            Component.text("3-『殷红』获得 10 永久最大生命值"),
                            Component.text("4-『浸血』每秒额外结算 1 层流血、饮血额外触发一次")
                    ));
        }

        @Override
        public RedEvolutionPassive create(String id, ComponentServicesPort services) {
            return new RedEvolutionPassive(id, services, this);
        }
    }

    @Override
    protected void onStart() {
        vitals = svc().components().get(VitalsComponent.class);
        levelUpEntry = addEvolutionLevelUpListener(this, this::onLevelUp);
    }

    @Override
    public void stop() {
        super.stop();
        if (vitals != null && selfPlayer() != null) {
            vitals.removeHealthModifier(HEALTH_BONUS_KEY);
        }
        vitals = null;
        levelUpEntry = null;
        healthApplied = false;
    }

    @Override
    protected void onPlayerKilled(VitalsComponent.PlayerKilledEvent event) {
        if (getCurrentEvolutionLevel() >= MAX_EVOLUTION_LEVEL) {
            return;
        }
        super.onPlayerKilled(event);
    }

    private void onLevelUp(LevelUp levelUp) {
        announce(levelUp.current());
        if (!healthApplied && levelUp.current() >= TIER_CRIMSON) {
            healthApplied = true;
            applyCrimson();
        }
    }

    private void applyCrimson() {
        Player player = selfPlayer();
        if (player == null || vitals == null) {
            return;
        }
        vitals.applyHealthModifier(HEALTH_BONUS_KEY, VitalsComponent.BASE_MAX_HEALTH + CRIMSON_MAX_HEALTH_BONUS);
        vitals.restoreFull(player);
    }

    private void announce(int level) {
        Player player = selfPlayer();
        Component message = evolutionMessage(level);
        if (player != null && message != null) {
            player.sendMessage(message);
        }
    }

    private Player selfPlayer() {
        SelfPort self = svc().self();
        return self == null ? null : self.player();
    }

    public static Component evolutionMessage(int level) {
        String text = switch (level) {
            case 1 -> "『深沉』——流血的上限，也变深了。";
            case 2 -> "『彷徨』——我数着你的脚步，一遍又一遍。";
            case 3 -> "『殷红』——我的血，为你多留了一分。";
            case 4 -> "『浸血』——浸透了，就再也洗不掉了。";
            default -> null;
        };
        if (text == null) {
            return null;
        }
        return Component.text("红 · " + level + " ", NamedTextColor.DARK_RED)
                .decorate(TextDecoration.BOLD)
                .append(Component.text(text, NamedTextColor.WHITE));
    }

    // ===== 进化读口 =====

    public int bleedCap() {
        return getCurrentEvolutionLevel() >= 1 ? DEEP_BLEED_CAP : RedBleedPassive.BASE_MAX_BLEED;
    }

    public int frugalSanTEBonus() {
        return getCurrentEvolutionLevel() >= 2 ? 4 : 0;
    }

    public double frugalHealBonus() {
        return getCurrentEvolutionLevel() >= 2 ? 2d : 0d;
    }

    public int frugalSettleStacks() {
        return getCurrentEvolutionLevel() >= 2 ? 4 : 0;
    }

    public int extraSettlePerSecond() {
        return getCurrentEvolutionLevel() >= 4 ? 1 : 0;
    }

    public int extraDrinkTimes() {
        return getCurrentEvolutionLevel() >= 4 ? 1 : 0;
    }
}
