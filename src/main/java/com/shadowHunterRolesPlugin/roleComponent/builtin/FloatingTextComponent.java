package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 悬浮文本被动组件，基于 {@link com.shadowHunterRolesPlugin.core.util.TextUtil} 在空闲、施法、受击、击杀与低血量时生成角色台词。
 * <p>每刻由 {@link #update()} 统一推进对象池与空闲计时，并在 {@link #stop()} 时清理展示实体。
 */
public class FloatingTextComponent extends PassiveSkill {

    public static final String ID = "floatingText";

    public static final String MOMENT_IDLE = "idle";

    public static final String MOMENT_CAST = "cast";

    public static final String MOMENT_HURT = "hurt";

    public static final String MOMENT_KILL = "kill";

    public static final String MOMENT_LOW_HP = "lowhp";

    public static final String MOMENT_SPAWN = "spawn";

    private static final double RADIUS_MIN = 0.9d;

    private static final double RADIUS_MAX = 1.8d;

    private static final double HEIGHT_MIN = 1.1d;

    private static final double HEIGHT_MAX = 2.2d;

    private static final int IDLE_INTERVAL_TICKS = 45;

    private static final int IDLE_JITTER_TICKS = 40;

    private static final int IDLE_QUIET_TICKS = 60;

    private static final double LOW_HP_RATIO = 0.35d;

    private static final int STAY_TICKS = -1;

    private static final int SPEED = 80;

    private static final double CAST_GROUND_OFFSET = 5d;

    private TextUtil.Pool pool;

    private TextUtil.Lexicon lexicon;

    private final Random random = new Random();

    private VitalsComponent.DamagedListener damagedEntry;

    private VitalsComponent.PlayerKilledListener killedEntry;

    private int tickCounter;

    private int lastCombatTick;

    private int nextIdleTick;

    private boolean started;

    public FloatingTextComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ===== 生命周期 =====

    /** 创建文本池并订阅受伤与击杀事件。 */
    @Override
    public void start() {
        this.pool = TextUtil.newPool(this);
        this.lexicon = lexicon();
        this.lastCombatTick = 0;
        int firstInterval = Math.max(1, idleIntervalTicks());
        int firstJitter = Math.max(0, idleJitterTicks());
        this.nextIdleTick = firstInterval + (firstJitter > 0 ? random.nextInt(firstJitter) : 0);
        registerDamagedListener();
        registerKillListener();
        this.started = true;

        say(self(), MOMENT_SPAWN, null);
    }

    /** 关闭文本池回收全部展示实体并撤销事件订阅。 */
    @Override
    public void stop() {
        this.started = false;
        unregisterDamagedListener();
        unregisterKillListener();
        if (pool != null) {
            pool.close();
            pool = null;
        }
    }

    /** 每刻推进存活文本动画并检测空闲与低血量触发。 */
    @Override
    public void update() {
        if (!started || pool == null) {
            return;
        }
        tickCounter++;
        pool.tick();

        Player self = self();
        if (self == null || !self.isOnline()) {
            return;
        }
        if (!idleEnabled()) {
            return;
        }

        boolean quiet = tickCounter - lastCombatTick >= IDLE_QUIET_TICKS;
        if (quiet && tickCounter >= nextIdleTick) {
            int interval = Math.max(1, idleIntervalTicks());
            int jitter = Math.max(0, idleJitterTicks());
            boolean roll = random.nextDouble() < Math.max(0d, Math.min(1d, idleChance()));
            if (roll && say(self, MOMENT_IDLE, null)) {
                nextIdleTick = tickCounter + interval + (jitter > 0 ? random.nextInt(jitter) : 0);
            } else {
                nextIdleTick = tickCounter + interval;
            }
        }
    }

    // ===== 对外触发接口 =====

    /** 发射一条指定时刻的悬浮文本，{@code text} 为空时从词库随机抽取。 */
    public boolean say(Player who, String moment, String text) {
        return say(who, moment, text, null, null);
    }

    /** 施法时按配置连续排队发射 1 到 3 句台词。 */
    public int onCast(Player who) {
        return sayBurst(who, MOMENT_CAST, castBurstMin(), castBurstMax(), castBurstGapTicks());
    }

    protected int castBurstMin() {
        return 1;
    }

    protected int castBurstMax() {
        return 3;
    }

    protected int castBurstGapTicks() {
        return TextUtil.SEQUENCE_GAP_TICKS;
    }

    /** 发射一条可覆写样式与缩放的悬浮文本。 */
    public boolean say(Player who, String moment, String text,
                       TextUtil.Style styleOverride, Float scaleOverride) {
        if (!started || pool == null || who == null) {
            return false;
        }
        String key = moment == null ? MOMENT_IDLE : moment;
        String content = (text == null || text.isBlank()) ? lexiconNow().pick(key, random) : text;
        if (content == null || content.isBlank()) {
            return false;
        }
        TextUtil.Style style = styleOverride != null ? styleOverride : styleFor(key);
        float scale = scaleOverride != null ? scaleOverride : scaleFor(key);
        int speed = speedFor(key);
        TextUtil.Look look = lookFor(key);

        boolean emitted;
        if (style == TextUtil.Style.GROUND_SMASH || style == TextUtil.Style.MITA_SCROLL) {
            emitted = TextUtil.emitOnGround(pool, who, key, content, style, look,
                    groundOffsetFor(key), RADIUS_MIN, RADIUS_MAX, HEIGHT_MIN, HEIGHT_MAX,
                    speed, STAY_TICKS, scale);
        } else {
            emitted = TextUtil.emit(pool, who, key, content, style, look,
                    RADIUS_MIN, RADIUS_MAX, HEIGHT_MIN, HEIGHT_MAX,
                    speed, STAY_TICKS, scale);
        }

        if (emitted && isCombatMoment(key)) {
            lastCombatTick = tickCounter;
        }
        return emitted;
    }

    /** 从词库随机抽取若干不重复台词按间隔排队播放。 */
    public int sayBurst(Player who, String moment, int minLines, int maxLines, int gapTicks) {
        if (!started || pool == null || who == null) {
            return 0;
        }
        String key = moment == null ? MOMENT_IDLE : moment;
        List<String> candidates = lexiconNow().candidates(key);
        if (candidates.isEmpty()) {
            return 0;
        }
        int lo = Math.max(1, minLines);
        int hi = Math.max(lo, maxLines);
        int want = lo + (hi > lo ? random.nextInt(hi - lo + 1) : 0);
        want = Math.min(want, candidates.size());

        List<String> picked = pickDistinct(candidates, want);
        if (picked.isEmpty()) {
            return 0;
        }

        TextUtil.Style style = styleFor(key);
        TextUtil.Look look = lookFor(key);
        double groundOffset = (style == TextUtil.Style.GROUND_SMASH || style == TextUtil.Style.MITA_SCROLL)
                ? groundOffsetFor(key) : 0d;
        int speed = speedFor(key);
        int queued = TextUtil.emitSequence(pool, who, key, picked, style, look,
                groundOffset, speed, gapTicks);
        if (queued > 0 && isCombatMoment(key)) {
            lastCombatTick = tickCounter;
        }
        return queued;
    }

    private List<String> pickDistinct(List<String> candidates, int n) {
        List<String> pool = new ArrayList<>(candidates);
        List<String> out = new ArrayList<>();
        int take = Math.min(Math.max(0, n), pool.size());
        for (int i = 0; i < take; i++) {
            out.add(pool.remove(random.nextInt(pool.size())));
        }
        return out;
    }

    private void registerDamagedListener() {
        if (damagedEntry != null) {
            return;
        }
        VitalsComponent vitals = getComponent(VitalsComponent.class);
        if (vitals == null) {
            return;
        }
        damagedEntry = vitals.addDamagedListener(this, event -> onDamaged(event.source(), event.amount()));
    }

    private void unregisterDamagedListener() {
        if (damagedEntry == null) {
            return;
        }
        VitalsComponent vitals = getComponent(VitalsComponent.class);
        if (vitals != null) {
            vitals.removeDamagedListener(damagedEntry);
        }
        damagedEntry = null;
    }

    /** 受到伤害结算后的观察钩子，子类可覆写。 */
    protected void onDamaged(Player source, double amount) {
        if (!started || pool == null) {
            return;
        }
        Player self = self();
        if (self == null) {
            return;
        }
        if (random.nextDouble() < Math.max(0d, Math.min(1d, hurtChance()))) {
            say(self, MOMENT_HURT, null);
        }
        if (lowHpEnabled() && isLowHp(self)) {
            say(self, MOMENT_LOW_HP, null);
        }
    }

    private void registerKillListener() {
        if (killedEntry != null) {
            return;
        }
        VitalsComponent vitals = getComponent(VitalsComponent.class);
        if (vitals == null) {
            return;
        }
        Player self = self();
        killedEntry = vitals.addPlayerKilledListener(this, event -> {
            if (!started) {
                return;
            }
            if (self != null && event.getKiller() != self) {
                return;
            }
            say(self(), MOMENT_KILL, null);
        });
    }

    private void unregisterKillListener() {
        if (killedEntry == null) {
            return;
        }
        VitalsComponent vitals = getComponent(VitalsComponent.class);
        if (vitals != null) {
            vitals.removePlayerKilledListener(killedEntry);
        }
        killedEntry = null;
    }

    // ===== 可覆写配置 =====

    /** 返回静态台词词库，默认为空。 */
    protected TextUtil.Lexicon lexicon() {
        return TextUtil.Lexicon.of(Map.of());
    }

    /** 返回当前时刻实际使用的词库，默认复用缓存词库，需要按状态动态切换台词的子类可覆写。 */
    protected TextUtil.Lexicon lexiconNow() {
        return lexicon != null ? lexicon : lexicon();
    }

    /** 返回指定时刻的文本动画风格。 */
    protected TextUtil.Style styleFor(String moment) {
        return switch (moment == null ? "" : moment) {
            case MOMENT_CAST -> TextUtil.STYLE_EMPHASIS;
            case MOMENT_HURT -> TextUtil.STYLE_GLITCH;
            case MOMENT_KILL -> TextUtil.STYLE_BURST;
            case MOMENT_LOW_HP -> TextUtil.STYLE_GLITCH;
            case MOMENT_SPAWN -> TextUtil.STYLE_WHISPER;
            default -> TextUtil.STYLE_CALM;
        };
    }

    /** 返回指定时刻的文本缩放倍率。 */
    protected float scaleFor(String moment) {
        return switch (moment == null ? "" : moment) {
            case MOMENT_CAST, MOMENT_KILL -> 1.15f;
            default -> 1.0f;
        };
    }

    /** 返回指定时刻的弹出速度，数值越大逐字间隔越短。 */
    protected int speedFor(String moment) {
        return SPEED;
    }

    /** 返回指定时刻的文本外观配置。 */
    protected TextUtil.Look lookFor(String moment) {
        return TextUtil.Look.PLAIN;
    }

    /** 返回落地样式相对基准点的起始高度。 */
    protected double groundOffsetFor(String moment) {
        return CAST_GROUND_OFFSET;
    }

    protected boolean idleEnabled() {
        return true;
    }

    protected int idleIntervalTicks() {
        return IDLE_INTERVAL_TICKS;
    }

    protected int idleJitterTicks() {
        return IDLE_JITTER_TICKS;
    }

    protected double idleChance() {
        return 1.0d;
    }

    protected double hurtChance() {
        return 1.0d;
    }

    protected boolean lowHpEnabled() {
        return true;
    }

    private Player self() {
        try {
            return svc().self().player();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isCombatMoment(String moment) {
        return MOMENT_CAST.equals(moment) || MOMENT_HURT.equals(moment)
                || MOMENT_KILL.equals(moment) || MOMENT_LOW_HP.equals(moment);
    }

    private static boolean isLowHp(Player player) {
        double max = player.getAttribute(Attribute.MAX_HEALTH) == null
                ? 20d
                : player.getAttribute(Attribute.MAX_HEALTH).getValue();
        return max > 0d && player.getHealth() / max <= LOW_HP_RATIO;
    }

    // ===== 描述符 =====

    /** 悬浮文本组件描述符，子类需保留自类型泛型参数以正确推导提供类型。 */
    public static class Specification<T extends FloatingTextComponent>
            extends PassiveSkill.Specification<T> {

        public Specification(Component displayName, List<Component> description) {
            super(displayName, description);
        }

        @Override
        @SuppressWarnings("unchecked")
        public T create(String id, ComponentServicesPort services) {
            return (T) createComponent(id, services);
        }

        protected FloatingTextComponent createComponent(String id, ComponentServicesPort services) {
            return new FloatingTextComponent(id, services, this);
        }
    }

    protected static TextUtil.Lexicon lexiconOf(Object... pairs) {
        return TextUtil.lexiconOf(pairs);
    }
}
