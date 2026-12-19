package com.shadowHunterRolesPlugin.roleComponent.custom.resist.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistControl;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistFloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistState;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistStrugglePassive;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistSwordModel;
import com.shadowHunterRolesPlugin.roleComponent.custom.resist.ResistVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.List;

/** 「抗争」一技能「谷底的怒吼」，引导 0.3 秒（缓慢 IV）后解除自身全部控制（不干预归零惩罚真伤与 SanTE 钉 0）、召唤 4 把巨剑并对半径 6 格敌人造成 5 点物理伤害与击退 3，每命中一人回复 15 点 TE 并增加 2 秒战斗时间。 */
public class ResistRoarSkill extends Skill {

    public static final String ID = "resist_roar_skill";

    public static final int COOLDOWN_TICKS = 200;

    public static final double RADIUS = 6.0d;

    public static final double PHYSICAL = 5d;

    public static final double KNOCKBACK = 3.0d;

    public static final int TE_HEAL = 15;

    public static final int BATTLE_ADD = 2;

    public static final int CHANNEL_TICKS = 6;

    public static final int CHANNEL_SLOW_AMPLIFIER = 3;

    /** 解控成功台词相对怒吼台词的延后刻数，避免同刻被浮空文本节流吞掉。 */
    public static final int CONTROLLED_LINE_DELAY_TICKS = 8;

    public static final int SWORD_RISE = 5;
    private static final int SWORD_HOLD = 30;
    private static final int SWORD_FALL = 10;

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private FactionComponent faction;
    private ResistStrugglePassive passive;
    private ResistFloatingTextComponent voice;
    private HotbarRenderComponent render;

    private ResistSwordModel swords;
    private int phase;

    private boolean channeling;

    private int channelTick;

    private int controlledBeforeChannel;

    private int controlledSayAtTick;

    public ResistRoarSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<ResistRoarSkill> {

        public Specification() {
            super(Component.text("谷底的怒吼"),
                    List.of(
                            Component.text("0.3 秒引导（缓慢 IV + 屏幕「引导中」）后发出末影龙怒吼"),
                            Component.text("解除自身所有控制（STUN / 沉默 / 负面药水 / 定身）"),
                            Component.text("若确实解掉了控制，会补一句挣脱台词"),
                            Component.text("从地底拔出 4 把巨剑（1.5 秒后落回消散）"),
                            Component.text("周围 6 格所有敌人：5 点物理 + 击退 3"),
                            Component.text("每命中一人：回复自身 15 点 TE、战斗时间 +2 秒"),
                            Component.text("冷却 10 秒")
                    ),
                    200, 0, Material.CRYING_OBSIDIAN);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(FactionComponent.class)
                    .requires(ResistStrugglePassive.class);
        }

        @Override
        public ResistRoarSkill create(String id, ComponentServicesPort services) {
            return new ResistRoarSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        passive = svc().components().get(ResistStrugglePassive.class);
        voice = getComponent(ResistFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
    }

    @Override
    public void stop() {
        Player owner = svc().self().player();
        if (owner != null) {
            owner.clearTitle();
            if (buff != null) {
                buff.removePotionEffect(PotionEffectType.SLOWNESS);
            }
        }
        channeling = false;
        channelTick = 0;
        controlledBeforeChannel = 0;
        controlledSayAtTick = 0;
        if (swords != null) {
            swords.remove();
            swords = null;
        }
        phase = 0;
        vitals = null;
        sante = null;
        buff = null;
        faction = null;
        passive = null;
        voice = null;
        render = null;
    }

    @Override
    protected boolean canUse() {
        Player owner = svc().self().player();
        if (owner == null) {
            return false;
        }
        if (channeling) {
            return false;      
        }
        if (ResistState.isLocked(owner, Bukkit.getCurrentTick())) {
            return false;
        }
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return 0;
    }

    // ===== 施放与引导 =====

    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !canUse() || isCoolingDown() || channeling) {
            return;
        }
        startCooldown(COOLDOWN_TICKS);
        controlledBeforeChannel = ResistControl.maskOf(buff, owner);
        channeling = true;
        channelTick = 0;
        World world = owner.getWorld();
        if (world != null) {
            ResistSound.rampageCharge(world, owner.getLocation(), 0);
            ResistVfx.rampageCharge(world, owner.getLocation(), 1);
        }
        if (render != null) {
            render.requestRepaint();
        }
    }

    private void tickChannel(Player owner) {
        channelTick++;
        World world = owner.getWorld();
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, 8, CHANNEL_SLOW_AMPLIFIER);
        }
        if (channelTick % 2 == 0) {
            showChannelTitle(owner);
            if (world != null) {
                ResistVfx.rampageCharge(world, owner.getLocation(), channelTick);
                ResistSound.rampageCharge(world, owner.getLocation(), channelTick / 2);
            }
        }
        if (channelTick >= CHANNEL_TICKS) {
            channeling = false;
            owner.clearTitle();
            if (buff != null) {
                buff.removePotionEffect(PotionEffectType.SLOWNESS);
            }
            releaseRoar(owner, world);
        }
    }

    private void showChannelTitle(Player owner) {
        double remain = Math.max(0d, (CHANNEL_TICKS - channelTick + 1) / 20d);
        Component main = Component.text(
                String.format(java.util.Locale.ROOT, "引导中：%.1f秒", remain),
                NamedTextColor.WHITE, TextDecoration.BOLD);
        owner.showTitle(Title.title(main, Component.empty(),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(400), Duration.ofMillis(80))));
    }

    /** 引导结束后的爆发结算，依次执行解控、召唤巨剑、范围伤害与回能加时。 */
    private void releaseRoar(Player owner, World world) {
        int now = Bukkit.getCurrentTick();
        releaseControl(owner);

        int controlledAfter = ResistControl.maskOf(buff, owner);
        if (ResistControl.isSuccessfullyCleared(controlledBeforeChannel, controlledAfter)) {
            controlledSayAtTick = now + CONTROLLED_LINE_DELAY_TICKS;
        }
        controlledBeforeChannel = 0;

        if (world != null) {
            swords = ResistSwordModel.spawn(world, owner.getLocation(), 4, 1.7d,
                    SWORD_RISE, SWORD_HOLD, SWORD_FALL, 6.0d);
            ResistSound.roar(world, owner.getLocation());
            ResistSound.controlBreak(world, owner.getLocation());
            ResistSound.swordsErupt(world, owner.getLocation());
            ResistVfx.roarEruption(world, owner.getLocation());
        }

        if (world != null) {
            for (Player target : world.getNearbyPlayers(owner.getLocation(), RADIUS)) {
                if (target == null || target.equals(owner) || !isAlive(target) || !isHostile(target)) {
                    continue;
                }
                if (vitals != null) {
                    vitals.physicalDamage(target, owner, PHYSICAL, KNOCKBACK);
                }
                target.setNoDamageTicks(0);
                if (sante != null) {
                    sante.increaseSanTE(owner.getUniqueId(), TE_HEAL);
                }
                if (passive != null) {
                    passive.addBattleSeconds(owner, BATTLE_ADD, now);
                }
                ResistVfx.swordQiImpact(world, target.getLocation(), 1);
            }
        }

        if (voice != null) {
            voice.saySkill(owner, ResistFloatingTextComponent.MOMENT_SKILL_ROAR);
        }
        phase = 2;
        if (render != null) {
            render.requestRepaint();
        }
    }

    /** 解除插件侧眩晕、沉默与原版负面药水及负跳跃效果，不改动 SanTE。 */
    private void releaseControl(Player owner) {
        if (buff != null) {
            buff.clearDebuff();
            buff.remove(BuffType.STUN);
            buff.remove(BuffType.SILENCE);
        }
        owner.removePotionEffect(PotionEffectType.SLOWNESS);
        owner.removePotionEffect(PotionEffectType.JUMP_BOOST);
        owner.removePotionEffect(PotionEffectType.BLINDNESS);
        owner.removePotionEffect(PotionEffectType.DARKNESS);
        owner.removePotionEffect(PotionEffectType.WEAKNESS);
        owner.removePotionEffect(PotionEffectType.MINING_FATIGUE);
        owner.removePotionEffect(PotionEffectType.NAUSEA);
        owner.setFallDistance(0f);

    }

    // ===== 每刻推进 =====

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            if (channeling) {
                channeling = false;
                channelTick = 0;
                controlledBeforeChannel = 0;
                controlledSayAtTick = 0;
                owner.clearTitle();
                if (buff != null) {
                    buff.removePotionEffect(PotionEffectType.SLOWNESS);
                }
            }
            if (swords != null) {
                swords.remove();
                swords = null;
            }
            phase = 0;
            return;
        }
        int now = Bukkit.getCurrentTick();

        if (channeling) {
            tickChannel(owner);
            return;
        }

        if (controlledSayAtTick > 0 && now >= controlledSayAtTick) {
            controlledSayAtTick = 0;
            if (voice != null) {
                voice.saySpecial(owner, ResistFloatingTextComponent.MOMENT_CONTROLLED);
            }
        }

        if (swords != null) {
            if (!swords.tick()) {
                swords = null;
                phase = 0;
            } else if (now % 2 == 0) {
                ResistVfx.roarDiamondOrbit(owner.getWorld(), owner.getLocation(), swords.age());
            }
        }
    }

    private boolean isHostile(Player other) {
        return faction != null && faction.isHostileTo(other.getUniqueId());
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
    }
}
