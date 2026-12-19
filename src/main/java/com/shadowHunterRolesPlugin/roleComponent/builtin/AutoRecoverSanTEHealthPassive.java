package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import java.util.List;

/** 脱战回复 SanTE 与生命的旧内建被动，现已由 {@link CombatStateComponent} 取代，保留仅供既有测试引用。 */
public class AutoRecoverSanTEHealthPassive extends PassiveSkill {

    public static final String ID = "autoRecoverSanTEPassive";

    private SanTEComponent sante;

    private int noEnemySurroundTime = 0;
    private int tickSecondRecord = 0;

    private VitalsComponent vitals;

    public AutoRecoverSanTEHealthPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<AutoRecoverSanTEHealthPassive> {

        public Specification(){
            super(Component.text("自动恢复SanTE"), List.of(Component.text("当周围10格没有敌人五秒后, 开始自动恢复SanTE, 每秒3")));
            requires(SanTEComponent.class).requires(VitalsComponent.class);
            requires(FactionComponent.class);
        }

        @Override
        public AutoRecoverSanTEHealthPassive create(String id, ComponentServicesPort services){
            return new AutoRecoverSanTEHealthPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        sante = svc().components().get(SanTEComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
    }

    /** 周围 10 格无敌对玩家累计满 200 刻后，每 20 刻恢复 3 点 SanTE 与 1 点生命。 */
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

        if(sante.current() <= 0) return;

        if(noEnemySurroundTime >= 200){
            tickSecondRecord++;
            if(tickSecondRecord >= 20){
                tickSecondRecord = 0;
                sante.increase(3);
                vitals.heal(1);
            }
        }
    }
}
