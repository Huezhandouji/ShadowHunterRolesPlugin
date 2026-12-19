package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;

/**
 * 「特克」二技能「落岳」，两段式释放，首次跃起 15 格后进入免摔伤且带抗性 II 的原版重力下落，空中再次释放切换为 3.5 格每刻加速下落。
 * <p>必须完全落地（脚格为空且下方紧邻实心方块）才对半径 5 格敌人造成 15 点物理伤害、1 秒眩晕与 1 层真理，落地或收尾后进入 12 秒冷却。
 */
public class TekYueSkill extends Skill {

    public static final String ID = "tekYueSkill";

    // ===== 数值常量 =====

    private static final double LEAP_HEIGHT = 15d;

    private static final int LEVITATION_TICKS = 4;

    private static final String LEVITATION_SECONDS = "0.2";

    private static final int RISE_TICKS = LEVITATION_TICKS;

    private static final double RISE_PER_TICK = LEAP_HEIGHT / RISE_TICKS;

    /** 下落期间维持抗性提升 II（增幅 1），第一档下落完全交给原版重力。 */

    private static final int RESISTANCE_AMPLIFIER = 1;

    /** 下落期间抗性 II 的短刷新时长（刻），落地后快速自然消散。 */
    private static final int RESISTANCE_REFRESH_DURATION_TICKS = 4;

    private static final double FALL_FAST_PER_TICK = 3.5d;

    private static final String FALL_FAST_SECONDS = "0.2";

    private static final int FALL_FAST_TICKS = (int) Math.ceil(LEAP_HEIGHT / FALL_FAST_PER_TICK);

    private static final double IMPACT_RADIUS = 5d;

    private static final double IMPACT_DAMAGE = 15d;

    private static final int STUN_TICKS = 20;

    private static final String STUN_SECONDS = "1";

    private static final int STUN_SLOWNESS_AMPLIFIER = 255;

    private static final int COOLDOWN_TICKS = 240;

    private static final String COOLDOWN_SECONDS = "12";

    private static final int ENERGY_COST = 0;

    /** 下落段兜底超时（刻），仅用于虚空或卡块时无伤害收工。 */
    private static final int FALL_GUARD_TICKS = 100;

    private VitalsComponent vitals;
    private BuffComponent buff;
    private TaskComponent timer;
    private HotbarRenderComponent render;
    private TekDestinyPassive destiny;

    // ===== 运行期状态 =====

    /** 两段式技能运行阶段，分别为空闲、跃起、正常重力下落与加速下落。 */
    enum Phase { IDLE, RISING, FALLING_NORMAL, FALLING_FAST }

    private Phase phase = Phase.IDLE;

    /** 根据当前阶段计算一次释放后的下一阶段（空中状态切入加速下落，已在加速时幂等）。 */
    static Phase phaseAfterCast(Phase current) {
        if (current == Phase.IDLE) {
            return Phase.RISING;
        }
        return Phase.FALLING_FAST;
    }

    private int phaseTicks;

    private Location leapOrigin;

    private ScheduledHandle levitationCancelTask;

    private double phase05;

    public TekYueSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<TekYueSkill> {

        public Specification() {
            super(Component.text("落岳"),
                    List.of(Component.text("释放：跃起 " + (int) LEAP_HEIGHT + " 格（利用 "
                                    + LEVITATION_SECONDS + " 秒漂浮）后正常原版下落"),
                            Component.text("下落期间获得抗性提升 II"),
                            Component.text("在空中再次释放：改为加速下落"),
                            Component.text("下落完毕后技能进入冷却，对落地范围内（r = "
                                    + (int) IMPACT_RADIUS + "）所有敌人造成 "
                                    + (int) IMPACT_DAMAGE + " 点物理伤害与 " + STUN_SECONDS + " 秒眩晕"),
                            Component.text("落地位置产生爆炸粒子，同时叠加一层「真理」"),
                            Component.text("冷却 " + COOLDOWN_SECONDS + " 秒")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.TUFF);
            requires(VitalsComponent.class).requires(BuffComponent.class)
                    .requires(TaskComponent.class).requires(HotbarRenderComponent.class)
                    .requires(TekDestinyPassive.class).requires(FactionComponent.class);
        }

        @Override
        public TekYueSkill create(String id, ComponentServicesPort services) {
            return new TekYueSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        timer = svc().components().get(TaskComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
        destiny = svc().components().get(TekDestinyPassive.class);
    }

    @Override
    public void stop() {
        if (levitationCancelTask != null) {
            levitationCancelTask.cancel();
            levitationCancelTask = null;
        }
        phase = Phase.IDLE;
        phaseTicks = 0;
        leapOrigin = null;
    }

    /** 两段式施放入口，地面起跳进入正常下落，空中再按切为加速下落，冷却推迟至下落结算后启动。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || vitals == null || buff == null || !buff.canCastSkill()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Phase next = phaseAfterCast(phase);

        if (next == phase) {
            return;
        }

        if (next == Phase.RISING) {
            if (isCoolingDown()) {
                return;
            }
            startLeap(owner, world);
            return;
        }

        accelerateFall(owner);
    }

    /** 第一次释放起跳，施加漂浮并进入 {@link Phase#RISING}。 */
    private void startLeap(Player owner, World world) {
        buff.applyPotionEffect(PotionEffectType.LEVITATION.createEffect(LEVITATION_TICKS, 4));
        levitationCancelTask = timer.addScheduleLater(this, LEVITATION_TICKS, () -> {
            Player p = svc().self().player();
            if (p != null) {
                p.removePotionEffect(PotionEffectType.LEVITATION);
            }
        });

        leapOrigin = owner.getLocation().clone();
        phase = Phase.RISING;
        phaseTicks = 0;
        phase05 = 0d;

        TekSound.yueLeapSound(world, owner.getLocation());
        repaint();
    }

    /** 切换至加速下落，若仍在上升则先撤除漂浮并重置下落起点。 */
    private void accelerateFall(Player owner) {
        boolean wasRising = phase == Phase.RISING;

        owner.removePotionEffect(PotionEffectType.LEVITATION);
        if (levitationCancelTask != null) {
            levitationCancelTask.cancel();
            levitationCancelTask = null;
        }

        phase = Phase.FALLING_FAST;
        phaseTicks = 0;
        if (wasRising) {
            leapOrigin = owner.getLocation().clone();
        }

        World world = owner.getWorld();
        if (world != null) {
            TekSound.yueAccelerateSound(world, owner.getLocation());
        }
        repaint();
    }

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || phase == Phase.IDLE) {
            return;
        }
        if (owner.isDead() || owner.getHealth() <= 0d) {
            phase = Phase.IDLE;
            phaseTicks = 0;
            leapOrigin = null;
            repaint();
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            phase = Phase.IDLE;
            return;
        }
        phase05 += 0.5d;
        phaseTicks++;

        owner.setFallDistance(0f);

        if (phase == Phase.RISING) {
            Location current = owner.getLocation();
            double nextY = current.getY() + RISE_PER_TICK;
            double ceilingY = (leapOrigin != null ? leapOrigin.getY() : current.getY()) + LEAP_HEIGHT;
            if (phaseTicks >= RISE_TICKS || nextY >= ceilingY) {
                if (nextY > ceilingY) {
                    nextY = ceilingY;
                }
                Location at = current.clone();
                at.setY(nextY);
                owner.teleport(at);
                phase = Phase.FALLING_NORMAL;
                phaseTicks = 0;
                return;
            }
            Location at = current.clone();
            at.setY(nextY);
            owner.teleport(at);
            TekVfx.leapColumn(world, owner.getLocation());
            return;
        }

        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.RESISTANCE.createEffect(
                    RESISTANCE_REFRESH_DURATION_TICKS, RESISTANCE_AMPLIFIER));
        }

        Location current = owner.getLocation();

        if (phase == Phase.FALLING_NORMAL) {
            if (isFullyLanded(current)) {
                impact(owner, current);
                return;
            }
            if (phaseTicks >= FALL_GUARD_TICKS) {
                endWithoutImpact(owner);
            }
            return;
        }

        double groundY = groundLevelY(current);
        double nextY = current.getY() - FALL_FAST_PER_TICK;

        if (nextY <= groundY) {
            Location landing = current.clone();
            landing.setY(groundY);
            owner.teleport(landing);

            if (isFullyLanded(landing)) {
                impact(owner, landing);
                return;
            }
            if (phaseTicks >= FALL_GUARD_TICKS) {
                endWithoutImpact(owner);
            }
            return;
        }

        Location at = current.clone();
        at.setY(nextY);
        owner.teleport(at);
        TekVfx.dashTrail(world, owner.getLocation(), 0.3d);
    }

    /** 从指定位置脚下一格起向下扫描首个实心方块顶面 Y，整列无实心方块时返回世界最低高度。 */
    private static double groundLevelY(Location from) {
        World world = from.getWorld();
        if (world == null) {
            return from.getY();
        }
        int bx = from.getBlockX();
        int bz = from.getBlockZ();
        return groundLevelY(from.getBlockY() - 1, world.getMinHeight(),
                by -> world.getBlockAt(bx, by, bz).getBoundingBox().getVolume() > 0d);
    }

    /** 从 {@code startBlockY} 向下扫描首个实心方块并返回其顶面 Y，无实心方块时返回 {@code minY}。 */
    static double groundLevelY(int startBlockY, int minY, java.util.function.IntPredicate solidAt) {
        for (int by = startBlockY; by >= minY; by--) {
            if (solidAt.test(by)) {
                return by + 1d;
            }
        }
        return minY;
    }

    /** 判断玩家是否完全落地，要求脚所在格非实心且紧邻下方格实心。 */
    static boolean isFullyLanded(boolean feetBlockSolid, boolean belowBlockSolid) {
        return !feetBlockSolid && belowBlockSolid;
    }

    private static boolean isFullyLanded(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        boolean feetSolid = at.getBlock().getBoundingBox().getVolume() > 0d;
        boolean belowSolid = at.clone().subtract(0d, 1d, 0d).getBlock()
                .getBoundingBox().getVolume() > 0d;
        return isFullyLanded(feetSolid, belowSolid);
    }

    /** 无法安全落地时结束技能并启动冷却，不结算落地攻击。 */
    private void endWithoutImpact(Player owner) {
        phase = Phase.IDLE;
        phaseTicks = 0;
        World world = owner != null ? owner.getWorld() : null;
        if (world != null) {
            TekSound.yueAbortSound(world, owner.getLocation());
        }
        startCooldown();
        repaint();
    }

    private void impact(Player owner, Location landing) {
        World world = landing.getWorld();
        phase = Phase.IDLE;
        phaseTicks = 0;

        if (world != null) {
            TekVfx.impactBurst(world, landing.clone().add(0d, 0.05d, 0d), IMPACT_RADIUS, phase05);
            TekSound.yueImpactSound(world, landing);
        }

        for (Player victim : landing.getNearbyPlayers(IMPACT_RADIUS)) {
            if (victim == null || victim.equals(owner) || !isAlive(victim)) {
                continue;
            }
            if (!svc().components().get(FactionComponent.class).isHostileTo(victim.getUniqueId())) {
                continue;
            }
            vitals.physicalDamage(victim, owner, IMPACT_DAMAGE);
            applyStun(victim);
            if (destiny != null) {
                destiny.onHit(victim);
            } else {
                TekTruth.addOne(victim.getUniqueId());
            }
        }

        startCooldown();
        repaint();
    }

    /** 对命中目标直接施加缓慢 255、失明与黑暗以等价实现 1 秒眩晕。 */
    private void applyStun(Player victim) {
        victim.addPotionEffect(PotionEffectType.SLOWNESS.createEffect(
                STUN_TICKS, STUN_SLOWNESS_AMPLIFIER));
        victim.addPotionEffect(PotionEffectType.BLINDNESS.createEffect(STUN_TICKS, 1));
        victim.addPotionEffect(PotionEffectType.DARKNESS.createEffect(STUN_TICKS, 1));
    }

    private void repaint() {
        if (render != null) {
            render.markDirty();
        }
    }

    public boolean isAirborne() {
        return phase != Phase.IDLE;
    }

    public String phaseName() {
        return phase.name().toLowerCase(java.util.Locale.ROOT);
    }

    public boolean isAccelerating() {
        return phase == Phase.FALLING_FAST;
    }

    static double fallFastPerTickForTest() {
        return FALL_FAST_PER_TICK;
    }

    static int resistanceAmplifierForTest() {
        return RESISTANCE_AMPLIFIER;
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    // ===== 物品外观 =====

    /** 构建技能物品，跃起与下落期间常亮附魔光效提示可再次按键加速。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (stack == null) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (phase != Phase.IDLE) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
            return stack;
        }
        if (!isCoolingDown() && canUse() && currentEnergy() < getEnergyCost()) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    protected boolean canUse() {
        return buff != null && buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }
}
