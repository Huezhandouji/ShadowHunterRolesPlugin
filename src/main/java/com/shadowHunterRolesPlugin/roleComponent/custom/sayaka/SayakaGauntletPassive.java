package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * 「芹泽沙耶香」被动「影尘吸收笼手」，管理 3 层笼手充能（每 30 秒自然回复 1 点）、失衡爆发结算（目标半径 5 格 8 点真伤、4 枚延迟回血追猎粒子、虚弱 I 与友方回复）、失衡闲置消退，并作为角色唯一的 ActionBar 与居合蓄力 Subtitle 发布者。
 * <p>本组件作为依赖图叶子节点，不依赖同角色其它自定义组件。
 */
public class SayakaGauntletPassive extends PassiveSkill {

    public static final String ID = "sayaka_gauntlet_passive";

    // ===== 数值常量 =====

    public static final int MAX_CHARGES = 3;

    public static final int CHARGE_REGEN_TICKS = 600;

    public static final int ENERGY_CAP = 100;

    public static final double BURST_TRUE_DAMAGE = 8d;

    /** 失衡爆发范围真实伤害半径（格），以被触发目标为圆心。 */
    public static final double BURST_RADIUS = 5.0d;

    public static final int HEAL_MOTES = 4;

    public static final double MOTE_SPEED_PER_TICK = 40.0d / 20d;

    public static final double MOTE_ARRIVE_DISTANCE = 1.2d;

    public static final int MOTE_MAX_LIFETIME_TICKS = 60;

    public static final int BURST_WEAKNESS_TICKS = 400;

    public static final int BURST_REWARD_ENERGY = 60;

    public static final double BURST_REWARD_HEAL = 8d;

    public static final int BURST_REWARD_CHARGE = 1;

    public static final double ALLY_RADIUS = 20.0d;

    public static final int ALLY_SAN_PER_SEC = 1;

    public static final int ALLY_ENERGY_PER_SEC = 1;

    private static final int HUD_KEEPALIVE_TICKS = 60;

    private static final String HUD_SEPARATOR = " | ";

    // ===== 屏幕提示与槽位符号 =====

    public static final String IAI_BAR_CHAR = "／";

    public static final int IAI_BAR_SLOTS = 14;

    private static final String IAI_HUD_GAP = "   ";

    public static final char GLYPH_EMPTY = '□';

    public static final char GLYPH_AVAILABLE = '◇';

    public static final char GLYPH_FORCED = '◆';

    private static final int SUBTITLE_KEEPALIVE_TICKS = 160;

    private static final int SUBTITLE_STAY_TICKS = 200;

    // ===== 协作组件 =====

    private EnergyComponent energy;
    private SanTEComponent sante;
    private VitalsComponent vitals;
    private FactionComponent faction;
    private SayakaFloatingTextComponent voice;

    // ===== 运行期状态 =====

    private int charges;

    private int chargeRegenTick;

    private String bladeLabel = "拔刀";
    private int bladeChargeLevel;
    private boolean grenadeHeld;
    private int grenadeCurrent;
    private int grenadeMax = SayakaGrenadeSkill.AMMO_MAX;

    private String lastHudText = "";
    private int hudTick;
    private int auraTick;

    private boolean iaiVisible;

    private double iaiProgress;

    private boolean iaiReady;

    private String lastSubtitleText = "";

    private int subtitleTick;

    private final List<HealMote> healMotes = new ArrayList<>();

    private int moteTick;

    /** 从目标处沿二次贝塞尔曲线飞向施法者的延迟回血粒子，抵达后才结算治疗。 */
    private static final class HealMote {
        private final Location start;
        private final Location control;
        private final double healAmount;
        private final int seed;
        private final double totalLength;
        private double t;
        private int age;

        private HealMote(Location start, Location control, double healAmount, int seed, double totalLength) {
            this.start = start;
            this.control = control;
            this.healAmount = healAmount;
            this.seed = seed;
            this.totalLength = Math.max(0.5d, totalLength);
        }
    }

    public SayakaGauntletPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<SayakaGauntletPassive> {

        public Specification() {
            super(Component.text("笼手 · 影尘吸收装备"),
                    List.of(
                            Component.text("失衡爆发：敌人失衡条积满 30 点时立即触发——对目标周围 5 格内所有敌人造成 8 点真实伤害"),
                            Component.text("          目标获得虚弱 1（20 秒）并每秒流失 1 点 SAN 值；爆发期间不再积累失衡，结束后重新积累"),
                            Component.text("          并为周围 20 格内同阵营（含自己）每秒回复 1 点 SAN 值与 1 点能量（20 秒）"),
                            Component.text("任意敌人触发失衡爆发时：自身立即回复 60 点能量并获得 1 点笼手充能"),
                            Component.text("          另有 4 枚黑红追踪粒子从敌人身边飞出，抵达自身时才各回复 2 点生命（共 8 点）"),
                            Component.text("笼手充能上限 3 点，每 30 秒自动回复 1 点；actionbar 显示 □/◇/◆ 三槽层数")
                    ));
            requires(EnergyComponent.class).requires(SanTEComponent.class)
                    .requires(VitalsComponent.class).requires(FactionComponent.class)
                    .requires(SayakaFloatingTextComponent.class);
        }

        @Override
        public SayakaGauntletPassive create(String id, ComponentServicesPort services) {
            return new SayakaGauntletPassive(id, services, this);
        }
    }

    // ===== 生命周期与每刻推进 =====

    @Override
    public void start() {
        energy = svc().components().get(EnergyComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        faction = svc().components().get(FactionComponent.class);
        voice = svc().components().get(SayakaFloatingTextComponent.class);
        charges = 0;
        chargeRegenTick = 0;
        bladeLabel = "拔刀";
        bladeChargeLevel = 0;
        grenadeHeld = false;
        lastHudText = "";
        hudTick = 0;
        iaiVisible = false;
        iaiProgress = 0d;
        iaiReady = false;
        lastSubtitleText = "";
        subtitleTick = 0;
        healMotes.clear();
        moteTick = 0;
        pinEnergy();
    }

    @Override
    public void stop() {
        Player owner = svc().self().player();
        if (owner != null && owner.isOnline() && !lastSubtitleText.isEmpty()) {
            owner.clearTitle();
        }
        lastSubtitleText = "";
        healMotes.clear();
        energy = null;
        sante = null;
        vitals = null;
        faction = null;
        voice = null;
    }

    @Override
    public void update() {
        int now = Bukkit.getCurrentTick();
        SayakaImbalance.sweep(now, target -> {
            Player carrier = Bukkit.getPlayer(target);
            return carrier == null || !carrier.isOnline() || carrier.isDead() || carrier.getHealth() <= 0d;
        });
        for (SayakaImbalance.DecayEvent event : SayakaImbalance.decay(now)) {
            Player carrier = Bukkit.getPlayer(event.target());
            if (carrier == null || !carrier.isOnline() || carrier.getWorld() == null) {
                continue;
            }
            SayakaVfx.imbalanceDecay(carrier.getWorld(), carrier.getLocation().clone().add(0d, 1.0d, 0d));
            SayakaSound.imbalanceDecay(carrier.getWorld(), carrier.getLocation(), event.after());
        }

        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            healMotes.clear();      
            iaiVisible = false;     
            iaiReady = false;
            return;
        }
        pinEnergy();
        advanceChargeRegen(owner);
        processBursts(owner, now);
        advanceHealMotes(owner);
        pinEnergy();
        publishHud(owner);
        publishSubtitle(owner);
        if (++auraTick % 2 == 0) {
            drawBurstAuras(now);
        }
    }

    // ===== 笼手充能 =====

    public int charges() {
        return charges;
    }

    public int maxCharges() {
        return MAX_CHARGES;
    }

    /** 尝试增加 1 点笼手充能，已满时返回 false。 */
    public boolean tryAddCharge() {
        if (charges >= MAX_CHARGES) {
            return false;
        }
        charges++;
        return true;
    }

    /** 取走全部笼手充能并清空，返回实际取走的层数。 */
    public int takeAllCharges() {
        int taken = charges;
        charges = 0;
        return taken;
    }

    private void advanceChargeRegen(Player owner) {
        if (++chargeRegenTick >= CHARGE_REGEN_TICKS) {
            chargeRegenTick -= CHARGE_REGEN_TICKS;
            if (charges < MAX_CHARGES) {
                charges++;
                SayakaSound.chargeStored(owner.getWorld(), owner.getLocation(), false);
                SayakaVfx.chargeStored(owner.getWorld(), owner.getLocation(), false);
                if (voice != null) {
                    voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_CHARGE_GAIN);
                }
            }
        }
    }

    private void pinEnergy() {
        if (energy != null && energy.current() > ENERGY_CAP) {
            energy.set(ENERGY_CAP);
        }
    }

    // ===== 失衡爆发与回血粒子 =====

    /** 扫描全局失衡账本，推进本实例触发目标的爆发开场与每秒结算。 */
    private void processBursts(Player owner, int now) {
        UUID selfId = owner.getUniqueId();
        List<SayakaImbalance.View> views = SayakaImbalance.snapshot();
        for (SayakaImbalance.View view : views) {
            if (view.burstOwner() == null || !view.burstOwner().equals(selfId)) {
                continue;   
            }
            Player victim = Bukkit.getPlayer(view.target());
            if (victim == null || !victim.isOnline() || victim.isDead() || victim.getHealth() <= 0d) {
                SayakaImbalance.clear(view.target());
                continue;
            }
            if (view.burstUntilTick() <= now) {
                continue;   
            }
            if (!view.startProcessed()) {
                SayakaImbalance.markStartProcessed(view.target());
                processBurstStart(owner, victim);
            }
            int due = SayakaImbalance.drainTargetFor(now - view.burstStartTick(), view.drainedCount());
            if (due > view.drainedCount()) {
                resolveBurstSecond(owner, victim);
                SayakaImbalance.markDrained(view.target());
            }
        }
    }

    /** 执行爆发开场，以目标为心对半径 5 格敌人造成 8 点真实伤害，施加虚弱 I，立即奖励能量与充能并放出 4 枚延迟回血粒子。 */
    private void processBurstStart(Player owner, Player victim) {
        World world = victim.getWorld();
        if (vitals != null) {
            vitals.trueDamage(victim, owner, BURST_TRUE_DAMAGE);
            victim.setNoDamageTicks(0);
        }
        if (vitals != null && world != null) {
            for (Player other : world.getNearbyPlayers(victim.getLocation(), BURST_RADIUS)) {
                if (other == null || other.equals(owner) || other.equals(victim)
                        || !isAlive(other) || !isHostile(other)) {
                    continue;
                }
                vitals.trueDamage(other, owner, BURST_TRUE_DAMAGE);
                other.setNoDamageTicks(0);
            }
        }
        victim.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS,
                BURST_WEAKNESS_TICKS, 0, true, false, true));
        if (energy != null) {
            energy.increase(BURST_REWARD_ENERGY);
        }
        for (int i = 0; i < BURST_REWARD_CHARGE; i++) {
            if (tryAddCharge()) {
                break;
            }
        }
        SayakaVfx.burstErupt(world, victim.getLocation().clone().add(0d, 1d, 0d));
        SayakaVfx.burstBlast(world, victim.getLocation(), BURST_RADIUS);
        SayakaSound.burstTriggered(world, victim.getLocation());
        SayakaVfx.chargeStored(owner.getWorld(), owner.getLocation(), true);
        SayakaSound.chargeStored(owner.getWorld(), owner.getLocation(), true);
        spawnHealMotes(owner, victim);
        if (voice != null) {
            voice.saySkill(owner, SayakaFloatingTextComponent.MOMENT_BURST);
        }
    }

    // ===== 回血追猎粒子 =====

    /** 以确定性伪随机位置放出 4 枚飞向施法者的二次贝塞尔曲线回血粒子。 */
    private void spawnHealMotes(Player owner, Player victim) {
        World world = victim.getWorld();
        if (world == null) {
            return;
        }
        if (owner.getWorld() != world) {
            if (vitals != null) {
                vitals.heal(owner, BURST_REWARD_HEAL);
            }
            return;
        }
        Location origin = victim.getLocation().clone().add(0d, 1.0d, 0d);
        Location eye = owner.getEyeLocation().clone();
        double each = BURST_REWARD_HEAL / HEAL_MOTES;
        int baseSeed = victim.getUniqueId().hashCode();
        for (int i = 0; i < HEAL_MOTES; i++) {
            double angle = ((baseSeed >>> (i * 5 + 1)) & 0xFF) / 255d * Math.PI * 2d;
            double radius = 0.5d + ((baseSeed >>> (i * 3 + 2)) & 0x7) / 14d;
            double dy = (i % 2 == 0) ? 0.35d : -0.2d;
            Location start = origin.clone().add(Math.cos(angle) * radius, dy, Math.sin(angle) * radius);
            Vector toOwner = eye.toVector().subtract(start.toVector());
            Vector flat = new Vector(toOwner.getX(), 0d, toOwner.getZ());
            Vector side = flat.lengthSquared() < 1.0E-6d
                    ? new Vector(1d, 0d, 0d)
                    : new Vector(-flat.getZ(), 0d, flat.getX()).normalize();
            double bend = (i % 2 == 0 ? 1d : -1d) * (1.1d + 0.4d * i);
            Location control = start.clone()
                    .add(toOwner.clone().multiply(0.5d))
                    .add(side.multiply(bend))
                    .add(0d, 0.9d, 0d);
            double total = start.distance(control) + control.distance(eye);
            healMotes.add(new HealMote(start, control, each, i, total));
        }
    }

    /** 逐刻推进在飞回血粒子，进入到达距离后结算单枚回血，超时或跨世界则作废。 */
    private void advanceHealMotes(Player owner) {
        if (healMotes.isEmpty()) {
            return;
        }
        Location end = owner.getEyeLocation().clone().add(0d, -0.25d, 0d);
        World world = end.getWorld();
        if (world == null) {
            healMotes.clear();
            return;
        }
        moteTick++;
        Iterator<HealMote> iterator = healMotes.iterator();
        while (iterator.hasNext()) {
            HealMote mote = iterator.next();
            Location current = bezier(mote.start, mote.control, end, Math.min(1d, mote.t), world);
            boolean arrived = mote.t >= 1d
                    || current.distanceSquared(end) <= MOTE_ARRIVE_DISTANCE * MOTE_ARRIVE_DISTANCE;
            if (arrived) {
                if (vitals != null) {
                    vitals.heal(owner, mote.healAmount);
                }
                SayakaVfx.healthMoteArrive(world, owner.getLocation());
                SayakaSound.healthMoteArrive(world, owner.getLocation());
                iterator.remove();
                continue;
            }
            SayakaVfx.healthMoteTrail(world, current, mote.seed);
            mote.age++;
            if (mote.age > MOTE_MAX_LIFETIME_TICKS) {
                iterator.remove();      
                continue;
            }
            mote.t = Math.min(1d, mote.t + MOTE_SPEED_PER_TICK / mote.totalLength);
        }
    }

    /** 按参数 {@code t} 计算二次贝塞尔曲线上的插值坐标。 */
    public static Location bezier(Location start, Location control, Location end, double t, World world) {
        if (start == null || control == null || end == null || world == null) {
            return null;
        }
        double clamped = Math.max(0d, Math.min(1d, t));
        double u = 1d - clamped;
        Vector point = start.toVector().multiply(u * u)
                .add(control.toVector().multiply(2d * u * clamped))
                .add(end.toVector().multiply(clamped * clamped));
        return point.toLocation(world);
    }

    /** 执行爆发每秒结算，扣除目标 1 点 SanTE 并回复周围 20 格内与自己同阵营的人（含自己）1 点 SanTE 与 1 点能量。 */
    private void resolveBurstSecond(Player owner, Player victim) {
        World world = victim.getWorld();
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(), 1);
        }
        if (world != null) {
            for (Player ally : world.getNearbyPlayers(victim.getLocation(), ALLY_RADIUS)) {
                if (ally == null || ally.equals(victim) || ally.isDead() || ally.getHealth() <= 0d) {
                    continue;
                }
                // 阵营看自己当前的，不看对方角色模板自带的是哪边：外部按队伍改过阵营后，同队的才是友方
                boolean self = ally.equals(owner);
                boolean hostile = !self && isHostile(ally);
                if (!isHealTarget(self, hostile)) {
                    continue;
                }
                if (self) {
                    if (sante != null) {
                        sante.increase(ALLY_SAN_PER_SEC);
                    }
                    if (energy != null) {
                        energy.increase(ALLY_ENERGY_PER_SEC);
                    }
                } else {
                    if (sante != null) {
                        sante.increaseSanTE(ally.getUniqueId(), ALLY_SAN_PER_SEC);
                    }
                    if (energy != null) {
                        energy.increaseEnergy(ally.getUniqueId(), ALLY_ENERGY_PER_SEC);
                    }
                }
                SayakaVfx.allyBless(world, ally.getLocation());
            }
            SayakaVfx.burstDrain(world, victim.getLocation());
            SayakaSound.burstTick(world, victim.getLocation());
        }
    }

    private void drawBurstAuras(int now) {
        Player owner = svc().self().player();
        if (owner == null) {
            return;
        }
        UUID selfId = owner.getUniqueId();
        for (SayakaImbalance.View view : SayakaImbalance.snapshot()) {
            if (view.burstOwner() == null || !view.burstOwner().equals(selfId)) {
                continue;
            }
            if (view.burstUntilTick() <= now) {
                continue;
            }
            Player victim = Bukkit.getPlayer(view.target());
            if (victim == null || !victim.isOnline() || victim.isDead() || victim.getHealth() <= 0d) {
                continue;   
            }
            SayakaVfx.burstAura(victim.getWorld(), victim.getLocation(), now);
        }
    }

    // ===== HUD 发布 =====

    public void publishBladeState(String label, int weaponChargeLevel) {
        this.bladeLabel = label == null ? "拔刀" : label;
        this.bladeChargeLevel = Math.max(0, weaponChargeLevel);
    }

    /** 接收主武器推送的居合蓄力状态，驱动准星下方 Subtitle 蓄力条显示。 */
    public void publishIai(boolean visible, double progress, boolean ready) {
        this.iaiVisible = visible;
        this.iaiProgress = SayakaVfx.clamp01(progress);
        this.iaiReady = visible && ready;
    }

    public void publishGrenade(boolean held, int current, int max) {
        this.grenadeHeld = held;
        this.grenadeCurrent = current;
        this.grenadeMax = Math.max(1, max);
    }

    private void publishHud(Player owner) {
        String text = hudPlainText();
        if (!text.equals(lastHudText)) {
            lastHudText = text;
            hudTick = 0;
            owner.sendActionBar(hudComponent());
            return;
        }
        if (++hudTick >= HUD_KEEPALIVE_TICKS) {
            hudTick = 0;
            owner.sendActionBar(hudComponent());
        }
    }

    /** 发布居合蓄力条 Subtitle，蓄力结束或无显示内容时立即清屏。 */
    private void publishSubtitle(Player owner) {
        String text = subtitlePlainText();
        if (!text.equals(lastSubtitleText)) {
            lastSubtitleText = text;
            subtitleTick = 0;
            if (text.isEmpty()) {
                owner.clearTitle();     
            } else {
                showSubtitle(owner);
            }
            return;
        }
        if (text.isEmpty()) {
            return;         
        }
        if (++subtitleTick >= SUBTITLE_KEEPALIVE_TICKS) {
            subtitleTick = 0;
            showSubtitle(owner);
        }
    }

    private void showSubtitle(Player owner) {
        owner.showTitle(Title.title(Component.empty(), subtitleComponent(),
                0, SUBTITLE_STAY_TICKS, 0));
    }

    private String hudPlainText() {
        StringBuilder sb = new StringBuilder();
        if (iaiReady) {
            sb.append("□居合准备完毕□").append(HUD_SEPARATOR);
        }
        sb.append('[').append(bladeLabel).append(']');
        if (bladeChargeLevel > 0) {
            sb.append(" 充能x").append(bladeChargeLevel);
        }
        sb.append(HUD_SEPARATOR).append(chargeGlyphs(charges, bladeChargeLevel, MAX_CHARGES)).append(" 笼手");
        if (grenadeHeld) {
            sb.append(HUD_SEPARATOR).append("榴弹 ").append(Math.max(0, grenadeCurrent)).append('/').append(grenadeMax);
        }
        return sb.toString();
    }

    private Component hudComponent() {
        Component body = Component.empty();
        if (iaiReady) {
            body = body.append(Component.text("□居合准备完毕□", NamedTextColor.RED, TextDecoration.BOLD))
                    .append(Component.text(HUD_SEPARATOR, NamedTextColor.DARK_GRAY));
        }
        Component head = Component.text("[" + bladeLabel + "]", NamedTextColor.DARK_RED, TextDecoration.BOLD);
        if (bladeChargeLevel > 0) {
            head = head.append(Component.text(" 充能x" + bladeChargeLevel, NamedTextColor.RED, TextDecoration.BOLD));
        }
        Component tail = Component.text(HUD_SEPARATOR, NamedTextColor.DARK_GRAY)
                .append(slotsComponent())
                .append(Component.text(" 笼手", NamedTextColor.DARK_RED, TextDecoration.BOLD));
        if (grenadeHeld) {
            tail = tail.append(Component.text(HUD_SEPARATOR, NamedTextColor.DARK_GRAY))
                    .append(Component.text("榴弹 " + Math.max(0, grenadeCurrent) + "/" + grenadeMax,
                            NamedTextColor.DARK_RED));
        }
        return body.append(head).append(tail);
    }

    /** 构建用于变化比对的居合蓄力条纯文本签名，含笼手层数提示。 */
    private String subtitlePlainText() {
        if (!iaiVisible) {
            return "";
        }
        return chargeGlyphs(charges, bladeChargeLevel, MAX_CHARGES) + IAI_HUD_GAP + "笼手" + IAI_HUD_GAP
                + iaiBarPlainText() + (iaiReady ? "#ready" : "");
    }

    /** 构建居中的居合蓄力条彩色组件，与 ActionBar 共用槽位着色逻辑。 */
    private Component subtitleComponent() {
        Component line = slotsComponent()
                .append(Component.text(IAI_HUD_GAP + "笼手" + IAI_HUD_GAP, NamedTextColor.DARK_RED, TextDecoration.BOLD));
        int filled = iaiFilledSlots(iaiProgress, IAI_BAR_SLOTS);
        Component bar;
        if (iaiReady) {
            bar = Component.text(repeat(IAI_BAR_CHAR, filled), NamedTextColor.RED, TextDecoration.BOLD)
                    .append(Component.text(repeat(IAI_BAR_CHAR, IAI_BAR_SLOTS - filled),
                            NamedTextColor.DARK_RED, TextDecoration.BOLD));
        } else {
            bar = Component.text(repeat(IAI_BAR_CHAR, filled), NamedTextColor.DARK_RED, TextDecoration.BOLD)
                    .append(Component.text(repeat(IAI_BAR_CHAR, IAI_BAR_SLOTS - filled),
                            NamedTextColor.DARK_GRAY));
        }
        return line.append(bar);
    }

    private String iaiBarPlainText() {
        int filled = iaiFilledSlots(iaiProgress, IAI_BAR_SLOTS);
        return repeat(IAI_BAR_CHAR, filled) + repeat(IAI_BAR_CHAR, IAI_BAR_SLOTS - filled);
    }

    /** 构建逐字符着色的笼手槽位组件（亮红已注入、暗红可用、深灰空槽）。 */
    private Component slotsComponent() {
        String glyphs = chargeGlyphs(charges, bladeChargeLevel, MAX_CHARGES);
        Component out = Component.empty();
        for (int i = 0; i < glyphs.length(); i++) {
            char glyph = glyphs.charAt(i);
            NamedTextColor color = switch (glyph) {
                case GLYPH_FORCED -> NamedTextColor.RED;
                case GLYPH_AVAILABLE -> NamedTextColor.DARK_RED;
                default -> NamedTextColor.DARK_GRAY;
            };
            out = out.append(Component.text(String.valueOf(glyph), color, TextDecoration.BOLD));
        }
        return out;
    }

    // ===== 纯函数与工具 =====

    /** 按已注入武器层数与可用笼手层数生成三槽状态符号串。 */
    public static String chargeGlyphs(int gauntletCharges, int weaponLevel, int slots) {
        int total = Math.max(0, slots);
        int forced = Math.max(0, Math.min(total, weaponLevel));
        int available = Math.max(0, Math.min(total - forced, gauntletCharges));
        StringBuilder sb = new StringBuilder(total);
        for (int i = 0; i < total; i++) {
            if (i < forced) {
                sb.append(GLYPH_FORCED);
            } else if (i < forced + available) {
                sb.append(GLYPH_AVAILABLE);
            } else {
                sb.append(GLYPH_EMPTY);
            }
        }
        return sb.toString();
    }

    public static int iaiFilledSlots(double progress, int slots) {
        int total = Math.max(0, slots);
        double p = SayakaVfx.clamp01(progress);
        return Math.max(0, Math.min(total, (int) Math.round(p * total)));
    }

    private static String repeat(String unit, int times) {
        if (unit == null || times <= 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(unit.length() * times);
        for (int i = 0; i < times; i++) {
            sb.append(unit);
        }
        return sb.toString();
    }

    /** 判断候选玩家是否接受爆发回复：自己恒回复，其余按自己的阵营判敌对，不敌对（即同阵营）才回复。 */
    static boolean isHealTarget(boolean self, boolean hostile) {
        return self || !hostile;
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }
}
