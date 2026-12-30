package com.shadowHunterRolesPlugin.roleComponent.custom.tremble;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackModifiers;
import com.shadowHunterRolesPlugin.roleComponent.builtin.attack.AttackPower;
import com.shadowHunterRolesPlugin.roleComponent.builtin.cooldown.SkillCooldownAccelerator;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 「震颤」技能之一：**哭嚎**（僵尸头图标）。
 *
 * <h2>行为（需求逐条）</h2>
 * <ol>
 *   <li>左键 / 右键 / Q：引导 {@value #CHANNEL_TICKS} 刻（0.8 秒，**不减速**）；</li>
 *   <li>随后嚎叫 {@value #HOWL_TICKS} 刻（2 秒），嚎叫期间自身缓慢 4（amplifier 3，持续刷新）；</li>
 *   <li>引导开始到技能结束：禁用技能与主武器（{@code state.lockFor(56)}，结束 {@code unlock()}）；</li>
 *   <li>每 {@value #HOP_INTERVAL_TICKS} 刻（0.2 秒）对 r={@value #RADIUS} 内敌人结算：
 *       <b>在哭嚎定向锥内</b>（与 {@code TrembleVfx#howlCone} 同一几何）⇒ 缓慢 3 +
 *       −{@value #SAN_REDUCE_PER_HOP} 特殊值 + {@value #EXPLOSION_RATIO} 爆炸物伤害 + 颤栗；
 *       <b>锥外</b> ⇒ 伤害降为每 {@value #OUTSIDE_HOP_DIVISOR} 跳一次（0.4 秒一跳），不挂缓慢 3；</li>
 *   <li>从嚎叫开始就在范围内、直到结束仍在范围内的敌人：结束时额外受
 *       {@value #FULL_HEAR_SPECIAL_RATIO} 特殊值伤害 + 颤栗（用 {@link #fullHear} 去重/淘汰）；</li>
 *   <li>嚎叫期间范围内所有友军（**自己也算**）：8 秒基础攻击力 +1 / 基础特殊值攻击力 +1、
 *       速度 II；每 0.2 秒回复 2 点特殊值；每 0.5 秒尝试给其正在冷却的技能各退 0.2 秒；</li>
 *   <li>结束：{@code unlock()}，然后才 {@code startCooldown(20 秒)}（不在 onCast 就起正式 CD）。</li>
 * </ol>
 *
 * <h2>口径申报</h2>
 * <ul>
 *   <li><b>冷却在技能完全结束后才起算</b>：onCast 里只 {@code lockFor(56)} + 自身状态挡重复施放，
 *       冷却要等 {@link #finishHowl(Player)} 才 {@code startCooldown(400)}；</li>
 *   <li><b>"全程听完"是集合淘汰语义</b>：嚎叫开始那一 tick 把范围内敌人 UUID 放进 {@link #fullHear}，
 *       之后每个伤害跳 {@code retainAll(本跳仍在范围内的敌人)} —— 离开范围 / 死亡者一旦被淘汰，
 *       即使之后回到范围内也不再享额外 10 点特殊值；</li>
 *   <li><b>友军判定</b> = 不敌对（{@link FactionComponent#isHostileTo(UUID)} 为 false），自己恒算友军；
 *       攻击力修正走 {@link AttackModifiers}（同 sourceKey 刷新不叠层），速度走
 *       {@link BuffComponent#applyPotionEffectTo(Player, PotionEffectType, int, int)}（交给目标自己的账本）；</li>
 *   <li><b>跨实例技能 CD 加速</b> = {@link SkillCooldownAccelerator#accelerateSkills(UUID, int)}，
 *       只影响对方**正在冷却**的技能；</li>
 *   <li><b>中途死亡 / 掉线</b> ⇒ 直接收拾状态并解锁，**不给冷却**（技能没有真的结束），
 *       与马提娜「神罚」的 abort 口径一致。</li>
 * </ul>
 */
public class TrembleHowlSkill extends Skill {

    /** 本组件的登记 id（装配点 {@code RoleLoader} 读它）。 */
    public static final String ID = "tremble_howl";

    /** 冷却（刻）—— 需求 20 秒，**技能完全结束后**才起算。 */
    public static final int COOLDOWN_TICKS = 400;

    /** 引导时长（刻）—— 需求 0.8 秒。 */
    public static final int CHANNEL_TICKS = 16;

    /** 嚎叫时长（刻）—— 需求 2 秒。 */
    public static final int HOWL_TICKS = 40;

    /** 整段技能时长 = 引导 + 嚎叫；技能锁就锁这么久（需求明写 56）。 */
    public static final int LOCK_TICKS = CHANNEL_TICKS + HOWL_TICKS;

    /** 嚎叫范围半径（需求 r=12）。 */
    public static final double RADIUS = 12.0d;

    /** 每 0.2 秒 = 4 刻一跳。 */
    public static final int HOP_INTERVAL_TICKS = 4;

    /** 锥内敌人的缓慢等级（缓慢 3 ⇒ amplifier 2）。 */
    public static final int CONE_SLOWNESS_AMPLIFIER = 2;

    /** 锥内缓慢的刷新时长（0.4 秒；每跳刷新 ⇒ 离开锥后最多再慢 0.4 秒）。 */
    public static final int CONE_SLOWNESS_TICKS = 8;

    /** 锥外伤害节拍：每 2 跳结算一次 ⇒ 0.4 秒一跳。 */
    public static final int OUTSIDE_HOP_DIVISOR = 2;

    /** 锥内判定的高度容差（格）。 */
    public static final double CONE_VERTICAL_TOLERANCE = 3.0d;

    /** 每跳对每个敌人扣的特殊值（需求 2 点；固定面值，不走攻击力公式）。 */
    public static final int SAN_REDUCE_PER_HOP = 2;

    /** 每跳对每个敌人的爆炸物伤害倍率（需求 1 点 ⇒ 10 × 0.1）。 */
    public static final double EXPLOSION_RATIO = 0.1d;

    /** 「全程听完」额外特殊值伤害倍率（需求 10 点 ⇒ 5 × 2.0）。 */
    public static final double FULL_HEAR_SPECIAL_RATIO = 2.0d;

    /** 友军基础攻击力 / 基础特殊值攻击力加成（需求各 +1）。 */
    public static final double FRIEND_ATTACK_BONUS = 1.0d;

    /** 友军攻击力加成与速度 II 的持续时间（需求 8 秒）。 */
    public static final int FRIEND_BUFF_TICKS = 160;

    /** 友军速度等级（速度 II ⇒ amplifier 1）。 */
    public static final int FRIEND_SPEED_AMPLIFIER = 1;

    /** 友军每跳回复的特殊值（需求每 0.2 秒 2 点）。 */
    public static final int FRIEND_SAN_REGEN_PER_HOP = 2;

    /** 技能 CD 加速间隔（需求每 0.5 秒 = 10 刻尝试一次）。 */
    public static final int CD_ACCEL_INTERVAL_TICKS = 10;

    /** 每次 CD 加速的刻数（需求 0.2 秒 = 4 刻）。 */
    public static final int CD_ACCEL_TICKS = 4;

    /** 自身缓慢等级（需求缓慢 4 ⇒ amplifier 3）。 */
    public static final int SELF_SLOWNESS_AMPLIFIER = 3;

    /** 自身缓慢的刷新时长（每 2 刻重刷；给 8 刻冗余）。 */
    public static final int SELF_SLOWNESS_REFRESH_TICKS = 8;

    /** 友军攻击力修正的来源键（同一来源覆盖写 ⇒ 刷新不叠层）。 */
    public static final String SOURCE_KEY_ATTACK = "tremble_howl_ally_attack";
    public static final String SOURCE_KEY_SPECIAL = "tremble_howl_ally_special";

    private static final int PHASE_IDLE = 0;
    private static final int PHASE_CHANNEL = 1;
    private static final int PHASE_HOWL = 2;

    private SanTEComponent sante;
    private BuffComponent buff;
    private FactionComponent faction;
    private TrembleStateComponent state;

    /** 0 空闲 / 1 引导 / 2 嚎叫。 */
    private int phase;

    /** 同一 tick 的去重（可放置物品右键会补发一个 LEFT_CLICK ⇒ 一次输入只认一次）。 */
    private int lastTriggerTick = Integer.MIN_VALUE;

    /** 引导已过刻数。 */
    private int channelTicks;

    /** 嚎叫已过刻数。 */
    private int howlTicks;

    /** 「全程听到」的敌人 UUID 集合（每跳淘汰离开范围 / 死亡者）。 */
    private final Set<UUID> fullHear = new HashSet<>();

    public TrembleHowlSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 技能描述符（无参构造，栏位由装配点 {@code setSlot(1)} 指定）。 */
    public static final class Specification extends Skill.Specification<TrembleHowlSkill> {

        public Specification() {
            super(Component.text("哭嚎"),
                    List.of(
                            Component.text("引导 0.8 秒（不减速），随后嚎叫 2 秒"),
                            Component.text("引导开始到结束禁用技能与主武器；嚎叫期间自身缓慢 IV"),
                            Component.text("嚎叫锥内（朝向前方）：每 0.2 秒 ")
                                    .append(AttackPower.damageText("2 特殊值", AttackPower.Kind.SPECIAL, 0.4d))
                                    .append(Component.text(" + "))
                                    .append(AttackPower.damageText("1 点爆炸物伤害",
                                            AttackPower.Kind.EXPLOSION, EXPLOSION_RATIO))
                                    .append(Component.text(" + 颤栗，并缓慢 3")),
                            Component.text("锥外敌人：伤害降为每 0.4 秒一跳"),
                            Component.text("全程听完嚎叫的敌人结束时额外受 ")
                                    .append(AttackPower.baseOnlyDamageText("10 点特殊值伤害",
                                            AttackPower.Kind.SPECIAL, FULL_HEAR_SPECIAL_RATIO))
                                    .append(Component.text(" + 颤栗")),
                            Component.text("友军（含自己）：8 秒 基础攻击力 +1、基础特殊值攻击力 +1、速度 II"),
                            Component.text("友军每 0.2 秒回复 2 点特殊值；每 0.5 秒使冷却中的技能各退 0.2 秒"),
                            Component.text("冷却 20 秒（技能完全结束后开始）")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.ZOMBIE_HEAD);
            requires(VitalsComponent.class)
                    .requires(SanTEComponent.class)
                    .requires(FactionComponent.class)
                    .requires(BuffComponent.class)
                    .requires(TrembleStateComponent.class);
        }

        @Override
        public TrembleHowlSkill create(String id, ComponentServicesPort services) {
            return new TrembleHowlSkill(id, services, this);
        }
    }

    // ───────── 生命周期 ─────────

    @Override
    public void start() {
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        state = svc().components().get(TrembleStateComponent.class);
    }

    @Override
    public void stop() {
        if (phase != PHASE_IDLE && state != null) {
            state.unlock();
        }
        clearSelfSlowness();
        phase = PHASE_IDLE;
        channelTicks = 0;
        howlTicks = 0;
        fullHear.clear();
        sante = null;
        buff = null;
        faction = null;
        state = null;
    }

    /** 现在允许施放吗？引导 / 嚎叫中由 {@code phase} 挡；技能锁由共享状态给。 */
    @Override
    protected boolean canUse() {
        if (phase != PHASE_IDLE) {
            return false;
        }
        if (state != null && state.isLocked()) {
            return false;
        }
        return buff == null || buff.canCastSkill();
    }

    /** 引导那 0.8 秒显示青「引导中」。 */
    @Override
    public boolean isChannelling() {
        return phase == PHASE_CHANNEL && (buff == null || buff.canCastSkill());
    }

    /** 嚎叫那 2 秒显示金「使用中 + 倒计时」（不再沿用「引导中」）。 */
    @Override
    public boolean isActivePhase() {
        return phase == PHASE_HOWL && (buff == null || buff.canCastSkill());
    }

    @Override
    public int activeRemainingTicks() {
        return Math.max(0, HOWL_TICKS - howlTicks);
    }

    /** 本技能 0 耗能。 */
    @Override
    protected int currentEnergy() {
        return 0;
    }

    // ───────── 施放 ─────────

    @Override
    public void onCast(CastSignal signal) {
        if (signal == null) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || state == null || !canUse() || isCoolingDown()) {
            return;
        }
        int triggerTick = Bukkit.getCurrentTick();
        if (lastTriggerTick != Integer.MIN_VALUE && triggerTick - lastTriggerTick <= 1) {
            return;     // 同一次右键可能补发 LEFT_CLICK ⇒ 同一 tick 只认一次
        }
        lastTriggerTick = triggerTick;
        phase = PHASE_CHANNEL;
        channelTicks = 0;
        howlTicks = 0;
        fullHear.clear();
        // 引导开始到技能结束：技能 + 主武器全锁；结束才 unlock
        state.lockFor(LOCK_TICKS);

        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 1.0f, 0.8f);
            world.playSound(owner.getLocation(), Sound.ENTITY_ZOMBIE_AMBIENT, 1.0f, 0.5f);
            spawnChannelBreath(world, owner.getLocation(), Bukkit.getCurrentTick());
        }
    }

    // ───────── 每刻 ─────────

    @Override
    public void update() {
        if (phase == PHASE_IDLE) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            abort();
            return;
        }
        if (phase == PHASE_CHANNEL) {
            tickChannel(owner);
        } else {
            tickHowl(owner);
        }
    }

    /** 引导 0.8 秒：不减速，只少量收束粒子 + 充能音；到期进入嚎叫。 */
    private void tickChannel(Player owner) {
        channelTicks++;
        World world = owner.getWorld();
        if (world != null && channelTicks % 2 == 0) {
            spawnChannelBreath(world, owner.getLocation(), Bukkit.getCurrentTick());
            if (channelTicks % 4 == 0) {
                world.playSound(owner.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.5f, 1.4f);
            }
        }
        if (channelTicks >= CHANNEL_TICKS) {
            beginHowl(owner);
        }
    }

    /** 引导结束 = 嚎叫开始：吼叫音效 + 一圈冲击波 + 立即给友军第一帧增益。 */
    private void beginHowl(Player owner) {
        phase = PHASE_HOWL;
        howlTicks = 0;
        World world = owner.getWorld();
        if (world != null) {
            world.playSound(owner.getLocation(), Sound.ENTITY_WARDEN_ROAR, 1.2f, 0.8f);
            world.playSound(owner.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 0.6f);
            spawnHowlOpen(world, owner.getLocation(), Bukkit.getCurrentTick());
        }
        // 嚎叫第一刻就给友军攻击/速度增益（不含 +2 特殊值：那条只按每 0.2 秒的节拍发）
        refreshFriends(owner, owner.getLocation(), false);
    }

    /** 嚎叫每刻：自身缓慢 4 刷新 / 每 0.2 秒一跳 / 每 0.5 秒 CD 加速 / 到期收工。 */
    private void tickHowl(Player owner) {
        howlTicks++;
        if (buff != null) {
            buff.applyPotionEffect(PotionEffectType.SLOWNESS, SELF_SLOWNESS_REFRESH_TICKS,
                    SELF_SLOWNESS_AMPLIFIER);
        }
        World world = owner.getWorld();
        if (howlTicks == 1) {
            snapshotFullHear(owner);
        }
        if (howlTicks % HOP_INTERVAL_TICKS == 0) {
            howlHop(owner);
        }
        if (howlTicks % CD_ACCEL_INTERVAL_TICKS == 0) {
            accelerateFriends(owner);
        }
        if (world != null && howlTicks % 2 == 0) {
            spawnHowlAmbience(world, owner.getLocation(), howlTicks,
                    owner.getEyeLocation().getDirection());
        }
        if (howlTicks >= HOWL_TICKS) {
            finishHowl(owner);
        }
    }

    // ───────── 嚎叫结算 ─────────

    /** 嚎叫开始那一 tick 的「首批听众」快照。 */
    private void snapshotFullHear(Player owner) {
        Location center = owner.getLocation();
        for (Player victim : center.getNearbyPlayers(RADIUS)) {
            if (!isEnemy(owner, victim)) {
                continue;
            }
            fullHear.add(victim.getUniqueId());
        }
    }

    /**
     * 一跳（每 0.2 秒）：r=12 内敌人结算 ——
     * <b>定向锥内</b>：缓慢 3 + −2 特殊值 + 1 点爆炸物伤害 + 颤栗（每跳都结算）；
     * <b>锥外</b>：只每 2 跳（0.4 秒）结算一次同样的伤害，且不挂缓慢 3。
     * 同时淘汰「全程听完」里离开范围 / 死亡者，并给范围内友军刷新增益。
     */
    private void howlHop(Player owner) {
        Location center = owner.getLocation();
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        Vector facing = owner.getEyeLocation().getDirection();
        boolean outsideDamageTick = howlTicks % (HOP_INTERVAL_TICKS * OUTSIDE_HOP_DIVISOR) == 0;
        Set<UUID> present = new HashSet<>();
        for (Player victim : center.getNearbyPlayers(RADIUS)) {
            if (!isEnemy(owner, victim)) {
                continue;
            }
            UUID id = victim.getUniqueId();
            present.add(id);    // 「全程听完」只看是否在 r12 内，与锥内/锥外伤害节拍无关
            boolean inCone = TrembleVfx.inHowlCone(center, facing, victim.getLocation(),
                    RADIUS, CONE_VERTICAL_TOLERANCE);
            if (inCone) {
                victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS,
                        CONE_SLOWNESS_TICKS, CONE_SLOWNESS_AMPLIFIER, false, true, true));
            } else if (!outsideDamageTick) {
                continue;   // 锥外：伤害降为 0.4 秒一跳（每 2 跳结算一次）
            }
            if (sante != null) {
                sante.decreaseSanTE(id, SAN_REDUCE_PER_HOP);
            }
            TrembleDamage.explosion(owner, victim, EXPLOSION_RATIO);
            TrembleChillPassive.chill(victim, owner);
            // 每跳的"声音砸在身上"：三缕魂火绕身体向上旋出（角度随刻前进 ⇒ 不在同一点叠粒）
            double spin = howlTicks * 0.7d + (id.hashCode() & 31);
            for (int k = 0; k < 3; k++) {
                double a = spin + k * (Math.PI * 2d / 3d);
                Location wisp = victim.getLocation().clone()
                        .add(Math.cos(a) * 0.45d, 0.9d + k * 0.35d, Math.sin(a) * 0.45d);
                world.spawnParticle(Particle.SOUL, wisp, 1, 0d, 0d, 0d, 0.01d);
            }
        }
        // 淘汰：只有本跳仍在范围内的敌人才能保留「全程听完」资格
        fullHear.retainAll(present);

        refreshFriends(owner, center, true);
        // 友军共鸣：每 0.8 秒给范围内的友军头顶补一圈绕转幽响尘（buff 生效的可视指示）
        if (howlTicks % 16 == 0) {
            for (Player friend : center.getNearbyPlayers(RADIUS)) {
                if (isOnlineAlive(friend) && !isEnemy(owner, friend)) {
                    TrembleVfx.allyResonance(world, friend.getLocation(), Bukkit.getCurrentTick());
                }
            }
        }
        world.playSound(center, Sound.ENTITY_ZOMBIE_AMBIENT, 0.7f, 0.55f);
        // 地面脉冲环：半径随嚎叫进度外推 ⇒ 每跳的环都比上一跳更靠外
        TrembleVfx.howlRingPulse(world, center, howlTicks, RADIUS * 0.35d
                + (howlTicks / (double) HOWL_TICKS) * RADIUS * 0.55d);
    }

    /** 嚎叫期间友军增益：攻击/特殊值 +1（刷新不叠层）、速度 II、+2 特殊值。 */
    private void refreshFriends(Player owner, Location center, boolean includeSante) {
        int now = Bukkit.getCurrentTick();
        Set<UUID> handled = new HashSet<>();
        for (Player friend : center.getNearbyPlayers(RADIUS)) {
            if (!isOnlineAlive(friend) || owner.equals(friend)) {
                continue;
            }
            if (faction != null && faction.isHostileTo(friend.getUniqueId())) {
                continue;
            }
            grantFriendBuff(friend, now, includeSante);
            handled.add(friend.getUniqueId());
        }
        // 自己也算友军（范围内列表通常也含自己，这里做兜底去重）
        if (!handled.contains(owner.getUniqueId())) {
            grantFriendBuff(owner, now, includeSante);
        }
    }

    /** 给一个友军写增益（固定 sourceKey ⇒ 每次刷新覆盖，不会叠层）。 */
    private void grantFriendBuff(Player friend, int now, boolean includeSante) {
        UUID id = friend.getUniqueId();
        int until = now + FRIEND_BUFF_TICKS;
        AttackModifiers.set(id, SOURCE_KEY_ATTACK, AttackModifiers.Type.ATTACK_MODIFIER,
                AttackPower.Kind.PHYSICAL, FRIEND_ATTACK_BONUS, until);
        AttackModifiers.set(id, SOURCE_KEY_SPECIAL, AttackModifiers.Type.ATTACK_MODIFIER,
                AttackPower.Kind.SPECIAL, FRIEND_ATTACK_BONUS, until);
        if (buff != null) {
            buff.applyPotionEffectTo(friend, PotionEffectType.SPEED, FRIEND_BUFF_TICKS,
                    FRIEND_SPEED_AMPLIFIER);
        }
        if (includeSante && sante != null) {
            sante.increaseSanTE(id, FRIEND_SAN_REGEN_PER_HOP);
        }
    }

    /** 每 0.5 秒：范围内友军（含自己）正在冷却的技能各退 0.2 秒。 */
    private void accelerateFriends(Player owner) {
        Location center = owner.getLocation();
        if (center.getWorld() == null) {
            return;
        }
        Set<UUID> handled = new HashSet<>();
        for (Player friend : center.getNearbyPlayers(RADIUS)) {
            if (!isOnlineAlive(friend)) {
                continue;
            }
            if (!owner.equals(friend) && faction != null && faction.isHostileTo(friend.getUniqueId())) {
                continue;
            }
            SkillCooldownAccelerator.accelerateSkills(friend.getUniqueId(), CD_ACCEL_TICKS);
            handled.add(friend.getUniqueId());
        }
        if (!handled.contains(owner.getUniqueId())) {
            SkillCooldownAccelerator.accelerateSkills(owner.getUniqueId(), CD_ACCEL_TICKS);
        }
    }

    /**
     * 收工：先结算「全程听完」的额外特殊值伤害，再解锁、最后才起正式冷却（20 秒）。
     */
    private void finishHowl(Player owner) {
        Location center = owner.getLocation();
        World world = center.getWorld();
        int special = AttackPower.baseOnlySpecial(FULL_HEAR_SPECIAL_RATIO);
        for (UUID id : new HashSet<>(fullHear)) {
            Player victim = Bukkit.getPlayer(id);
            if (!isOnlineAlive(victim) || !isEnemy(owner, victim)) {
                continue;
            }
            if (world == null || !world.equals(victim.getWorld())
                    || victim.getLocation().distanceSquared(center) > RADIUS * RADIUS) {
                continue;
            }
            if (sante != null) {
                sante.decreaseSanTE(id, special);
            }
            TrembleChillPassive.chill(victim, owner);
            if (world != null) {
                // 全程听完者：一圈幽响塌缩砸进身体（声音落在人身上的可视化）
                TrembleVfx.convergeShell(world, victim.getLocation(), 0.9d,
                        Bukkit.getCurrentTick() * 0.6d);
            }
        }
        if (world != null) {
            world.playSound(center, Sound.ENTITY_WARDEN_SONIC_BOOM, 1.0f, 0.7f);
            world.playSound(center, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 0.55f);
            spawnHowlClose(world, center);
        }
        clearSelfSlowness();
        if (state != null) {
            state.unlock();
        }
        phase = PHASE_IDLE;
        channelTicks = 0;
        howlTicks = 0;
        fullHear.clear();
        // 需求：技能完全结束后才进 CD
        startCooldown(COOLDOWN_TICKS);
    }

    /** 中途被打断（死亡 / 掉线）：收拾状态、解锁，但不给冷却。 */
    private void abort() {
        clearSelfSlowness();
        if (state != null) {
            state.unlock();
        }
        phase = PHASE_IDLE;
        channelTicks = 0;
        howlTicks = 0;
        fullHear.clear();
    }

    // ───────── 表现（全部走地脉 TrembleVfx：几何随刻演化，不原地叠粒） ─────────

    /** 引导期：呼吸式塌缩壳（大地在吸气）。 */
    private static void spawnChannelBreath(World world, Location center, int tick) {
        TrembleVfx.channelBreath(world, center, tick, 1.9d);
    }

    /** 嚎叫期间：拧着前进的定向声波锥（地面脉冲环由每跳的 {@code howlRingPulse} 单独推进）。 */
    private static void spawnHowlAmbience(World world, Location center, int tick, Vector facing) {
        TrembleVfx.howlCone(world, center, facing, tick, RADIUS);
    }

    /** 嚎叫开始：吸气完成 → 一次塌缩 + 冲击环。 */
    private static void spawnHowlOpen(World world, Location center, int tick) {
        TrembleVfx.convergeShell(world, center, 2.2d, tick * 0.6d);
        TrembleVfx.seismicRing(world, center, 3.2d, tick * 0.4d);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, center.clone().add(0d, 0.5d, 0d), 1);
    }

    /** 嚎叫收尾：三层塌缩 + 白热闪 + 最后的大号地面环（全部由 TrembleVfx 编排）。 */
    private static void spawnHowlClose(World world, Location center) {
        TrembleVfx.howlFinale(world, center, RADIUS);
    }

    private void clearSelfSlowness() {
        if (buff != null) {
            buff.removePotionEffect(PotionEffectType.SLOWNESS);
        }
    }

    // ───────── 工具 ─────────

    /** 敌人 = 在线活着、创造/旁观除外、且阵营敌对。 */
    private boolean isEnemy(Player owner, Player candidate) {
        return candidate != null
                && !candidate.equals(owner)
                && isOnlineAlive(candidate)
                && faction != null
                && faction.isHostileTo(candidate.getUniqueId());
    }

    /** 在线且活着（创造 / 旁观者不参与伤害与减速）。 */
    private static boolean isOnlineAlive(Player player) {
        return player != null
                && player.isOnline()
                && !player.isDead()
                && player.getHealth() > 0d
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
    }
}
