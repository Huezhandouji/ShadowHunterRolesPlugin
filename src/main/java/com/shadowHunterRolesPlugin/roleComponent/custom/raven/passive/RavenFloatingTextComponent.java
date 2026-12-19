package com.shadowHunterRolesPlugin.roleComponent.custom.raven.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.raven.mainWeapon.RavenRevolverMainWeapon;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 「绯红渡鸦」的悬浮文本台词库，以干脆稳定的指挥语气区分 15 种文本风格，全组加粗且缩放不低于 {@value #MIN_SCALE}。
 * <p>击杀台词通过 {@link #lexiconNow()} 按普通击杀、空中击杀与击杀充能三组动态切换，避免重复订阅触发。
 */
public class RavenFloatingTextComponent extends FloatingTextComponent {

    public static final String ID = "raven_floating_text";

    // ===== 台词时刻 =====

    public static final String MOMENT_MELEE_HIT = "raven_melee_hit";

    public static final String MOMENT_SHOT_HIT = "raven_shot_hit";

    public static final String MOMENT_SKILL_DASH = "raven_skill_dash";

    public static final String MOMENT_SKILL_MOBILITY = "raven_skill_mobility";

    public static final String MOMENT_SKILL_DEADEYE = "raven_skill_deadeye";

    public static final String MOMENT_SKILL_SOMERSAULT = "raven_skill_somersault";

    public static final String MOMENT_HOVER = "raven_hover";

    public static final String MOMENT_LANDING = "raven_landing";

    public static final String MOMENT_CONTROLLED = "raven_controlled";

    public static final String MOMENT_RELOAD = "raven_reload";

    public static final String MOMENT_NO_TARGET = "raven_no_target";

    public static final String MOMENT_DEATH = "raven_death";

    // ===== 节奏与配色 =====

    public static final float MIN_SCALE = 1.30f;

    public static final int COMBAT_LINE_GAP_TICKS = 20;

    public static final int HOVER_LINE_INTERVAL_TICKS = 80;

    private static final int HOVER_LINE_JITTER_TICKS = 60;

    private static final int CRIMSON = 0xC81A2E;

    private static final int GOLD = 0xFFC24A;

    private static final int AMBER = 0xFF9A2E;

    private static final int PALE = 0xF2F2F8;

    private static final int STEEL = 0xB0BAC6;

    private static final int SLATE = 0x8A93A6;

    private static final int DEEP_RED = 0x8C1220;

    // ===== 运行期状态 =====

    private int lastCombatLineTick = -1000;

    private int nextHoverLineTick = -1;

    private boolean weaponBusyLastTick;

    private boolean castReadyLastTick;

    private boolean controlSeenClosed;

    private boolean deathSaid;

    public RavenFloatingTextComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ===== 外部触发入口 =====

    /** 播放技能台词，一次连说 1 到 2 句并与命中台词共用节流。 */
    public int saySkill(Player who, String moment) {
        if (moment == null) {
            return 0;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (now - lastCombatLineTick < COMBAT_LINE_GAP_TICKS) {
            return 0;       
        }
        lastCombatLineTick = now;
        return sayBurst(who, moment, 1, 2, castBurstGapTicks());
    }

    /** 播放单句状态或命中台词，自带内部节流避免高频刷屏。 */
    public boolean saySpecial(Player who, String moment) {
        if (moment == null) {
            return false;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (now - lastCombatLineTick < COMBAT_LINE_GAP_TICKS) {
            return false;
        }
        lastCombatLineTick = now;
        return say(who, moment, null);
    }

    // ===== 每刻观察 =====

    /** 每刻观察浮空状态、主武器换弹或空仓边沿与解控边沿，随后委托基类处理空闲台词。 */
    @Override
    public void update() {
        Player me = me();
        if (me != null && me.isOnline()) {
            observeHover(me);
            observeWeaponBusy(me);
            observeControlReleased(me);
        }
        super.update();
    }

    private void observeHover(Player me) {
        RavenAirMobilityPassive flight = findComponent(RavenAirMobilityPassive.class);
        if (flight == null || !flight.isHovering()) {
            nextHoverLineTick = -1;     
            return;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (nextHoverLineTick < 0) {
            nextHoverLineTick = now + HOVER_LINE_INTERVAL_TICKS + 1;
            say(me, MOMENT_HOVER, null);
            return;
        }
        if (now >= nextHoverLineTick) {
            if (say(me, MOMENT_HOVER, null)) {
                nextHoverLineTick = now + HOVER_LINE_INTERVAL_TICKS
                        + java.util.concurrent.ThreadLocalRandom.current().nextInt(HOVER_LINE_JITTER_TICKS);
            } else {
                nextHoverLineTick = now + 20;   
            }
        }
    }

    private void observeWeaponBusy(Player me) {
        RavenRevolverMainWeapon weapon = findComponent(RavenRevolverMainWeapon.class);
        boolean busy = weapon != null && (weapon.reloading() || weapon.ammo() <= 0);
        if (busy && !weaponBusyLastTick) {
            say(me, MOMENT_RELOAD, null);
        }
        weaponBusyLastTick = busy;
    }

    private void observeControlReleased(Player me) {
        BuffComponent buff = findComponent(BuffComponent.class);
        boolean ready = buff == null || buff.canCastSkill();
        if (ready && !castReadyLastTick && controlSeenClosed) {
            say(me, MOMENT_CONTROLLED, null);
        }
        if (!ready) {
            controlSeenClosed = true;
        }
        castReadyLastTick = ready;
    }

    // ===== 受伤与表现钩子 =====

    /** 监听受伤通知，若本次伤害使血量归零则在角色清理前同步触发死亡台词。 */
    @Override
    public void onDamaged(Player source, double amount) {
        Player me = me();
        if (me != null && me.getHealth() <= 0d && !deathSaid) {
            deathSaid = true;
            say(me, MOMENT_DEATH, null);
            return;     
        }
        super.onDamaged(source, amount);
    }

    @Override
    public void start() {
        deathSaid = false;
        weaponBusyLastTick = false;
        castReadyLastTick = true;
        controlSeenClosed = false;
        nextHoverLineTick = -1;
        super.start();
    }

    /** 实时按当前击杀充能与空中状态选取对应击杀词库。 */
    @Override
    protected TextUtil.Lexicon lexiconNow() {
        RavenAirMobilityPassive flight = findComponent(RavenAirMobilityPassive.class);
        if (flight != null) {
            if (flight.killChargeJustGranted()) {
                return LEXICON_KILL_CHARGE;
            }
            if (flight.isAirborneNow()) {
                return LEXICON_KILL_AIR;
            }
        }
        return LEXICON_GROUND;
    }

    @Override
    protected TextUtil.Lexicon lexicon() {
        return LEXICON_GROUND;
    }

    /** 为各台词时刻分配对应的 {@link TextUtil.Style} 动画风格。 */
    @Override
    protected TextUtil.Style styleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> TextUtil.Style.PLAIN_FADE;                  
            case MOMENT_SPAWN -> TextUtil.Style.GROW_SLOW;                  
            case MOMENT_MELEE_HIT -> TextUtil.Style.POP_SCALE;              
            case MOMENT_SHOT_HIT -> TextUtil.Style.SLIDE_LEFT_IN;           
            case MOMENT_CAST, MOMENT_SKILL_DASH -> TextUtil.Style.FLOAT_UP_IN;   
            case MOMENT_SKILL_MOBILITY -> TextUtil.Style.SPIN_RIGHT_IN;     
            case MOMENT_SKILL_DEADEYE -> TextUtil.Style.CENTER_IN_CENTER_OUT;   
            case MOMENT_SKILL_SOMERSAULT -> TextUtil.Style.DROP_DOWN_IN;    
            case MOMENT_HOVER -> TextUtil.Style.FLOAT_UP_IN;                
            case MOMENT_LANDING -> TextUtil.Style.GROUND_SMASH;             
            case MOMENT_KILL -> TextUtil.Style.POP_STRETCH_Y;               
            case MOMENT_CONTROLLED -> TextUtil.Style.DECODE_IN;             
            case MOMENT_RELOAD -> TextUtil.Style.TYPEWRITER_FADE;           
            case MOMENT_NO_TARGET -> TextUtil.Style.RANDOM_FADE_IN_RANDOM_OUT;   
            case MOMENT_HURT -> TextUtil.Style.FLIP_RANDOM_Y_IN;            
            case MOMENT_LOW_HP -> TextUtil.Style.TYPEWRITER_BACKSPACE_BOTH;  
            case MOMENT_DEATH -> TextUtil.Style.OBFUSCATE_OUT;              
            default -> TextUtil.Style.PLAIN_FADE;
        };
    }

    /** 为全组台词统一启用加粗并按语气分配配色与颤抖效果。 */
    @Override
    protected TextUtil.Look lookFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> TextUtil.Look.colored(SLATE).withBold();
            case MOMENT_SPAWN -> TextUtil.Look.glowOf(CRIMSON).withBold();
            case MOMENT_MELEE_HIT -> TextUtil.Look.colored(CRIMSON).withBold();
            case MOMENT_SHOT_HIT -> TextUtil.Look.colored(GOLD).withBold();
            case MOMENT_CAST, MOMENT_SKILL_DASH -> TextUtil.Look.glowOf(CRIMSON).withBold();
            case MOMENT_SKILL_MOBILITY -> TextUtil.Look.gradientOf(AMBER).withBold();
            case MOMENT_SKILL_DEADEYE -> TextUtil.Look.glowOf(GOLD).withBold();
            case MOMENT_SKILL_SOMERSAULT -> TextUtil.Look.gradientOf(CRIMSON).withTremble().withBold();
            case MOMENT_HOVER -> TextUtil.Look.colored(STEEL).withBold();
            case MOMENT_LANDING -> TextUtil.Look.gradientOf(CRIMSON).withTremble().withBold();
            case MOMENT_KILL -> TextUtil.Look.glowOf(PALE).withBold();
            case MOMENT_CONTROLLED -> TextUtil.Look.colored(DEEP_RED).withTremble().withBold();
            case MOMENT_RELOAD -> TextUtil.Look.colored(STEEL).withBold();
            case MOMENT_NO_TARGET -> TextUtil.Look.colored(SLATE).withBold();
            case MOMENT_HURT -> TextUtil.Look.colored(DEEP_RED).withBold();
            case MOMENT_LOW_HP -> TextUtil.Look.colored(DEEP_RED).withTremble().withBold();
            case MOMENT_DEATH -> TextUtil.Look.gradientOf(DEEP_RED).withBold();
            default -> TextUtil.Look.colored(STEEL).withBold();
        };
    }

    /** 按场合权重返回不小于 {@value #MIN_SCALE} 的缩放字号。 */
    @Override
    protected float scaleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> 1.30f;
            case MOMENT_HOVER, MOMENT_RELOAD, MOMENT_NO_TARGET -> 1.35f;
            case MOMENT_SPAWN, MOMENT_CONTROLLED -> 1.50f;
            case MOMENT_HURT, MOMENT_LOW_HP -> 1.40f;
            case MOMENT_MELEE_HIT, MOMENT_SHOT_HIT -> 1.45f;
            case MOMENT_CAST, MOMENT_SKILL_DASH, MOMENT_SKILL_MOBILITY,
                 MOMENT_SKILL_DEADEYE, MOMENT_SKILL_SOMERSAULT -> 1.55f;
            case MOMENT_KILL -> 1.60f;
            case MOMENT_LANDING -> 1.70f;
            case MOMENT_DEATH -> 1.55f;
            default -> MIN_SCALE;
        };
    }

    @Override
    protected int speedFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE, MOMENT_HOVER -> 100;
            case MOMENT_DEATH -> 70;
            case MOMENT_MELEE_HIT, MOMENT_SHOT_HIT -> 140;
            case MOMENT_CAST, MOMENT_SKILL_DASH, MOMENT_SKILL_MOBILITY,
                 MOMENT_SKILL_DEADEYE, MOMENT_SKILL_SOMERSAULT -> 150;
            case MOMENT_KILL -> 145;
            default -> 115;
        };
    }

    @Override
    protected double groundOffsetFor(String moment) {
        return MOMENT_LANDING.equals(moment) ? 6.0d : 4.0d;
    }

    @Override
    protected boolean idleEnabled() {
        return true;
    }

    @Override
    protected boolean lowHpEnabled() {
        return true;
    }

    // ===== 内部工具 =====

    private Player me() {
        try {
            return svc().self() == null ? null : svc().self().player();
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ===== 词库 =====

    private static final String[] IDLE_LINES = {
            "空域干净。各小队保持通讯。",
            "别盯着我的腿看，它比你想的贵。",
            "所以我得替你们盯着。",
            "渡鸦，待命。……这代号谁取的？",
            "地面交给你们。",
            "如果我没回话，可能是在空中。别慌。",
            "任务结束之后，我请客。前提是都活着。",
            "我不喜欢战争，但我擅长让它快点结束。"
    };

    private static final String[] SPAWN_LINES = {
            "绯红渡鸦——到岗。",
            "空中与地面，我一并接管。",
            "散华已上膛。开始吧。"
    };

    private static final String[] MELEE_HIT_LINES = {
            "近身？你选错了对手。",
            "义体不光是用来飞的。",
            "让开，我不想在你身上浪费子弹。",
            "敲掉一个。",
            "别贴太近。",
            "这一下，算你倒霉。"
    };

    private static final String[] SHOT_HIT_LINES = {
            "命中。",
            "下一个。",
            "别动，准星已经在你身上了。",
            "全威力弹。",
            "左轮不是摆设。",
            "命中确认，继续推进。"
    };

    private static final String[] SKILL_DASH_LINES = {
            "升空。视野给我。",
            "我已就位。",
            "地面掩护，我从上方进攻。",
            "别抬头，干好你自己的工作。",
            "空中机动，准备锁定。",
            "我绕一圈，你们稳住。"
    };

    private static final String[] SKILL_DEADEYE_LINES = {
            "锁定。",
            "都别动，我来点名。",
            "装填完毕。",
            "一个都跑不了。",
            "空中还是地面？我都能打。",
            "目标太多？那就排队。",
            "别站在我视野里，除非你是队友。"
    };

    private static final String[] SKILL_SOMERSAULT_LINES = {
            "筋斗——俯冲。",
            "标记落点，别站圈里。",
            "见过特技表演吗？",
            "落地区域清空，重复，清空。",
            "这一下，地面会记住。"
    };

    private static final String[] HOVER_LINES = {
            "浮空稳定，锁定中。",
            "我在上面，你们放心。",
            "空中视野良好。",
            "让我看看你们在哪。",
            "悬停不是休息。"
    };

    private static final String[] LANDING_LINES = {
            "落地——清场。",
            "站稳了，冲击来了。",
            "我下来了，别站太近。",
            "落地确认，周围安全。"
    };

    private static final String[] LOW_HP_LINES = {
            "还能飞。别管我。",
            "义体在响……但没断。",
            "我没事，继续任务。",
            "别过来，守住你们的位置。"
    };

    private static final String[] HURT_LINES = {
            "被咬了。无碍。",
            "义体吃住了。继续。",
            "擦伤而已。别分心。",
            "我还在。守住阵线。"
    };

    private static final String[] CONTROLLED_LINES = {
            "控制解除。继续。",
            "想困住我？我的腿不是白装的。",
            "别碍事。"
    };

    private static final String[] RELOAD_LINES = {
            "换弹中，掩护我。",
            "给我一秒。",
            "别催，我在装。"
    };

    private static final String[] NO_TARGET_LINES = {
            "没有目标。继续搜索。",
            "空域干净，保持警戒。",
            "他们躲起来了。别放松。"
    };

    private static final String[] DEATH_LINES = {
            "……小队，交给你们了。",
            "别为我停……继续走。",
            "天空………"
    };

    private static final String[] KILL_GROUND_LINES = {
            "目标清除。继续。",
            "倒下一个。",
            "别停，还有下一个。",
            "确认击杀。",
            "这就是挡路的下场。",
            "小队，推进。"
    };

    private static final String[] KILL_AIR_LINES = {
            "空中清除。",
            "从上面看，你们太慢了。",
            "收工。"
    };

    private static final String[] KILL_CHARGE_LINES = {
            "机动就绪，继续。",
            "又充能了。别浪费。",
            "不经打啊。"
    };

    private static final TextUtil.Lexicon LEXICON_GROUND = build(KILL_GROUND_LINES);

    private static final TextUtil.Lexicon LEXICON_KILL_AIR = build(KILL_AIR_LINES);

    private static final TextUtil.Lexicon LEXICON_KILL_CHARGE = build(KILL_CHARGE_LINES);

    // ===== 测试读口 =====

    static final List<String> ALL_MOMENTS = List.of(
            MOMENT_IDLE, MOMENT_SPAWN, MOMENT_MELEE_HIT, MOMENT_SHOT_HIT,
            MOMENT_SKILL_DASH, MOMENT_SKILL_MOBILITY, MOMENT_SKILL_DEADEYE, MOMENT_SKILL_SOMERSAULT,
            MOMENT_HOVER, MOMENT_LANDING, MOMENT_CONTROLLED, MOMENT_RELOAD,
            MOMENT_NO_TARGET, MOMENT_HURT, MOMENT_LOW_HP, MOMENT_KILL, MOMENT_DEATH);

    static List<String> allLines() {
        List<String> out = new java.util.ArrayList<>();
        for (String[] group : List.of(IDLE_LINES, SPAWN_LINES, MELEE_HIT_LINES, SHOT_HIT_LINES,
                SKILL_DASH_LINES, SKILL_DEADEYE_LINES, SKILL_SOMERSAULT_LINES, HOVER_LINES,
                LANDING_LINES, LOW_HP_LINES, HURT_LINES, CONTROLLED_LINES, RELOAD_LINES,
                NO_TARGET_LINES, DEATH_LINES, KILL_GROUND_LINES, KILL_AIR_LINES, KILL_CHARGE_LINES)) {
            out.addAll(List.of(group));
        }
        return List.copyOf(out);
    }

    static List<String> killLines(boolean chargeJustGranted, boolean airborne) {
        TextUtil.Lexicon picked = chargeJustGranted ? LEXICON_KILL_CHARGE
                : (airborne ? LEXICON_KILL_AIR : LEXICON_GROUND);
        return picked.candidates(MOMENT_KILL);
    }

    private static TextUtil.Lexicon build(String[] killLines) {
        return lexiconOf(
                MOMENT_IDLE, IDLE_LINES,
                MOMENT_SPAWN, SPAWN_LINES,
                MOMENT_MELEE_HIT, MELEE_HIT_LINES,
                MOMENT_SHOT_HIT, SHOT_HIT_LINES,
                MOMENT_SKILL_DASH, SKILL_DASH_LINES,
                MOMENT_SKILL_MOBILITY, SKILL_DASH_LINES,
                MOMENT_SKILL_DEADEYE, SKILL_DEADEYE_LINES,
                MOMENT_SKILL_SOMERSAULT, SKILL_SOMERSAULT_LINES,
                MOMENT_HOVER, HOVER_LINES,
                MOMENT_LANDING, LANDING_LINES,
                MOMENT_LOW_HP, LOW_HP_LINES,
                MOMENT_HURT, HURT_LINES,
                MOMENT_CONTROLLED, CONTROLLED_LINES,
                MOMENT_RELOAD, RELOAD_LINES,
                MOMENT_NO_TARGET, NO_TARGET_LINES,
                MOMENT_DEATH, DEATH_LINES,
                MOMENT_KILL, killLines
        );
    }

    // ===== 描述符 =====

    /** 组件描述符，保留自类型以确保其它组件可按本类查找。 */
    public static final class Specification
            extends FloatingTextComponent.Specification<RavenFloatingTextComponent> {

        public Specification() {
            super(Component.text("散华语音"),
                    List.of(
                            Component.text("空闲：8 句氛围台词（指挥口吻）"),
                            Component.text("命中：近战 6 句 / 左轮 6 句"),
                            Component.text("技能：升空突袭与主动机动 6 句 / 死亡之眼 7 句 / 筋斗 5 句"),
                            Component.text("击杀：普通 6 句 / 空中 3 句 / 顺手充能 3 句（按当时状态自动选一组）"),
                            Component.text("状态：浮空机动中 5 句 / 落地冲击 4 句 / 受击 4 句 / 濒死 4 句 / 解控 3 句"),
                            Component.text("其他：换弹 3 句 / 无人可锁 3 句 / 死亡 3 句"),
                            Component.text("全部台词加大字号（≥1.3 倍）、加粗，并按语义选用 15 种不同的浮现风格")
                    ));
            requires(VitalsComponent.class);
        }

        @Override
        protected FloatingTextComponent createComponent(String id, ComponentServicesPort services) {
            return new RavenFloatingTextComponent(id, services, this);
        }
    }
}
