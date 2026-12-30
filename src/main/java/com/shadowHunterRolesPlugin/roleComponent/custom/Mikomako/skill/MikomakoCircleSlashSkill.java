package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower.Kind;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoChargeComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoMadness;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoSanDrainComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.MikomakoVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 三技能：**圆弧斩**（模型：烈焰膏）。
 *
 * <h2>需求</h2>
 * <ul>
 *   <li>引导 <b>0.8 秒</b>：自身<b>缓慢 IV + 抗性 III</b>；</li>
 *   <li>引导完毕：弓箭命中声 ⇒ 对周围 <b>8 格</b>（SanTE ≤ 40 时 <b>9 格</b>）敌人
 *       <b>14 物理 + 4~6 特殊值</b>，每命中一名敌人回复 <b>4 生命</b>；</li>
 *   <li>尝试消耗充能（最多 1 层）：范围内敌人各追加 <b>3 真实伤害</b>，每名敌人额外回复 <b>4 生命</b>
 *       （SanTE ≤ 50 时再 +2）；</li>
 *   <li>CD 6 秒、耗能 10；</li>
 *   <li>表现：起手金红边缘 → 从左手边甩出红金冲击波快速转满一圈 → 命中者身上翻滚菱形。</li>
 * </ul>
 *
 * <h2>★★ 口径申报：引导期间的减速/抗性用 Buff 组件记账</h2>
 * 走 {@code buff.applyPotionEffect} 而不是 {@code player.addPotionEffect}：角色被清 / 换角色时
 * 由 Buff 组件统一回收，不会把"缓慢 IV"留在玩家身上。
 */
public class MikomakoCircleSlashSkill extends Skill {

    /** 本组件的登记 id。 */
    public static final String ID = "mikomako_skill_circle_slash";

    /** 引导时长（刻）—— 需求 0.8 秒。 */
    public static final int CHANNEL_TICKS = 16;

    /** 引导期间缓慢等级 IV ⇒ amplifier 3。 */
    public static final int CHANNEL_SLOW_AMPLIFIER = 3;

    /** 引导期间抗性等级 III ⇒ amplifier 2。 */
    public static final int CHANNEL_RESIST_AMPLIFIER = 2;

    /** 基础范围（需求 8 格）。 */
    public static final double RADIUS = 8d;

    /** 40 档额外范围（需求 +1 格）。 */
    public static final double RADIUS_BONUS = 1d;

    /** 物理倍率：旧伤害 14 ⇒ 14/10。 */
    private static final double PHYSICAL_RATIO = 1.4d;

    /** 特殊值区间（需求：4~6）；倍率 0.8~1.2，按 0.2 步长对应旧整数 roll。 */
    public static final int SANTE_MIN = 4;
    public static final int SANTE_MAX = 6;
    private static final double SPECIAL_RATIO_MIN = 0.8d;
    private static final double SPECIAL_RATIO_MAX = 1.2d;

    /** 每名敌人回复（需求 4）。 */
    public static final double HEAL_PER_ENEMY = 4d;

    /** 消耗一层充能：每名敌人追加真实伤害倍率：旧伤害 3 ⇒ 3/10（BASE_ONLY）。 */
    private static final double CHARGE_TRUE_RATIO = 0.3d;

    /** 消耗一层充能：每名敌人额外回复（需求 4）。 */
    public static final double CHARGE_HEAL_PER_ENEMY = 4d;

    /** 冲击波动画刻数（一圈）。 */
    public static final int SWEEP_TICKS = 10;

    /** 10 档控制余波半径。 */
    public static final double ECHO_RADIUS = 6d;

    private EnergyComponent energy;
    private BuffComponent buff;
    private VitalsComponent vitals;
    private SanTEComponent sante;
    private FactionComponent faction;
    private TaskComponent timers;
    private MikomakoChargeComponent charge;
    private MikomakoSanDrainComponent sanDrain;
    private MikomakoFloatingTextComponent voice;

    private ScheduledHandle channelVfxTask;
    private ScheduledHandle detonateTask;

    /**
     * **引导段标记**（2026-11-14）：施放置真、{@link #detonate} / {@link #cancelChannel} 置假。
     * <p>★ 不能用"两个句柄非空"推导 —— {@code detonateTask} 在 {@link #onCast} 里被<b>立即排定</b>，
     * 整个引导期都非空，那样写出来的判据永远是 false。
     */
    private boolean channelPhase;
    private ScheduledHandle sweepTask;

    public MikomakoCircleSlashSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符：CD 120 刻 / 耗能 10。 */
    public static final class Specification extends Skill.Specification<MikomakoCircleSlashSkill> {

        public Specification() {
            super(
                    Component.text("圆弧斩"),
                    List.of(
                            Component.text("引导 0.8 秒（缓慢 IV + 抗性 III）"),
                            Component.text("周围 8 格：")
                                    .append(AttackPower.damageText("14 物理", Kind.PHYSICAL, PHYSICAL_RATIO))
                                    .append(Component.text(" + "))
                                    .append(AttackPower.damageText("4~6 特殊值", Kind.SPECIAL,
                                            SPECIAL_RATIO_MIN, SPECIAL_RATIO_MAX)),
                            Component.text("每命中一名敌人回复 4 生命"),
                            Component.text("消耗 1 层充能：每敌 +")
                                    .append(AttackPower.baseOnlyDamageText("3 真伤", Kind.TRUE, CHARGE_TRUE_RATIO))
                                    .append(Component.text("、+4 回复"))
                    ),
                    120,
                    10,
                    Material.MAGMA_CREAM
            );
            requires(EnergyComponent.class).requires(BuffComponent.class).requires(VitalsComponent.class)
                    .requires(SanTEComponent.class).requires(FactionComponent.class)
                    .requires(TaskComponent.class).requires(MikomakoChargeComponent.class)
                    .requires(MikomakoSanDrainComponent.class);
            requiresOptional(MikomakoFloatingTextComponent.class);
        }

        @Override
        public MikomakoCircleSlashSkill create(String id, ComponentServicesPort services) {
            return new MikomakoCircleSlashSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        energy = getComponent(EnergyComponent.class);
        buff = getComponent(BuffComponent.class);
        vitals = getComponent(VitalsComponent.class);
        sante = getComponent(SanTEComponent.class);
        faction = getComponent(FactionComponent.class);
        timers = getComponent(TaskComponent.class);
        charge = getComponent(MikomakoChargeComponent.class);
        sanDrain = getComponent(MikomakoSanDrainComponent.class);
        voice = getComponent(MikomakoFloatingTextComponent.class);
    }

    @Override
    public void onCast(CastSignal signal) {
        final Player caster = svc().self().player();
        if (caster == null || !buff.canCastSkill()) {
            return;
        }
        if (!energy.tryConsume(getEnergyCost())) {
            return;
        }

        startCooldown();

        buff.applyPotionEffect(PotionEffectType.SLOWNESS, CHANNEL_TICKS + 6, CHANNEL_SLOW_AMPLIFIER, true, false);
        buff.applyPotionEffect(PotionEffectType.RESISTANCE, CHANNEL_TICKS + 6, CHANNEL_RESIST_AMPLIFIER, true, false);
        MikomakoSound.channelStart(caster);
        if (voice != null) {
            voice.sayMoment(caster, MikomakoFloatingTextComponent.MOMENT_SKILL_CIRCLE);
        }

        // 引导开始：真实半径的范围红环 + 第一个字
        final double radius = RADIUS
                + (MikomakoMadness.circleReachBonus(sante.current()) ? RADIUS_BONUS : 0d);
        MikomakoVfx.channelRange(caster.getLocation(), radius, 0);
        showChannelText(caster, "圆");

        final int[] phase = {0};
        channelPhase = true;
        channelVfxTask = timers.addScheduleRepeating(this, 1L, 2L, () -> {
            Player player = svc().self().player();
            if (player == null || !player.isOnline() || player.isDead()) {
                cancelChannel(player);
                return;
            }
            phase[0]++;
            MikomakoVfx.channelRange(player.getLocation(), radius, phase[0]);
            switch (phase[0]) {
                case 2 -> {
                    showChannelText(player, "圆弧");
                    MikomakoSound.channelTick(player, 1);
                }
                case 4 -> {
                    showChannelText(player, "圆弧~");
                    MikomakoSound.channelTick(player, 2);
                }
                case 6 -> MikomakoSound.channelTick(player, 3);
                default -> {
                }
            }
        });

        detonateTask = timers.addScheduleLater(this, CHANNEL_TICKS, () -> detonate(caster, radius));
    }

    private void detonate(Player caster, double radius) {
        channelPhase = false;                  // 引导结束 ⇒ 主武器立刻恢复
        if (channelVfxTask != null) {
            channelVfxTask.cancel();
            channelVfxTask = null;
        }
        //本任务已经跑到（或即将跑完）⇒ 清掉句柄，避免"引导中"判据被陈旧任务永久占住
        detonateTask = null;
        if (caster == null || !caster.isOnline() || caster.isDead()) {
            return;
        }

        int san = sante.current();
        Location center = caster.getLocation();
        Vector forward = center.getDirection().setY(0d);
        if (forward.lengthSquared() < 1e-6) {
            forward = new Vector(0, 0, 1);
        }
        forward.normalize();
        List<Player> victims = new ArrayList<>();

        for (Player victim : center.getNearbyPlayers(radius)) {
            if (victim == null || victim.equals(caster) || !faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            victims.add(victim);
            vitals.physicalDamage(victim, caster, AttackPower.physical(caster, PHYSICAL_RATIO));
            int specialRoll = ThreadLocalRandom.current().nextInt(SANTE_MAX - SANTE_MIN + 1);
            sante.decreaseSanTE(victim.getUniqueId(),
                    AttackPower.special(caster, SPECIAL_RATIO_MIN + specialRoll * 0.2d));
            MikomakoVfx.slashHit(victim, victims.size());
        }

        if (!victims.isEmpty() && sanDrain != null) {
            sanDrain.onHit();
        }

        double heal = HEAL_PER_ENEMY * victims.size() + MikomakoMadness.healBonus(san) * victims.size();
        // 需求：充能层数**只在命中敌人时**才尝试消耗（空砍不扣层）
        int used = victims.isEmpty() ? 0 : charge.consume(1);
        if (used > 0) {
            for (Player victim : victims) {
                vitals.trueDamage(victim, caster, AttackPower.baseOnlyTrue(CHARGE_TRUE_RATIO * used));
            }
            heal += CHARGE_HEAL_PER_ENEMY * victims.size();
            MikomakoVfx.chargeBurst(caster);
        }
        if (heal > 0d) {
            vitals.heal(caster, heal);
        }

        if (MikomakoMadness.controlEcho(san)) {
            applyControlEcho(caster);
        }

        MikomakoSound.channelRelease(caster);
        showSlashTitle(caster);
        MikomakoVfx.impact(center, used > 0);
        playSweep(center, radius, victims, used > 0, forward);
    }

    /** 引导文案：金色、逐字浮现（"圆" → "圆弧" → "圆弧~"），走 subtitle 不挡准星。 */
    private void showChannelText(Player player, String text) {
        player.showTitle(Title.title(
                Component.empty(),
                Component.text(text, NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(120))));
    }

    /** 出刀：屏幕正中一个金色的「斩！」。 */
    private void showSlashTitle(Player player) {
        player.showTitle(Title.title(
                Component.text("斩！", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.empty(),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(450), Duration.ofMillis(150))));
    }

    /** 冲击波：从**左手边**（90°）起、角度递减向右手推进，每刻 36°，十刻转满一圈。 */
    private void playSweep(Location center, double radius, List<Player> victims, boolean charged,
                           Vector forward) {
        final int[] step = {0};
        sweepTask = timers.addScheduleRepeating(this, 1L, 1L, () -> {
            step[0]++;
            double angle = 90d - step[0] * (360d / SWEEP_TICKS);
            MikomakoVfx.shockwaveWave(center, forward, radius, angle, step[0]);
            for (Player victim : victims) {
                if (victim != null && victim.isOnline() && !victim.isDead()) {
                    MikomakoVfx.rollingDiamond(victim, step[0]);
                }
            }
            if (step[0] >= SWEEP_TICKS) {
                if (sweepTask != null) {
                    sweepTask.cancel();
                    sweepTask = null;
                }
                if (charged) {
                    MikomakoVfx.chargedRing(center, radius);
                }
            }
        });
    }

    private void applyControlEcho(Player caster) {
        for (Player target : caster.getLocation().getNearbyPlayers(ECHO_RADIUS)) {
            if (target == null || target.equals(caster) || !faction.isHostileTo(target.getUniqueId())) {
                continue;
            }
            buff.applyPotionEffectTo(target, PotionEffectType.SLOWNESS, 20, 0, true, false);
        }
        buff.applyPotionEffect(PotionEffectType.ABSORPTION, 100, 0, true, false);
        MikomakoVfx.controlEcho(caster.getLocation());
    }

    private void cancelChannel(Player player) {
        channelPhase = false;
        if (channelVfxTask != null) {
            channelVfxTask.cancel();
            channelVfxTask = null;
        }
        if (detonateTask != null) {
            detonateTask.cancel();
            detonateTask = null;
        }
    }

    @Override
    public void stop() {
        cancelChannel(null);
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
    }

    /**
     * 就绪态名字：有充能层数 ⇒ 金色加粗并在名末加 {@code !}（技能标准：充能可消耗的角色标记）。
     * <p>只改名字样式，不画 LACK —— 缺充能不是"资源不足"，技能本身照常可放。
     */
    @Override
    protected Component readyName(Component rawName) {
        if (charge != null && charge.stacks() > 0) {
            return rawName.color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD)
                    .append(Component.text("!", NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
        }
        return super.readyName(rawName);
    }

    /** S10：引导/结算期间真的不能放（`channelVfxTask` / `detonateTask` 非空 = 本次施法尚未收尾）。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill()
                && channelVfxTask == null && detonateTask == null;
    }

    /**
     * **引导段**（0.8 秒蓄势，立方体尚未结算）：主武器读它来禁普攻 / 右键投掷。
     * <p>只含引导，不含结算收尾（{@link #detonate} 一开始就把标记清掉，主武器立刻恢复）。
     */
    public boolean isChannelPhase() {
        return channelPhase;
    }

    /** 引导 + 结算收尾整段显示「引导中」（本技能 S1 起 CD，冷却中仍按 CD 画秒数）。 */
    @Override
    public boolean isChannelling() {
        return buff != null && buff.canCastSkill()
                && (channelVfxTask != null || detonateTask != null);
    }

    @Override
    protected int currentEnergy() {
        return energy == null ? 0 : energy.current();
    }
}
