package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;

/** 冷识一技能「遗忘」，首次引导 0.8 秒在脚下烙下 10 秒时空裂缝，第二次引导 1 秒传送回裂缝并启动冷却，进化 3 级可还原血量与 SanTE。 */
public class LetheForgetSkill extends Skill {

    public static final String ID = "lethe_forget_skill";

    // ===== 常量 =====

    private static final int COOLDOWN_TICKS = 240;

    private static final int COOLDOWN_SECONDS = COOLDOWN_TICKS / 20;

    private static final int MARK_CHANNEL_TICKS = 16;

    private static final int RETURN_CHANNEL_TICKS = 20;

    private static final int SLOWNESS_SAFETY_TICKS = 10;

    private static final int MARK_SLOWNESS_AMPLIFIER = 3;

    private static final int RETURN_SLOWNESS_AMPLIFIER = 2;

    private static final int RIFT_LIFETIME_TICKS = 200;

    private static final double MAX_RIFT_DISTANCE = 75d;

    private static final int RIFT_GUIDE_PERIOD_TICKS = 20;

    private static final int RETURN_GUIDE_PERIOD_TICKS = 4;

    // ===== 实例状态 =====

    private enum Phase {
        IDLE,
        CHANNEL_MARK,
        CHANNEL_RETURN,
        RIFT
    }

    private Phase phase = Phase.IDLE;

    private int phaseTicks;

    private Location rift;

    private int riftTicksLeft;

    private boolean fateRecorded;

    private double recordedHealth;

    private int recordedSante;

    private boolean channelSlownessApplied;

    private BuffComponent buff;
    private VitalsComponent vitals;
    private SanTEComponent sante;
    private LetheEvolutionPassive evolution;
    private HotbarRenderComponent render;
    private LetheFloatingTextComponent voice;

    private LetheReshapeSkill reshape;

    public LetheForgetSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<LetheForgetSkill> {

        public Specification() {
            super(Component.text("遗忘"),
                    List.of(
                            Component.text("第一次：引导0.8秒后，在脚下烙下时空裂缝（10秒，物品变身「回忆」）"),
                            Component.text("裂缝期间物品lore实时显示与裂缝的距离；离裂缝超过75格则裂缝消散"),
                            Component.text("第二次：引导1秒后传送回裂缝点，传送成功后开始冷却"),
                            Component.text("进化[3]「无憾」：标记时记录血量与特殊值，归还时还原"),
                            Component.text("CD " + COOLDOWN_SECONDS + "s（第二次释放、传送成功后才开始）")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.SOUL_TORCH);
            requires(BuffComponent.class)
                    .requires(VitalsComponent.class)
                    .requires(SanTEComponent.class)
                    .requires(LetheEvolutionPassive.class)
                    .requires(HotbarRenderComponent.class)
                    .requires(LetheFloatingTextComponent.class)
                    .requiresOptional(LetheReshapeSkill.class);
        }

        @Override
        public LetheForgetSkill create(String id, ComponentServicesPort services) {
            return new LetheForgetSkill(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        evolution = getComponent(LetheEvolutionPassive.class);
        render = svc().components().get(HotbarRenderComponent.class);
        voice = svc().components().get(LetheFloatingTextComponent.class);
        reshape = findComponent(LetheReshapeSkill.class);
    }

    @Override
    public void stop() {
        clearTransientState();
        buff = null;
        vitals = null;
        sante = null;
        evolution = null;
        render = null;
        voice = null;
        reshape = null;
    }

    // ===== 施放与状态机 =====

    @Override
    public void onCast(CastSignal signal) {
        if (signal.trigger() != CastTrigger.RIGHT_CLICK) {
            return;   
        }
        if (isCoolingDown()) {
            return;
        }
        if (!canUse()) {
            return;
        }
        if (reshape != null && reshape.isChanneling()) {
            return;   
        }
        if (phase == Phase.CHANNEL_MARK || phase == Phase.CHANNEL_RETURN) {
            return;   
        }
        Player self = selfPlayer();
        if (self == null) {
            return;
        }
        beginChannel(self, phase != Phase.RIFT);
    }

    @Override
    public void update() {
        if (phase == Phase.IDLE && rift == null) {
            return;   
        }
        Player self = selfPlayer();
        if (self == null || !self.isOnline() || self.isDead()) {
            clearTransientState();
            return;
        }
        if (rift != null && !tickRift(self)) {
            return;
        }
        switch (phase) {
            case CHANNEL_MARK -> tickMarkChannel(self);
            case CHANNEL_RETURN -> tickReturnChannel(self);
            default -> {
            }
        }
    }

    private void beginChannel(Player self, boolean marking) {
        phase = marking ? Phase.CHANNEL_MARK : Phase.CHANNEL_RETURN;
        phaseTicks = 0;
        if (buff != null) {
            int amplifier = marking ? MARK_SLOWNESS_AMPLIFIER : RETURN_SLOWNESS_AMPLIFIER;
            int duration = (marking ? MARK_CHANNEL_TICKS : RETURN_CHANNEL_TICKS) + SLOWNESS_SAFETY_TICKS;
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, duration, amplifier);
            channelSlownessApplied = true;
        }
        if (!marking && rift != null) {
            LetheVfx.forgetGuide(self.getWorld(), self.getLocation(), rift);
        }
        repaint();
    }

    private void tickMarkChannel(Player self) {
        phaseTicks++;
        LetheVfx.forgetOpenOrbit(self.getWorld(), self.getLocation(), phaseTicks);
        if (!canUse()) {
            interruptChannel();
            return;
        }
        if (phaseTicks >= MARK_CHANNEL_TICKS) {
            placeRift(self);
        }
    }

    private void tickReturnChannel(Player self) {
        phaseTicks++;
        LetheVfx.forgetCloseOrbit(self.getWorld(), self.getLocation(), phaseTicks);
        if (!canUse()) {
            interruptChannel();
            return;
        }
        if (rift != null && phaseTicks % RETURN_GUIDE_PERIOD_TICKS == 0) {
            LetheVfx.forgetGuide(self.getWorld(), self.getLocation(), rift);
        }
        if (phaseTicks >= RETURN_CHANNEL_TICKS) {
            completeReturn(self);
        }
    }

    /** 推进裂缝有效期与超距判定，失效时提前消散并返回 false。 */
    private boolean tickRift(Player self) {
        riftTicksLeft--;
        if (riftTicksLeft <= 0) {
            expireRift();
            return false;
        }
        World riftWorld = rift.getWorld();
        if (riftWorld == null || !riftWorld.equals(self.getWorld())) {
            expireRift();
            return false;
        }
        if (self.getLocation().distance(rift) > MAX_RIFT_DISTANCE) {
            expireRift();
            return false;
        }
        if (riftTicksLeft % RIFT_GUIDE_PERIOD_TICKS == 0) {
            LetheVfx.forgetGuide(self.getWorld(), self.getLocation(), rift);
        }
        repaint();
        return true;
    }

    private void placeRift(Player self) {
        rift = self.getLocation().clone();
        riftTicksLeft = RIFT_LIFETIME_TICKS;
        phase = Phase.RIFT;
        phaseTicks = 0;
        removeSlowness();

        fateRecorded = false;
        if (evolution != null && evolution.hasFateRecall()) {
            fateRecorded = true;
            recordedHealth = self.getHealth();
            recordedSante = sante != null ? sante.current() : 0;
        }

        World world = self.getWorld();
        LetheVfx.forgetPlace(world, rift);
        LetheSound.forgetPlace(world, rift);
        say(self, LetheFloatingTextComponent.MOMENT_FORGET_MARK);
        repaint();
    }

    private void completeReturn(Player self) {
        Location target = rift;
        removeSlowness();
        if (target == null || target.getWorld() == null || !target.getWorld().equals(self.getWorld())) {
            expireRift();
            return;
        }
        self.teleport(target.clone());

        restoreFateRecord(self);

        rift = null;
        riftTicksLeft = 0;
        phase = Phase.IDLE;
        phaseTicks = 0;

        World world = self.getWorld();
        LetheVfx.forgetReturn(world, self.getLocation());
        LetheSound.forgetReturn(world, self.getLocation());
        say(self, LetheFloatingTextComponent.MOMENT_FORGET_RETURN);

        startCooldown();
        repaint();
    }

    private void restoreFateRecord(Player self) {
        if (!fateRecorded) {
            return;
        }
        fateRecorded = false;
        if (evolution == null || !evolution.hasFateRecall()) {
            return;   
        }
        double maxHealth = VitalsComponent.BASE_MAX_HEALTH;
        if (self.getAttribute(Attribute.MAX_HEALTH) != null) {
            maxHealth = self.getAttribute(Attribute.MAX_HEALTH).getValue();
        }
        double targetHealth = Math.max(1d, Math.min(recordedHealth, maxHealth));
        if (self.getHealth() < targetHealth && vitals != null) {
            vitals.heal(self, targetHealth - self.getHealth());
        } else {
            self.setHealth(targetHealth);
        }
        if (sante != null) {
            sante.set(recordedSante);   
        }
    }

    private void interruptChannel() {
        removeSlowness();
        phase = rift != null ? Phase.RIFT : Phase.IDLE;
        phaseTicks = 0;
        repaint();
    }

    private void expireRift() {
        rift = null;
        riftTicksLeft = 0;
        fateRecorded = false;
        phase = Phase.IDLE;
        phaseTicks = 0;
        removeSlowness();
        repaint();
    }

    private void clearTransientState() {
        rift = null;
        riftTicksLeft = 0;
        fateRecorded = false;
        phase = Phase.IDLE;
        phaseTicks = 0;
        removeSlowness();
        repaint();
    }

    // ===== 物品外观 =====

    @Override
    public ItemStack baseItem(String id) {
        if (rift == null) {
            return super.baseItem(id);
        }
        ItemStack stack = new ItemStack(Material.REDSTONE_TORCH);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(recallName());
            meta.lore(getDescription());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        Location point = rift;
        if (point == null) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(distanceLine(point));
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private Component recallName() {
        Player self = selfPlayer();
        Location point = rift;
        if (self == null || point == null || point.getWorld() == null
                || !point.getWorld().equals(self.getWorld())) {
            return Component.text("回忆", NamedTextColor.AQUA, TextDecoration.BOLD);
        }
        double distance = self.getLocation().distance(point);
        double seconds = riftTicksLeft / 20d;
        return Component.text(String.format("回忆 · %.1f格 · %.1fs", distance, seconds),
                NamedTextColor.AQUA, TextDecoration.BOLD);
    }

    private Component distanceLine(Location point) {
        Player self = selfPlayer();
        World world = point.getWorld();
        if (self == null || world == null || !world.equals(self.getWorld())) {
            return Component.text("裂缝：已不在同一世界", NamedTextColor.AQUA);
        }
        double distance = self.getLocation().distance(point);
        double seconds = riftTicksLeft / 20d;
        return Component.text(String.format("距裂缝 %.1f 格 · 剩余 %.1fs", distance, seconds),
                NamedTextColor.AQUA);
    }

    // ===== 基类契约与工具 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }

    private void removeSlowness() {
        if (!channelSlownessApplied) {
            return;
        }
        channelSlownessApplied = false;
        if (buff != null) {
            buff.removePotionEffect(PotionEffectType.SLOWNESS);
        }
    }

    private void repaint() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    private void say(Player self, String moment) {
        if (voice != null && self != null) {
            voice.say(self, moment, null);
        }
    }

    // ===== 状态读口 =====

    public boolean hasRift() {
        return rift != null;
    }

    public int riftTicksLeft() {
        return rift == null ? 0 : Math.max(0, riftTicksLeft);
    }
}
