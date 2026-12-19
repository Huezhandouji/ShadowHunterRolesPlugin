package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * 「芹泽沙耶香」二技能「瞬影连斩」，消耗 5 点能量在 0.15 秒内突进 6 格并斩击路径敌人（12 物理、4 失衡），命中回复 6 生命与 1 点笼手充能并在 3 秒内可连续刷新至多 4 次（共 5 段，每段递增 1 真伤与 2 失衡）。
 * <p>每次使用后武装主武器 5 秒防御居合窗口，防御居合触发后下一段突进优先锁定该敌人方向。
 */
public class SayakaFlashSlashSkill extends Skill {

    public static final String ID = "sayaka_flash_slash_skill";

    // ===== 数值常量 =====

    public static final double DASH_DISTANCE = 6.0d;

    public static final int DASH_TICKS = 3;

    public static final double SLASH_RANGE = DASH_DISTANCE + 1.0d;

    public static final double SLASH_LATERAL = 1.5d;

    public static final double SLASH_VERTICAL = 2.5d;

    public static final double BASE_PHYSICAL = 12d;

    public static final int BASE_IMBALANCE = 4;

    public static final int IMBALANCE_STEP = 2;

    public static final int TRUE_STEP = 1;

    public static final double HIT_HEAL = 6d;

    public static final int CHAIN_MAX_CASTS = 5;

    public static final int REFRESH_WINDOW_TICKS = 60;

    public static final int COOLDOWN_TICKS = 400;

    public static final int ENERGY_COST = 5;

    private static final double SAMPLE_STEP = 0.4d;

    // ===== 协作组件 =====

    private VitalsComponent vitals;
    private EnergyComponent energy;
    private BuffComponent buff;
    private FactionComponent faction;
    private SayakaGauntletPassive passive;
    private SayakaBladeMainWeapon weapon;
    private SayakaFloatingTextComponent voice;
    private HotbarRenderComponent render;

    // ===== 运行期状态 =====

    private int chainCasts;

    private int refreshWindowUntil;

    private int dashRemaining;

    private Location dashFrom;
    private Location dashTo;
    private Location dashLast;

    private List<Player> pendingHits = new ArrayList<>();
    private int pendingCastIndex;

    private String lastRenderSignature = "";

    public SayakaFlashSlashSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<SayakaFlashSlashSkill> {

        public Specification() {
            super(Component.text("瞬影连斩"),
                    List.of(Component.text("向指定方向 0.15 秒突进并斩击：路径敌人 12 点物理伤害 + 4 点失衡积累"),
                            Component.text("命中：回复 6 生命、获得 1 点笼手充能；3 秒内可再次使用（每段 +1 真伤 / +2 失衡）"),
                            Component.text("最多连续刷新 4 次（共 5 段），第 4 次刷新后立即进入冷却；未命中即进入冷却"),
                            Component.text("每次使用后 5 秒内持续防御判定：被敌人攻击触发一次居合（每次刷新后仅一次）"),
                            Component.text("居合完成后可直接锁定敌人方向（下一次突进朝它）；冷却 20 秒，每次消耗 5 能量")),
                    COOLDOWN_TICKS,
                    ENERGY_COST,
                    Material.IRON_SWORD);
            requires(VitalsComponent.class)
                    .requires(EnergyComponent.class).requires(BuffComponent.class)
                    .requires(FactionComponent.class).requires(SayakaGauntletPassive.class)
                    .requires(SayakaBladeMainWeapon.class).requires(SayakaFloatingTextComponent.class);
        }

        @Override
        public SayakaFlashSlashSkill create(String id, ComponentServicesPort services) {
            return new SayakaFlashSlashSkill(id, services, this);
        }
    }

    // ===== 每刻推进 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        energy = svc().components().get(EnergyComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        passive = svc().components().get(SayakaGauntletPassive.class);
        weapon = svc().components().get(SayakaBladeMainWeapon.class);
        voice = svc().components().get(SayakaFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        chainCasts = 0;
        refreshWindowUntil = 0;
        clearDash();
        lastRenderSignature = "";
    }

    @Override
    public void stop() {
        chainCasts = 0;
        refreshWindowUntil = 0;
        clearDash();
        vitals = null;
        energy = null;
        buff = null;
        faction = null;
        passive = null;
        weapon = null;
        voice = null;
        render = null;
    }

    @Override
    public void update() {
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead() || owner.getHealth() <= 0d) {
            chainCasts = 0;
            refreshWindowUntil = 0;
            clearDash();
            return;
        }
        int now = Bukkit.getCurrentTick();
        advanceDash(owner, now);
        if (dashRemaining == 0 && chainCasts > 0 && now > refreshWindowUntil && !isCoolingDown()) {
            endChain(true);
        }
        requestRenderIfChanged();
    }

    /** 分 3 刻插值推进突进位移，到位后结算本段伤害与连段状态。 */
    private void advanceDash(Player owner, int now) {
        if (dashRemaining <= 0 || dashFrom == null || dashTo == null) {
            return;
        }
        dashRemaining--;
        double progress = 1d - dashRemaining / (double) DASH_TICKS;
        Location at = dashFrom.clone().add(dashTo.toVector().subtract(dashFrom.toVector()).multiply(progress));
        Location previous = dashLast == null ? dashFrom.clone() : dashLast.clone();
        owner.teleport(at);
        owner.setFallDistance(0f);
        if (owner.getWorld() != null) {
            SayakaVfx.dashTrail(owner.getWorld(), previous, at, passive == null ? 0 : passive.charges());
        }
        dashLast = at.clone();
        if (dashRemaining == 0) {
            List<Player> hits = pendingHits;
            int castIndex = pendingCastIndex;
            clearDash();
            resolveChain(owner, hits, castIndex, now);
        }
    }

    private void clearDash() {
        dashRemaining = 0;
        dashFrom = null;
        dashTo = null;
        dashLast = null;
        pendingHits = new ArrayList<>();
        pendingCastIndex = 0;
    }

    // ===== 施放与结算 =====

    /** 发动一段连斩突进，优先朝向防御居合锁定的敌人并在 3 刻位移结束后结算命中。 */
    @Override
    public void onCast(CastSignal signal) {
        Player owner = svc().self().player();
        if (owner == null || !canUse() || isCoolingDown() || dashRemaining > 0) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (chainCasts > 0 && now > refreshWindowUntil) {
            endChain(true);     
            return;
        }
        if (energy == null || energy.current() < ENERGY_COST || !energy.tryConsume(ENERGY_COST)) {
            SayakaSound.grenadeDenied(owner.getWorld(), owner.getLocation());
            if (voice != null) {
                voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_ENERGY_OUT);
            }
            return;
        }
        Vector axis = null;
        if (weapon != null) {
            Player locked = weapon.lockedEnemy(now);
            if (locked != null) {
                axis = horizontal(locked.getLocation().toVector()
                        .subtract(owner.getLocation().toVector()));
            }
        }
        if (axis == null) {
            axis = horizontal(owner.getEyeLocation().getDirection());
        }
        if (axis == null) {
            axis = horizontal(owner.getFacing().getDirection());
        }
        if (axis == null) {
            axis = new Vector(1d, 0d, 0d);
        }
        List<Player> hits = collectHits(owner, axis);
        int castIndex = chainCasts;
        if (voice != null && castIndex == 0) {
            voice.saySkill(owner, SayakaFloatingTextComponent.MOMENT_CHAIN_FIRST);
        }
        Location from = owner.getLocation().clone();
        Location destination = dashDestination(from, axis, DASH_DISTANCE);
        SayakaSound.dash(owner.getWorld(), from);
        if (destination == null) {
            resolveChain(owner, hits, castIndex, now);
            return;
        }
        dashFrom = from;
        dashTo = destination;
        dashLast = from.clone();
        dashRemaining = DASH_TICKS;
        pendingHits = hits;
        pendingCastIndex = castIndex;
        SayakaVfx.dashTrail(owner.getWorld(), from, destination, passive == null ? 0 : passive.charges());
    }

    /** 结算路径命中伤害、回血充能与续段窗口，未命中或达第 5 段时进入冷却。 */
    private void resolveChain(Player owner, List<Player> hits, int castIndex, int now) {
        for (Player victim : hits) {
            if (vitals != null) {
                vitals.physicalDamage(victim, owner, BASE_PHYSICAL);
                double extraTrue = chainTrue(castIndex);
                if (extraTrue > 0d) {
                    vitals.trueDamage(victim, owner, extraTrue);
                }
            }
            SayakaImbalance.add(victim.getUniqueId(), chainImbalance(castIndex), now, owner.getUniqueId());
            victim.setNoDamageTicks(0);
        }
        if (!hits.isEmpty()) {
            if (vitals != null) {
                vitals.heal(owner, HIT_HEAL);
            }
            if (passive != null && passive.tryAddCharge()) {
                SayakaVfx.chargeStored(owner.getWorld(), owner.getLocation(), false);
                SayakaSound.chargeStored(owner.getWorld(), owner.getLocation(), false);
            }
            SayakaSound.chainHit(owner.getWorld(), owner.getLocation(), castIndex);
            if (voice != null && castIndex > 0) {
                if (castIndex >= CHAIN_MAX_CASTS - 1) {
                    voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_CHAIN_FINAL);
                } else {
                    voice.saySpecial(owner, SayakaFloatingTextComponent.MOMENT_CHAIN_REFRESH);
                }
            }
            if (weapon != null) {
                weapon.armDefenseWindow(now);
            }
            chainCasts++;
            if (chainContinues(chainCasts)) {
                refreshWindowUntil = now + REFRESH_WINDOW_TICKS;
            } else {
                endChain(true);     
            }
        } else {
            SayakaSound.chainMissed(owner.getWorld(), owner.getLocation());
            endChain(true);
        }
    }

    private void endChain(boolean cooldown) {
        chainCasts = 0;
        refreshWindowUntil = 0;
        if (cooldown) {
            startCooldown(COOLDOWN_TICKS);
        }
        requestRenderIfChanged();
    }

    private List<Player> collectHits(Player owner, Vector axis) {
        List<Player> hits = new ArrayList<>();
        Location origin = owner.getLocation();
        if (origin.getWorld() == null) {
            return hits;
        }
        for (Player candidate : origin.getNearbyPlayers(SLASH_RANGE + 2.0d)) {
            if (candidate == null || candidate.equals(owner) || !isAlive(candidate) || !isHostile(candidate)) {
                continue;
            }
            Location t = candidate.getLocation();
            if (insideSlashCorridor(t.getX() - origin.getX(), t.getZ() - origin.getZ(), t.getY() - origin.getY(),
                    axis.getX(), axis.getZ())) {
                hits.add(candidate);
            }
        }
        return hits;
    }

    private static Location dashDestination(Location origin, Vector axis, double distance) {
        if (origin == null || origin.getWorld() == null || axis == null) {
            return null;
        }
        Location best = null;
        for (double t = SAMPLE_STEP; t <= distance + 1.0E-6d; t += SAMPLE_STEP) {
            Location candidate = origin.clone().add(axis.clone().multiply(t));
            if (isStandable(candidate)) {
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isStandable(Location at) {
        if (at == null || at.getWorld() == null) {
            return false;
        }
        Block feet = at.getBlock();
        Block head = at.clone().add(0d, 1d, 0d).getBlock();
        return feet.isPassable() && head.isPassable();
    }

    // ===== 纯函数 =====

    /** 计算第 {@code castIndex} 段（从 0 起）的失衡积累。 */
    public static int chainImbalance(int castIndex) {
        int k = Math.max(0, Math.min(castIndex, CHAIN_MAX_CASTS - 1));
        return BASE_IMBALANCE + IMBALANCE_STEP * k;
    }

    /** 计算第 {@code castIndex} 段（从 0 起）的额外真实伤害。 */
    public static int chainTrue(int castIndex) {
        int k = Math.max(0, Math.min(castIndex, CHAIN_MAX_CASTS - 1));
        return TRUE_STEP * k;
    }

    public static boolean chainContinues(int castsResolved) {
        return castsResolved < CHAIN_MAX_CASTS;
    }

    public static double dashProgress(int elapsedTicks) {
        if (elapsedTicks <= 0) {
            return 0d;
        }
        return Math.min(1d, elapsedTicks / (double) DASH_TICKS);
    }

    public static boolean insideSlashCorridor(double dx, double dz, double dy, double axisX, double axisZ) {
        double along = dx * axisX + dz * axisZ;
        if (along < 0d || along > SLASH_RANGE) {
            return false;
        }
        double lateral = Math.abs(dx * axisZ - dz * axisX);
        if (lateral > SLASH_LATERAL) {
            return false;
        }
        return Math.abs(dy) <= SLASH_VERTICAL;
    }

    // ===== 外观与工具 =====

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return energy != null ? energy.current() : getEnergyCost();
    }

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        boolean energyLack = !isCoolingDown() && canUse() && currentEnergy() < getEnergyCost();
        if (energyLack) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
        } else if (chainCasts > 0) {
            meta.displayName(getDisplayName().color(NamedTextColor.RED).decorate(TextDecoration.BOLD)
                    .append(Component.text(" 连斩x" + chainCasts, NamedTextColor.RED, TextDecoration.BOLD)));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    private void requestRenderIfChanged() {
        if (render == null) {
            return;
        }
        String signature = chainCasts + "/" + isCoolingDown();
        if (!signature.equals(lastRenderSignature)) {
            lastRenderSignature = signature;
            render.requestRepaint();
        }
    }

    private static Vector horizontal(Vector vector) {
        if (vector == null) {
            return null;
        }
        Vector flat = new Vector(vector.getX(), 0d, vector.getZ());
        if (flat.lengthSquared() < 1.0E-6d) {
            return null;
        }
        return flat.normalize();
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d;
    }

    private boolean isHostile(Player player) {
        return faction == null || faction.isHostileTo(player.getUniqueId());
    }
}
