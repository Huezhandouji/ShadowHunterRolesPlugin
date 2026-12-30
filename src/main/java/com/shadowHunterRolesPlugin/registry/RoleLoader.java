package com.shadowHunterRolesPlugin.registry;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.Role;
import com.shadowHunterRolesPlugin.roleComponent.builtin.*;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPowerDisplayComponent;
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
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.mainWeapon.SeekVanishBladeMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.passive.SeekGoldSlashPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekDeathAndLifeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekExistAndVanishSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.seek.skill.SeekReasonAndRightSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.mainWeapon.SinThornFangMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.LawWordPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.SinThornEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.SinThornPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill.JudgmentThornSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill.SinDefenseSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill.SinThornEntangleSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekDestinyPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekTridentMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekTruthThrustSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekXiaoSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.TekYueSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tek.passive.TekEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleChargeSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleChillPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleCrystalSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleEquipmentsPassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleHowlSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleMainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleQuakePassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.tremble.TrembleStateComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 显式角色装配器：装配发生在 {@code onEnable} 里、由主类显式调用，时序可见、可测试。
 *
 * <p><b>fail-fast 且按角色隔离</b>：某个角色装配失败（例如槽位冲突抛出的
 * {@link IllegalArgumentException}）则记 {@code SEVERE}、该角色不被注册，其余角色继续装配，
 * 不会升级成 {@code ExceptionInInitializerError} 拖垮整个插件。
 *
 * <p>角色定义（数值、文案、槽位、图标）逐字未改。
 */
public class RoleLoader {

    /** 一条角色定义：id 仅用于日志定位，构建逻辑由 {@code builder} 提供（便于注入失败用例做校验）。 */
    public record Definition(String id, Supplier<Role.Builder> builder) { }



    private final Logger logger;

    public RoleLoader(Logger logger) {
        this.logger = logger;
    }

    /**
     * 本插件的角色定义（自 {@code RoleRegistry} 静态块逐字迁移：组件集合、注册序、表现值都不变）。
     * <p>示例角色 {@code self_update_example} 的用途 = 给"组件可请求重绘"这条能力一个生产使用点。
     */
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
                new Definition("resist", RoleLoader::resistBuilder),
                new Definition("tremble", RoleLoader::trembleBuilder),
                new Definition("seek", RoleLoader::seekBuilder)
        );
    }

    public int loadInto(RoleRegistry registry) {
        return loadInto(registry, defaultDefinitions());
    }

    /**
     * 逐条装配并注册。
     * <p>在 {@code build()} 与 {@code register()} 之间插入 {@link Role#verifyDependencies()}：
     * 依赖不齐（或缺依赖环）的模板在注册之前就抛异常，由下面的 {@code catch (Throwable)}
     * 记一条 {@code SEVERE} 并跳过该角色，因此它根本不在注册表里
     * （既不会被 {@code /role set} 选中，也不会走到任何 {@code awake()}）。
     * 检查时机因此被钉死：{@code build()} 之后、任何 {@code awake()} 之前
     * （实例化发生在 {@code RoleInstance} 构造期，而只有注册过的模板才会被实例化）。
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
                //装配期依赖检查（缺必需依赖 / 依赖环则抛 ComponentDependencyException）
                role.verifyDependencies();
                registry.register(role);
                registered++;
            } catch (Throwable failure) {
                // fail-fast：只跳过这一个角色，其余角色照常装配；绝不让异常冒泡成 ExceptionInInitializerError
                logger.log(Level.SEVERE,
                        "Role '" + id + "' failed assembly validation and was NOT registered; continuing with the remaining roles.",
                        failure);
            }
        }
        return registered;
    }

    /**
     * 把内建组件加进装配表（与技能 / 被动同一条路，它们就是普通组件）。
     *
     * <p><b>必须排在最前</b>：{@code EnergyComponent} 的描述符要按 id 取到渲染组件并挂
     * 「变更即置脏」的监听，因此渲染组件必须先注册（本方法内部也把它放在第一位）。
     *
     * <p>顺序 = 渲染 / 能量 / SanTE / 生命 / buff / 任务 / 阵营（装配序与行为都不变）。
     *
     * <p>调用点 = 每个角色的 builder 开头，内建块在模板组件之前；
     * 与「服务组件登记在模板之后」的旧序不同，但渲染 / 能量之间的相对序不变。
     *
     * <p><b>★ 声明阵营由装配点显式传入</b>：{@code declared} 就是同一角色
     * {@code Role.Builder#faction(...)} 写的那个值（本方法在链式调用里先于 {@code .faction(...)} 执行
     * ⇒ 描述符无法从 builder 反查，只能由调用方给）。阵营组件的描述符<b>每次都要 new</b>：
     * {@code create} 经方法引用捕获描述符实例，共享一份会让两个角色拿到同一个声明阵营。
     */
    private static Role.Builder withBuiltIns(Role.Builder builder, Faction declared) {
        return withBuiltIns(builder, declared, SanTEComponent.Configuration.DEFAULT, null);
    }

    /**
     * 内建段 + **每个角色可自定义的 SanTE 配置**（2026-10-30 框架改进）。
     *
     * <p><b>为什么要有这个重载</b>：TE/SAN 的上限、下限、惩罚触发阈值、是否启用默认惩罚
     * 都属于"每个角色一份"的设计值，不能写死在框架里。角色 builder 只要把
     * {@link SanTEComponent.Configuration} 传进来（例如
     * {@code Configuration.DEFAULT.withMax(150).withPunishmentThreshold(-100)}），
     * 内建段就会把配置交给 {@code SanTEComponent}；关闭惩罚时**不注册**默认惩罚组件，
     * 角色可自行加自己的惩罚被动。
     *
     * <p><b>不传 = 默认配置</b>（100 / -999 / 阈值 0 / 惩罚开启）⇒ 与改动前行为逐字一致；
     * 因此现有角色的调用点（{@link #withBuiltIns(Role.Builder, Faction)}）无需改动。
     *
    * <p>装配顺序：渲染 / 能量 / SanTE / 生命 / buff / 任务 / 阵营 / **战斗状态** / 默认惩罚 / BOSS 条 /
    * **名下属性显示**。
    * 2026-10-31 起旧的「自动回 SanTE（无敌人 10 格满 200 刻）」由 {@link CombatStateComponent}
    * 统一接管（战斗状态 + 脱战恢复 + 回血间隔期），旧的 {@code AutoRecoverSanTEHealthPassive}
    * 不再注册（类保留供既有单测/引用）。
    */
    private static Role.Builder withBuiltIns(Role.Builder builder, Faction declared,
                                             SanTEComponent.Configuration santeConfig) {
        return withBuiltIns(builder, declared, santeConfig, null);
    }

    /**
     * 内建段 + 自定义 SanTE 配置 + **自定义默认惩罚的参数**（2026-10-30 框架改进）。
     *
     * <p>第三个参数管"边界与触发"（上限 / 下限 / 阈值 / 是否启用），第四个参数管"默认惩罚的
     * 节奏与强度"（眩晕时长 / 跳数 / 每跳真伤百分比，见
     * {@link DefaultSanTEZeroPunishment.Specification}）。两者都可以不传：
     * <ul>
     *   <li>{@code santeConfig == null} ⇒ 用 {@link SanTEComponent.Configuration#DEFAULT}；</li>
     *   <li>{@code punishmentSpec == null} ⇒ 用默认惩罚参数（100 刻 / 3 跳 / 每跳 10% 最大生命，
     *       与改动前逐字一致）；</li>
     *   <li>{@code config.punishmentEnabled() == false} ⇒ 即使给了 {@code punishmentSpec} 也不注册
     *       默认惩罚组件（角色自行实现惩罚或不惩罚）。</li>
     * </ul>
     */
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
                //★ 2026-10-31 战斗状态框架：4 格有敌人 / 给敌人上状态 / 受敌方攻击 ⇒ 战斗；
                //  6 秒无刷新脱战；方块伤害走 3 秒回血间隔期；脱战按阵营每秒恢复（见组件 javadoc）
                .addComponent(CombatStateComponent.ID, new CombatStateComponent.Specification());
        //关闭默认惩罚 ⇒ 不注册它（角色自行实现惩罚，或干脆不惩罚）
        if (config.punishmentEnabled()) {
            DefaultSanTEZeroPunishment.Specification spec =
                    punishmentSpec != null ? punishmentSpec : new DefaultSanTEZeroPunishment.Specification();
            built = built.addComponent(DefaultSanTEZeroPunishment.ID, spec);
        }
        return built
                .addComponent(BossbarRoleAttributesDisplayComponent.ID,
                        new BossbarRoleAttributesDisplayComponent.Specification())
                //★ 2026-10-31 名下显示：其他玩家视角的名字下方 = ❤ 血量 + SAN/TE
                //  （猎影人 SAN 紫色 / 影都 TE 亮黄色；TextDisplay 跟随玩家，死亡/隐身/掉线自动隐藏）
                .addComponent(NameplateVitalsDisplayComponent.ID,
                        new NameplateVitalsDisplayComponent.Specification())
                //★ 2026-11-11 统一攻击力框架：背包第 1/2 格展示基础攻击力 / 基础特殊值攻击力
                //  （raw slot 9/10；槽位被玩家物品占用时本次不显示，腾空后自动出现）
                .addComponent(AttackPowerDisplayComponent.BASE_ID,
                        new AttackPowerDisplayComponent.BaseSpecification().setSlot(9))
                .addComponent(AttackPowerDisplayComponent.SPECIAL_ID,
                        new AttackPowerDisplayComponent.SpecialSpecification().setSlot(10))
                //★ 2026-11-14 伤害数字：被打时在「受害者↔伤害源」连线上飘一条（类型色 + 破甲/暴击/减伤前缀），
                //  恢复时在自己身边飘一条；全角色通用（数据来自 Vitals / SanTE 的 consumer 名单）
                .addComponent(DamageNumberComponent.ID, new DamageNumberComponent.Specification());
    }

    private static Role.Builder mikomakoBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.HUNTER;

        //★ 2026-10-31 需求：鹤子有自己的「须狂命」归零逻辑（0.5 秒引导 → 15 秒狂命 → 自持 5 秒惩罚），
        //  不再沿用默认特殊值惩罚 ⇒ 关闭默认惩罚组件（它根本不会被注册）。
        return withBuiltIns(new Role.Builder("mikomako"), faction,
                SanTEComponent.Configuration.DEFAULT.withPunishmentEnabled(false))
 //「已被提供的类型」由装配方注入（core/Role 本身不认识任何组件类），
 //  否则组件声明 requires(框架级组件) 会被模板侧的依赖校验误报成"缺必需依赖"。
                .displayName(Component.text("梅妻鹤子"))
                //Component.text("战斗疯子\n普攻20能量以上左键造成范围伤害并消耗能量，20以下只能打一个人\n一技能加速\n二技能三段突进并造成伤害\n三技能圆弧斩，范围真伤")
                .description(List.of(
                        Component.text("休言半纸无多重，万斛离愁尽耐担"),
                        Component.text("普攻：8 物理 + 3~6 特殊值；每秒耗 5 能量充能（上限 3 层）"),
                        Component.text("充能攻击：回 4 生命 + 触及范围 3 真伤；满层触及 +2"),
                        Component.text("右键蓄力 0.8 秒丢出决爵，命中者插着跑；靠近拾回"),
                        Component.text("须狂命：SanTE 越低增益越多，归零时爆发 15 秒")
                ))
                //表现值（名字/描述/冷却/耗能/图标）随组件自己的 Specification 走，
 //装配点只写 setSlot；注册顺序与既有实现逐字一致（= 派发序 = 渲染序）。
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
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("red"), faction)
                .displayName(Component.text("红"))
                //Component.text("待到血腥降临，一切化为土尘\n普攻造成15流血\n一技能捅人恢复生命\n二技能致盲敌人并结算5层流血恢复te\n三技能烧自己te开启狂暴")
                .description(List.of(
                        Component.text("待到血腥降临，一切化为土尘"),
                        Component.text("纯白之刺：前方锥形穿刺，8 物理 + 3~6 特殊值 + 5 层流血"),
                        Component.text("饮血 / 何足挂齿：流血敌人回血回 SanTE，每 3 次命中减 CD"),
                        Component.text("贯通新生 / 烟血震慑 / 血亲呼唤：四段穿刺、范围结算、燃烧 SanTE 的狂暴"),
                        Component.text("血衣：四件保护 V；耐久 20，每 3 秒回复 1，破损 10 秒后补发（半耐久 10）")
                ))
                .faction(faction)
                .addComponent(RedBleedPassive.ID, new RedBleedPassive.Specification())
                //进化被动（无栏位、不占热键栏）：红的五档增益与升级消息都归它
                //  紧跟在流血被动之后 —— 流血被动与两个技能都声明它为必需依赖（档位读口）
                .addComponent(RedEvolutionPassive.ID, new RedEvolutionPassive.Specification())
                .addComponent(RedSanctifiedBladeMainWeapon.ID, new RedSanctifiedBladeMainWeapon.Specification().setSlot(0))
                //技能栏位按需求描述顺序：1=贯通新生 / 2=烟血震慑 / 3=血亲呼唤
                .addComponent(RedDeeplySorrowSkill.ID, new RedDeeplySorrowSkill.Specification().setSlot(1))
                .addComponent(RedEvilShockSkill.ID, new RedEvilShockSkill.Specification().setSlot(2))
                .addComponent(RedSolitaryArroganceSkill.ID, new RedSolitaryArroganceSkill.Specification().setSlot(3))
                .addComponent(RedEquipmentsPassive.ID, new RedEquipmentsPassive.Specification())
                .addComponent(RedFloatingTextComponent.ID, new RedFloatingTextComponent.Specification())
                .icon(Material.POPPY);
    }

    /**
     * 苍鹭（阵营 HUNTER）：忧郁创痕（主武器）+ 音澜（双持左轮）+ 旋律选取（勾爪）+ 湛蓝命运（大招），
     * 被动「深度癔症」。
     *
     * <p>装配口径：
     * <ul>
     *   <li><b>主武器「忧郁创痕」占 0 号栏</b> —— 插件只把攻击事件投递给主武器组件，
     *       「每次攻击叠一层创伤」因此必须有它作为落点；</li>
     *   <li>音澜占 1 号栏（左键左枪 / 右键右枪 / 双手同按齐射、Q 双手换弹），
     *       旋律选取占 2 号栏（右键发射勾爪、再按拉拽），
     *       湛蓝命运占 3 号栏（右键突进 + 展开领域）；</li>
     *   <li>「深度癔症」经 {@code addComponent} 统一入口注册（被动无栏位，不占热键栏），
     *       它是「创伤」层数的唯一持有者；</li>
     *   <li>基础属性不显式声明，与其余角色一致，走框架默认；</li>
     *   <li>数值（真值在各自组件里，这里是摘要）：忧郁创痕 10 物伤 + 3~7 SanTE + 抽 5 能量、0.1 秒一击；
     *       音澜 双枪各 6 发、单发 6 弹射物 + 3~5 SanTE、换弹 32 刻 / 每把 15 能量；
     *       <b>物品栏角标 = 子弹更多那把的数量</b>（名字保持 {左 x/6 右 y/6}；两把都空 ⇒ 红字
     *       {@code NO AMMO} + 结构空位；换弹词缀 / 两把同时换弹的屏障 {@code 换弹中....} 在名字里，
     *       subtitle 进度条已移除）；
     *       旋律选取 8 物伤 + 4~6 SanTE、存量 2 个、12 秒恢复一个 / 10 能量；
     *       湛蓝命运 8 格突进 + r25 领域 20 秒，<b>每次使用消耗 10 能量</b>，
     *       领域内 CD 4 秒、领域结束后 25 秒冷却。</li>
     * </ul>
     */
    private static Role.Builder cangluBuilder(){
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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

    /**
     * 示例角色：唯一目的 = 给「组件可请求重绘」这条能力一个生产使用点
     * （没有使用点的能力 = 未验证的能力）。
     * <p>它不改动任何既有角色：{@code red} / {@code Mikomako} 的组件集合与注册序一字未动。
     * <p>它的一个组件 = {@code ExampleSelfRefreshingSkill}（占槽 0），同时演示
     * 「请求式刷新」与「{@code dependsOnLiveState()==false} 则不每 tick 重绘」两件事。
     */
    private static Role.Builder selfUpdateExampleBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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

    /**
     * 罪棘（阵营 SHADOW）：尖牙光环 + 律法罪罚 + 三个主动。
     *
     * <p>装配口径（各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「罪棘之牙」占 0 号栏</b> —— 插件只把攻击事件投递给主武器组件
     *       （{@code listener/MainWeaponListener#onAttackPlayer}），而"玩家近战也触发律法之言"
     *       要求有它作为落点（否则那条效果永远不触发）；</li>
     *   <li>三个主动占 1 / 2 / 3 号栏，全部 0 耗能（只靠冷却限制强度）；</li>
     *   <li>三个被动同样经 {@code addComponent} 统一入口注册（被动无栏位，不占热键栏）：
     *       尖牙光环 / 律法之言 / **荆棘甲胄**；</li>
     *   <li><b>荆棘甲胄（四件）</b>由 {@link SinThornEquipmentsPassive} 在进场时发放：
     *       顶罚判决（下界合金头盔）/ 无罪！无罪！（下界合金胸甲）/
     *       荆棘白铁（锁链护腿）/ 可叹！可叹！（铁靴子），四件统一 **荆棘 III + 保护 III**；</li>
     *   <li>基础属性不显式声明，与 {@code red} / {@code Mikomako} 一致，走框架默认；</li>
     *   <li>数值：尖牙 6 点伤害 / 4 点 SanTE / 7 格 / 1.5 秒（强化期 0.5 秒且打全体）；
     *       律法之言 15 秒、每 0.5 秒 1 点 SanTE；罪棘缠 CD 7 秒；罪恶的辩护 5 秒 + <b>结束后</b> CD 10 秒；
     *       审判孤刺 CD 40 秒。</li>
     * </ul>
     */
    private static Role.Builder sinThornBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("sin_thorn"), faction)
                .displayName(Component.text("罪棘"))
                .description(List.of(
                        Component.text("你负以荆棘，亦负以罪孽"),
                        Component.text("罪棘：7格内的敌人每1.5秒被召唤者尖牙撕咬，受6点伤害并损失4点特殊值"),
                        Component.text("律法之言：每次攻击附加15秒罪罚，每0.5秒削减目标1点特殊值"),
                        Component.text("荆棘甲胄：顶罚判决 / 无罪！无罪！ / 荆棘白铁 / 可叹！可叹！（荆棘 III + 保护 III + 绑定诅咒 I）"),
                        Component.text("语音：荆棘律法 —— 登场的罪、空闲的数刺、受击的黑血、死亡时与罪同钉")
                ))
                .faction(faction)
                .addComponent(SinThornFangMainWeapon.ID, new SinThornFangMainWeapon.Specification().setSlot(0))
                .addComponent(SinThornEntangleSkill.ID, new SinThornEntangleSkill.Specification().setSlot(1))
                .addComponent(SinDefenseSkill.ID, new SinDefenseSkill.Specification().setSlot(2))
                .addComponent(JudgmentThornSkill.ID, new JudgmentThornSkill.Specification().setSlot(3))
                .addComponent(SinThornPassive.ID, new SinThornPassive.Specification())
                .addComponent(LawWordPassive.ID, new LawWordPassive.Specification())
                //★ 2026-10-31 需求：罪棘四件荆棘甲胄（荆棘 III + 保护 III，灰色加粗名）
                .addComponent(SinThornEquipmentsPassive.ID, new SinThornEquipmentsPassive.Specification())
                //★ 2026-10-31 全员语音：影都语气（巨大怪物，少有人性，却要有人性）
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.sinThornVoice())
                .icon(Material.WITHER_ROSE);
    }

    /**
     * **狂躁牧师 · 马提娜(Matina)**（阵营 HUNTER）：医疗设备 + 诉说苦怒（狂暴值 {@code KUANG}）
     * + 三个主动 + 圣装（四件专属护甲）。
     *
     * <p>装配口径（逐条对应需求；各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「医疗设备」占 0 号栏</b> —— 插件只把攻击事件投递给主武器组件
     *       （{@code listener/MainWeaponListener#onAttackPlayer}）⇒ "每次命中"的回血 / 特殊值伤害 /
     *       狂暴结算都必须落在这一把武器上；铁铲 = {@code Material.IRON_SHOVEL}，
     *       攻速 0.1 秒（2 刻）且冷却中不出伤；</li>
     *   <li>三个主动占 1 / 2 / 3 号栏：<b>海晶灯</b>（CD 6 秒 / 耗能 15）· <b>无人机</b>
     *       （CD 20 秒，技能完全后起算 / 耗能 20）· <b>神罚</b>（CD 50 秒，技能完全后起算 / 耗能 0）；</li>
     *   <li>被动「诉说苦怒」经 {@code addComponent} 统一入口注册（被动无栏位 ⇒ 不占热键栏），
     *       它是<b>狂暴值的唯一持有者</b>：层数 / 每秒衰减 / 阈值加成 / 暴走死亡判定 / 层数粒子 /
     *       actionbar HUD（狂暴值 + {@code [############]} 进度条，60 层后红色乱码快速闪动）全在它里面；</li>
     *   <li><b>圣装「狂躁牧师的圣装」</b>经 {@code addComponent} 统一入口注册（被动无栏位 ⇒ 不占热键栏）：
     *       发放四件专属护甲 —— 锁链头盔 / 铁胸甲 / 红色皮革裤 / 铁靴，各带保护与绑定诅咒 I，
     *       名字统一白色、加粗、不倾斜（2026-10-31 需求）；</li>
     *   <li>基础属性<b>不显式声明</b> ⇒ 与 {@code red} / {@code Mikomako} 一致，走框架默认
     *       （生命上限 40、能量上限 100、SanTE 上限 100）；</li>
     *   <li>数值：普攻 4 点物理 + 目标回血 8 + 目标 5 点特殊值；海晶灯 r8 治疗 10 点 / 敌军 3 秒
     *       缓慢 II + 凋零 II + 虚弱 II；无人机 r8 跟随 / r5 每秒治疗 4 点或 1 秒中毒 III / 持续 15 秒；
     *       神罚 r25、引导 3 秒 + 7 秒、共 70 点特殊值。</li>
     * </ul>
     */
    private static Role.Builder matinaBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("matina"), faction)
                .displayName(Component.text("狂躁牧师·马提娜"))
                .description(List.of(
                        Component.text("狂暴值越高，越是接近神，也越是接近死"),
                        Component.text("医疗设备：每次命中造成4点物理伤害，为目标回复8点生命并造成5点特殊值伤害"),
                        Component.text("诉说苦怒：每次成功治疗或成功攻击增加1点狂暴值；每秒减少1层，高于60层时每秒可能直接死亡"),
                        Component.text("海晶灯：洒出药物治疗同阵营（含自己）并削弱敌人；施放时正中心生成巨大粒子十字架"),
                        Component.text("远程医疗·无人机：放出爱心无人机跟随并持续治疗（含自己）；图标随派出/跟随/召回显示剩余时间"),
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

    /**
     * **冷识(Lethe)**（阵营 {@link Faction#SHADOW}）：`Lether`（弓）+ 遗忘 / 召圣 / 重塑三技能
     * + 「如影随形」与五档进化 + 「腐化的圣装」。
     *
     * <p>装配口径：
     * <ul>
     *   <li><b>主武器 Lether 占 0 号栏</b> —— 每次射击给箭打「流连」标记；带标记的箭命中额外
     *       10 特殊值 + 4 真实伤害，停下时张开 r=3 共鸣圈（默认 0.25 秒一跳、5 跳后消散）；</li>
     *   <li>遗忘（1 栏，灵魂火把 → 回忆）、召圣（2 栏，抬升 / 召回 / 自爆共鸣箭）、
     *       重塑（3 栏，立方体砸落 + r=15/10 爆发 + 浮空）；</li>
     *   <li><b>三个服务组件无栏位</b>：共鸣组件（标记箭与共鸣圈的持有者）、箭袋组件
     *       （血泪 4 / 箭矢 12 的恢复）、进化被动（五档；2 档写共鸣圈上限，需要它在共鸣组件之后）；</li>
     *   <li>语音组件最后注册（依赖图的叶子）；</li>
     *   <li>基础属性不显式声明 ⇒ 走框架默认（40 血 / 100 能量 / 100 SanTE）；进化的「吟唱」把上限抬到 150。</li>
     * </ul>
     */
    public static Role.Builder letheBuilder(){
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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
                //共鸣组件最先：主武器与三技能都读它；进化被动在它之后（2 档要写它的圈上限）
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
    /**
     * **特克(Tek)**：逆命天理（三叉戟）+ 逆转天意（「真理」层数持有者）+ 三个主动。
     *
     * <p>装配口径（逐条对应需求；各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「逆命天理」占 0 号栏</b> —— 插件只把攻击事件投递给主武器组件
     *       （{@code listener/MainWeaponListener#onAttackPlayer}），"每次攻击 4 物理 + 4 真实 + 叠真理"
     *       因此必须落在这一把武器上；三叉戟 = {@code Material.TRIDENT}，
     *       攻击间隔 0.2 秒（4 刻）且冷却中不出伤，长按右键 0.8 秒蓄力突进 10 格（突进 CD 3 秒）；</li>
     *   <li>三个主动占 1 / 2 / 3 号栏：<b>刺霄</b>（CD 10 秒）· <b>落岳</b>（CD 12 秒）·
     *       <b>真理之刺</b>（CD 20 秒，场上有人真理 ≥ 10 才解锁；0.3 秒引导 + 约 1 秒 60 格突进）；</li>
     *   <li>被动「逆转天意」经 {@code addComponent} 统一入口注册（被动无栏位 ⇒ 不占热键栏），
     *       它是<b>「真理」层数的门面</b>（真值在 {@code TekTruth} 静态账本，跨玩家实例可读），
     *       并负责"命中减 1 秒所有技能 CD / 得 1 点能量 / 能量 ≥ 90 且残血给护盾"；</li>
     *   <li><b>甲胄（四件）</b>由 {@link TekEquipmentsPassive} 在进场时发放：
     *       残巾（金头盔）/ 苦叹（金胸甲）金色字、白尊（铁护腿）/ 净尘（铁靴子）白色字，
     *       四件统一 **保护 III + 绑定诅咒 I**；</li>
     *   <li>基础属性不显式声明 ⇒ 走框架默认（生命上限 40、能量上限 100、SanTE 上限 100）；</li>
     *   <li>数值：普攻 4 物理 + 4 真实；突进 10 格 / 3 秒 CD；刺霄 6.5 格 / 10 点物理；
     *       落岳 15 格高 / r5 / 15 点物理 + 1 秒眩晕；
     *       真理之刺 0.3 秒引导 + 1 秒 60 格突进，15 点真实 + 回自身 20 生命。</li>
     * </ul>
     */
    private static Role.Builder tekBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.HUNTER;
        return withBuiltIns(new Role.Builder("tek"), faction)
                .displayName(Component.text("特克"))
                .description(List.of(
                        Component.text("真理在枪尖上，命运在枪尖外"),
                        Component.text("逆命天理：每次攻击造成4点物理与4点真实伤害，并附加一层「真理」"),
                        Component.text("逆转天意：命中减少1秒所有技能冷却并获得1点能量；能量≥90且残血时获得20点伤害吸收"),
                        Component.text("刺霄：向前刺出一击并瞬移到最远被击中敌人身后"),
                        Component.text("落岳：跃起后砸落，对范围内敌人造成伤害与眩晕"),
                        Component.text("真理之刺：场上有真理≥10的角色时解锁；引导0.3秒后约1秒突进60格，命中爆出真理碎晶并清空全场真理"),
                        Component.text("甲胄：残巾 / 苦叹（金色字）· 白尊 / 净尘（白色字），四件保护 III + 绑定诅咒 I"),
                        Component.text("语音：把真理逼到枪尖上的读数 —— 冷、准、像在给自己录口供")
                ))
                .faction(faction)
                .addComponent(TekTridentMainWeapon.ID, new TekTridentMainWeapon.Specification().setSlot(0))
                .addComponent(TekXiaoSkill.ID, new TekXiaoSkill.Specification().setSlot(1))
                .addComponent(TekYueSkill.ID, new TekYueSkill.Specification().setSlot(2))
                .addComponent(TekTruthThrustSkill.ID, new TekTruthThrustSkill.Specification().setSlot(3))
                .addComponent(TekDestinyPassive.ID, new TekDestinyPassive.Specification())
                //★ 2026-11-02 需求：特克四件甲胄（金头盔/金胸甲金色字，铁护腿/铁靴子白色字，保护 III + 绑定诅咒 I）
                .addComponent(TekEquipmentsPassive.ID, new TekEquipmentsPassive.Specification())
                //★ 2026-10-31 全员语音：猎影人语气（复杂背景下的反英雄）
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.tekVoice())
                .icon(Material.NETHERITE_SCRAP);
    }

    /**
     * **猎手(Hunter)**（阵营 {@link Faction#SHADOW}）：遗愤（下界合金剑）+
     * 猎杀（标记）+ 进化指数（五档）+ 三个主动。
     *
     * <p>装配口径（逐条对应需求；各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「遗愤」占 0 号栏</b> —— 插件只把攻击事件投递给主武器组件
     *       （{@code listener/MainWeaponListener#onAttackPlayer}），"每次攻击回血 / 随机物理 +
     *       随机 SanTE / 对被标记者额外灵魂伤害"因此必须落在这一把武器上；
     *       下界合金剑 = {@code Material.NETHERITE_SWORD}，攻击间隔 0.3 秒（6 刻）且冷却中不出伤；</li>
     *   <li>三个主动占 1 / 2 / 3 号栏：<b>扑击</b>（金锭，CD 3 秒）· <b>拉回</b>（垂泪藤，CD 6 秒）·
     *       <b>遁形</b>（哭泣的黑曜石，CD 20 秒且 <b>技能完全后</b>起算）；三者<b>全部 0 耗能</b>
     *       （需求未提耗能，只靠冷却限制强度 —— 与罪棘 / 特克同口径）；</li>
     *   <li>三个被动经 {@code addComponent} 统一入口注册（被动无栏位 ⇒ 不占热键栏）：
     *       <b>猎杀</b>（30 格内最近敌人的标记持有者 + 标记时给速度 III）、
     *       <b>进化指数</b>（五档，击杀升级，封顶 5 级）与
     *       <b>影都之壳</b>（四件下界合金护甲：黑色甲壳 / 腹部肢体 / 肌腱隔膜 / 锐利末端，
     *       各带保护类附魔 + 绑定诅咒 I，名字亮紫、加粗、不倾斜 —— 2026-10-31 需求）；</li>
     *   <li>基础属性<b>不显式声明</b> ⇒ 走框架默认（生命上限 40、能量上限 100、SanTE 上限 100）；</li>
     *   <li>数值：遗愤 6~10 物理 + 4~10 SanTE + 回自己 4 生命（0.3 秒一击）；
     *       扑击 4 格位移 → 3 格内 12 物理 + 3 秒缓慢 III + 回自己 4 生命；
     *       拉回 0.3 秒蓄力（2 倍速弩蓄力音）→ 12 格穿刺 15 物理（最多一人，打空也画紫色投出路径）
     *       → 0.8 秒后按每秒 10 格拽向视角前方（再次释放 20 格/秒，最多 2.5 秒）；
     *       遁形 15 秒速度 VI + 隐身 + 抗性 V + 免疫缓慢，用技能或攻击即中断。</li>
     * </ul>
     */
    private static Role.Builder hunterBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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
                //★ 2026-10-31 全员语音：影都语气（短促、饥饿；人性只以残片漏出）
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.hunterVoice())
                .icon(Material.NETHERITE_SWORD);
    }

    /**
     * **艾尔伯特(Albert)**：构筑者铳剑 + 锁定（标记 / 零件）+ 过度响应协议（无人机编队）
     * + 四个主动。
     *
     * <p>装配口径（逐条对应需求；各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「构筑者铳剑」占 0 号栏</b> —— 插件只把攻击事件投递给主武器组件
     *       （{@code listener/MainWeaponListener#onAttackPlayer}），
     *       "近战 9 物理 + 3~6 特殊值 / 积攒零件"必须落在这一把武器上；
     *       右键射击也走它的 {@code onCast}（同一把武器，两种攻击形态）；</li>
     *   <li>四个主动占 <b>1 / 2 / 3 / 4</b> 号栏：<b>高斯装配</b>（铁锭，CD 8 秒 / 耗能 10）·
     *       <b>猎杀指令</b>（金锭，CD 12 秒 / 耗能 10）· <b>全功率推进</b>（末影珍珠，
     *       无 CD、储存 2 次、每 8 秒耗 6 能量回一次）· <b>过载协议</b>（下界之星，
     *       CD 30 秒<b>技能完全后</b>起算 / 耗能 70）；</li>
     *   <li><b>两个被动经 {@code addComponent} 统一入口注册</b>（被动无栏位 ⇒ 不占热键栏）：
     *       <b>锁定</b>（「猎杀目标」标记与「零件」层数的持有者）与
     *       <b>过度响应协议</b>（无人机编队 + 主动防御 + 光环 + actionbar HUD）；</li>
     *   <li>★ <b>注册序有语义</b>：锁定被动排在无人机系统之前 —— 后者在自己的 {@code start()} 里
     *       取前者（依赖解析走装配期，但"读口第一次被读到之前它已经在表里"仍应成立）；</li>
     *   <li>悬浮文本「独白」最后注册（它是依赖图的叶子，别的组件单方向依赖它）；</li>
     *   <li>基础属性<b>不显式声明</b> ⇒ 走框架默认（生命上限 40、能量上限 100、SanTE 上限 100）；</li>
     *   <li>★ <b>阵营 = {@link Faction#HUNTER}</b>（需求未指定 ⇒ 取默认假设，
     *       要改只需动这一行）。</li>
     * </ul>
     */
    private static Role.Builder albertBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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
                //被动先行：锁定（标记 + 零件）→ 无人机编队（读标记、部署、主动防御、HUD）
                .addComponent(AlbertLockOnPassive.ID, new AlbertLockOnPassive.Specification())
                .addComponent(AlbertDroneSystem.ID, new AlbertDroneSystem.Specification())
                //主武器 + 四个主动（0 / 1 / 2 / 3 / 4 号栏）
                .addComponent(AlbertMainWeapon.ID, new AlbertMainWeapon.Specification().setSlot(0))
                .addComponent(AlbertAssembleSkill.ID, new AlbertAssembleSkill.Specification().setSlot(1))
                .addComponent(AlbertHuntOrderSkill.ID, new AlbertHuntOrderSkill.Specification().setSlot(2))
                .addComponent(AlbertThrustSkill.ID, new AlbertThrustSkill.Specification().setSlot(3))
                .addComponent(AlbertOverloadSkill.ID, new AlbertOverloadSkill.Specification().setSlot(4))
                //悬浮文本（叶子：只依赖 VitalsComponent）
                .addComponent(AlbertFloatingTextComponent.ID, new AlbertFloatingTextComponent.Specification())
                .icon(Material.IRON_SWORD);
    }

    /**
     * **林(Lin)**（阵营 HUNTER）：铁血镇压者（铁剑）+ 三重打击 / 影袭 / 透骨钉 +
     * 开普勒装置 / 殉道 / 殉道者的遗装（四件专属护甲）。
     *
     * <p>装配口径（逐条对应需求；各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「铁血镇压者」占 0 号栏</b>（{@code Material.IRON_SWORD}）——
     *       插件只把攻击事件投递给主武器组件，而"每次攻击 8 物理 + 4~10 特殊值 + 回 1 能量 +
     *       削敌攻击力 + 紫色打击粒子 + 破碎音效"都必须落在这一把武器上；
     *       攻速 100（原版冷却 0.2 秒）且冷却中不出伤（{@code onAttack} 开头自判）；</li>
     *   <li>三个主动占 1 / 2 / 3 号栏：<b>三重打击</b>（CD 8 秒 / 耗能 0）· <b>影袭</b>
     *       （CD 8 秒 / 耗能 0）· <b>透骨钉</b>（CD 25 秒 / 耗能 25）；</li>
     *   <li>三个被动经 {@code addComponent} 统一入口注册（被动无栏位 ⇒ 不占热键栏）：
     *       「开普勒装置」是能量 / 特殊值的循环引擎，「殉道」是特殊值归零时的替代惩罚，
     *       「殉道者的遗装」发放四件专属护甲（黑色皮革帽 / 黑色皮革胸甲 / 下界合金护腿 / 下界合金靴，
     *       统一绑定诅咒 I，名字灰色、加粗、不倾斜 —— 2026-10-31 需求）；</li>
     *   <li><b>装配序有意安排</b>：三个被动排在主武器与技能之后 ——
     *       组件之间没有回指依赖（主武器 → 三重打击是单向的），因此顺序不影响装配校验；</li>
     *   <li>基础属性<b>不显式声明</b> ⇒ 与其余角色一致，走框架默认（生命上限 40 / 能量 100 / SanTE 100）；</li>
     *   <li>数值：铁血镇压者 8 物理 + 4~10 特殊值 + 1 能量 + 敌攻 −2（5 秒）；
     *       三重打击 3 层 / 每层 3 真伤 + 3 特殊值 / 窗口 5 秒；影袭 8 格突进（穿墙 ≤2 格）+
     *       r2 圆柱 4 真伤 + 每目标回 4 血；透骨钉 10 物理 + 8 格推动（0.3 秒），
     *       撞墙则 2 秒无法移动 / 致盲 / 沉默，未撞则 2 秒缓慢 IV + 致盲。</li>
     * </ul>
     *
     * <p>★ <b>默认特殊值惩罚已在本角色关闭（2026-10-31 修复）</b>：林的惩罚是它自己的
     * 「殉道」（{@link LinMartyrPassive}），因此装配点传
     * {@code SanTEComponent.Configuration.DEFAULT.withPunishmentEnabled(false)} ——
     * 内建 {@code DefaultSanTEZeroPunishment} **不会注册**，归零时只有殉道生效
     * （旧实现靠"拉回 + 逐刻压制"对抗内建惩罚，已随框架配置能力上线删除）。
     */
    private static Role.Builder linBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.HUNTER;
        //★ 2026-10-31 需求：林有自己的「殉道」惩罚，不再沿用默认特殊值惩罚 ⇒ 关闭默认惩罚组件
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
                //★ 2026-10-31 全员语音：猎影人语气（以血为薪的镇压者）
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.linVoice())
                .icon(Material.IRON_SWORD);
    }

    /**
     * **绯红渡鸦 · 林晨霜(Raven)**（阵营 {@link Faction#HUNTER}）：散华『改』（弩）+
     * 升空突袭 / 死亡之眼 / 涅斯捷罗夫筋斗 + 浮空机动 / 穿戴装备。
     *
     * <p>装配口径（逐条对应需求；各组件 javadoc 里有更细的行为与口径申报）：
     * <ul>
     *   <li><b>主武器「散华『改』」占 0 号栏</b>（{@code Material.CROSSBOW}）——
     *       插件只把攻击事件投递给主武器组件，而"近战 12 物理 + 3~6 特殊值 / 击退 2 /
     *       右键射击 / 地面丢出换弹 / 空中丢出机动 / 浮空锁定射击"都必须落在这一把武器上；
     *       攻速 100 且 {@code onAttack} 开头自判冷却（近战 CD 0.4 秒）；</li>
     *   <li>三个主动占 1 / 2 / 3 号栏：<b>升空突袭</b>（CD 8 秒，地面形态<b>落地才结算</b>）·
     *       <b>死亡之眼</b>（CD 20 秒）· <b>涅斯捷罗夫筋斗</b>（CD 40 秒），
     *       三者<b>全部 0 耗能</b>（耗能发生在武器装填那一步）；</li>
     *   <li><b>两个被动经 {@code addComponent} 统一入口注册</b>（被动无栏位 ⇒ 不占热键栏）：
     *       <b>浮空机动</b>（空中状态的唯一持有者：悬停 / 瞄准模式 / 机动充能 / 落地冲击 /
     *       <b>actionbar HUD</b>）与 <b>穿戴装备</b>（三件盔甲 + 角色常驻速度 2；★ 能量低于 50 时速度消失、回到 50 立刻恢复）；</li>
     *   <li>★ <b>注册序有语义</b>：浮空机动排在最前 —— 主武器与三个技能都在自己的
     *       {@code start()} 里取它，且技能一的"能否起跳"与技能三的落点预测都读它的几何读数；
     *       "读口第一次被读到之前它已经在表里"才是结构上的事实（同 {@code albert} 的口径）；</li>
     *   <li><b>语音组件「散华语音」最后注册</b>（被动无栏位）：它按需求给了 15 组台词
     *       （空闲 / 命中 / 三个技能 / 三种击杀 / 浮空 / 落地冲击 / 濒死 / 解控 / 换弹 /
     *       无人可锁 / 死亡），全部**加大字号 + 加粗 + 15 种不同浮现风格**。
     *       ★ 注册序有语义：它读「浮空机动」的"击杀是否顺手充了机动"标记，
     *       而那个标记由浮空机动的击杀订阅写入 ⇒ 浮空机动必须排在它前面；</li>
     *   <li>基础属性<b>不显式声明</b> ⇒ 走框架默认（生命上限 40 / 能量 100 / SanTE 100）；</li>
     *   <li>★ <b>阵营 = {@link Faction#HUNTER}</b>（需求未指定 ⇒ 取用户当面确认值，
     *       要改只需动这一行）。</li>
     * </ul>
     *
     * <p>★ <b>已知的口径取舍（如实申报）</b>：
     * <ol>
     *   <li>主武器的<b>近战冷却（0.4 秒）会挡住右键 / 左键 / Q</b> —— 施放管道统一查
     *       {@code isCoolingDown()}，彻底解耦必须改框架（禁改区）。0.4 秒已小于射击间隔
     *       （0.7 秒）⇒ 实际不构成可感损失；</li>
     *   <li><b>"悬停"用关重力 + 读原始输入实现</b>（水平按按键 + 朝向自算、垂直按跳键），
     *       而不是原版飞行 —— 详见 {@link RavenAirMobilityPassive} 的口径申报二 / 三；</li>
     *   <li><b>落地区域标记是"落点射线"的实时预览</b>（与俯冲目标出自同一个函数
     *       {@code RavenSomersaultSkill#resolveLandingPoint}）⇒ "标记与实际不符"这一类 BUG
     *       被结构性消除；只要技能在主手就显示，<b>不看冷却状态</b>。
     *       ★ 落点规则 = 头部射出 25 格射线 → 可穿越方块穿过 / 不可穿越方块需（上方 2 格净空
     *       <b>且</b> 高度 &lt; 跃起后高度 − 3）→ 全不合格则末端垂直下坠取垂足（不得高于自己 6 格）。</li>
     * </ol>
     */
    private static Role.Builder ravenBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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
                //被动先行：浮空机动（空中状态持有者）→ 装备（角色特质，依赖图叶子）
                .addComponent(RavenAirMobilityPassive.ID, new RavenAirMobilityPassive.Specification())
                .addComponent(RavenEquipmentsPassive.ID, new RavenEquipmentsPassive.Specification())
                //主武器 + 三个主动（0 / 1 / 2 / 3 号栏）
                .addComponent(RavenRevolverMainWeapon.ID, new RavenRevolverMainWeapon.Specification().setSlot(0))
                .addComponent(RavenSkyStrikeSkill.ID, new RavenSkyStrikeSkill.Specification().setSlot(1))
                .addComponent(RavenDeathEyeSkill.ID, new RavenDeathEyeSkill.Specification().setSlot(2))
                .addComponent(RavenSomersaultSkill.ID, new RavenSomersaultSkill.Specification().setSlot(3))
                //★ 语音组件**最后注册**：它的"击杀分三组"要靠读浮空机动的充能标记，
                //  而那个标记由浮空机动的击杀订阅打上 —— 注册序 = 订阅序 ⇒ 必须先有浮空机动。
                .addComponent(RavenFloatingTextComponent.ID, new RavenFloatingTextComponent.Specification())
                .icon(Material.CROSSBOW);
    }

    /**
     * 「芹泽沙耶香 · 瓦尔基里」（SACPD 试验部队 / 猎影人）——正面持续作战 / 失衡爆发核心 / 能量循环。
     *
     * <p><b>注册顺序有语义</b>：
     * <ol>
     *   <li>笼手被动排最前（它是"失衡爆发"的执行器与 actionbar HUD 的唯一发布者，
     *       且是依赖图的叶子 —— 其余组件都 requires 它）；</li>
     *   <li>主武器 = 0 号栏（影切：拔刀 / 纳刀双形态 + 充能 + 居合）；</li>
     *   <li>技能一 = 1 号栏（影稳态榴弹发射器）；技能二 = 2 号栏（瞬影连斩）；大招 = 3 号栏（剑刃风暴）；</li>
     *   <li>技能二 / 大招 requires 主武器（防御判定窗口 / 风暴接管），但主武器不认识它们 ⇒ 无依赖环；</li>
     *   <li>语音组件排最后（纯叶子）：台词由其余五个组件经 {@code saySpecial / saySkill} 显式喊话。</li>
     * </ol>
     */
    /**
     * 「抗争 · Resist」（SHADOW）——被压迫者的革命领袖。
     *
     * <p>依赖图（无环）：
     * <pre>
     *   ResistStrugglePassive（叶子：战斗时间 / 八档阈值 / HUD 唯一发布者）
     *        ↑ requires
     *   ResistMainWeapon / 三个主动技能
     *   语音与衣物是纯叶子（只依赖内建）。
     * </pre>
     */
    private static Role.Builder resistBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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
                        Component.text("衣物：▓磐山▓ / ▓亡我▓ / ▓重林▓ / ▓阔地▓（各保护 II）"),
                        Component.text("语音：三个技能点名台词 + 空闲/命中/受控/受击/濒死/击杀/死亡的反问句")
                ))
                .faction(faction)
                //被动先行：战斗时间账本 / 八档阈值 / actionbar 唯一发布者（依赖图叶子）
                .addComponent(ResistStrugglePassive.ID, new ResistStrugglePassive.Specification())
                //主武器 + 三个主动（0 / 1 / 2 / 3 号栏）
                .addComponent(ResistMainWeapon.ID, new ResistMainWeapon.Specification().setSlot(0))
                .addComponent(ResistRoarSkill.ID, new ResistRoarSkill.Specification().setSlot(1))
                .addComponent(ResistConquestSkill.ID, new ResistConquestSkill.Specification().setSlot(2))
                .addComponent(ResistRampageSkill.ID, new ResistRampageSkill.Specification().setSlot(3))
                //衣物（纯内建依赖）
                .addComponent(ResistEquipmentsPassive.ID, new ResistEquipmentsPassive.Specification())
                //★ 语音最后注册：纯叶子，台词由其余组件显式喊
                .addComponent(ResistFloatingTextComponent.ID, new ResistFloatingTextComponent.Specification())
                .icon(Material.IRON_SWORD);
    }

    private static Role.Builder sayakaBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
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
                //被动先行：笼手（失衡爆发执行器 / 充能持有者 / HUD 唯一发布者 —— 依赖图叶子）
                .addComponent(SayakaGauntletPassive.ID, new SayakaGauntletPassive.Specification())
                //主武器 + 三个主动（0 / 1 / 2 / 3 号栏）
                .addComponent(SayakaBladeMainWeapon.ID, new SayakaBladeMainWeapon.Specification().setSlot(0))
                .addComponent(SayakaGrenadeSkill.ID, new SayakaGrenadeSkill.Specification().setSlot(1))
                .addComponent(SayakaFlashSlashSkill.ID, new SayakaFlashSlashSkill.Specification().setSlot(2))
                .addComponent(SayakaBladeStormSkill.ID, new SayakaBladeStormSkill.Specification().setSlot(3))
                //★ 语音组件最后注册：它是纯叶子（只依赖内建），台词全部由其余五个组件显式喊话
                .addComponent(SayakaFloatingTextComponent.ID, new SayakaFloatingTextComponent.Specification())
                .icon(Material.NETHERITE_SWORD);
    }

    /**
     * 震颤 Tremble（阵营 SHADOW）：下界合金铲 + 两个被动 + 三个主动。
     *
     * <p>装配口径（数值真值在各组件里，这里是摘要）：
     * <ul>
     *   <li><b>震颤</b> 占 0 号栏：左键每次震颤 R=5 2 爆炸伤害；命中 4 物理 + 4~6 特殊值 + 0.3 秒后目标处再震颤；CD 0.7 秒；</li>
     *   <li><b>颤栗</b>：每次成功伤害 ⇒ 目标 2 秒缓慢 2 + 基础攻击力/基础特殊值攻击力各 −1；</li>
     *   <li><b>地震</b>：地面每走 4 格震颤一次（强结晶期间 2 格）；</li>
     *   <li><b>哭嚎 / 猛冲 / 强结晶</b> 占 1 / 2 / 3 号栏；三个技能 0 耗能，CD 分别在技能完全结束后开始。</li>
     * </ul>
     */
    private static Role.Builder trembleBuilder() {
        Faction faction = Faction.SHADOW;
        return withBuiltIns(new Role.Builder("tremble"), faction)
                .displayName(Component.text("震颤"))
                .description(List.of(
                        Component.text("大地先响，骨头后响"),
                        Component.text("震颤【下界合金铲】：左键震颤 R5 2 爆炸伤害；命中 4 物理 + 4~6 特殊值，0.3 秒后目标处再震颤；CD 0.7 秒；发动时勾勒黑色伤害范围圈（0.3 秒）"),
                        Component.text("颤栗：每次成功伤害使目标缓慢 2，基础攻击力与基础特殊值攻击力各 −1（2 秒）"),
                        Component.text("地震：地面每行进 4 格触发一次震颤；强结晶期间减半"),
                        Component.text("哭嚎：引导 0.8 秒后嚎叫 2 秒；朝向锥内敌人每 0.2 秒 −2 特殊值与 1 爆炸伤害并缓慢 3，锥外降为 0.4 秒一跳；全程听完额外 10 特殊值；友军获得攻击/特殊值 +1、速度 II、特殊值回复与技能 CD 加速"),
                        Component.text("猛冲：最多 20 格冲撞，撞墙震颤；命中 r3 10 爆炸伤害、击退、4 秒破甲（物理/弹射物/爆炸 +15% 最终承伤）、缓慢 4、反胃与落地定身"),
                        Component.text("强结晶：引导 2 秒后展开 r15 影尘场 20 秒；友军受到伤害 −15% 并每秒回 2 特殊值；自身缓慢 2、震颤 +1、地震距离减半、一次退一二技能 5 秒 CD；CD 60 秒"),
                        Component.text("枯骨行装：枯槁头颅 / 震荡碎片 / 覆甲薄膜 / 颅开尽裂（保护 I + 弹射物保护 II + 爆炸保护 II + 绑定诅咒 I）")
                ))
                .faction(faction)
                // 共享状态先注册：主武器 / 被动 / 三个技能都在 start() 里取它
                .addComponent(TrembleStateComponent.ID, new TrembleStateComponent.Specification())
                .addComponent(TrembleMainWeapon.ID, new TrembleMainWeapon.Specification().setSlot(0))
                .addComponent(TrembleHowlSkill.ID, new TrembleHowlSkill.Specification().setSlot(1))
                .addComponent(TrembleChargeSkill.ID, new TrembleChargeSkill.Specification().setSlot(2))
                .addComponent(TrembleCrystalSkill.ID, new TrembleCrystalSkill.Specification().setSlot(3))
                .addComponent(TrembleChillPassive.ID, new TrembleChillPassive.Specification())
                .addComponent(TrembleQuakePassive.ID, new TrembleQuakePassive.Specification())
                .addComponent(TrembleEquipmentsPassive.ID, new TrembleEquipmentsPassive.Specification())
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.trembleVoice())
                .icon(Material.NETHERITE_SHOVEL);
    }

    /**
     * 寻我（阵营 SHADOW）：不存在的利剑（主武器）+ 死与生 / 理与义 / 存在与消亡（三主动），
     * 被动「金色斩击」。
     *
     * <p>装配口径：
     * <ul>
     *   <li><b>归零惩罚关闭</b>（同美子子 / 林）：三技能「存在与消亡」会主动烧掉自己一半的特殊值，
     *       撞上默认的归零惩罚会很怪 ⇒ 走自己的节奏，不注册默认惩罚组件；</li>
     *   <li>槽位：主武器 0 / 死与生 1 / 理与义 2 / 存在与消亡 3；被动不占栏；</li>
     *   <li>数值摘要（真值在各组件）：普攻 4 物理 + 4 弹射物 + 6~7 特殊值、0.2 秒一击、
     *       第 3 击刺击（4.5 格 r1.5、击退 2）；金色斩击 = 技能后强化普攻（扇形 5 格 + 4 爆炸，
     *       第 3 击化为 6 格突刺；命中回已损特殊值 10% + 4 点吸收 4 秒 + 标记「闪金」
     *       ⇒ 友方非持续伤害 +1 真伤）；死与生 8 格双段（CD 10）；理与义挑飞 + 3 秒追击（CD 12）；
     *       存在与消亡耗半特殊值刷新一二技能（CD 24）。</li>
     * </ul>
     */
    private static Role.Builder seekBuilder() {
        //本角色声明阵营的唯一书写点：同一变量传给内建段（阵营组件）与 .faction(...)
        Faction faction = Faction.SHADOW;

        return withBuiltIns(new Role.Builder("seek"), faction,
                        SanTEComponent.Configuration.DEFAULT.withPunishmentEnabled(false))
                .displayName(Component.text("寻我"))
                .description(List.of(
                        Component.text("高机动、连续追击、依靠技能与普攻交替输出的影剑士"),
                        Component.text("挥出去的每一剑都在找它自己"),
                        Component.text("金纹行装 · 寻影兜帽 / 白昼短衣 / 夜行护腿 / 逐光长靴"),
                        Component.text("不存在的利剑：4 物理 + 4 弹射物 + 6~7 特殊值，0.2 秒一击；每第 3 击为 4.5 格刺击（击退 2）"),
                        Component.text("金色斩击 · 技能后获得 3 秒速度 III，左键释放一次强化普攻"),
                        Component.text("前方 120° 扇形 5 格，额外 4 点爆炸伤害，第 3 击改为 6 格突刺"),
                        Component.text("命中回复已损特殊值 10% + 4 点吸收 4 秒，并标记「闪金」：友方非持续伤害 +1 灵魂伤害"),
                        Component.text("死与生（10 秒）· 0.25 秒突进 8 格，落地回旋斩，5 秒内可向后再突进一次"),
                        Component.text("理与义（12 秒）· 突进 2 格挑飞，3 秒内下次普攻追击最多 5 格，击退 +0.5"),
                        Component.text("存在与消亡（24 秒）· 耗当前特殊值一半，引导 0.3 秒后刷新一、二技能"),
                        Component.text("每次攻击命中敌人，存在与消亡的剩余冷却减少 1 秒")
                ))
                .faction(faction)
                .addComponent(SeekVanishBladeMainWeapon.ID, new SeekVanishBladeMainWeapon.Specification().setSlot(0))
                .addComponent(SeekDeathAndLifeSkill.ID, new SeekDeathAndLifeSkill.Specification().setSlot(1))
                .addComponent(SeekReasonAndRightSkill.ID, new SeekReasonAndRightSkill.Specification().setSlot(2))
                .addComponent(SeekExistAndVanishSkill.ID, new SeekExistAndVanishSkill.Specification().setSlot(3))
                .addComponent(SeekGoldSlashPassive.ID, new SeekGoldSlashPassive.Specification())
                .addComponent(SeekEquipmentsPassive.ID, new SeekEquipmentsPassive.Specification())
                .addComponent(ScriptedVoiceComponent.ID, VoiceScripts.seekVoice())
                .icon(Material.GOLDEN_SWORD);
    }

}
