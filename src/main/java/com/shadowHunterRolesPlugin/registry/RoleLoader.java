package com.shadowHunterRolesPlugin.registry;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.roleComponent.builtin.*;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertAssembleSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertDroneSystem;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertHuntOrderSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertLockOnPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertOverloadSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.albert.AlbertThrustSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronRevolverSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronFateSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronTraumaPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronHookSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.canglu.HeronMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterEvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterGrudgeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterPounceSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterPreyPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterPullSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.hunter.HunterStealthSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.mainWeapon.LinIronBloodMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive.LinEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive.LinKeplerPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive.LinMartyrPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill.LinBoneNailSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill.LinShadowRaidSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.skill.LinTripleStrikeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.mainWeapon.MatinaMedicalShovelMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive.MatinaKuangPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill.MatinaJudgmentSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill.MatinaRedstoneDroneSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.skill.MatinaSeaCrystalLampSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoChargeComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoMadnessPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoSanDrainComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoThrowComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.mainWeapon.MikomakoJuejueMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.passive.MikomakoEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoBloodySlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoCircleSlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoUnconcernSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.mainWeapon.RavenRevolverMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenAirMobilityPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive.RavenFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.skill.RavenDeathEyeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.skill.RavenSkyStrikeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.skill.RavenSomersaultSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedBleedPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedDeeplySorrowSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedEvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedEvilShockSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedSanctifiedBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.red.RedSolitaryArroganceSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.lethe.*;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistStrugglePassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.passive.ResistEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill.ResistConquestSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill.ResistRampageSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill.ResistRoarSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sayaka.SayakaBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.sayaka.SayakaBladeStormSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sayaka.SayakaFlashSlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sayaka.SayakaFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.voice.ScriptedVoiceComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.voice.VoiceScripts;
import com.shadowHunterRolesPlugin.roleComponent.custom.sayaka.SayakaGauntletPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sayaka.SayakaGrenadeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.mainWeapon.SinThornFangMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.LawWordPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.SinThornPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill.JudgmentThornSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill.SinDefenseSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill.SinThornEntangleSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekDestinyPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekTridentMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekTruthThrustSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekXiaoSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekYueSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 角色模板装配器，在插件启用时逐个构建并校验角色依赖。
 * 单个角色装配失败只记日志并跳过，不影响其余角色注册。
 */
public class RoleLoader {

    public record Definition(String id, Supplier<Role.Builder> builder) { }



    private final Logger logger;

    public RoleLoader(Logger logger) {
        this.logger = logger;
    }

    public List<Definition> defaultDefinitions() {
        return List.of(
                new Definition("mikomako", RoleLoader::mikomakoBuilder),
                new Definition("red", RoleLoader::redBuilder),
                new Definition("self_update_example", RoleLoader::selfUpdateExampleBuilder),
                new Definition("heron", RoleLoader::cangluBuilder),
                new Definition("sin_thorn", RoleLoader::sinThornBuilder),
                new Definition("matina", RoleLoader::matinaBuilder),
                new Definition("lethe", RoleLoader::letheBuilder),
                new Definition("tek", RoleLoader::tekBuilder),
                new Definition("hunter", RoleLoader::hunterBuilder),
                new Definition("albert", RoleLoader::albertBuilder),
                new Definition("lin", RoleLoader::linBuilder),
                new Definition("raven", RoleLoader::ravenBuilder),
                new Definition("sayaka", RoleLoader::sayakaBuilder),
                new Definition("resist", RoleLoader::resistBuilder)
        );
    }

    public int loadInto(RoleRegistry registry) {
        return loadInto(registry, defaultDefinitions());
    }

    /**
     * 逐条构建、校验依赖并注册到给定注册表。
     *
     * @return 成功注册的角色数
     */
    public int loadInto(RoleRegistry registry, List<Definition> definitions) {
        if (registry == null) {
            throw new IllegalArgumentException("registry cannot be null");
        }
        int registered = 0;
        for (Definition definition : definitions) {
            String id = definition.id();
            try {
                Role.Builder builder = definition.builder().get();
                Role role = builder.build();
                role.verifyDependencies();
                registry.register(role);
                registered++;
            } catch (Throwable failure) {
                logger.log(Level.SEVERE,
                        "Role '" + id + "' failed assembly validation and was NOT registered; continuing with the remaining roles.",
                        failure);
            }
        }
        return registered;
    }

    private static Role.Builder withBuiltIns(Role.Builder builder, Faction declared) {
        return withBuiltIns(builder, declared, SanTEComponent.Configuration.DEFAULT, null);
    }

    private static Role.Builder withBuiltIns(Role.Builder builder, Faction declared,
                                             SanTEComponent.Configuration santeConfig) {
        return withBuiltIns(builder, declared, santeConfig, null);
    }

    /** 装配角色共用的内建组件，渲染组件须最先注册以供能量组件绑定变更监听。 */
    private static Role.Builder withBuiltIns(Role.Builder builder, Faction declared,
                                             SanTEComponent.Configuration santeConfig,
                                             DefaultSanTEZeroPunishment.Specification punishmentSpec) {
        SanTEComponent.Configuration config =
                santeConfig == null ? SanTEComponent.Configuration.DEFAULT : santeConfig;
        Role.Builder built = builder
                .addComponent(HotbarRenderComponent.ID, new HotbarRenderComponent.Specification())
                .addComponent(EnergyComponent.ID, new EnergyComponent.Specification())
                .addComponent(SanTEComponent.ID, new SanTEComponent.Specification(config))
                .addComponent(VitalsComponent.ID, new VitalsComponent.Specification())
                .addComponent(BuffComponent.ID, new BuffComponent.Specification())
                .addComponent(TaskComponent.ID, new TaskComponent.Specification())
                .addComponent(FactionComponent.ID, new FactionComponent.Specification(declared))
                .addComponent(CombatStateComponent.ID, new CombatStateComponent.Specification());
        if (config.punishmentEnabled()) {
            DefaultSanTEZeroPunishment.Specification spec =
                    punishmentSpec != null ? punishmentSpec : new DefaultSanTEZeroPunishment.Specification();
            built = built.addComponent(DefaultSanTEZeroPunishment.ID, spec);
        }
        return built
                .addComponent(BossbarRoleAttributesDisplayComponent.ID,
                        new BossbarRoleAttributesDisplayComponent.Specification())
                .addComponent(NameplateVitalsDisplayComponent.ID,
                        new NameplateVitalsDisplayComponent.Specification());
    }

    private static Role.Builder mikomakoBuilder() {
        Faction faction = Faction.HUNTER;
        // 使用角色自带的须狂命归零机制，关闭默认惩罚
        return withBuiltIns(new Role.Builder("mikomako"), faction,
                SanTEComponent.Configuration.DEFAULT.withPunishmentEnabled(false))
                .displayName(Component.text("梅妻鹤子"))
                .description(List.of(
                        Component.text("休言半纸无多重，万斛离愁尽耐担"),
                        Component.text("普攻：8 物理 + 3~6 特殊值；每秒耗 5 能量充能（上限 3 层）"),
                        Component.text("充能攻击：回 4 生命 + 触及范围 3 真伤；满层触及 +2"),
                        Component.text("右键蓄力 0.8 秒丢出决爵，命中者插着跑；靠近拾回"),
                        Component.text("须狂命：SanTE 越低增益越多，归零时爆发 15 秒")
                ))
                .addComponent(MikomakoChargeComponent.ID, new MikomakoChargeComponent.Specification())
                .addComponent(MikomakoThrowComponent.ID, new MikomakoThrowComponent.Specification())
                .addComponent(MikomakoSanDrainComponent.ID, new MikomakoSanDrainComponent.Specification())
                .addComponent(MikomakoUnconcernSkill.ID, new MikomakoUnconcernSkill.Specification().setSlot(1))
                .addComponent(MikomakoBloodySlashSkill.ID, new MikomakoBloodySlashSkill.Specification().setSlot(2))
                .addComponent(MikomakoCircleSlashSkill.ID, new MikomakoCircleSlashSkill.Specification().setSlot(3))
                .addComponent(MikomakoJuejueMainWeapon.ID, new MikomakoJuejueMainWeapon.Specification().setSlot(0))
                .faction(faction)
                .addComponent(MikomakoEquipmentsPassive.ID, new MikomakoEquipmentsPassive.Specification())
                .addComponent(MikomakoMadnessPassive.ID, new MikomakoMadnessPassive.Specification())
                .addComponent(MikomakoFloatingTextComponent.ID, new MikomakoFloatingTextComponent.Specification())
                .icon(Material.DIAMOND_HOE);
    }

    private static Role.Builder redBuilder() {
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("red"), faction)
                .displayName(Component.text("红"))
                .description(List.of(
                        Component.text("待到血腥降临，一切化为土尘"),
                        Component.text("纯白之刺：前方锥形穿刺，8 物理 + 3~6 特殊值 + 5 层流血"),
                        Component.text("饮血 / 何足挂齿：流血敌人回血回 SanTE，每 3 次命中减 CD"),
                        Component.text("贯通新生 / 烟血震慑 / 血亲呼唤：四段穿刺、范围结算、燃烧 SanTE 的狂暴")
                ))
                .faction(faction)
                .addComponent(RedBleedPassive.ID, new RedBleedPassive.Specification())
                .addComponent(RedEvolutionPassive.ID, new RedEvolutionPassive.Specification())
                .addComponent(RedSanctifiedBladeMainWeapon.ID, new RedSanctifiedBladeMainWeapon.Specification().setSlot(0))
                .addComponent(RedDeeplySorrowSkill.ID, new RedDeeplySorrowSkill.Specification().setSlot(1))
                .addComponent(RedEvilShockSkill.ID, new RedEvilShockSkill.Specification().setSlot(2))
                .addComponent(RedSolitaryArroganceSkill.ID, new RedSolitaryArroganceSkill.Specification().setSlot(3))
                .addComponent(RedEquipmentsPassive.ID, new RedEquipmentsPassive.Specification())
                .addComponent(RedFloatingTextComponent.ID, new RedFloatingTextComponent.Specification())
                .icon(Material.POPPY);
    }

    private static Role.Builder cangluBuilder(){
        Faction faction = Faction.HUNTER;

        return withBuiltIns(new Role.Builder("heron"), faction)
                .displayName(Component.text("Heron"))
                .description(List.of(
                        Component.text("忧郁创痕"),
                        Component.text("深度癔症")
                ))
                .faction(faction)
                .addComponent(HeronMainWeapon.ID, new HeronMainWeapon.Specification().setSlot(0))
                .addComponent(HeronRevolverSkill.ID, new HeronRevolverSkill.Specification().setSlot(1))
                .addComponent(HeronHookSkill.ID, new HeronHookSkill.Specification().setSlot(2))
                .addComponent(HeronFateSkill.ID, new HeronFateSkill.Specification().setSlot(3))
                .addComponent(HeronEquipmentsPassive.ID, new HeronEquipmentsPassive.Specification())
                .addComponent(HeronFloatingTextComponent.ID, new HeronFloatingTextComponent.Specification())
                .addComponent(HeronTraumaPassive.ID, new HeronTraumaPassive.Specification())
                .icon(Material.BLUE_ICE);
    }

    private static Role.Builder selfUpdateExampleBuilder() {
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("self_update_example"), faction)
                .displayName(Component.text("Self-Update Example"))
                .description(List.of(
                        Component.text("示例角色：演示「组件可请求重绘」"),
                        Component.text("组件只请求、不写：写入仍由框架在帧末 flush 完成")
                ))
                .faction(faction)
                .addComponent(ExampleSelfRefreshingSkill.ID, new ExampleSelfRefreshingSkill.Specification().setSlot(0))
                .icon(Material.CLOCK);
    }

    private static Role.Builder sinThornBuilder() {
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("sin_thorn"), faction)
                .displayName(Component.text("罪棘"))
                .description(List.of(
                        Component.text("你负以荆棘，亦负以罪孽"),
                        Component.text("罪棘：7格内的敌人每1.5秒被召唤者尖牙撕咬，受6点伤害并损失4点特殊值"),
                        Component.text("律法之言：每次攻击附加15秒罪罚，每0.5秒削减目标1点特殊值"),
                        Component.text("语音：荆棘律法 —— 登场的罪、空闲的数刺、受击的黑血、死亡时与罪同钉")
                ))
                .faction(faction)
                .addComponent(SinThornFangMainWeapon.ID, new SinThornFangMainWeapon.Specification().setSlot(0))
                .addComponent(SinThornEntangleSkill.ID, new SinThornEntangleSkill.Specification().setSlot(1))
                .addComponent(SinDefenseSkill.ID, new SinDefenseSkill.Specification().setSlot(2))
                .addComponent(JudgmentThornSkill.ID, new JudgmentThornSkill.Specification().setSlot(3))
                .addComponent(SinThornPassive.ID, new SinThornPassive.Specification())
                .addComponent(LawWordPassive.ID, new LawWordPassive.Specification())
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.sinThornVoice())
                .icon(Material.WITHER_ROSE);
    }

    private static Role.Builder matinaBuilder() {
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("matina"), faction)
                .displayName(Component.text("狂躁牧师·马提娜"))
                .description(List.of(
                        Component.text("狂暴值越高，越是接近神，也越是接近死"),
                        Component.text("医疗设备：每次命中造成4点物理伤害，为目标回复8点生命并造成5点特殊值伤害"),
                        Component.text("诉说苦怒：每次成功治疗或成功攻击增加1点狂暴值；每秒减少1层，高于60层时每秒可能直接死亡"),
                        Component.text("海晶灯：洒出药物治疗同阵营（含自己）并削弱敌人；施放时正中心生成巨大粒子十字架"),
                        Component.text("远程医疗：放出爱心无人机跟随并持续治疗（含自己）"),
                        Component.text("神罚：引导3秒后展开魔法阵，对范围内敌人倾泻特殊值伤害")
                ))
                .faction(faction)
                .addComponent(MatinaMedicalShovelMainWeapon.ID,
                        new MatinaMedicalShovelMainWeapon.Specification().setSlot(0))
                .addComponent(MatinaSeaCrystalLampSkill.ID,
                        new MatinaSeaCrystalLampSkill.Specification().setSlot(1))
                .addComponent(MatinaRedstoneDroneSkill.ID,
                        new MatinaRedstoneDroneSkill.Specification().setSlot(2))
                .addComponent(MatinaJudgmentSkill.ID,
                        new MatinaJudgmentSkill.Specification().setSlot(3))
                .addComponent(MatinaKuangPassive.ID, new MatinaKuangPassive.Specification())
                .addComponent(MatinaEquipmentsPassive.ID, new MatinaEquipmentsPassive.Specification())
                .addComponent(MatinaFloatingTextComponent.ID, new MatinaFloatingTextComponent.Specification())
                .icon(Material.SEA_LANTERN);
    }

    public static Role.Builder letheBuilder(){
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("lethe"), faction)
                .displayName(Component.text("冷识"))
                .description(List.of(
                        Component.text("他相信神明与救赎，却早已是黑色的、灼燃的怪物"),
                        Component.text("Lether：每次射击标记「流连」；命中额外 10 特殊值 + 4 真实伤害"),
                        Component.text("流连之箭停下会张开 r=3 共鸣圈：0.25 秒一跳（1 真实 + 2 特殊值），5 跳后消散"),
                        Component.text("遗忘 / 回忆：留下时空裂缝并返回；召圣：抬升共鸣箭，召回或自爆"),
                        Component.text("重塑：引导后立方体砸落，r=15 与每支共鸣箭处 r=10 爆发，并把受击者抛上 10 格")
                ))
                .faction(faction)
                .addComponent(LetheResonanceComponent.ID, new LetheResonanceComponent.Specification())
                .addComponent(LetheEvolutionPassive.ID, new LetheEvolutionPassive.Specification())
                .addComponent(LetheQuiverComponent.ID, new LetheQuiverComponent.Specification())
                .addComponent(LetheMainWeapon.ID, new LetheMainWeapon.Specification().setSlot(0))
                .addComponent(LetheForgetSkill.ID, new LetheForgetSkill.Specification().setSlot(1))
                .addComponent(LetheSummonSkill.ID, new LetheSummonSkill.Specification().setSlot(2))
                .addComponent(LetheReshapeSkill.ID, new LetheReshapeSkill.Specification().setSlot(3))
                .addComponent(LetheShadowsPassive.ID, new LetheShadowsPassive.Specification())
                .addComponent(LetheEquipmentsPassive.ID, new LetheEquipmentsPassive.Specification())
                .addComponent(LetheFloatingTextComponent.ID, new LetheFloatingTextComponent.Specification())
                .icon(Material.SOUL_LANTERN);
    }

    private static Role.Builder tekBuilder() {
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("tek"), faction)
                .displayName(Component.text("特克"))
                .description(List.of(
                        Component.text("真理在枪尖上，命运在枪尖外"),
                        Component.text("逆命天理：每次攻击造成4点物理与4点真实伤害，并附加一层「真理」"),
                        Component.text("逆转天意：命中减少1秒所有技能冷却并获得1点能量；能量≥90且残血时获得20点伤害吸收"),
                        Component.text("刺霄：向前刺出一击并瞬移到最远被击中敌人身后"),
                        Component.text("落岳：跃起后砸落，对范围内敌人造成伤害与眩晕"),
                        Component.text("真理之刺：场上有真理≥10的角色时解锁，瞬移刺击并清空全场真理"),
                        Component.text("语音：把真理逼到枪尖上的读数 —— 冷、准、像在给自己录口供")
                ))
                .faction(faction)
                .addComponent(TekTridentMainWeapon.ID, new TekTridentMainWeapon.Specification().setSlot(0))
                .addComponent(TekXiaoSkill.ID, new TekXiaoSkill.Specification().setSlot(1))
                .addComponent(TekYueSkill.ID, new TekYueSkill.Specification().setSlot(2))
                .addComponent(TekTruthThrustSkill.ID, new TekTruthThrustSkill.Specification().setSlot(3))
                .addComponent(TekDestinyPassive.ID, new TekDestinyPassive.Specification())
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.tekVoice())
                .icon(Material.NETHERITE_SCRAP);
    }

    private static Role.Builder hunterBuilder() {
        Faction faction = Faction.SHADOW;
        return withBuiltIns(new Role.Builder("hunter"), faction)
                .displayName(Component.text("猎手"))
                .description(List.of(
                        Component.text("猎手：先标记猎物，再把它拽回眼前"),
                        Component.text("遗愤：每次攻击回复4点生命，造成6~10点物理与4~10点特殊值伤害"),
                        Component.text("猎杀：标记30格内最近的敌人，标记时获得10秒速度III，普攻被标记者额外造成10点灵魂伤害"),
                        Component.text("扑击：向前扑击4格，并撕咬3格内最近的一名敌人"),
                        Component.text("拉回：引导0.3秒后穿刺12格，0.8秒后把命中者拽向视角前方"),
                        Component.text("遁形：速度VI、隐身、抗性V并免疫缓慢，使用技能或攻击即中断"),
                        Component.text("进化指数：击杀敌人可进化五档"),
                        Component.text("语音：会记得名字的怪物 —— 影都的饥饿里，偶尔漏出一盏灯、一个名字")
                ))
                .faction(faction)
                .addComponent(HunterGrudgeMainWeapon.ID,
                        new HunterGrudgeMainWeapon.Specification().setSlot(0))
                .addComponent(HunterPounceSkill.ID,
                        new HunterPounceSkill.Specification().setSlot(1))
                .addComponent(HunterPullSkill.ID,
                        new HunterPullSkill.Specification().setSlot(2))
                .addComponent(HunterStealthSkill.ID,
                        new HunterStealthSkill.Specification().setSlot(3))
                .addComponent(HunterPreyPassive.ID, new HunterPreyPassive.Specification())
                .addComponent(HunterEvolutionPassive.ID, new HunterEvolutionPassive.Specification())
                .addComponent(HunterEquipmentsPassive.ID, new HunterEquipmentsPassive.Specification())
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.hunterVoice())
                .icon(Material.NETHERITE_SWORD);
    }

    private static Role.Builder albertBuilder() {
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("albert"), faction)
                .displayName(Component.text("艾尔伯特"))
                .description(List.of(
                        Component.text("未来像雾……可我已经学会在雾里装填"),
                        Component.text("构筑者铳剑：近战 9 物理 + 3~6 特殊值，每命中积攒 1 层「零件」"),
                        Component.text("满 4 层零件自动部署一架高斯无人机（最多 4 架）"),
                        Component.text("右键射击：6 发弹匣的亚音速穿甲弹，命中标记「猎杀目标」20 秒"),
                        Component.text("锁定：无人机优先打猎杀目标；击杀猎杀目标立刻补充一架无人机"),
                        Component.text("过度响应协议：无人机主动防御抵消攻击，主动防御期间获得抗性 255"),
                        Component.text("高斯装配 / 猎杀指令 / 全功率推进 / 过载协议")
                ))
                .faction(faction)
                .addComponent(AlbertLockOnPassive.ID, new AlbertLockOnPassive.Specification())
                .addComponent(AlbertDroneSystem.ID, new AlbertDroneSystem.Specification())
                .addComponent(AlbertMainWeapon.ID, new AlbertMainWeapon.Specification().setSlot(0))
                .addComponent(AlbertAssembleSkill.ID, new AlbertAssembleSkill.Specification().setSlot(1))
                .addComponent(AlbertHuntOrderSkill.ID, new AlbertHuntOrderSkill.Specification().setSlot(2))
                .addComponent(AlbertThrustSkill.ID, new AlbertThrustSkill.Specification().setSlot(3))
                .addComponent(AlbertOverloadSkill.ID, new AlbertOverloadSkill.Specification().setSlot(4))
                .addComponent(AlbertFloatingTextComponent.ID, new AlbertFloatingTextComponent.Specification())
                .icon(Material.IRON_SWORD);
    }

    private static Role.Builder linBuilder() {
        Faction faction = Faction.HUNTER;
        // 使用角色自带的殉道惩罚，关闭默认特殊值惩罚
        return withBuiltIns(new Role.Builder("lin"), faction,
                SanTEComponent.Configuration.DEFAULT.withPunishmentEnabled(false))
                .displayName(Component.text("林"))
                .description(List.of(
                        Component.text("以血为薪，以骨为钉"),
                        Component.text("铁血镇压者：每次攻击造成8点物理与4~10点特殊值伤害，回复1点能量，并使目标攻击力下降2"),
                        Component.text("开普勒装置：每秒回复1点能量；特殊值偏低时以4:1转换为特殊值，能量越高获得越多增益"),
                        Component.text("殉道：特殊值归零时不受到惩罚，但永久扣除4点生命上限并流失15点血量，随后回满至50"),
                        Component.text("三重打击：加强下三次攻击，额外造成真实伤害与特殊值伤害"),
                        Component.text("影袭：瞬间向前跃进8格并撕裂路径上的敌人"),
                        Component.text("透骨钉：发射一条高速白色射线，命中后推动目标，撞墙则将其钉死"),
                        Component.text("语音：账本上的名字 —— 把殉道说成流程，把镇压说成清点")
                ))
                .faction(faction)
                .addComponent(LinIronBloodMainWeapon.ID, new LinIronBloodMainWeapon.Specification().setSlot(0))
                .addComponent(LinTripleStrikeSkill.ID, new LinTripleStrikeSkill.Specification().setSlot(1))
                .addComponent(LinShadowRaidSkill.ID, new LinShadowRaidSkill.Specification().setSlot(2))
                .addComponent(LinBoneNailSkill.ID, new LinBoneNailSkill.Specification().setSlot(3))
                .addComponent(LinKeplerPassive.ID, new LinKeplerPassive.Specification())
                .addComponent(LinMartyrPassive.ID, new LinMartyrPassive.Specification())
                .addComponent(LinEquipmentsPassive.ID, new LinEquipmentsPassive.Specification())
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.linVoice())
                .icon(Material.IRON_SWORD);
    }

    private static Role.Builder ravenBuilder() {
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("raven"), faction)
                .displayName(Component.text("绯红渡鸦·林晨霜"))
                .description(List.of(
                        Component.text("SACPD 试验部队总队长——空中机动射手"),
                        Component.text("散华『改』：近战 12 点物理 + 3~6 点特殊值（击退 2）；右键发射全威力弹（10 点物理 + 3~6 点特殊值）"),
                        Component.text("弹匣 6 枚；每 2 秒消耗 3 能量自动回复 1 枚；换弹每发 3 能量；耐久条显示弹药量"),
                        Component.text("地面丢出武器：换弹（每发 0.5 秒 / 3 能量，左键可打断）"),
                        Component.text("浮空机动：空中丢出武器快装 2 发并 0.2 秒内前冲 8 格；上限 3 层，15 秒耗 10 能量充 1 层"),
                        Component.text("浮空机动中武器转为锁定模式：右键蓄力 0.8 秒后轮流锁定 3 名敌人；空中左键切换瞄准模式"),
                        Component.text("0.2 秒内双击空格，或按住蹲 ⇒ 主动解除浮空开始下落（按住蹲越久落得越快）"),
                        Component.text("升空突袭：向斜上方突进 7 格撕裂路径上的敌人（地面形态附带击退）；浮空时改为向前 4 格、向上 2 格并刷新浮空"),
                        Component.text("死亡之眼：跃起并瞬间补满弹药，锁定 20 格内所有敌人齐射"),
                        Component.text("涅斯捷罗夫筋斗：跃起 12 格后高速俯冲；落点由 25 格射线判定（可穿越方块穿过、不可穿越方块需"),
                        Component.text("      上方 2 格净空且高度低于「跃起后高度 − 3」，否则末端垂直下坠取垂足）"),
                        Component.text("      最长持续 10 秒；超时或撞墙则不再尝试突进，就地进行砸地；落地造成范围伤害、眩晕并击飞"),
                        Component.text("落地冲击：空中位移结束且离地 ≥1.5 格时，落地对 r5 内敌人追加伤害、击退并获得速度 6")
                ))
                .faction(faction)
                .addComponent(RavenAirMobilityPassive.ID, new RavenAirMobilityPassive.Specification())
                .addComponent(RavenEquipmentsPassive.ID, new RavenEquipmentsPassive.Specification())
                .addComponent(RavenRevolverMainWeapon.ID, new RavenRevolverMainWeapon.Specification().setSlot(0))
                .addComponent(RavenSkyStrikeSkill.ID, new RavenSkyStrikeSkill.Specification().setSlot(1))
                .addComponent(RavenDeathEyeSkill.ID, new RavenDeathEyeSkill.Specification().setSlot(2))
                .addComponent(RavenSomersaultSkill.ID, new RavenSomersaultSkill.Specification().setSlot(3))
                .addComponent(RavenFloatingTextComponent.ID, new RavenFloatingTextComponent.Specification())
                .icon(Material.CROSSBOW);
    }

    private static Role.Builder resistBuilder() {
        Faction faction = Faction.SHADOW;
        return withBuiltIns(new Role.Builder("resist"), faction)
                .displayName(Component.text("抗争 · Resist"))
                .description(List.of(
                        Component.text("SHADOW 的革命领袖——越战越强，以斗争时间换取八档增益"),
                        Component.text("▓抗争▓【铁剑】：左键击退 1 + 随机白/灰/紫剑气（TNT 音效）"),
                        Component.text("      目标周围 5 格所有敌人：10 物理 + 3~6 特殊值；每次命中战斗时间 +1 秒；CD 0.6 秒"),
                        Component.text("不停歇的斗争：战斗时间上限 999 秒，每 5 秒一档——"),
                        Component.text("      5s 剑气+5 / 10s 抗性 I / 15s 速度 I + 每 2 秒回 1 TE / 20s 生命回复 II"),
                        Component.text("      25s 每 3 秒回 4 生命 / 30s 抗性 II + 每秒减 0.2 秒技能 CD / 35s 剑气再+5 / 40s 每 5 秒 8 点吸收"),
                        Component.text("      10 秒未命中或被攻击 ⇒ 每 0.1 秒退 1 层；每 5 层一枚绕身暴击粒子 + 一档音效"),
                        Component.text("      40 层后身后常驻白灰双层圆环，每 2 秒扩大闪动一次；actionbar 显示战斗时间"),
                        Component.text("谷底的怒吼【哭泣的黑曜石】：末影龙怒吼，解除全部控制（STUN/定身/负面药水），拔出 4 把巨剑"),
                        Component.text("      r6 内 5 物理 + 击退 3；每命中一人回 15 TE、战斗时间 +2 秒；冷却 10 秒"),
                        Component.text("命运的征服【下界石英】：引导 0.5 秒（缓慢 II / 抗性 III / 禁跳 / 禁其它技能与主武器）"),
                        Component.text("      三刀半圆（r8 / r8 / r9）：1.5 / 1.5 / 2.0 倍剑气伤害 + 击退 2 + 击落；命中触发 0.1 秒 FOV 放大"),
                        Component.text("      每命中一人 +3 秒战斗时间；任意一刀命中 ⇒ 收尾速度 III 1 秒；冷却 15 秒"),
                        Component.text("被欺压者的咆哮【重生锚】：引导 0.8 秒拔剑，向前突进 30 格（25 格/秒，撞墙即停）"),
                        Component.text("      途中 r5：8 物理 + 4~6 特殊值（每人一次）；落点 r10：10 物理 + 5~10 特殊值（可叠加）"),
                        Component.text("      每次命中 +3 秒战斗时间；冷却 40 秒"),
                        Component.text("衣物：▓磐山▓ / ▓亡我▓ / ▓重林▓ / ▓阔地▓（各保护 I）"),
                        Component.text("语音：三个技能点名台词 + 空闲/命中/受控/受击/濒死/击杀/死亡的反问句")
                ))
                .faction(faction)
                .addComponent(ResistStrugglePassive.ID, new ResistStrugglePassive.Specification())
                .addComponent(ResistMainWeapon.ID, new ResistMainWeapon.Specification().setSlot(0))
                .addComponent(ResistRoarSkill.ID, new ResistRoarSkill.Specification().setSlot(1))
                .addComponent(ResistConquestSkill.ID, new ResistConquestSkill.Specification().setSlot(2))
                .addComponent(ResistRampageSkill.ID, new ResistRampageSkill.Specification().setSlot(3))
                .addComponent(ResistEquipmentsPassive.ID, new ResistEquipmentsPassive.Specification())
                .addComponent(ResistFloatingTextComponent.ID, new ResistFloatingTextComponent.Specification())
                .icon(Material.IRON_SWORD);
    }

    private static Role.Builder sayakaBuilder() {
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("sayaka"), faction)
                .displayName(Component.text("芹泽沙耶香·瓦尔基里"))
                .description(List.of(
                        Component.text("SACPD 试验部队——失衡爆发核心 / 能量循环"),
                        Component.text("影稳态失衡：攻击积累失衡（上限 30），积满触发爆发——目标周围 5 格内敌人各 8 真伤、虚弱 1、每秒 1 点 SAN 流失（20 秒）"),
                        Component.text("          爆发期间不再积累；同时为周围 20 格内同阵营（含自己）每秒回复 1 点 SAN 与 1 点能量"),
                        Component.text("笼手：任意敌人爆发时自身立即回 60 能量 / 1 笼手充能；另有 4 枚追踪粒子飞到身边才各回 2 生命"),
                        Component.text("          充能上限 3、每 30 秒回 1；能量上限 100；actionbar 显示 □/◇/◆ 三槽层数"),
                        Component.text("影切【下界合金剑】：丢出切换「拔刀 / 纳刀」；右键消耗全部笼手充能为其注入充能（每次 5 能量）"),
                        Component.text("拔刀：近战 CD 0.1 秒；8 物理 + 2 真伤 + 2 失衡；充能兑现：+5/7/9 失衡、回 4/6/8 生命、周围 4 格 2/3/4 真伤"),
                        Component.text("纳刀：0.3 秒准备（期间缓慢 4）；纳刀后缓慢 4 并持抗性 I；0.3 秒斜杠蓄力条 + 递增音；蓄满提示「居合准备完毕」"),
                        Component.text("      居合对路径 8 米敌人 5 失衡 + 8 物理；一次居合后 / 切走主武器都会立刻解除纳刀"),
                        Component.text("      充能兑现（防御）：+9/18/30 失衡与 2/3/4 真伤；（主动）：+5/9/15 失衡；3 层防御成功免疫 1 秒"),
                        Component.text("榴弹发射器：30 格/秒抛物线（带后座与落地冲击）、最远 20 格；炸开 5 物理（r5）并生成 5 秒稳态场"),
                        Component.text("      场内敌人每秒 1 真伤 + 2 失衡并缓慢 2（重叠不积累）；自己入场获速度 4 + 再生 1"),
                        Component.text("      存储上限 6、每 10 秒存 1、开局满；射击耗 6 能量、射速 0.8 秒"),
                        Component.text("瞬影连斩：0.15 秒突进斩击 12 物理 + 4 失衡；命中回 6 生命、+1 笼手充能、3 秒内可再放（每段 +1 真伤 / +2 失衡）"),
                        Component.text("      最多连续刷新 4 次（共 5 段）；每次使用后 5 秒防御判定（被击触发居合并锁定敌人方向）；冷却 20 秒"),
                        Component.text("剑刃风暴：三段、每段间隔 1 秒；纳刀且解除移动限制、持续居合判定；瞬移至敌后（无敌人则前移 4 格）"),
                        Component.text("      每段 r8 内 15 物理 + 10 失衡（爆发中敌人额外 5 真伤）；进入范围的敌人被红黑菱形锁定提示"),
                        Component.text("      收尾 12 米黑暗 10 秒；抗性 2、免疫控制；冷却 60 秒"),
                        Component.text("语音：空闲 14 句 / 命中与技能全程台词 / 击杀 9 句 / 状态台词（濒死·能量·失神·死亡）")
                ))
                .faction(faction)
                .addComponent(SayakaGauntletPassive.ID, new SayakaGauntletPassive.Specification())
                .addComponent(SayakaBladeMainWeapon.ID, new SayakaBladeMainWeapon.Specification().setSlot(0))
                .addComponent(SayakaGrenadeSkill.ID, new SayakaGrenadeSkill.Specification().setSlot(1))
                .addComponent(SayakaFlashSlashSkill.ID, new SayakaFlashSlashSkill.Specification().setSlot(2))
                .addComponent(SayakaBladeStormSkill.ID, new SayakaBladeStormSkill.Specification().setSlot(3))
                .addComponent(SayakaFloatingTextComponent.ID, new SayakaFloatingTextComponent.Specification())
                .icon(Material.NETHERITE_SWORD);
    }

}
