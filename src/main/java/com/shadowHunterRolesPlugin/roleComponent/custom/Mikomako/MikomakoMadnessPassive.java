package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BossbarRoleAttributesDisplayComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoBloodySlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoCircleSlashSkill;
import com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako.skill.MikomakoUnconcernSkill;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * 被动「须狂命」，SanTE 越低解锁的档位增益越多。
 * <p>SanTE 降至 1 以下时先引导 0.5 秒，随后进入 15 秒狂命爆发形态并自绘 BossBar，结束后进入 5 秒眩晕惩罚并回满 SanTE。
 */
public class MikomakoMadnessPassive extends PassiveSkill {

    public static final String ID = "mikomako_madness_passive";

    public static final int WINDUP_TICKS = 10;

    public static final int WINDUP_SLOW_AMPLIFIER = 4;

    private static final NamespacedKey NO_JUMP_KEY = KeyFactory.Registry.of("mikomako_no_jump");

    public static final int SECOND_TICKS = 20;

    public static final int CD_REFUND_PER_SECOND = 10;

    public static final int BURST_TICKS = 300;

    public static final int PENALTY_TICKS = 100;

    public static final int BURST_SPEED_AMPLIFIER = 1;

    public static final double BURST_RADIUS = 12d;

    public static final double BURST_TRUE_DAMAGE = 5d;

    public static final int BURST_DARKNESS_TICKS = 20;

    public static final double BURST_HEAL_PER_ENEMY = 10d;

    public static final int BURST_ENERGY_PER_ENEMY = 20;

    private SanTEComponent sante;
    private VitalsComponent vitals;
    private BuffComponent buff;
    private EnergyComponent energy;
    private FactionComponent faction;
    private MikomakoChargeComponent charge;
    private MikomakoFloatingTextComponent voice;
    private MikomakoUnconcernSkill unconcern;
    private MikomakoBloodySlashSkill bloodySlash;
    private MikomakoCircleSlashSkill circleSlash;

    private int secondTimer;
    private int burstTicks;
    private boolean inBurst;
    private boolean inWindup;
    private int windupTicks;
    private int windupPhase;
    private int penaltyTicks;
    private final List<TextUtil.Instance> windupTexts = new ArrayList<>();

    private BossBar sanBar;
    private BossBar builtinBar;
    private int barTimer;

    public MikomakoMadnessPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<MikomakoMadnessPassive> {

        public Specification() {
            super(Component.text("须狂命"),
                    List.of(
                            Component.text("SanTE 越低，增益越多（十档）"),
                            Component.text("≥90：技能 CD 每秒 -0.5 秒"),
                            Component.text("≤90 速度 I / ≤80 普攻加伤 / ≤70 回能"),
                            Component.text("≤60 抗性 I / ≤50 流血换治疗加成"),
                            Component.text("≤40 圆弧斩 +1 格 / ≤30 暴击 / ≤20 双充能"),
                            Component.text("≤10 技能附控制余波 / 0：狂命爆发 15 秒")
                    ));
            requires(SanTEComponent.class).requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(EnergyComponent.class).requires(FactionComponent.class)
                    .requires(BossbarRoleAttributesDisplayComponent.class)
                    .requires(MikomakoChargeComponent.class)
                    .requires(MikomakoUnconcernSkill.class)
                    .requires(MikomakoBloodySlashSkill.class)
                    .requires(MikomakoCircleSlashSkill.class);
            requiresOptional(MikomakoFloatingTextComponent.class);
        }

        @Override
        public MikomakoMadnessPassive create(String id, ComponentServicesPort services) {
            return new MikomakoMadnessPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        sante = getComponent(SanTEComponent.class);
        vitals = getComponent(VitalsComponent.class);
        buff = getComponent(BuffComponent.class);
        energy = getComponent(EnergyComponent.class);
        faction = getComponent(FactionComponent.class);
        charge = getComponent(MikomakoChargeComponent.class);
        voice = getComponent(MikomakoFloatingTextComponent.class);
        unconcern = getComponent(MikomakoUnconcernSkill.class);
        bloodySlash = getComponent(MikomakoBloodySlashSkill.class);
        circleSlash = getComponent(MikomakoCircleSlashSkill.class);

        installSanBar(svc().self().player());
    }

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null || !player.isOnline() || player.isDead()) {
            return;
        }

        tickSanBar(player);

        if (inWindup) {
            tickWindup(player);
            return;
        }

        if (inBurst) {
            tickBurst(player);
            return;
        }

        if (penaltyTicks > 0) {
            tickPenalty();
            return;
        }

        int san = sante.current();

        if (san <= 1) {
            startWindup(player);
            return;
        }

        if (++secondTimer < SECOND_TICKS) {
            return;
        }
        secondTimer = 0;
        tickSecond(player, san);
    }

    private void tickSecond(Player player, int san) {
        if (MikomakoMadness.energyRegen(san)) {
            energy.increase(1);
        }
        if (MikomakoMadness.bloodDrain(san)) {
            double health = player.getHealth();
            if (health > 0d) {
                player.setHealth(Math.max(0d, health - 1d));
            }
        }
        if (MikomakoMadness.cdBoost(san)) {
            refundCooldowns();
        }
        if (MikomakoMadness.speed(san)) {
            buff.applyPotionEffect(PotionEffectType.SPEED, SECOND_TICKS * 2, 0, true, false);
        }
        if (MikomakoMadness.resistance(san)) {
            buff.applyPotionEffect(PotionEffectType.RESISTANCE, SECOND_TICKS * 2, 0, true, false);
        }
    }

    private void refundCooldowns() {
        refund(unconcern);
        refund(bloodySlash);
        refund(circleSlash);
    }

    private void refund(com.shadowHunterRolesPlugin.roleComponent.ActiveComponent skill) {
        if (skill == null) {
            return;
        }
        int remaining = skill.remainingCooldownTicks();
        if (remaining > 0) {
            skill.startCooldown(Math.max(0, remaining - CD_REFUND_PER_SECOND));
        }
    }

    // ===== BossBar 显示 =====

    /** 隐藏内建属性 BossBar 并切换为本角色自绘的 SanTE 条。 */
    private void installSanBar(Player player) {
        if (player == null) {
            return;
        }
        builtinBar = resolveBuiltinBar();
        if (builtinBar == null) {
            return;
        }
        sanBar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        player.hideBossBar(builtinBar);
        player.showBossBar(sanBar);
    }

    private BossBar resolveBuiltinBar() {
        try {
            Object component = getComponent(BossbarRoleAttributesDisplayComponent.class);
            if (component == null) {
                return null;
            }
            Field field = BossbarRoleAttributesDisplayComponent.class.getDeclaredField("bossbar");
            field.setAccessible(true);
            Object value = field.get(component);
            return value instanceof BossBar bar ? bar : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void tickSanBar(Player player) {
        if (sanBar == null) {
            return;
        }
        if (++barTimer < 5) {
            return;
        }
        barTimer = 0;

        if (builtinBar != null) {
            player.hideBossBar(builtinBar);
        }

        if (inBurst || inWindup) {
            String suffix = inWindup
                    ? " ｜ 引导"
                    : " ｜ 狂命 " + Math.max(0, (BURST_TICKS - burstTicks) / SECOND_TICKS) + "s";
            sanBar.name(Component.text("SAN -999/" + sante.max(), NamedTextColor.RED)
                    .decorate(TextDecoration.BOLD)
                    .append(Component.text(suffix, NamedTextColor.GOLD).decorate(TextDecoration.BOLD)));
            return;
        }

        sanBar.name(Component.text("SAN " + sante.current() + "/" + sante.max(), NamedTextColor.YELLOW)
                .decorate(TextDecoration.BOLD)
                .append(Component.text(" || ", NamedTextColor.WHITE).decorate(TextDecoration.BOLD))
                .append(Component.text("ENERGY " + energy.current() + "/" + energy.max(),
                        NamedTextColor.GREEN).decorate(TextDecoration.BOLD)));
    }

    public boolean isBursting() {
        return inBurst || inWindup;
    }

    public int burstRemainingTicks() {
        return inBurst ? Math.max(0, BURST_TICKS - burstTicks) : 0;
    }

    @Override
    public void stop() {
        Player player = svc().self().player();
        if (player != null) {
            clearNoJump(player);
            if (sanBar != null) {
                player.hideBossBar(sanBar);
            }
        }
        retireWindupTexts();
        inWindup = false;
        sanBar = null;
        builtinBar = null;
    }

    // ===== 狂命引导与爆发 =====

    /** 开始 0.5 秒狂命引导，期间施加缓慢 V、禁跳与范围提示。 */
    private void startWindup(Player player) {
        inWindup = true;
        windupTicks = 0;
        windupPhase = 0;
        sante.set(1);
        buff.clearDebuff();
        buff.applyPotionEffect(PotionEffectType.SLOWNESS, WINDUP_TICKS + 6, WINDUP_SLOW_AMPLIFIER, true, false);
        applyNoJump(player);
        spawnWindupTexts(player);
        MikomakoVfx.burstRange(player.getLocation(), BURST_RADIUS, 0);
        MikomakoSound.burstCharge(player);
    }

    private void tickWindup(Player player) {
        windupTicks++;
        sante.set(1);
        if (windupTicks % 2 == 0) {
            MikomakoVfx.burstRange(player.getLocation(), BURST_RADIUS, ++windupPhase);
        }
        advanceWindupTexts();
        if (windupTicks >= WINDUP_TICKS) {
            inWindup = false;
            clearNoJump(player);
            retireWindupTexts();
            startBurst(player);
        }
    }

    private void spawnWindupTexts(Player player) {
        retireWindupTexts();
        String[] words = {"疯", "狂", "命", "妄", "斩", "梦", "痛", "笑"};
        float yaw = player.getLocation().getYaw();
        TextUtil.Look look = new TextUtil.Look(0xFFFFC83C, false, true, 0xFFFF2A2A, false, true);
        for (int i = 0; i < words.length; i++) {
            double angle = Math.toRadians(i * 45d);
            Location at = player.getLocation().clone().add(Math.cos(angle) * 1.25d,
                    0.55d + (i % 3) * 0.5d, Math.sin(angle) * 1.25d);
            TextUtil.Instance instance = TextUtil.spawn(at, yaw + 180f - i * 45f, words[i],
                    TextUtil.STYLE_EMPHASIS, 120, 14, 1.15f, look);
            if (instance != null) {
                windupTexts.add(instance);
            }
        }
    }

    private void advanceWindupTexts() {
        Iterator<TextUtil.Instance> iterator = windupTexts.iterator();
        while (iterator.hasNext()) {
            TextUtil.Instance instance = iterator.next();
            if (!TextUtil.advance(instance)) {
                TextUtil.retire(instance);
                iterator.remove();
            }
        }
    }

    private void retireWindupTexts() {
        for (TextUtil.Instance instance : windupTexts) {
            TextUtil.retire(instance);
        }
        windupTexts.clear();
    }

    private void applyNoJump(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (attribute == null) {
            return;
        }
        attribute.removeModifier(NO_JUMP_KEY);
        attribute.addModifier(new AttributeModifier(NO_JUMP_KEY, -0.42d,
                AttributeModifier.Operation.ADD_NUMBER));
    }

    private void clearNoJump(Player player) {
        if (player == null) {
            return;
        }
        AttributeInstance attribute = player.getAttribute(Attribute.JUMP_STRENGTH);
        if (attribute != null) {
            attribute.removeModifier(NO_JUMP_KEY);
        }
    }

    // ===== 狂命形态 =====

    private void startBurst(Player player) {
        inBurst = true;
        penaltyTicks = 0;
        burstTicks = 0;
        secondTimer = 0;

        buff.clearDebuff();
        sante.set(1);
        if (charge != null) {
            charge.clear();
        }

        MikomakoVfx.diamondBurst(player.getLocation(), BURST_RADIUS);
        MikomakoSound.burst(player);
        if (voice != null) {
            voice.sayMoment(player, MikomakoFloatingTextComponent.MOMENT_BURST);
        }
        if (sanBar == null) {
            player.showTitle(net.kyori.adventure.title.Title.title(
                    Component.empty(),
                    Component.text("SAN -999 / " + sante.max(), NamedTextColor.RED)
                            .decorate(TextDecoration.BOLD),
                    net.kyori.adventure.title.Title.Times.times(java.time.Duration.ZERO,
                            java.time.Duration.ofMillis(1500), java.time.Duration.ofMillis(300))));
        }

        for (Player victim : player.getLocation().getNearbyPlayers(BURST_RADIUS)) {
            if (victim == null || victim.equals(player) || !faction.isHostileTo(victim.getUniqueId())) {
                continue;
            }
            buff.applyPotionEffectTo(victim, PotionEffectType.DARKNESS, BURST_DARKNESS_TICKS, 0, true, false);
            vitals.trueDamage(victim, player, BURST_TRUE_DAMAGE);
            vitals.heal(player, BURST_HEAL_PER_ENEMY);
            energy.increase(BURST_ENERGY_PER_ENEMY);
        }
    }

    private void tickBurst(Player player) {
        burstTicks++;
        sante.set(1);
        buff.clearDebuff();

        if (burstTicks % 5 == 0) {
            MikomakoVfx.burstAura(player);
        }
        if (burstTicks % SECOND_TICKS == 1) {
            buff.applyPotionEffect(PotionEffectType.SPEED, SECOND_TICKS * 2, BURST_SPEED_AMPLIFIER, true, false);
        }
        if (burstTicks % SECOND_TICKS == 0) {
            MikomakoSound.soulWail(player);
        }
        if (burstTicks >= BURST_TICKS) {
            inBurst = false;
            sante.set(0);
            buff.add(BuffType.STUN, PENALTY_TICKS);
            penaltyTicks = PENALTY_TICKS;
        }
    }

    private void tickPenalty() {
        penaltyTicks--;
        sante.set(0);
        if (penaltyTicks <= 0) {
            penaltyTicks = 0;
            sante.set(sante.max());
        }
    }
}
