package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;

/** 须狂命的命中扣减账本，梅妻鹤子每次对敌人造成伤害时扣除 3 点 SanTE，避免与被动形成循环依赖。 */
public class MikomakoSanDrainComponent extends RoleComponent {

    public static final String ID = "mikomako_san_drain";

    public static final int SANTE_PER_HIT = 3;

    private SanTEComponent sante;

    public MikomakoSanDrainComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<MikomakoSanDrainComponent> {

        public Specification() {
            super("MikomakoSanDrain");
            requires(SanTEComponent.class);
        }

        @Override
        public MikomakoSanDrainComponent create(String id, ComponentServicesPort services) {
            return new MikomakoSanDrainComponent(id, services, this);
        }
    }

    @Override
    public void start() {
        sante = getComponent(SanTEComponent.class);
    }

    public void onHit() {
        if (sante != null) {
            sante.decrease(SANTE_PER_HIT);
        }
    }

    public void onHit(int times) {
        if (sante != null && times > 0) {
            sante.decrease(SANTE_PER_HIT * times);
        }
    }
}
