package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import org.bukkit.entity.Player;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验「笼手」爆发回复的受众：自己恒回复，其余按沙耶香自己当前的阵营判敌对，不敌对才回复。 */
public class SayakaBurstRegenTest {

    /** 自己恒回复，被误判为敌对也不例外。 */
    @Test
    public void burstRegenAlwaysTargetsSelf() {
        assertTrue("自己 + 非敌对 ⇒ 回复", SayakaGauntletPassive.isHealTarget(true, false));
        assertTrue("自己 + 被误判为敌对 ⇒ 仍然回复", SayakaGauntletPassive.isHealTarget(true, true));
    }

    /** 其他人按敌对判定分流：不敌对（同阵营）回复，敌对不回复。 */
    @Test
    public void burstRegenSplitsOthersByHostility() {
        assertTrue("不敌对 ⇒ 回复", SayakaGauntletPassive.isHealTarget(false, false));
        assertFalse("敌对 ⇒ 不回复", SayakaGauntletPassive.isHealTarget(false, true));
    }

    /**
     * 接上角色插件真实的阵营组件：沙耶香的角色模板是猎影人，被改成影都之后，影都模板的才是队友。
     * <p>以前这里写死「猎影人才回」，改成影都的沙耶香连自己都不回。
     */
    @Test
    public void burstRegenFollowsSayakasCurrentFaction() {
        UUID sayaka = UUID.randomUUID();
        UUID hunterTemplate = UUID.randomUUID();
        UUID shadowTemplate = UUID.randomUUID();
        FactionComponent self = registeredFaction(sayaka, Faction.HUNTER);
        FactionComponent hunter = registeredFaction(hunterTemplate, Faction.HUNTER);
        FactionComponent shadow = registeredFaction(shadowTemplate, Faction.SHADOW);
        try {
            assertTrue("模板阵营下：猎影人模板的是队友，回",
                    SayakaGauntletPassive.isHealTarget(false, self.isHostileTo(hunterTemplate)));
            assertFalse("模板阵营下：影都模板的是敌人，不回",
                    SayakaGauntletPassive.isHealTarget(false, self.isHostileTo(shadowTemplate)));

            self.set(Faction.SHADOW);

            assertFalse("改成影都后：猎影人模板的成了对面，不回",
                    SayakaGauntletPassive.isHealTarget(false, self.isHostileTo(hunterTemplate)));
            assertTrue("改成影都后：影都模板的成了队友，回",
                    SayakaGauntletPassive.isHealTarget(false, self.isHostileTo(shadowTemplate)));
            assertTrue("没角色的人对谁都是敌人", self.isHostileTo(UUID.randomUUID()));
        } finally {
            self.stop();
            hunter.stop();
            shadow.stop();
        }
    }

    // 造一个像角色装配时那样登记进角色插件 FactionManager 的阵营组件；它是静态的，用完要 stop 注销
    private static FactionComponent registeredFaction(UUID player, Faction declared) {
        SelfPort self = new SelfPort() {
            @Override
            public Player player() {
                return null;
            }

            @Override
            public UUID id() {
                return player;
            }
        };
        return new FactionComponent("faction", new ComponentServicesPort(self, null, null), declared);
    }
}
