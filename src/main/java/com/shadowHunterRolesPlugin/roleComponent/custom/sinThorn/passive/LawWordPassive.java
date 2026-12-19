package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 「罪棘」被动「律法之言」，为主武器近战与尖牙命中目标挂上 15 秒罪罚，每 0.5 秒削减 1 点 SanTE（重复命中刷新时长，不叠层）。 */
public class LawWordPassive extends PassiveSkill {

    public static final String ID = "sinThorn_passive_lawWord";

    private static final int LAW_DURATION_TICKS = 300;

    private static final int LAW_TICK_INTERVAL_TICKS = 10;

    private static final int SANTE_PER_TICK = 1;

    private final Map<UUID, Integer> lawRemainingTicks = new HashMap<>();

    private SanTEComponent sante;

    private int tickCounter = 0;

    public LawWordPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<LawWordPassive> {

        public Specification() {
            super(Component.text("律法之言"),
                    List.of(Component.text("每次攻击附加15秒罪罚：每0.5秒削减目标1点特殊值")));
            requires(SanTEComponent.class);
        }

        @Override
        public LawWordPassive create(String id, ComponentServicesPort services) {
            return new LawWordPassive(id, services, this);
        }
    }

    /** 为目标挂上或刷新 15 秒「律法之言」罪罚，供近战与尖牙共用。 */
    public void applyLaw(UUID victimId) {
        if (victimId == null) {
            return;
        }
        lawRemainingTicks.put(victimId, LAW_DURATION_TICKS);
    }

    public int activeLawCount() {
        return lawRemainingTicks.size();
    }

    @Override
    public void start() {
        sante = svc().components().get(SanTEComponent.class);
    }

    @Override
    public void update() {
        if (lawRemainingTicks.isEmpty()) {
            return;
        }

        tickCounter++;
        if (tickCounter < LAW_TICK_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        List<UUID> finished = new ArrayList<>();

        for (Map.Entry<UUID, Integer> entry : lawRemainingTicks.entrySet()) {
            UUID victimId = entry.getKey();
            Integer recorded = entry.getValue();
            int remaining = recorded != null ? recorded : 0;

            Player victim = Bukkit.getPlayer(victimId);
            if (victim == null || victim.isDead() || !victim.isOnline() || victim.getHealth() <= 0d) {
                finished.add(victimId);
                continue;
            }

            if (sante != null) {
                sante.decreaseSanTE(victimId, SANTE_PER_TICK);
            }

            int left = remaining - LAW_TICK_INTERVAL_TICKS;
            if (left <= 0) {
                finished.add(victimId);
            } else {
                lawRemainingTicks.put(victimId, left);
            }
        }

        for (UUID victimId : finished) {
            lawRemainingTicks.remove(victimId);
        }
    }

    @Override
    public void stop() {
        lawRemainingTicks.clear();
        tickCounter = 0;
    }
}
