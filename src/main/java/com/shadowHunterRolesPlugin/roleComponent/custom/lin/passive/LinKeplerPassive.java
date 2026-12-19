package com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 「林」被动「开普勒装置」，每秒优先按 4 比 1 将高于特殊值的能量转为特殊值，否则回复 1 点能量，能量高于 25 或 50 时分别维持速度 I 与生命恢复 I 并附带图腾粒子。 */
public class LinKeplerPassive extends PassiveSkill {

    public static final String ID = "lin_passive_kepler";

    public static final int TICK_PERIOD = 20;

    public static final int ENERGY_GAIN_PER_SECOND = 1;

    public static final int CONVERT_ENERGY_COST = 4;

    public static final int CONVERT_SANTE_GAIN = 1;

    public static final int SPEED_THRESHOLD = 25;

    public static final int REGEN_THRESHOLD = 50;

    public static final int FOOTPRINT_ENERGY = 25;

    private static final int AURA_REFRESH_TICKS = 60;

    private EnergyComponent energy;
    private SanTEComponent sante;
    private BuffComponent buff;

    private HotbarRenderComponent render;

    private int tickCounter;

    private double footprintPhase;

    private boolean converting;

    public LinKeplerPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<LinKeplerPassive> {

        public Specification() {
            super(Component.text("开普勒装置"),
                    List.of(
                            Component.text("每秒回复1点能量"),
                            Component.text("当特殊值比能量低时，优先以每秒4能量的速率转换为特殊值"),
                            Component.text("能量大于25时获得速度I，大于50时获得生命恢复I"),
                            Component.text("转换期间喷出不死图腾粒子并伴随轻声经验吸取音效"),
                            Component.text("能量足够时脚下出现不死图腾踪迹粒子")
                    ));
            requires(EnergyComponent.class).requires(SanTEComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinKeplerPassive create(String id, ComponentServicesPort services) {
            return new LinKeplerPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        energy = svc().components().get(EnergyComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        tickCounter = 0;
        footprintPhase = 0d;
        converting = false;
    }

    @Override
    public void stop() {
        tickCounter = 0;
        footprintPhase = 0d;
        converting = false;
    }

    /** 每刻按秒结算能量转换或回复，刷新增益与脚下踪迹并请求热键栏重绘。 */
    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || energy == null || sante == null) {
            return;
        }

        tickCounter++;
        if (tickCounter >= TICK_PERIOD) {
            tickCounter = 0;
            runSecondBeat(owner);
        }

        refreshAuras(owner);

        drawFootprint(owner);

        if (render != null) {
            render.requestRepaint();
        }
    }

    /** 执行每秒一次的转换或回能节拍，转换时播放图腾粒子与经验吸取音效。 */
    private void runSecondBeat(Player owner) {
        boolean shouldConvert = shouldConvert(energy.current(), sante.current());
        if (shouldConvert && energy.current() >= CONVERT_ENERGY_COST) {
            energy.decrease(CONVERT_ENERGY_COST);
            sante.increase(CONVERT_SANTE_GAIN);
            Location at = owner.getLocation().clone().add(0d, 1d, 0d);
            LinVfx.keplerConvert(owner.getWorld(), at);
            LinSound.keplerSiphonSound(owner.getWorld(), owner.getLocation());
            converting = true;
        } else {
            energy.increase(ENERGY_GAIN_PER_SECOND);
            converting = false;
        }
    }

    /** 当特殊值低于能量且能量足够支付转换消耗时返回 true。 */
    public static boolean shouldConvert(int energy, int sante) {
        return sante < energy;
    }

    /** 按当前能量阈值刷新速度 I 与生命恢复 I，跌破阈值时移除对应效果。 */
    private void refreshAuras(Player owner) {
        if (buff == null) {
            return;
        }
        int current = energy.current();
        if (current > SPEED_THRESHOLD) {
            buff.applyPotionEffect(PotionEffectType.SPEED, AURA_REFRESH_TICKS, 0);
        } else if (owner.hasPotionEffect(PotionEffectType.SPEED)) {
            owner.removePotionEffect(PotionEffectType.SPEED);
        }
        if (current > REGEN_THRESHOLD) {
            buff.applyPotionEffect(PotionEffectType.REGENERATION, AURA_REFRESH_TICKS, 0);
        } else if (owner.hasPotionEffect(PotionEffectType.REGENERATION)) {
            owner.removePotionEffect(PotionEffectType.REGENERATION);
        }
    }

    private void drawFootprint(Player owner) {
        if (energy.current() < FOOTPRINT_ENERGY) {
            return;
        }
        footprintPhase += 0.35d;
        if (footprintPhase > Math.PI * 2d) {
            footprintPhase -= Math.PI * 2d;
        }
        LinVfx.keplerFootprint(owner.getWorld(), owner.getLocation(), footprintPhase);
    }

    public boolean converting() {
        return converting;
    }
}
