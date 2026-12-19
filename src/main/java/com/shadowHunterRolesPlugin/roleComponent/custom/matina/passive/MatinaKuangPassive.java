package com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.OperationProvider;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.matina.MatinaRageVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 「马提娜」被动「诉说苦怒」，维护 0 到 100 的狂暴层数（攻击或治疗加 1，每秒衰减 1），并按层数解锁攻击回血、回能、回 SanTE、免疫缓慢、额外真伤、抗性 II 与 60 层以上暴走判定，同时作为角色唯一的 ActionBar 发布者。 */
public class MatinaKuangPassive extends PassiveSkill implements OperationProvider {

    public static final String ID = "matina_passive_kuang";

    public static final int KUANG_MAX = 100;

    public static final int DECAY_PERIOD_TICKS = 20;

    public static final int LAYER_SELF_HEAL = 1;
    public static final int LAYER_ENERGY_GAIN = 4;
    public static final int LAYER_SANTE_GAIN = 7;
    public static final int LAYER_SLOW_IMMUNE = 10;
    public static final int LAYER_TRUE_DAMAGE_LOW = 15;
    public static final int LAYER_TRUE_DAMAGE_HIGH = 20;
    public static final int LAYER_RESISTANCE = 30;
    public static final int OVERLOAD_THRESHOLD = 60;

    // ===== HUD 与数值常量 =====

    public static final int LAYERS_PER_BAR_SEGMENT = 5;

    public static final int BAR_SEGMENTS = OVERLOAD_THRESHOLD / LAYERS_PER_BAR_SEGMENT;

    public static final int HUD_REFRESH_TICKS = 2;

    private static final String GARBLE_CHARS = "!@%^&*?/\\|<>{}~$";

    private static final NamedTextColor[] GARBLE_COLORS = {NamedTextColor.RED, NamedTextColor.DARK_RED};

    private static final NamedTextColor BAR_DIM_COLOR = NamedTextColor.DARK_GRAY;

    private static final double ATTACK_SELF_HEAL = 8d;
    private static final int ATTACK_ENERGY_GAIN = 1;
    private static final int ATTACK_SANTE_GAIN = 5;
    private static final double TRUE_DAMAGE_LOW = 6d;
    private static final double TRUE_DAMAGE_HIGH = 8d;

    private static final int RESISTANCE_REFRESH_TICKS = 60;
    private static final int RESISTANCE_AMPLIFIER = 1;

    private static final double ORBIT_RADIUS = 0.9d;
    /** 环绕粒子层数间隔，每 2 层增加 1 颗粒子。 */
    private static final int ORBIT_LAYERS_PER_PARTICLE = 2;
    /** 环绕粒子的封顶层数（30 层后不再增高或增多）。 */
    private static final int ORBIT_FULL_LAYER = 30;
    private static final double ORBIT_MAX_HEIGHT = 2.0d;
    private static final double ORBIT_STEP_Y =
            ORBIT_MAX_HEIGHT / (ORBIT_FULL_LAYER / (double) ORBIT_LAYERS_PER_PARTICLE - 1d);
    private static final int ORBIT_MAX_PARTICLES = ORBIT_FULL_LAYER / ORBIT_LAYERS_PER_PARTICLE;

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private SanTEComponent sante;
    private BuffComponent buff;

    // ===== 运行期状态 =====
    private int kuang;

    private int decayCounter;

    private double orbitPhase;

    private int hudCounter;

    private int garbleFrame;

    public MatinaKuangPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<MatinaKuangPassive> {

        public Specification() {
            super(Component.text("诉说苦怒"),
                    List.of(Component.text("每次成功治疗或成功攻击增加 1 点狂暴值"),
                            Component.text("狂暴值越高加成越多；每秒减少 1 层"),
                            Component.text("高于 60 层时，每秒可能直接死亡")));
            requires(VitalsComponent.class).requires(EnergyComponent.class)
                    .requires(SanTEComponent.class).requires(BuffComponent.class);
        }

        @Override
        public MatinaKuangPassive create(String id, ComponentServicesPort services) {
            return new MatinaKuangPassive(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);

        hudCounter = 0;
        garbleFrame = 0;
    }

    @Override
    public void stop() {
        kuang = 0;
        decayCounter = 0;
        orbitPhase = 0d;
        hudCounter = 0;
        garbleFrame = 0;
    }

    /** 每刻推进衰减、免疫缓慢、环绕粒子与 ActionBar 刷新。 */

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline()) {
            return;
        }

        decayCounter++;
        if (decayCounter >= DECAY_PERIOD_TICKS) {
            decayCounter = 0;
            if (kuang > 0) {
                kuang--;
            }
            rollOverloadDeath(owner);
            refreshLayerAuras(owner);
        }

        if (kuang >= LAYER_SLOW_IMMUNE) {
            stripSlowness(owner);
        }

        drawRageOrbit(owner);

        if (++hudCounter >= HUD_REFRESH_TICKS) {
            hudCounter = 0;
            publishHud(owner);
        }
    }

    // ===== 读写入口与阈值加成 =====

    public int kuang() {
        return kuang;
    }

    /** 增加狂暴值，已在上限时忽略并返回 false。 */
    public boolean addKuang(int amount) {
        if (amount <= 0) {
            return false;
        }
        if (kuang >= KUANG_MAX) {
            return false;
        }
        kuang = Math.min(KUANG_MAX, kuang + amount);
        return true;
    }

    public boolean addKuang() {
        return addKuang(1);
    }

    public void clearKuang() {
        kuang = 0;
    }

    public void setKuang(int value) {
        kuang = Math.clamp(value, 0, KUANG_MAX);
    }

    public boolean hasSelfHeal() {
        return kuang >= LAYER_SELF_HEAL;
    }

    public boolean hasSlowImmunity() {
        return kuang >= LAYER_SLOW_IMMUNE;
    }

    public boolean hasResistance() {
        return kuang >= LAYER_RESISTANCE;
    }

    public double attackTrueDamage() {
        if (kuang >= LAYER_TRUE_DAMAGE_HIGH) {
            return TRUE_DAMAGE_HIGH;
        }
        if (kuang >= LAYER_TRUE_DAMAGE_LOW) {
            return TRUE_DAMAGE_LOW;
        }
        return 0d;
    }

    /** 结算一次成功攻击带来的狂暴层数与 1、4、7、15、20 层攻击加成。 */
    public void applyAttackBonuses(Player attacker, Player victim) {
        if (attacker == null) {
            return;
        }
        if (kuang >= LAYER_SELF_HEAL) {
            healSelf(attacker, ATTACK_SELF_HEAL);
        }
        if (kuang >= LAYER_ENERGY_GAIN && energy != null) {
            energy.increase(ATTACK_ENERGY_GAIN);
        }
        if (kuang >= LAYER_SANTE_GAIN && sante != null) {
            sante.increase(ATTACK_SANTE_GAIN);
        }
        if (victim != null && vitals != null) {
            double extra = attackTrueDamage();
            if (extra > 0d) {
                vitals.trueDamage(victim, attacker, extra);
            }
        }
        addKuang();
    }

    // ===== 光环、暴走与环绕粒子 =====

    private void refreshLayerAuras(Player owner) {
        if (kuang >= LAYER_RESISTANCE && buff != null) {
            buff.applyPotionEffect(PotionEffectType.RESISTANCE, RESISTANCE_REFRESH_TICKS, RESISTANCE_AMPLIFIER);
        }
    }

    /** 移除玩家身上的缓慢效果，神罚等自技能定身由对应技能每刻写回。 */
    private void stripSlowness(Player owner) {
        if (owner.hasPotionEffect(PotionEffectType.SLOWNESS)) {
            owner.removePotionEffect(PotionEffectType.SLOWNESS);
        }
    }

    // ===== 暴走判定 =====

    /** 高于 60 层时每秒执行暴走死亡判定（基础 10%，每层加 1%），触发后清零狂暴。 */
    private void rollOverloadDeath(Player owner) {
        if (kuang <= OVERLOAD_THRESHOLD) {
            return;
        }
        int percent = Math.clamp(kuang - OVERLOAD_THRESHOLD + 9, 10, 100);
        if (java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= percent) {
            return;
        }
        if (vitals != null) {
            double health = Math.max(owner.getHealth(), 0d);
            vitals.trueDamage(owner, owner, health + 1000d);
        }
        clearKuang();
    }

    // ===== 回复、粒子与 HUD =====

    /** 通过生命组件按当前上限回复自身生命。 */
    private void healSelf(Player owner, double amount) {
        if (vitals == null || owner == null || amount <= 0d) {
            return;
        }
        vitals.heal(owner, amount);
    }

    /** 绘制脚底逐颗叠高的狂暴环绕红石粒子，30 层封顶。 */
    private void drawRageOrbit(Player owner) {
        int particles = orbitParticleCount(kuang);
        if (particles <= 0) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }
        orbitPhase += 0.16d;
        if (orbitPhase > Math.PI * 2d) {
            orbitPhase -= Math.PI * 2d;
        }
        Location center = owner.getLocation().clone();
        MatinaRageVfx.rageOrbit(world, center, particles,
                orbitPhase, ORBIT_RADIUS, ORBIT_STEP_Y);
    }

    /** 计算当前狂暴层数对应的环绕粒子数量，30 层封顶为 15 颗。 */
    public static int orbitParticleCount(int kuang) {
        int capped = Math.min(Math.max(0, kuang), ORBIT_FULL_LAYER);
        return capped / ORBIT_LAYERS_PER_PARTICLE;
    }

    /** 计算当前狂暴层数对应的环绕粒子最高高度，30 层封顶为 2 格。 */
    public static double orbitTopHeight(int kuang) {
        int particles = orbitParticleCount(kuang);
        return particles <= 0 ? 0d : (particles - 1) * ORBIT_STEP_Y;
    }

    public static int orbitFullLayer() {
        return ORBIT_FULL_LAYER;
    }

    public static int orbitMaxParticles() {
        return ORBIT_MAX_PARTICLES;
    }

    // ===== ActionBar 进度条 =====

    /** 计算 60 层前已填充的进度格数，每 5 层 1 格，满 12 格。 */
    public static int barFilled(int kuang) {
        int layers = Math.clamp(kuang, 0, OVERLOAD_THRESHOLD);
        return layers / LAYERS_PER_BAR_SEGMENT;
    }

    public static boolean isOverloadDisplay(int kuang) {
        return kuang > OVERLOAD_THRESHOLD;
    }

    /** 构建 ActionBar 进度条，60 层前为红灰分段，60 层后切换为随帧闪动的红色乱码。 */
    public static Component barComponent(int kuang, int frame) {
        Component bar = Component.text("[").color(BAR_DIM_COLOR);
        if (isOverloadDisplay(kuang)) {
            for (int index = 0; index < BAR_SEGMENTS; index++) {
                bar = bar.append(Component.text(String.valueOf(garbleChar(frame, index)))
                        .color(GARBLE_COLORS[index % GARBLE_COLORS.length])
                        .decorate(TextDecoration.BOLD));
            }
        } else {
            int filled = barFilled(kuang);
            for (int index = 0; index < BAR_SEGMENTS; index++) {
                boolean on = index < filled;
                Component slot = Component.text("#").color(on ? NamedTextColor.RED : BAR_DIM_COLOR);
                if (on) {
                    slot = slot.decorate(TextDecoration.BOLD);
                }
                bar = bar.append(slot);
            }
        }
        return bar.append(Component.text("]").color(BAR_DIM_COLOR));
    }

    private static char garbleChar(int frame, int index) {
        int state = frame * 0x9E3779B9 + index * 1103515245 + 0x632BE5AB;
        state ^= (state >>> 16);
        int pick = state & Integer.MAX_VALUE;
        return GARBLE_CHARS.charAt(pick % GARBLE_CHARS.length());
    }

    /** 构建整行 ActionBar 文本，60 层后追加暴走标记。 */
    public static Component hudComponent(int kuang, int frame) {
        int clamped = Math.clamp(kuang, 0, KUANG_MAX);
        Component text = Component.text("狂暴 ").color(NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD)
                .append(Component.text(clamped + "/" + KUANG_MAX).color(NamedTextColor.RED).decorate(TextDecoration.BOLD))
                .append(Component.text(" ").color(NamedTextColor.GRAY))
                .append(barComponent(clamped, frame));
        if (isOverloadDisplay(clamped)) {
            text = text.append(Component.text(" 暴走").color(NamedTextColor.DARK_RED).decorate(TextDecoration.BOLD));
        }
        return text;
    }

    private void publishHud(Player owner) {
        owner.sendActionBar(hudComponent(kuang, garbleFrame++));
    }

    // ===== 操作面与读口 =====

    /** 组件操作面，支持 {@code value}、{@code add}、{@code set}、{@code clear} 与 {@code tags}。 */
    @Override
    public String onOperationCommand(String payload) {
        if (payload == null) {
            return null;
        }
        String[] tokens = payload.trim().split("\\s+");
        if (tokens.length == 0 || tokens[0].isEmpty()) {
            return null;
        }
        switch (tokens[0]) {
            case "value" -> {
                return tokens.length == 1 ? Integer.toString(kuang) : null;
            }
            case "tags" -> {
                if (tokens.length != 1) {
                    return null;
                }
                StringBuilder tags = new StringBuilder();
                if (kuang >= LAYER_SELF_HEAL) tags.append("heal8,");
                if (kuang >= LAYER_ENERGY_GAIN) tags.append("energy1,");
                if (kuang >= LAYER_SANTE_GAIN) tags.append("sante5,");
                if (kuang >= LAYER_SLOW_IMMUNE) tags.append("slowImmune,");
                if (attackTrueDamage() > 0d) tags.append("trueDamage").append((int) attackTrueDamage()).append(',');
                if (kuang >= LAYER_RESISTANCE) tags.append("resistance2,");
                if (tags.length() == 0) {
                    return "none";
                }
                tags.setLength(tags.length() - 1);
                return tags.toString();
            }
            case "add", "set" -> {
                if (tokens.length != 2) {
                    return null;
                }
                int amount = parseNonNegative(tokens[1]);
                if (amount < 0) {
                    return null;
                }
                if ("add".equals(tokens[0])) {
                    addKuang(amount);
                } else {
                    setKuang(amount);
                }
                return Integer.toString(kuang);
            }
            case "clear" -> {
                if (tokens.length != 1) {
                    return null;
                }
                clearKuang();
                return Integer.toString(kuang);
            }
            default -> {
                return null;
            }
        }
    }

    private static int parseNonNegative(String token) {
        try {
            int value = Integer.parseInt(token);
            return value >= 0 ? value : -1;
        } catch (NumberFormatException notANumber) {
            return -1;
        }
    }

    public boolean overloaded() {
        return kuang > OVERLOAD_THRESHOLD;
    }

    public String hudText() {
        return PlainTextComponentSerializer.plainText().serialize(hudComponent(kuang, garbleFrame));
    }

    /** 构建供主武器 lore 显示的狂暴层数文本行。 */
    public static Component loreLineFor(int kuang) {
        return Component.text("狂暴：" + kuang + " 层").color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                .append(Component.text(kuang > OVERLOAD_THRESHOLD ? "（暴走判定中）" : "")
                        .color(NamedTextColor.DARK_RED));
    }
}
