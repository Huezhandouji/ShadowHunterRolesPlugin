package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.List;

/**
 * 「外观会自己变」的示例组件：本类同时是两项能力的生产使用点
 * （没有使用点的能力 = 未验证的能力）。
 * <p>
 * 它演示的第一件事 = 组件可以「请求重绘」：组件只请求、不写 —— 它从容器里取
 * {@link HotbarRenderComponent}（唯一重绘通道），不持有渲染器、
 * 不持有任何 Bukkit 库存对象。请求只置脏，真正的写入仍由框架在帧末 flush 完成，
 * 因此「空闲 tick 零 setItem」逐字不变。
 * <p>
 * 它演示的第二件事 = {@code dependsOnLiveState()} 的<b>自报</b>能力：本类报
 * {@code false}（"外观不依赖活状态"）。★ 如实申报：该自报值目前<b>全仓无消费者</b>
 * （{@code HotbarRenderComponent} 只提供 {@code dependsOnLiveStateOf(...)} 读口，没人读它），
 * 因此本类与其它技能在刷新节拍上没有行为差异；保留覆写 + 冻结真值表，是为了让
 * "能力有生产使用点"这件事仍可被单测钉住。
 * <p>
 * 它演示的第三件事 = <b>S1 冷却落点</b>：{@link #onCast(CastSignal)} 里调
 * {@code startCooldown()}（旧版没有这个覆写 ⇒ 声明了 200 刻却永不进冷却）。
 * <p>
 * 名称与三态画法完全交给基类 {@link Skill#buildItem()}（标准 S7/S8/S10 口径）；
 * 本类自己的活状态计数追加在 <b>lore</b>（{@link #extraLoreLines()}），
 * 不再用正则删秒数、更不用纯文本重建名字（旧做法会丢色丢加粗）。
 * <p>
 * 请求窗口（本示例的口径，便于取证）：前 {@value #REQUEST_WINDOW_START_TICKS} 刻不请求
 * （「请求前不刷」的对照窗）；之后到 {@value #REQUEST_WINDOW_END_TICKS} 刻之间每
 * {@value #REQUEST_PERIOD_TICKS} 刻请求一次（「请求后刷新」）；窗口结束后再次安静（证明确实停了）。
 * <p>
 * 边界：本类不在 {@code buildItem()} 里写背包、不读任何渲染器状态 —— 它只产出物品。
 */
public class ExampleSelfRefreshingSkill extends Skill {

    /** 本组件的登记 id（知识归属：组件自己 —— 谁是什么 id 由谁说了算）。 */
    public static final String ID = "example_self_refreshing_skill";

    //渲染组件引用采用「字段 + 在 start() 内赋值」的形态（与全仓统一形态一致）：
    //  取组件只能在本钩子（或新写/既有 start()）里做，不得放 awake()；
    //  注册表装配期后冻结，因此缓存引用与按需查找恒等（未装配时仍为 null，下面的静默检查逐字保留）。
    private HotbarRenderComponent renderComponent;

    //可用性判定下放给子类（基类不持 buff / energy、不查容器），
    //  故本组件自己持 buff 字段（在既有 start() 内一次查好，与全仓统一形态一致）。
    private BuffComponent buff;

    /** 请求窗口起点（刻）：此前不请求 ⇒ 用于「请求前不刷」的对照窗。 */
    public static final int REQUEST_WINDOW_START_TICKS = 100;
    /** 请求窗口终点（刻）：此后不再请求 ⇒ 用于证明「请求确实停了」。 */
    public static final int REQUEST_WINDOW_END_TICKS = 300;
    /** 请求周期（刻）：窗口内每这么多刻请求一次。 */
    public static final int REQUEST_PERIOD_TICKS = 20;

    /** 本组件自己的活状态（显示在 lore 里的计数；刷新节拍 = 显式请求）。 */
    private int ticks;

    public ExampleSelfRefreshingSkill(String id, ComponentServicesPort services, Specification specification){
        super(id, services, specification);
    }

    /**
     * 组件自己的状态变化点：窗口内每 {@value #REQUEST_PERIOD_TICKS} 刻主动请求一次重绘。
     * <p>这正是「外观由组件决定」所缺的那一环：框架并不知道本组件的外观需要更新。
     * <p>请求走渲染组件这一条通道（容器查找；未装配时为 {@code null} ⇒ 静默不请求）。
     */
    @Override
    public void update(){
        ticks++;
        if(ticks < REQUEST_WINDOW_START_TICKS || ticks > REQUEST_WINDOW_END_TICKS) return;
        if(ticks % REQUEST_PERIOD_TICKS != 0) return;
        if(renderComponent != null){
            renderComponent.markDirty();
        }
    }

    /**
     * 施放（S1）：技能真的进冷却 —— 旧版没有这个覆写，声明 200 刻只在
     * {@code /debug cooldown restart} 生效（"声明与行为不一致"）。
     * <p>冷却中 / 不可用时不重复起冷却（保持幂等）。
     */
    @Override
    public void onCast(CastSignal signal){
        if(!canUse() || isCoolingDown()){
            return;
        }
        startCooldown();
        if(renderComponent != null){
            renderComponent.markDirty();
        }
    }

    /**
     * {@code false} = 外观不依赖活状态（自报值；★ 目前全仓无消费者，见类注释）。
     * <p>刷新节拍由 {@link #update()} 的显式请求驱动。
     */
    @Override
    public boolean dependsOnLiveState(){
        return false;
    }

    /**
     * 额外的 lore 行（基类把它们追加在描述之后）：本示例自己的计数。
     * <p>★ 不再重写 {@code buildItem()}：旧版用正则把父类画的 {@code " x.xs"} 从名字里删掉、
     * 再用纯文本重建名字 ⇒ 丢色 / 丢加粗，且违反 S7（冷却秒数应保留在名末）。
     */
    @Override
    protected List<Component> extraLoreLines(){
        return List.of(Component.text("示例：请求式刷新计数 #" + ticks));
    }

    /** 供探针/调试读取（不改任何玩家可见状态）。 */
    public int getTicks(){
        return ticks;
    }

    /** 技能描述符（纯声明）：冷却 200 刻 ⇒ 施放后可在冷却窗口里观察刷新节拍。 */
    public static final class Specification extends Skill.Specification<ExampleSelfRefreshingSkill> {

        public Specification(){
            super(Component.text("自刷新示例"),
                    List.of(Component.text("外观会自己变：组件只请求重绘，不写物品")),
                    200,
                    0,
                    Material.CLOCK);
        }

        @Override
        public ExampleSelfRefreshingSkill create(String id, ComponentServicesPort services){
            return new ExampleSelfRefreshingSkill(id, services, this);
        }
    }

    /**
     * 开始生效：把渲染组件一次查好缓存进字段（不在 {@code update()} 里按需查找）。
     * <p>取组件只能在本钩子里做，不得放 {@code awake()}；注册表装配期后冻结，因此与按需查找恒等。
     */
    @Override
    public void start(){
        renderComponent = svc().components().get(HotbarRenderComponent.class);
        buff = svc().components().get(BuffComponent.class);
    }

    /**
     * 闸门是否放行（基类不再取 buff，由本组件用自己的字段判）。
     * <p>未装配（{@code buff == null}）按放行处理 —— 与其它技能口径一致。
     */
    @Override
    protected boolean canUse(){
        return buff == null || buff.canCastSkill();
    }

    /**
     * 当前能量：本组件不参与能量维度（声明耗能 0），因此返回声明值；
     * 与既有读法逐字等价（能量组件内 clamp 到 {@code [0, max]}，判定 {@code current() < 0} 恒假）。
     */
    @Override
    protected int currentEnergy(){
        return getEnergyCost();
    }
}
