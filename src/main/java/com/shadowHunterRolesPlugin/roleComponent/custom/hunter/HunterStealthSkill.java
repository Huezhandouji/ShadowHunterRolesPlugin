package com.shadowHunterRolesPlugin.roleComponent.custom.hunter;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.CastSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.List;
import java.util.Random;

/**
 * 猎手的大招「遁形」，激活后获得速度 VI、隐身和抗性 V，期间免疫缓慢，使用技能或攻击会中断。
 * 基础持续 15 秒，冷却 20 秒且在技能结束后才起算，激活期间再次施放被忽略。
 * 5 级进化起持续缩短为 6 秒，并获得每 0.5 秒一次的灵魂脉冲。
 */
public class HunterStealthSkill extends Skill {

    public static final String ID = "hunter_skill_stealth";

    /** 冷却 20 秒，技能结束后才起算。 */
    private static final int COOLDOWN_TICKS = 400;

    private static final int ENERGY_COST = 0;

    public static final int BASE_DURATION_TICKS = 300;

    /** 速度 VI 的增幅值，增幅从 0 起算。 */
    private static final int SPEED_AMPLIFIER = 5;

    /** 抗性 V 的增幅值。 */
    private static final int RESISTANCE_AMPLIFIER = 4;

    /** 三个自施效果的时长，靠每刻重刷维持，结束后最多残留 0.4 秒。 */
    private static final int EFFECT_REFRESH_TICKS = 8;

    // ===== 灵魂脉冲 =====

    public static final double PULSE_RADIUS = 5d;

    public static final int PULSE_INTERVAL_TICKS = 10;

    private static final double PULSE_SOUL_DAMAGE = 3d;

    private static final int PULSE_SANTE_DAMAGE = 10;

    private static final double PULSE_SELF_HEAL = 4d;

    // ===== 持续表现 =====

    /** 表现粒子的重画间隔，每 2 刻一批。 */
    private static final int STEALTH_VFX_INTERVAL_TICKS = 2;

    /** 每批紫色粒子的颗数区间，两端都含。 */
    private static final int STEALTH_PURPLE_MIN = 2;
    private static final int STEALTH_PURPLE_MAX = 4;

    /** 每批药水粒子的颗数区间（含两端）。 */
    private static final int STEALTH_POTION_MIN = 1;
    private static final int STEALTH_POTION_MAX = 3;

    /** 表现粒子的散布半径，贴着身形。 */
    private static final double STEALTH_VFX_RADIUS = 0.95d;

    /** 只用于装饰性抖动的随机源。 */
    private static final Random VFX_JITTER = new Random();

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private HotbarRenderComponent render;
    private HunterEvolutionPassive evolution;

    // ===== 状态 =====

    private boolean active;

    private int remainingTicks;

    private int pulseTick;

    private int vfxTick;

    public HunterStealthSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 描述符，哭泣的黑曜石。 */
    public static final class Specification extends Skill.Specification<HunterStealthSkill> {

        public Specification() {
            super(Component.text("遁形"),
                    List.of(
                            Component.text("获得速度 VI、完全隐身、抗性 V"),
                            Component.text("期间免疫缓慢"),
                            Component.text("使用技能或攻击将中断遁形"),
                            Component.text("持续 15 秒，冷却在技能完全后起算（20 秒）"),
                            Component.text("5 级进化：持续缩短为 6 秒，"
                                    + "但 5 格内敌人每 0.5 秒受 3 点灵魂伤害与 10 点特殊值伤害，"
                                    + "造成伤害则回复自己 4 点生命")
                    ),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.CRYING_OBSIDIAN);
            requires(VitalsComponent.class).requires(FactionComponent.class);
            requires(SanTEComponent.class);
            requires(BuffComponent.class);
            requires(HotbarRenderComponent.class);
            requires(HunterEvolutionPassive.class);
        }

        @Override
        public HunterStealthSkill create(String id, ComponentServicesPort services) {
            return new HunterStealthSkill(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
        evolution = svc().components().get(HunterEvolutionPassive.class);
    }

    /** 清掉本组件施加的效果和依赖引用，不起冷却。 */
    @Override
    public void stop() {
        Player owner = svc().self().player();
        if (owner != null) {
            clearSelfEffects(owner);
            if (evolution != null) {
                // 把被覆盖掉的进化抗性补回来
                evolution.reapplyPermanentEffects();
            }
        }
        active = false;
        remainingTicks = 0;
        pulseTick = 0;
        vfxTick = 0;
        vitals = null;
        sante = null;
        buff = null;
        render = null;
        evolution = null;
    }

    // ===== 施放 =====

    /** 施放入口。已在遁形中时忽略，冷却不在施放时起，而是结束时才起。 */
    @Override
    public void onCast(CastSignal signal) {
        if (active) {
            return;
        }
        if (isCoolingDown() || !canUse()) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            return;
        }

        int duration = evolution == null
                ? BASE_DURATION_TICKS
                : evolution.stealthDurationTicks(BASE_DURATION_TICKS);
        if (duration <= 0) {
            return;
        }

        active = true;
        remainingTicks = duration;
        pulseTick = 0;
        vfxTick = 0;
        applySelfEffects(owner);

        World world = owner.getWorld();
        if (world != null) {
            HunterSound.tridentThunderHunterStealthCastSound(world, owner.getLocation());
        }

        repaint();
    }

    // ===== 每刻 =====

    /** 每刻重刷三个效果、移除缓慢、画表现粒子，5 级起每 10 刻一次灵魂脉冲，到点收工。 */
    @Override
    public void update() {
        if (!active) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            // 拿不到玩家时状态作废，但不起冷却
            active = false;
            remainingTicks = 0;
            pulseTick = 0;
            vfxTick = 0;
            repaint();
            return;
        }

        applySelfEffects(owner);
        drawStealthVfx(owner);

        if (evolution != null && evolution.stealthSoulPulse()) {
            pulseTick++;
            if (pulseTick % PULSE_INTERVAL_TICKS == 0) {
                soulPulse(owner);
            }
        }

        remainingTicks--;
        if (remainingTicks <= 0) {
            endStealth(owner);
        }
    }

    // ===== 中断 =====

    /** 中断遁形，供同角色的主武器和其它技能调用，不在遁形中时不做事。中断后照常起冷却。 */
    public boolean breakStealth() {
        if (!active) {
            return false;
        }
        Player owner = svc().self().player();
        endStealth(owner);
        return true;
    }

    public boolean isStealthed() {
        return active;
    }

    public int remainingStealthTicks() {
        return Math.max(0, remainingTicks);
    }

    // ===== 起效与收工 =====

    /** 施加或重刷速度、抗性和隐身三个效果，并移除自己身上的缓慢。 */
    private void applySelfEffects(Player owner) {
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SPEED, EFFECT_REFRESH_TICKS, SPEED_AMPLIFIER);
            buff.applyPotionEffect(PotionEffectType.RESISTANCE, EFFECT_REFRESH_TICKS, RESISTANCE_AMPLIFIER);
            buff.applyPotionEffect(PotionEffectType.INVISIBILITY, EFFECT_REFRESH_TICKS, 0);
        }
        owner.removePotionEffect(PotionEffectType.SLOWNESS);
    }

    /** 收工，摘掉本组件的三个效果，把被覆盖的进化抗性补回来，然后起冷却。不用整体清除，那会连进化的永久效果一起清掉。 */
    private void endStealth(Player owner) {
        active = false;
        remainingTicks = 0;
        pulseTick = 0;
        vfxTick = 0;
        if (owner != null) {
            clearSelfEffects(owner);
            if (evolution != null) {
                evolution.reapplyPermanentEffects();
            }
        }
        // 冷却在技能结束后才起算
        startCooldown(adjustedCooldownTicks());
        repaint();
    }

    /** 摘掉本组件施加的三个效果，不显式摘会残留到自然到期。 */
    private void clearSelfEffects(Player owner) {
        owner.removePotionEffect(PotionEffectType.INVISIBILITY);
        owner.removePotionEffect(PotionEffectType.SPEED);
        owner.removePotionEffect(PotionEffectType.RESISTANCE);
    }

    /** 持续表现，每 2 刻随机放一批紫色粒子和药水粒子。 */
    private void drawStealthVfx(Player owner) {
        vfxTick++;
        if (vfxTick % STEALTH_VFX_INTERVAL_TICKS != 0) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        Location center = owner.getLocation();
        HunterVfx.randomPurpleHunterStealth(world, center,
                STEALTH_PURPLE_MIN + VFX_JITTER.nextInt(STEALTH_PURPLE_MAX - STEALTH_PURPLE_MIN + 1),
                STEALTH_VFX_RADIUS);
        HunterVfx.potionSpiralHunterStealth(world, center,
                STEALTH_POTION_MIN + VFX_JITTER.nextInt(STEALTH_POTION_MAX - STEALTH_POTION_MIN + 1),
                STEALTH_VFX_RADIUS);
    }

    /** 5 级的灵魂脉冲，范围内所有敌人各受 3 点真伤和 10 点 SanTE 伤害，伤到人就回复自己 4 点生命。 */
    private void soulPulse(Player owner) {
        Location center = owner.getLocation();
        int damaged = 0;
        for (Player candidate : center.getNearbyPlayers(PULSE_RADIUS)) {
            if (candidate == null || candidate.equals(owner)) {
                continue;
            }
            if (!candidate.isOnline() || candidate.isDead() || candidate.getHealth() <= 0d) {
                continue;
            }
            Location at = candidate.getLocation();
            if (at.getWorld() == null || center.getWorld() == null || !at.getWorld().equals(center.getWorld())) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(candidate.getUniqueId())) {
                continue;
            }
            if (vitals != null) {
                vitals.trueDamage(candidate, owner, PULSE_SOUL_DAMAGE);
            }
            if (sante != null) {
                sante.decreaseSanTE(candidate.getUniqueId(), PULSE_SANTE_DAMAGE);
            }
            damaged++;
        }
        if (damaged > 0 && vitals != null) {
            vitals.heal(owner, PULSE_SELF_HEAL);
        }
    }

    // ===== 外观 =====

    /** 在基类成品上给激活态加常亮附魔光效。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!active) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.setEnchantmentGlintOverride(Boolean.TRUE);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 请求一次热键栏重绘，开始和结束都要调。 */
    private void repaint() {
        if (render != null) {
            render.markDirty();
        }
    }

    /** 本次应起的冷却（3 级进化起减 1 秒）。 */
    private int adjustedCooldownTicks() {
        return evolution == null ? getCooldownTicks() : evolution.adjustedSkillCooldownTicks(getCooldownTicks());
    }

    /** 被眩晕或沉默时不可用。 */
    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    /** 本技能 0 耗能，直接回声明耗能，否则会多出一个能量不足态。 */
    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }
}
