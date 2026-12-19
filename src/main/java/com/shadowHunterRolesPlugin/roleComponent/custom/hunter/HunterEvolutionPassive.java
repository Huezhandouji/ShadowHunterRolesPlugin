package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.ports.SelfPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EvolutionPassive;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.UUID;

/**
 * 猎手的进化被动，击杀敌人升一级，封顶 5 级，每级解锁一档增益。
 * <p>五档依次为永久生命恢复 II、永久抗性 I、所有技能冷却减少 1 秒、遗愤攻击回复 5 点 TE 值、
 * 遁形缩短为 6 秒并获得灵魂脉冲。各档数值与文案只在本类声明一次，供猎手其它组件读取。
 */
public class HunterEvolutionPassive extends EvolutionPassive {

    public static final String ID = "hunter_evolution_passive";

    // ===== 档位 =====

    private static final int MEMORY_OF_GOODNESS_TIER = 1;

    private static final int MEMORY_OF_FAMILY_TIER = 2;

    private static final int MEMORY_OF_TRAINING_TIER = 3;

    private static final int MEMORY_OF_HUNTING_TIER = 4;

    private static final int GRASP_THE_YEARLING_TIER = 5;

    /** 进化封顶，取最后一档的档位号。 */
    public static final int MAX_EVOLUTION_LEVEL = GRASP_THE_YEARLING_TIER;

    // ===== 各档数值 =====

    /** 生命恢复 II 的增幅值，增幅从 0 起算。 */
    private static final int REGENERATION_AMPLIFIER = 1;

    /** 抗性 I 的增幅值。 */
    private static final int RESISTANCE_AMPLIFIER = 0;

    /** 3 级起所有技能冷却减少的刻数。 */
    public static final int SKILL_COOLDOWN_RELIEF_TICKS = 20;

    /** 4 级起遗愤每次攻击回复的 TE 值。 */
    private static final int GRUDGE_SANTE_RESTORE = 5;

    /** 5 级起遁形缩短后的持续时间。 */
    public static final int STEALTH_SHORT_DURATION_TICKS = 120;

    /** 1 和 2 档永久效果的时长，1 小时。永久只指角色存续期内有效，所以不用 {@code Integer.MAX_VALUE}。 */
    private static final int PERMANENT_EFFECT_TICKS = 20 * 60 * 60;

    // ===== 档位文案 =====

    /** 一档进化，档位号加上该档文案。 */
    private record Tier(int level, String text) {
    }

    /** 五档文案，描述符与升级消息都从这里读。 */
    private static final List<Tier> TIERS = List.of(
            new Tier(MEMORY_OF_GOODNESS_TIER, "你想起了美好,获得永久生命恢复2"),
            new Tier(MEMORY_OF_FAMILY_TIER, "你想起了家庭,获得永久抗性1"),
            new Tier(MEMORY_OF_TRAINING_TIER, "你想起了训练的日子,所有技能CD减少1"),
            new Tier(MEMORY_OF_HUNTING_TIER, "你想起了游猎,[遗愤]攻击回复5点TE值"),
            new Tier(GRASP_THE_YEARLING_TIER,
                    "你要抓住那些憧憬,[遁形]持续时间缩短为6秒,"
                            + "但在范围[5格]内的所有敌人每0.5秒受到3点的灵魂伤害与10点特殊值伤害,"
                            + "若成功造成伤害,会为[猎手]回复4点生命,其它不变")
    );

    /** 该档文案，前缀是档位号和一个短横线，档位超出范围时返回 {@code null}。 */
    public static String tierTextOf(int level) {
        for (Tier tier : TIERS) {
            if (tier.level() == level) {
                return tier.level() + "-" + tier.text();
            }
        }
        return null;
    }

    // ===== 升级消息 =====

    /** 消息前缀，右括号后带两个空格。 */
    private static final String EVOLUTION_TAG = "[进化]  ";

    private static final TextColor EVOLUTION_TAG_COLOR = NamedTextColor.LIGHT_PURPLE;

    private static final TextColor EVOLUTION_BODY_COLOR = NamedTextColor.WHITE;

    /** 该档的纯文本消息，档位超出范围时返回 {@code null}。 */
    public static String evolutionMessageOf(int level) {
        String tierText = tierTextOf(level);
        return tierText == null ? null : EVOLUTION_TAG + tierText;
    }

    /** 该档发给玩家的消息，前缀加粗淡紫，正文白色并显式关掉继承来的粗体。档位超出范围时返回 {@code null}。 */
    public static Component evolutionMessage(int level) {
        String tierText = tierTextOf(level);
        if (tierText == null) {
            return null;
        }
        return Component.text(EVOLUTION_TAG, EVOLUTION_TAG_COLOR)
                .decoration(TextDecoration.BOLD, true)
                .append(Component.text(tierText, EVOLUTION_BODY_COLOR)
                        .decoration(TextDecoration.BOLD, false));
    }

    // ===== 实例状态 =====

    private VitalsComponent vitals;
    private BuffComponent buff;

    /** 本组件挂在自己身上的升级登记，基类 {@code stop()} 会清空整份名单，不用单独撤。 */
    private EvolutionLevelUpListener levelUpEntry;

    /** 上一次算过层的敌人，与上一次的刻一起用于击杀去重。 */
    private UUID lastKilledVictim;

    /** 上一次算过层的刻，{@code Integer.MIN_VALUE} 表示还没算过。 */
    private int lastKilledAtTick = Integer.MIN_VALUE;

    /**
     * 这条击杀通知是否是同一刻同一敌人的重复投递。同一刻不同敌人死亡各算一次，
     * 复活后再被杀也算新击杀，所以敌人和刻都要比较。
     */
    static boolean isDuplicateKill(UUID lastVictim, int lastTick, UUID victim, int tick) {
        return victim != null && victim.equals(lastVictim) && tick == lastTick;
    }

    public HunterEvolutionPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，显示名「进化指数」，描述五行是五档文案。 */
    public static final class Specification extends EvolutionPassive.Specification<HunterEvolutionPassive> {

        public Specification() {
            super(Component.text("进化指数"), List.of(
                    Component.text(tierTextOf(MEMORY_OF_GOODNESS_TIER)),
                    Component.text(tierTextOf(MEMORY_OF_FAMILY_TIER)),
                    Component.text(tierTextOf(MEMORY_OF_TRAINING_TIER)),
                    Component.text(tierTextOf(MEMORY_OF_HUNTING_TIER)),
                    Component.text(tierTextOf(GRASP_THE_YEARLING_TIER))
            ));
        }

        @Override
        public HunterEvolutionPassive create(String id, ComponentServicesPort services) {
            return new HunterEvolutionPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    /** 取依赖，订阅自己的升级，并补上已经达到的永久效果。 */
    @Override
    protected void onStart() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        levelUpEntry = addEvolutionLevelUpListener(this, this::onEvolutionLevelUp);
        reapplyPermanentEffects();
    }

    /** 清本类字段，等级不清零。 */
    @Override
    public void stop() {
        super.stop();
        vitals = null;
        buff = null;
        levelUpEntry = null;
    }

    /**
     * 击杀后升一级，已到 {@link #MAX_EVOLUTION_LEVEL} 时不再上调基类。
     * 去重必须排在封顶之前，否则满级时的重复投递不会记下去重键，之后仍可能被当成新击杀。
     */
    @Override
    protected void onPlayerKilled(VitalsComponent.PlayerKilledEvent event) {
        if (event == null) {
            return;
        }
        UUID victimId = event.getVictim() == null ? null : event.getVictim().getUniqueId();
        int tick = Bukkit.getCurrentTick();
        if (isDuplicateKill(lastKilledVictim, lastKilledAtTick, victimId, tick)) {
            return;     // 同一刻同一敌人的重复投递，不算击杀
        }
        lastKilledVictim = victimId;
        lastKilledAtTick = tick;

        if (getCurrentEvolutionLevel() >= MAX_EVOLUTION_LEVEL) {
            return;
        }
        super.onPlayerKilled(event);
    }

    // ===== 升级处理 =====

    /** 升级后发本档消息，并补上该档的永久效果。 */
    private void onEvolutionLevelUp(LevelUp levelUp) {
        announce(levelUp.current());
        reapplyPermanentEffects();
    }

    /** 发一条档位消息，拿不到玩家或该档没有文案时跳过。 */
    private void announce(int level) {
        Player player = selfPlayer();
        Component message = evolutionMessage(level);
        if (player == null || message == null) {
            return;
        }
        player.sendMessage(message);
    }

    // ===== 永久效果 =====

    /**
     * 重新施加当前档位应有的永久药水效果，可重复调用。遁形期间会用自己的短时长抗性 V
     * 覆盖掉这里的抗性 I，所以遁形结束时也调它把抗性 I 补回来。
     */
    public void reapplyPermanentEffects() {
        if (buff == null) {
            return;
        }
        if (hasReached(MEMORY_OF_GOODNESS_TIER)) {
            buff.applyPotionEffect(PotionEffectType.REGENERATION, PERMANENT_EFFECT_TICKS, REGENERATION_AMPLIFIER);
        }
        if (hasReached(MEMORY_OF_FAMILY_TIER)) {
            buff.applyPotionEffect(PotionEffectType.RESISTANCE, PERMANENT_EFFECT_TICKS, RESISTANCE_AMPLIFIER);
        }
    }

    /** 本实例的玩家，离线或服务集未绑定时返回 {@code null}。 */
    private Player selfPlayer() {
        SelfPort self = svc().self();
        return self == null ? null : self.player();
    }

    // ===== 效果读口 =====

    private boolean hasReached(int tier) {
        return getCurrentEvolutionLevel() >= tier;
    }

    /** 3 级起每次施放技能应减少的冷却刻数，未达到时为 0。 */
    public int skillCooldownReliefTicks() {
        return hasReached(MEMORY_OF_TRAINING_TIER) ? SKILL_COOLDOWN_RELIEF_TICKS : 0;
    }

    /**
     * 把声明的冷却换算成本次实际应起的冷却，未到 3 级时原样返回。
     * 下限取 1 刻而不是 0，因为 {@code startCooldown} 收到 0 或负数等于直接清冷却。
     */
    public int adjustedSkillCooldownTicks(int baseTicks) {
        if (baseTicks <= 0) {
            return baseTicks;
        }
        int relief = skillCooldownReliefTicks();
        return relief <= 0 ? baseTicks : Math.max(1, baseTicks - relief);
    }

    /** 4 级起遗愤每次攻击回复的 TE 值，未达到时为 0。 */
    public int grudgeSanTERestore() {
        return hasReached(MEMORY_OF_HUNTING_TIER) ? GRUDGE_SANTE_RESTORE : 0;
    }

    /** 5 级起遁形缩短后的持续时间，未达到时返回声明的 {@code baseTicks}。 */
    public int stealthDurationTicks(int baseTicks) {
        return hasReached(GRASP_THE_YEARLING_TIER) ? STEALTH_SHORT_DURATION_TICKS : baseTicks;
    }

    /** 5 级起遁形期间是否开启灵魂脉冲。 */
    public boolean stealthSoulPulse() {
        return hasReached(GRASP_THE_YEARLING_TIER);
    }
}
