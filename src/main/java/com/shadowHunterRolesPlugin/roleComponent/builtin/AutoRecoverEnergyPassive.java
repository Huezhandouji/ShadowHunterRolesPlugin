package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import net.kyori.adventure.text.Component;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import java.util.List;

public class AutoRecoverEnergyPassive extends PassiveSkill {

    public static final String ID = "autoRecoverEnergy_passive";

    private EnergyComponent energy;

    private int noEnemySurroundTime = 0;
    private int tickSecondRecord = 0;

    public AutoRecoverEnergyPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<AutoRecoverEnergyPassive> {

        public Specification(){
            super(Component.text("自动恢复能量"), List.of(Component.text("周围10格没有敌人时，每秒恢复3点能量")));
            requires(EnergyComponent.class);
            requires(FactionComponent.class);
        }

        @Override
        public AutoRecoverEnergyPassive create(String id, ComponentServicesPort services){
            return new AutoRecoverEnergyPassive(id, services, this);
        }
    }

    /** 周围 10 格无敌对玩家累计满 200 刻后，每 20 刻恢复 3 点能量。 */
    @Override
    public void update() {
        if(svc().components().get(FactionComponent.class).hasEnemyInRange(10)){
            if(noEnemySurroundTime != 0) noEnemySurroundTime = 0;
        }
        else{
            if(noEnemySurroundTime < 200){
                noEnemySurroundTime++;
            }
        }

        if(noEnemySurroundTime >= 200){
            tickSecondRecord++;
            if(tickSecondRecord >= 20){
                tickSecondRecord = 0;
                energy.increase(3);
            }
        }
    }
    @Override
    public void start(){
        energy = svc().components().get(EnergyComponent.class);
    }

}
